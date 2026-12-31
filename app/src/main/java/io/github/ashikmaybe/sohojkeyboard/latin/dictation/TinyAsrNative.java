/*
 * Copyright (C) 2026
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3.
 */
package io.github.ashikmaybe.sohojkeyboard.latin.dictation;

/**
 * JNI bridge to the tinyasr C API.
 */
public final class TinyAsrNative {
    static {
        System.loadLibrary("tinyasr_jni");
    }

    private TinyAsrNative() {
        // Utility class.
    }

    public static native long loadModel(String asrPath, String vadPath);
    public static native void freeModel(long model);
    public static native long createSession(long model, String lang, int beam);
    public static native String push(long session, float[] samples, int length);
    public static native String finish(long session);
    public static native void freeSession(long session);
}
