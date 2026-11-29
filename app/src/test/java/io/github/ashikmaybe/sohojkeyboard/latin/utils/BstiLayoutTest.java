package io.github.ashikmaybe.sohojkeyboard.latin.utils;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

public class BstiLayoutTest {

    private static final String NS = "http://schemas.android.com/apk/res-auto";

    private static final String[] ROW1_BASE = {
            "\u0999", "\u09AF", "\u09A1", "\u09AA", "\u099F",
            "\u099A", "\u099C", "\u09B9", "\u0997", "\u09DC"
    };
    private static final String[] ROW1_SHIFT = {
            "\u0982", "\u09DF", "\u09A2", "\u09AB", "\u09A0",
            "\u099B", "\u099D", "\u099E", "\u0998", "\u09DD"
    };
    private static final String[] ROW2_BASE = {
            "\u09C3", "\u09C1", "\u09BF", "\u09BE", "\u09CD",
            "\u09AC", "\u0995", "\u09A4", "\u09A6"
    };
    private static final String[] ROW2_SHIFT = {
            "\u09B0\u09CD", "\u09C2", "\u09C0", "\u0985", "\u0981",
            "\u09AD", "\u0996", "\u09A5", "\u09A7"
    };
    private static final String[] ROW3_BASE = {
            "\u09CD\u09AF", "\u09CB", "\u09C7", "\u09B0",
            "\u09A8", "\u09B8", "\u09AE"
    };
    private static final String[] ROW3_SHIFT = {
            "\u09CD\u09AF", "\u09CC", "\u09C8", "\u09B2",
            "\u09A3", "\u09B7", "\u09B6"
    };

    @Test
    public void baseKeySpecs_matchBstiLayout() throws Exception {
        assertEquals(expectedBase(), readKeySpecs(
                "src/main/res/xml/rowkeys_bsti1.xml",
                "src/main/res/xml/rowkeys_bsti2.xml",
                "src/main/res/xml/rowkeys_bsti3.xml"));
    }

    @Test
    public void shiftKeySpecs_matchBstiLayout() throws Exception {
        assertEquals(expectedShift(), readKeySpecs(
                "src/main/res/xml/rowkeys_bsti_shift1.xml",
                "src/main/res/xml/rowkeys_bsti_shift2.xml",
                "src/main/res/xml/rowkeys_bsti_shift3.xml"));
    }

    @Test
    public void baseKeyHintLabels_matchShiftWhereDifferent_andOmittedWhereSame() throws Exception {
        final List<String> base = expectedBase();
        final List<String> shift = expectedShift();
        final List<String> hints = readKeyHintLabels(
                "src/main/res/xml/rowkeys_bsti1.xml",
                "src/main/res/xml/rowkeys_bsti2.xml",
                "src/main/res/xml/rowkeys_bsti3.xml");
        assertEquals(base.size(), hints.size());
        for (int i = 0; i < base.size(); i++) {
            if (base.get(i).equals(shift.get(i))) {
                assertNull("hint should be omitted where shift == base at index " + i,
                        hints.get(i));
            } else {
                assertEquals("hint should match shift at index " + i, shift.get(i), hints.get(i));
            }
        }
    }

    @Test
    public void shiftRows_haveNoKeyHintLabel() throws Exception {
        final List<String> hints = readKeyHintLabels(
                "src/main/res/xml/rowkeys_bsti_shift1.xml",
                "src/main/res/xml/rowkeys_bsti_shift2.xml",
                "src/main/res/xml/rowkeys_bsti_shift3.xml");
        for (int i = 0; i < hints.size(); i++) {
            assertNull("shift hint should be absent at index " + i, hints.get(i));
        }
    }

    @Test
    public void requiredCodePoints_presentInBaseOrShiftKeySpecs() throws Exception {
        final StringBuilder all = new StringBuilder();
        for (String s : expectedBase()) all.append(s);
        for (String s : expectedShift()) all.append(s);
        final String combined = all.toString();
        assertTrue(combined.indexOf('\u09DC') >= 0);
        assertTrue(combined.indexOf('\u09DD') >= 0);
        assertTrue(combined.indexOf('\u09DF') >= 0);
        assertTrue(combined.indexOf('\u09CB') >= 0);
        assertTrue(combined.indexOf('\u09CC') >= 0);
    }

