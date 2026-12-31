/*
 * Copyright (C) 2026
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3.
 */
package io.github.ashikmaybe.sohojkeyboard.latin.dictation;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Handler;
import android.os.Looper;
import android.view.inputmethod.InputConnection;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Handles on-device voice dictation for the IME.
 *
 * <p>All engine/AudioRecord work happens on a worker thread. InputConnection updates are posted
 * to the main thread. Not safe for concurrent calls except stop/cancel from any thread.
 */
public final class DictationController {
    public enum State { IDLE, LISTENING, PROCESSING, ERROR }

    public interface Host {
        Context getContext();
        InputConnection getCurrentInputConnection();
        String getDictationLanguageCode(); // "en" or "bn" or null
        void onDictationStateChanged(State state);
        void requestDictationPermission();
    }

    private static final int SAMPLE_RATE = 16000;
    private static final int CHANNEL = AudioFormat.CHANNEL_IN_MONO;
    private static final int FORMAT = AudioFormat.ENCODING_PCM_16BIT;
    private static final int CHUNK_MS = 100;
    private static final int CHUNK_SAMPLES = SAMPLE_RATE * CHUNK_MS / 1000;
    private static final int MAX_BUFFER_SECONDS = 60;

    private final Host mHost;
    private final Handler mMainHandler = new Handler(Looper.getMainLooper());
    private final TinyAsrEngine mEngine = new TinyAsrEngine();

    private final Object mLock = new Object();
    private State mState = State.IDLE;
    private AudioRecord mAudioRecord;
    private Thread mThread;
    private AtomicBoolean mStopRequested;
    private String mLoadedModelKey;

    public DictationController(final Host host) {
        mHost = host;
    }

    public State getState() {
        synchronized (mLock) { return mState; }
    }

    public boolean isActive() {
        final State s = getState();
        return s == State.LISTENING || s == State.PROCESSING;
    }

    public void toggle() {
        final State state = getState();
        if (state == State.LISTENING) {
            stopAndTranscribe();
        } else if (state == State.PROCESSING) {
            cancel();
        } else {
            start();
        }
    }

