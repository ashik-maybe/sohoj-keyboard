/*
 * Copyright (C) 2026
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3.
 */
package io.github.ashikmaybe.sohojkeyboard.latin.dictation;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Small wrapper around tinyasr's streaming session API.
 *
 * <p>Not thread-safe. Call from a single dictation worker thread.
 */
public final class TinyAsrEngine {
    public static final class Result {
        public final String committedText;
        public final String partialText;
        public final boolean hasReplace;

        Result(final String committedText, final String partialText, final boolean hasReplace) {
            this.committedText = committedText;
            this.partialText = partialText;
            this.hasReplace = hasReplace;
        }

        public String composingText() {
            if (committedText.isEmpty()) return partialText;
            if (partialText.isEmpty()) return committedText;
            final char last = committedText.charAt(committedText.length() - 1);
            if (last == ' ' || last == '\n') return committedText + partialText;
            return committedText + " " + partialText;
        }
    }

    private long mModel;
    private long mSession;
    private final StringBuilder mCommitted = new StringBuilder();
    private String mPartial = "";

    public boolean isModelLoaded() {
        return mModel != 0;
    }

    public boolean isSessionActive() {
        return mSession != 0;
    }

    public boolean loadModel(final File asrModel, final File vadModel) {
        releaseModel();
        if (asrModel == null || vadModel == null || !asrModel.isFile() || !vadModel.isFile()) {
            return false;
        }
        mModel = TinyAsrNative.loadModel(asrModel.getAbsolutePath(), vadModel.getAbsolutePath());
        return mModel != 0;
    }

    public void releaseModel() {
        finishSession();
        if (mModel != 0) {
            TinyAsrNative.freeModel(mModel);
            mModel = 0;
        }
    }

    public boolean startSession(final String langCode) {
        finishSession();
        mCommitted.setLength(0);
        mPartial = "";
        if (mModel == 0) return false;
        mSession = TinyAsrNative.createSession(mModel, langCode, 0);
        return mSession != 0;
    }

    public Result pushPcm16(final short[] pcm16, final int length) {
        if (mSession == 0 || pcm16 == null || length <= 0) {
            return snapshot();
        }
        final float[] samples = new float[length];
        for (int i = 0; i < length; i++) {
            samples[i] = pcm16[i] / 32768.0f;
        }
        final String json = TinyAsrNative.push(mSession, samples, length);
        applyEvents(json);
        return snapshot();
    }

    public Result finishSession() {
        if (mSession == 0) {
            return snapshot();
        }
        final String json = TinyAsrNative.finish(mSession);
        applyEvents(json);
        TinyAsrNative.freeSession(mSession);
        mSession = 0;
        final Result result = snapshot();
        mPartial = "";
        return result;
    }

    public void cancelSession() {
        if (mSession != 0) {
            TinyAsrNative.freeSession(mSession);
            mSession = 0;
        }
        mCommitted.setLength(0);
        mPartial = "";
    }

    public Result snapshot() {
        return new Result(mCommitted.toString(), mPartial, false);
    }

    /* package */ String committedTextForTest() {
        return mCommitted.toString();
    }

    /* package */ String partialTextForTest() {
        return mPartial;
    }

    void applyEvents(final String json) {
        if (json == null || json.isEmpty()) return;
        final List<Object> events = parseJsonArray(json);
        for (Object evObj : events) {
            if (!(evObj instanceof JsonMap)) continue;
            final JsonMap event = (JsonMap) evObj;
            final String type = event.getString("type");
            if ("commit".equals(type)) {
                appendWords(mCommitted, event.getArray("words"));
                mPartial = "";
            } else if ("replace".equals(type)) {
                mCommitted.setLength(0);
                appendWords(mCommitted, event.getArray("words"));
                mPartial = "";
            } else if ("partial".equals(type)) {
                final StringBuilder partial = new StringBuilder();
                appendWords(partial, event.getArray("open"));
                appendWords(partial, event.getArray("tail"));
                mPartial = partial.toString();
            }
        }
    }

    private static void appendWords(final StringBuilder out, final List<Object> words) {
        if (words == null) return;
        for (Object wObj : words) {
            if (!(wObj instanceof JsonMap)) continue;
            final JsonMap word = (JsonMap) wObj;
            String text = word.getString("text");
            if (text == null || text.isEmpty()) continue;
            final boolean join = word.getBoolean("join", false);
            if (out.length() > 0 && !join) {
                final char last = out.charAt(out.length() - 1);
                if (last != ' ' && last != '\n') {
                    out.append(' ');
                }
            }
            if (!join) {
                text = trimLeadingSpaces(text);
            }
            if (text.isEmpty()) continue;
            out.append(text);
        }
    }

    private static String trimLeadingSpaces(final String text) {
        int i = 0;
        while (i < text.length() && text.charAt(i) == ' ') i++;
        return i == 0 ? text : text.substring(i);
    }