    @Test
    public void defaultSubtypeLocales_stillHasOnlyEnUsAndBnZz() {
        assertEquals(Arrays.asList("en_US", "bn_ZZ"), DefaultSubtypeLocales.locales());
        assertEquals(2, DefaultSubtypeLocales.locales().size());
    }

    @Test
    public void shiftKey_isPresentInBothBstiLayouts() throws Exception {
        assertTrue(hasShiftKey("src/main/res/xml/rows_bengali_bsti.xml"));
        assertTrue(hasShiftKey("src/main/res/xml/rows_bengali_bsti_shift.xml"));
    }

    @Test
    public void moreKeys_matchSourceOverlaysOnBaseAndShiftLayers() throws Exception {
        final Map<String, List<String>> baseExpected = expectedBaseMoreKeys();
        final List<String> baseSpecs = readKeySpecs(
                "src/main/res/xml/rowkeys_bsti1.xml",
                "src/main/res/xml/rowkeys_bsti2.xml",
                "src/main/res/xml/rowkeys_bsti3.xml");
        final List<String> baseMoreKeys = readMoreKeys(
                "src/main/res/xml/rowkeys_bsti1.xml",
                "src/main/res/xml/rowkeys_bsti2.xml",
                "src/main/res/xml/rowkeys_bsti3.xml");
        assertEquals(26, baseSpecs.size());
        assertEquals(baseSpecs.size(), baseMoreKeys.size());
        for (int i = 0; i < baseSpecs.size(); i++) {
            final String key = baseSpecs.get(i);
            final List<String> expected = baseExpected.containsKey(key)
                    ? baseExpected.get(key) : Collections.<String>emptyList();
            assertEquals("base moreKeys for " + key + " at index " + i,
                    expected, splitMoreKeys(baseMoreKeys.get(i)));
        }

        final Map<String, List<String>> shiftExpected = expectedShiftMoreKeys();
        final List<String> shiftSpecs = readKeySpecs(
                "src/main/res/xml/rowkeys_bsti_shift1.xml",
                "src/main/res/xml/rowkeys_bsti_shift2.xml",
                "src/main/res/xml/rowkeys_bsti_shift3.xml");
        final List<String> shiftMoreKeys = readMoreKeys(
                "src/main/res/xml/rowkeys_bsti_shift1.xml",
                "src/main/res/xml/rowkeys_bsti_shift2.xml",
                "src/main/res/xml/rowkeys_bsti_shift3.xml");
        assertEquals(26, shiftSpecs.size());
        assertEquals(shiftSpecs.size(), shiftMoreKeys.size());
        for (int i = 0; i < shiftSpecs.size(); i++) {
            final String key = shiftSpecs.get(i);
            final List<String> expected = shiftExpected.containsKey(key)
                    ? shiftExpected.get(key) : Collections.<String>emptyList();
            assertEquals("shift moreKeys for " + key + " at index " + i,
                    expected, splitMoreKeys(shiftMoreKeys.get(i)));
        }
    }

    private static Map<String, List<String>> expectedBaseMoreKeys() {
        final Map<String, List<String>> m = new HashMap<String, List<String>>();
        m.put("\u09C3", Collections.singletonList("\u098B"));
        m.put("\u09C1", Collections.singletonList("\u0989"));
        m.put("\u09BF", Collections.singletonList("\u0987"));
        m.put("\u09BE", Collections.singletonList("\u0986"));
        m.put("\u09A4", Collections.singletonList("\u09CE"));
        m.put("\u09CB", Collections.singletonList("\u0993"));
        m.put("\u09C7", Collections.singletonList("\u098F"));
        m.put("\u09AE", Collections.singletonList("\u0983"));
        return m;
    }

