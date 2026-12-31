/*
 * Copyright (C) 2026
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, version 3.
 */
package io.github.ashikmaybe.sohojkeyboard.latin.dictation;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TinyAsrEngineTest {
    @Test
    public void commitEventsBuildCommittedText() {
        final TinyAsrEngine engine = new TinyAsrEngine();
        engine.applyEvents("[{\"type\":\"commit\",\"words\":[{\"text\":\"Hello\",\"start\":0.0,\"end\":0.5},{\"text\":\"world\",\"start\":0.5,\"end\":1.0}]}]");
        assertEquals("Hello world", engine.committedTextForTest());
        assertEquals("", engine.partialTextForTest());
    }

    @Test
    public void partialEventsReplacePartialOnly() {
        final TinyAsrEngine engine = new TinyAsrEngine();
        engine.applyEvents("[{\"type\":\"commit\",\"words\":[{\"text\":\"Hello\",\"start\":0.0,\"end\":0.5}]}]");
        engine.applyEvents("[{\"type\":\"partial\",\"open\":[{\"text\":\"wor\",\"start\":0.5,\"end\":0.8}],\"tail\":[]}]");
        assertEquals("Hello", engine.committedTextForTest());
        assertEquals("wor", engine.partialTextForTest());
        assertEquals("Hello wor", engine.snapshot().composingText());
    }

    @Test
    public void replaceEventReplacesCommittedText() {
        final TinyAsrEngine engine = new TinyAsrEngine();
        engine.applyEvents("[{\"type\":\"commit\",\"words\":[{\"text\":\"hello\",\"start\":0.0,\"end\":0.5}]}]");
        engine.applyEvents("[{\"type\":\"replace\",\"words\":[{\"text\":\"Hello.\",\"start\":0.0,\"end\":0.5}]}]");
        assertEquals("Hello.", engine.committedTextForTest());
        assertEquals("", engine.partialTextForTest());
    }

    @Test
    public void joinedWordsDoNotInsertSpace() {
        final TinyAsrEngine engine = new TinyAsrEngine();
        engine.applyEvents("[{\"type\":\"commit\",\"words\":[{\"text\":\"你\",\"start\":0.0,\"end\":0.2},{\"text\":\"好\",\"start\":0.2,\"end\":0.4,\"join\":true}]}]");
        assertEquals("你好", engine.committedTextForTest());
    }
}
