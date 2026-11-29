package io.github.ashikmaybe.sohojkeyboard.latin.utils;

import java.util.Arrays;
import java.util.List;

public final class DefaultSubtypeLocales {

    private DefaultSubtypeLocales() {
        // This utility class is not publicly instantiable.
    }

    public static List<String> locales() {
        return Arrays.asList("en_US", "bn_ZZ");
    }
}
