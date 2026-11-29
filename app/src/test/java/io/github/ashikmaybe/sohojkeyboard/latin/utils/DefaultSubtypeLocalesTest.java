package io.github.ashikmaybe.sohojkeyboard.latin.utils;

import static org.junit.Assert.assertEquals;

import java.util.List;

import org.junit.Test;

public class DefaultSubtypeLocalesTest {

    @Test
    public void locales_hasTwoEntries() {
        assertEquals(2, DefaultSubtypeLocales.locales().size());
    }

    @Test
    public void locales_firstIsEnglishUs() {
        assertEquals("en_US", DefaultSubtypeLocales.locales().get(0));
    }

    @Test
    public void locales_secondIsBanglaPhonetic() {
        assertEquals("bn_ZZ", DefaultSubtypeLocales.locales().get(1));
    }

    @Test
    public void locales_orderIsStableAcrossCalls() {
        final List<String> first = DefaultSubtypeLocales.locales();
        final List<String> second = DefaultSubtypeLocales.locales();
        assertEquals(first, second);
        assertEquals("en_US", first.get(0));
        assertEquals("bn_ZZ", first.get(1));
        assertEquals("en_US", second.get(0));
        assertEquals("bn_ZZ", second.get(1));
    }
}