    private static Map<String, List<String>> expectedShiftMoreKeys() {
        final Map<String, List<String>> m = new HashMap<String, List<String>>();
        m.put("\u0982", Collections.singletonList("\u0999\u09CD\u0995"));
        m.put("\u09DF", Collections.singletonList("\u099E\u09CD\u099D"));
        m.put("\u099B", Collections.singletonList("\u099E\u09CD\u099B"));
        m.put("\u099D", Collections.singletonList("\u099C\u09CD\u099E"));
        m.put("\u099E", Collections.singletonList("\u099E\u09CD\u099C"));
        m.put("\u0998", Collections.singletonList("\u0999\u09CD\u0997"));
        m.put("\u09C2", Collections.singletonList("\u098A"));
        m.put("\u09C0", Collections.singletonList("\u0988"));
        m.put("\u0996", Collections.singletonList("\u0995\u09CD\u09B7"));
        m.put("\u09CC", Collections.singletonList("\u0994"));
        m.put("\u09C8", Collections.singletonList("\u0990"));
        m.put("\u09B2", Collections.singletonList("\u09AC\u09BC\u09CD\u09AF"));
        m.put("\u09A3", Collections.singletonList("\u099E\u09CD\u099A"));
        m.put("\u09B7", Collections.singletonList("\u09B7\u09CD\u09A3"));
        m.put("\u09B6", Collections.singletonList("\u09B9\u09CD\u09AE"));
        return m;
    }

    private static List<String> splitMoreKeys(String moreKeys) {
        if (moreKeys == null || moreKeys.isEmpty()) {
            return Collections.<String>emptyList();
        }
        return Arrays.asList(moreKeys.split(","));
    }

    private static List<String> readMoreKeys(String... paths) throws Exception {
        final List<String> out = new ArrayList<String>();
        for (String path : paths) {
            for (Element key : readKeys(path)) {
                if (key.hasAttributeNS(NS, "moreKeys")) {
                    out.add(key.getAttributeNS(NS, "moreKeys"));
                } else {
                    out.add(null);
                }
            }
        }
        return out;
    }

    private static boolean hasShiftKey(String path) throws Exception {
        for (Element key : readKeys(path)) {
            if ("shiftKeyStyle".equals(key.getAttributeNS(NS, "keyStyle"))) {
                return true;
            }
        }
        return false;
    }

    private static List<String> expectedBase() {
        final List<String> out = new ArrayList<String>(26);
        out.addAll(Arrays.asList(ROW1_BASE));
        out.addAll(Arrays.asList(ROW2_BASE));
        out.addAll(Arrays.asList(ROW3_BASE));
        return out;
    }

    private static List<String> expectedShift() {
        final List<String> out = new ArrayList<String>(26);
        out.addAll(Arrays.asList(ROW1_SHIFT));
        out.addAll(Arrays.asList(ROW2_SHIFT));
        out.addAll(Arrays.asList(ROW3_SHIFT));
        return out;
    }

    private static List<String> readKeySpecs(String... paths) throws Exception {
        final List<String> specs = new ArrayList<String>();
        for (String path : paths) {
            for (Element key : readKeys(path)) {
                specs.add(key.getAttributeNS(NS, "keySpec"));
            }
        }
        return specs;
    }

    private static List<String> readKeyHintLabels(String... paths) throws Exception {
        final List<String> hints = new ArrayList<String>();
        for (String path : paths) {
            for (Element key : readKeys(path)) {
                if (key.hasAttributeNS(NS, "keyHintLabel")) {
                    hints.add(key.getAttributeNS(NS, "keyHintLabel"));
                } else {
                    hints.add(null);
                }
            }
        }
        return hints;
    }

    private static List<Element> readKeys(String path) throws Exception {
        final DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        final Document doc = factory.newDocumentBuilder().parse(new File(path));
        final NodeList nodes = doc.getElementsByTagName("Key");
        final List<Element> keys = new ArrayList<Element>(nodes.getLength());
        for (int i = 0; i < nodes.getLength(); i++) {
            final Node node = nodes.item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE) {
                keys.add((Element) node);
            }
        }
        return keys;
    }
}