    public void start() {
        synchronized (mLock) {
            if (mState == State.LISTENING || mState == State.PROCESSING) return;
        }
        final Context context = mHost.getContext();
        if (context == null) return;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M
                && context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            setState(State.IDLE);
            mHost.requestDictationPermission();
            return;
        }
        final String lang = mHost.getDictationLanguageCode();
        if (lang == null) {
            setState(State.ERROR);
            return;
        }
        final AtomicBoolean stopFlag = new AtomicBoolean(false);
        synchronized (mLock) {
            mStopRequested = stopFlag;
            setStateLocked(State.PROCESSING);
        }
        final Thread t = new Thread(() -> runSession(lang, stopFlag), "sohoj-dictation");
        synchronized (mLock) {
            mThread = t;
        }
        t.start();
    }

    public void stopAndTranscribe() {
        final AtomicBoolean stopFlag;
        synchronized (mLock) {
            stopFlag = mStopRequested;
            if (mState != State.LISTENING) return;
            setStateLocked(State.PROCESSING);
        }
        if (stopFlag != null) stopFlag.set(true);
        // Worker thread will finish and commit.
    }

    /** Stops recording and discards composing text. Safe to call from any thread. */
    public void cancel() {
        final Thread t;
        final AtomicBoolean stopFlag;
        final AudioRecord ar;
        final boolean wasActive;
        synchronized (mLock) {
            wasActive = mState == State.LISTENING || mState == State.PROCESSING || mEngine.isSessionActive();
            stopFlag = mStopRequested;
            t = mThread;
            ar = mAudioRecord;
            mStopRequested = null;
            mThread = null;
            mAudioRecord = null;
        }
        if (stopFlag != null) stopFlag.set(true);
        if (ar != null) {
            try { ar.stop(); } catch (Throwable ignored) {}
            try { ar.release(); } catch (Throwable ignored) {}
        }
        if (t != null && t != Thread.currentThread()) {
            try { t.join(1500); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); }
        }
        synchronized (mLock) {
            if (mEngine.isSessionActive()) mEngine.cancelSession();
            if (mState != State.IDLE) setStateLocked(State.IDLE);
        }
        if (wasActive) {
            postToMain(() -> {
                final InputConnection ic = mHost.getCurrentInputConnection();
                if (ic != null) ic.setComposingText("", 1);
            });
        }
    }

    /** Release resources. Called when IME is finishing. */
    public void shutdown() {
        cancel();
        synchronized (mLock) {
            mEngine.releaseModel();
            mLoadedModelKey = null;
        }
    }

    private void runSession(final String lang, final AtomicBoolean stopFlag) {
        try {
            final Context context = mHost.getContext();
            if (context == null) { fail(); return; }
            if (!ensureModelLoaded(context, lang)) { fail(); return; }
            synchronized (mLock) {
                if (stopFlag.get()) { setStateLocked(State.IDLE); return; }
                if (!mEngine.startSession(lang)) { failLocked(); return; }
            }

            final int minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL, FORMAT);
            final int bufSize = Math.max(minBuf, CHUNK_SAMPLES * 2 * 2);
            final AudioRecord record = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE, CHANNEL, FORMAT, bufSize);
            synchronized (mLock) {
                if (stopFlag.get()) {
                    record.release();
                    mEngine.cancelSession();
                    setStateLocked(State.IDLE);
                    return;
                }
                mAudioRecord = record;
            }
            if (record.getState() != AudioRecord.STATE_INITIALIZED) {
                record.release();
                synchronized (mLock) { mAudioRecord = null; mEngine.cancelSession(); failLocked(); }
                return;
            }
            final short[] chunk = new short[CHUNK_SAMPLES];
            int totalSamples = 0;
            record.startRecording();
            synchronized (mLock) {
                if (!stopFlag.get() && mState == State.PROCESSING) {
                    setStateLocked(State.LISTENING);
                }
            }
            while (!stopFlag.get()) {
                final int read = record.read(chunk, 0, CHUNK_SAMPLES);
                if (read > 0) {
                    totalSamples += read;
                    if (totalSamples > SAMPLE_RATE * MAX_BUFFER_SECONDS) {
                        stopFlag.set(true);
                        break;
                    }
                    final TinyAsrEngine.Result r;
                    synchronized (mLock) {
                        r = mEngine.pushPcm16(chunk, read);
                    }
                    final String composing = r.composingText();
                    postToMain(() -> {
                        final InputConnection ic = mHost.getCurrentInputConnection();
                        if (ic != null) ic.setComposingText(composing, 1);
                    });
                } else if (read == 0) {
                    try { Thread.sleep(10); } catch (InterruptedException ignored) { break; }
                } else {
                    break;
                }
            }
            try { record.stop(); } catch (Throwable ignored) {}
            try { record.release(); } catch (Throwable ignored) {}
            synchronized (mLock) { mAudioRecord = null; }

            final TinyAsrEngine.Result finalResult;
            synchronized (mLock) {
                finalResult = mEngine.finishSession();
                setStateLocked(State.IDLE);
            }
            final String finalText = finalResult.composingText();
            postToMain(() -> {
                final InputConnection ic = mHost.getCurrentInputConnection();
                if (ic == null) return;
                if (finalText == null || finalText.isEmpty()) {
                    ic.setComposingText("", 1);
                } else {
                    ic.setComposingText(finalText, 1);
                    ic.commitText(finalText, 1);
                }
            });
        } catch (Throwable t) {
            synchronized (mLock) {
                if (mEngine.isSessionActive()) mEngine.cancelSession();
                failLocked();
            }
            postToMain(() -> {
                final InputConnection ic = mHost.getCurrentInputConnection();
                if (ic != null) ic.setComposingText("", 1);
            });
        } finally {
            synchronized (mLock) {
                mThread = null;
            }
        }
    }

    private boolean ensureModelLoaded(final Context context, final String lang) {
        final String modelName;
        final String modelAsset;
        if ("bn".equals(lang)) {
            modelName = "bn";
            modelAsset = "dictation/bn.tzf.gz";
        } else {
            modelName = "en";
            modelAsset = "dictation/en-es-it-pt.tzf.gz";
        }
        synchronized (mLock) {
            if (mEngine.isModelLoaded() && modelName.equals(mLoadedModelKey)) return true;
            mEngine.releaseModel();
            mLoadedModelKey = null;
        }
        try {
            final File dir = new File(context.getFilesDir(), "dictation-models");
            if (!dir.exists() && !dir.mkdirs()) return false;
            final File vadFile = extractAsset(context, "dictation/silero_vad.onnx", new File(dir, "silero_vad.onnx"));
            final File asrFile = extractAsset(context, modelAsset, new File(dir, modelName + ".tzf"));
            if (vadFile == null || asrFile == null) return false;
            synchronized (mLock) {
                final boolean ok = mEngine.loadModel(asrFile, vadFile);
                if (ok) mLoadedModelKey = modelName;
                return ok;
            }
        } catch (Throwable t) {
            return false;
        }
    }

    private static File extractAsset(final Context context, final String assetName, final File outFile) throws IOException {
        if (outFile.exists() && outFile.length() > 0) return outFile;
        final File tmp = new File(outFile.getParentFile(), outFile.getName() + ".tmp");
        try (InputStream raw = context.getAssets().open(assetName);
             InputStream in = assetName.endsWith(".gz") ? new java.util.zip.GZIPInputStream(raw) : raw;
             FileOutputStream out = new FileOutputStream(tmp)) {
            final byte[] buf = new byte[8192];
            int read;
            while ((read = in.read(buf)) >= 0) {
                if (read > 0) out.write(buf, 0, read);
            }
            out.flush();
        }
        if (!tmp.renameTo(outFile)) {
            if (outFile.exists() && outFile.length() > 0) {
                //noinspection ResultOfMethodCallIgnored
                tmp.delete();
                return outFile;
            }
            throw new IOException("Failed to rename extracted model");
        }
        return outFile;
    }

    private void fail() {
        synchronized (mLock) { failLocked(); }
    }

    private void failLocked() {
        setStateLocked(State.ERROR);
    }

    private void setState(final State state) {
        synchronized (mLock) { setStateLocked(state); }
    }

    private void setStateLocked(final State state) {
        mState = state;
        postToMain(() -> mHost.onDictationStateChanged(state));
    }

    private void postToMain(final Runnable r) {
        if (Looper.myLooper() == Looper.getMainLooper()) r.run();
        else mMainHandler.post(r);
    }
}