    static final class JsonMap {
        final LinkedHashMap<String, Object> map = new LinkedHashMap<>();
        String getString(final String key) {
            final Object v = map.get(key);
            return v instanceof String ? (String) v : null;
        }
        boolean getBoolean(final String key, final boolean def) {
            final Object v = map.get(key);
            return v instanceof Boolean ? ((Boolean) v).booleanValue() : def;
        }
        @SuppressWarnings("unchecked")
        List<Object> getArray(final String key) {
            final Object v = map.get(key);
            return v instanceof List ? (List<Object>) v : null;
        }
    }

    static List<Object> parseJsonArray(final String json) {
        final Parser p = new Parser(json);
        final Object v = p.parseValue();
        if (v instanceof List) {
            @SuppressWarnings("unchecked") final List<Object> list = (List<Object>) v;
            return list;
        }
        return new ArrayList<Object>();
    }

    private static final class Parser {
        private final String s;
        private int i;

        Parser(final String s) { this.s = s; this.i = 0; }

        Object parseValue() {
            skipWs();
            if (i >= s.length()) return null;
            final char c = s.charAt(i);
            if (c == '{') return parseObject();
            if (c == '[') return parseArray();
            if (c == '"') return parseString();
            if (c == 't') return parseLiteral("true", Boolean.TRUE);
            if (c == 'f') return parseLiteral("false", Boolean.FALSE);
            if (c == 'n') return parseLiteral("null", null);
            if (c == '-' || (c >= '0' && c <= '9')) return parseNumber();
            i++;
            return null;
        }

        private JsonMap parseObject() {
            final JsonMap obj = new JsonMap();
            i++; // {
            skipWs();
            if (i < s.length() && s.charAt(i) == '}') { i++; return obj; }
            while (i < s.length()) {
                skipWs();
                final String key = parseString();
                skipWs();
                if (i < s.length() && s.charAt(i) == ':') i++;
                final Object val = parseValue();
                if (key != null) obj.map.put(key, val);
                skipWs();
                if (i >= s.length()) break;
                final char c = s.charAt(i);
                if (c == ',') { i++; continue; }
                if (c == '}') { i++; break; }
                i++;
            }
            return obj;
        }

        private List<Object> parseArray() {
            final ArrayList<Object> arr = new ArrayList<Object>();
            i++; // [
            skipWs();
            if (i < s.length() && s.charAt(i) == ']') { i++; return arr; }
            while (i < s.length()) {
                final Object v = parseValue();
                arr.add(v);
                skipWs();
                if (i >= s.length()) break;
                final char c = s.charAt(i);
                if (c == ',') { i++; continue; }
                if (c == ']') { i++; break; }
                i++;
            }
            return arr;
        }

        private String parseString() {
            if (i >= s.length() || s.charAt(i) != '"') return "";
            i++; // opening quote
            final StringBuilder sb = new StringBuilder();
            while (i < s.length()) {
                final char c = s.charAt(i++);
                if (c == '"') break;
                if (c == '\\') {
                    if (i >= s.length()) break;
                    final char e = s.charAt(i++);
                    switch (e) {
                        case '"': sb.append('"'); break;
                        case '\\': sb.append('\\'); break;
                        case '/': sb.append('/'); break;
                        case 'n': sb.append('\n'); break;
                        case 'r': sb.append('\r'); break;
                        case 't': sb.append('\t'); break;
                        case 'b': sb.append('\b'); break;
                        case 'f': sb.append('\f'); break;
                        case 'u':
                            if (i + 4 <= s.length()) {
                                try {
                                    sb.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                                } catch (NumberFormatException ignored) {}
                                i += 4;
                            }
                            break;
                        default: sb.append(e); break;
                    }
                } else {
                    sb.append(c);
                }
            }
            return sb.toString();
        }

        private Object parseNumber() {
            final int start = i;
            if (i < s.length() && s.charAt(i) == '-') i++;
            while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') i++;
            if (i < s.length() && s.charAt(i) == '.') {
                i++;
                while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') i++;
            }
            if (i < s.length() && (s.charAt(i) == 'e' || s.charAt(i) == 'E')) {
                i++;
                if (i < s.length() && (s.charAt(i) == '+' || s.charAt(i) == '-')) i++;
                while (i < s.length() && s.charAt(i) >= '0' && s.charAt(i) <= '9') i++;
            }
            try {
                return Double.valueOf(s.substring(start, i));
            } catch (NumberFormatException e) {
                return Double.valueOf(0);
            }
        }

        private Object parseLiteral(final String literal, final Object value) {
            if (s.regionMatches(i, literal, 0, literal.length())) {
                i += literal.length();
                return value;
            }
            i++;
            return null;
        }

        private void skipWs() {
            while (i < s.length()) {
                final char c = s.charAt(i);
                if (c == ' ' || c == '\n' || c == '\r' || c == '\t') i++;
                else break;
            }
        }
    }
}
