// SPDX-License-Identifier: Apache-2.0
package app.open360;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

public final class BleScanTest {
    private static BleScan.Device dev(String name) {
        return new BleScan.Device(name, "00:11:22:33:44:55", -50);
    }

    @Test public void cameraNamesMatch() {
        assertTrue(BleScan.looksLikeCamera("X5 AB12CD"));
        assertTrue(BleScan.looksLikeCamera("X6 FF0011"));
        assertTrue(BleScan.looksLikeCamera("Insta360 X4 001122"));
        assertTrue(BleScan.looksLikeCamera("GO 3 ABC123"));
        assertTrue(BleScan.looksLikeCamera("GO ULTRA XYZ"));
        assertTrue(BleScan.looksLikeCamera("Ace Pro 2 XYZ"));
        assertTrue(BleScan.looksLikeCamera("ONE RS 99AA99"));
        assertTrue(BleScan.looksLikeCamera("Sphere 36FGXR"));
        assertTrue(BleScan.looksLikeCamera("Luna Ultra AB12"));
    }

    @Test public void nonCameraNamesDoNotMatch() {
        assertFalse(BleScan.looksLikeCamera(null));
        assertFalse(BleScan.looksLikeCamera(""));
        assertFalse(BleScan.looksLikeCamera("   "));
        assertFalse(BleScan.looksLikeCamera("Pixel Buds"));
        assertFalse(BleScan.looksLikeCamera("00:11:22:33:44:55"));
        assertFalse(BleScan.looksLikeCamera("Keyboard K380"));
        assertFalse(BleScan.looksLikeCamera("ELK-BLEDDM"));
    }

    @Test public void caseInsensitiveAndTurkishLocaleSafe() {
        assertTrue(BleScan.looksLikeCamera("x5 ab12cd"));
        assertTrue(BleScan.looksLikeCamera("insta360 ace"));
    }

    @Test public void wifiSsidGuessAppendsOscSuffix() {
        assertEquals("X5 8HJ96U.OSC", BleScan.guessWifiSsid("X5 8HJ96U"));
        assertEquals("X5 8HJ96U.OSC", BleScan.guessWifiSsid("X5 8HJ96U.OSC"));
        assertEquals("GO 3 ABC123.OSC", BleScan.guessWifiSsid("GO 3 ABC123"));
        assertEquals("Pixel Buds", BleScan.guessWifiSsid("Pixel Buds"));
        assertEquals(null, BleScan.guessWifiSsid(null));
        assertEquals(null, BleScan.guessWifiSsid("  "));
        assertEquals("X5 8HJ96U.OSC", BleScan.guessWifiSsid("  X5 8HJ96U  "));
    }

    @Test public void onlyCameraLikeSingleMatch() {
        BleScan.Device x5 = dev("X5 8HJ96U");
        assertSame(x5, BleScan.onlyCameraLike(Arrays.asList(dev("Pixel Buds"), x5, dev("Keyboard"))));
        assertSame(x5, BleScan.onlyCameraLike(Collections.singletonList(x5)));
    }

    @Test public void onlyCameraLikeRejectsZeroOrMultiple() {
        assertNull(BleScan.onlyCameraLike(null));
        assertNull(BleScan.onlyCameraLike(Collections.emptyList()));
        assertNull(BleScan.onlyCameraLike(Arrays.asList(dev("Pixel Buds"), dev(null))));
        assertNull(BleScan.onlyCameraLike(Arrays.asList(dev("X5 AAAAAA"), dev("X4 BBBBBB"))));
        assertNull(BleScan.onlyCameraLike(Arrays.asList(dev("X5 AAAAAA"), dev("X5 AAAAAA"))));
    }

    // --- appended coverage: every hint, substring semantics, SSID edge cases,
    // onlyCameraLike counts, and Device name sanitization ---

    @Test public void looksLikeCameraEveryHint() {
        assertTrue(BleScan.looksLikeCamera("X5 AB12CD"));
        assertTrue(BleScan.looksLikeCamera("X6 AB12CD"));
        assertTrue(BleScan.looksLikeCamera("X4 AB12CD"));
        assertTrue(BleScan.looksLikeCamera("X3 AB12CD"));
        assertTrue(BleScan.looksLikeCamera("X2 AB12CD"));
        assertTrue(BleScan.looksLikeCamera("ONE ABC123"));
        assertTrue(BleScan.looksLikeCamera("GO 2 ABC123"));
        assertTrue(BleScan.looksLikeCamera("GO2 ABC123"));
        assertTrue(BleScan.looksLikeCamera("GO 3 ABC123"));
        assertTrue(BleScan.looksLikeCamera("GO3 ABC123"));
        assertTrue(BleScan.looksLikeCamera("GO ULTRA XYZ"));
        assertTrue(BleScan.looksLikeCamera("ACE ABC123"));
        assertTrue(BleScan.looksLikeCamera("SPHERE ABC123"));
        assertTrue(BleScan.looksLikeCamera("LUNA ABC123"));
        assertTrue(BleScan.looksLikeCamera("INSTA ABC123"));
        assertTrue(BleScan.looksLikeCamera("RS ABC123"));
        assertTrue(BleScan.looksLikeCamera("CAMERA ABC123"));
        // bare tokens also match (contains semantics)
        assertTrue(BleScan.looksLikeCamera("X3"));
        assertTrue(BleScan.looksLikeCamera("RS"));
        assertTrue(BleScan.looksLikeCamera("CAMERA"));
    }

    @Test public void looksLikeCameraLowercaseEveryHint() {
        String[] names = {
            "x5 abc", "x6 abc", "x4 abc", "x3 abc", "x2 abc", "one abc",
            "go 2 abc", "go2 abc", "go 3 abc", "go3 abc", "go ultra abc",
            "ace abc", "sphere abc", "luna abc", "insta abc", "rs abc", "camera abc"
        };
        for (String n : names) assertTrue(n, BleScan.looksLikeCamera(n));
        assertTrue(BleScan.looksLikeCamera("InStA360 X5"));
        assertTrue(BleScan.looksLikeCamera("x5"));
    }

    @Test public void looksLikeCameraSubstringIsMatch() {
        // Implementation is contains(hint): mid-word substrings match too.
        assertTrue(BleScan.looksLikeCamera("FOOX5BAR"));
        assertTrue(BleScan.looksLikeCamera("99X6ZZ"));
        assertTrue(BleScan.looksLikeCamera("MYGO3CAM"));
        assertTrue(BleScan.looksLikeCamera("PHONE XYZ")); // "ONE" substring of PHONE
        assertTrue(BleScan.looksLikeCamera("SPACE STATION")); // "ACE" substring of SPACE
        assertTrue(BleScan.looksLikeCamera("FIRST PLACE")); // "RS" substring of FIRST
        assertTrue(BleScan.looksLikeCamera("  X4 112233  "));
    }

    @Test public void looksLikeCameraNearMissNegatives() {
        assertFalse(BleScan.looksLikeCamera(null));
        assertFalse(BleScan.looksLikeCamera(""));
        assertFalse(BleScan.looksLikeCamera("   "));
        assertFalse(BleScan.looksLikeCamera("\t"));
        assertFalse(BleScan.looksLikeCamera("X"));
        assertFalse(BleScan.looksLikeCamera("X1 ABC"));
        assertFalse(BleScan.looksLikeCamera("X7 ABC"));
        assertFalse(BleScan.looksLikeCamera("X8 ABC"));
        assertFalse(BleScan.looksLikeCamera("X9 ABC"));
        assertFalse(BleScan.looksLikeCamera("5X ABC"));
        assertFalse(BleScan.looksLikeCamera("X 5 ABC"));
        assertFalse(BleScan.looksLikeCamera("GO"));
        assertFalse(BleScan.looksLikeCamera("GO 4 ABC"));
        assertFalse(BleScan.looksLikeCamera("GO1 ABC"));
        assertFalse(BleScan.looksLikeCamera("GO  3 ABC")); // double space: no hint matches
        assertFalse(BleScan.looksLikeCamera("ON ABC"));
        assertFalse(BleScan.looksLikeCamera("AC ABC"));
        assertFalse(BleScan.looksLikeCamera("CAMER ABC"));
        assertFalse(BleScan.looksLikeCamera("INST ABC"));
        assertFalse(BleScan.looksLikeCamera("LUN ABC"));
        assertFalse(BleScan.looksLikeCamera("SPHER ABC"));
        assertFalse(BleScan.looksLikeCamera("R S ABC"));
        assertFalse(BleScan.looksLikeCamera("AB12CD"));
        assertFalse(BleScan.looksLikeCamera("001122"));
        assertFalse(BleScan.looksLikeCamera("Pixel Buds"));
        assertFalse(BleScan.looksLikeCamera("Keyboard K380"));
        assertFalse(BleScan.looksLikeCamera("Mouse MX"));
        assertFalse(BleScan.looksLikeCamera("Printer HP416"));
    }

    @Test public void guessWifiSsidOscIdempotentAndPreserved() {
        // .OSC suffix check is case-insensitive; existing suffix preserved verbatim
        assertEquals("X5 ABC.osc", BleScan.guessWifiSsid("X5 ABC.osc"));
        assertEquals("x5 abc.Osc", BleScan.guessWifiSsid("x5 abc.Osc"));
        assertEquals("X5 ABC.OSC", BleScan.guessWifiSsid("  X5 ABC.OSC  "));
        assertEquals("Pixel Buds.OSC", BleScan.guessWifiSsid("Pixel Buds.OSC"));
        String once = BleScan.guessWifiSsid("X5 ABC123");
        assertEquals("X5 ABC123.OSC", once);
        assertEquals(once, BleScan.guessWifiSsid(once));
        assertEquals(once, BleScan.guessWifiSsid(BleScan.guessWifiSsid(once)));
        // .OSC only counts at the end; mid-string .OSC still gets a suffix appended
        assertEquals("X5 ABC.OSC XYZ.OSC", BleScan.guessWifiSsid("X5 ABC.OSC XYZ"));
        // case preserved when appending; substring camera-like names also append
        assertEquals("x5 abc123.OSC", BleScan.guessWifiSsid("x5 abc123"));
        assertEquals("FOOX5BAR.OSC", BleScan.guessWifiSsid("FOOX5BAR"));
    }

    @Test public void guessWifiSsidNonCameraUnchangedAndBlank() {
        assertNull(BleScan.guessWifiSsid(null));
        assertNull(BleScan.guessWifiSsid(""));
        assertNull(BleScan.guessWifiSsid("   "));
        assertNull(BleScan.guessWifiSsid(" \t\n "));
        assertEquals("Pixel Buds", BleScan.guessWifiSsid("Pixel Buds"));
        assertEquals("Pixel Buds", BleScan.guessWifiSsid("  Pixel Buds  "));
        assertEquals("Keyboard K380", BleScan.guessWifiSsid("Keyboard K380"));
        assertEquals("AB12CD", BleScan.guessWifiSsid("AB12CD"));
        assertEquals("Mouse MX", BleScan.guessWifiSsid("Mouse MX"));
    }

    @Test public void onlyCameraLikeCountsWithNullsAndDuplicates() {
        BleScan.Device x5 = dev("X5 8HJ96U");
        // zero camera-like
        assertNull(BleScan.onlyCameraLike(Collections.singletonList(dev("Pixel Buds"))));
        assertNull(BleScan.onlyCameraLike(Collections.singletonList(dev(null))));
        assertNull(BleScan.onlyCameraLike(Arrays.<BleScan.Device>asList(null, null)));
        assertNull(BleScan.onlyCameraLike(Arrays.asList(dev("Pixel Buds"), null, dev("Keyboard K380"))));
        // exactly one, surrounded by nulls / non-cameras / null names
        assertSame(x5, BleScan.onlyCameraLike(Arrays.<BleScan.Device>asList(null, x5)));
        assertSame(x5, BleScan.onlyCameraLike(Arrays.<BleScan.Device>asList(x5, null)));
        assertSame(x5, BleScan.onlyCameraLike(Arrays.asList(dev(null), dev("Pixel Buds"), x5, dev("Mouse MX"))));
        // two or more -> null, incl. same instance twice and substring false positive
        assertNull(BleScan.onlyCameraLike(Arrays.asList(x5, x5)));
        assertNull(BleScan.onlyCameraLike(Arrays.asList(dev("X5 AAAAAA"), dev("Pixel Buds"), dev("X4 BBBBBB"))));
        assertNull(BleScan.onlyCameraLike(Arrays.asList(dev("X5 AAAAAA"), dev("PHONE XYZ"))));
        assertNull(BleScan.onlyCameraLike(Arrays.asList(dev("X5 AAAAAA"), dev("X4 BBBBBB"), dev("GO 3 CCCCCC"))));
    }

    @Test public void deviceNameSanitizationStripsControlsAndBlanks() {
        assertNull(dev(null).name);
        assertNull(dev("").name);
        assertNull(dev("   ").name);
        assertNull(dev("\t\r\n").name);
        assertNull(dev(" \t ").name);
        // all-control name (NUL, US, DEL)
        assertNull(dev("" + (char) 0x00 + (char) 0x1F + (char) 0x7F).name);
        // control chars stripped mid-name, kept chars concatenated
        assertEquals("X5ABCDEFGHIJKL",
            dev("X5\tAB\nCD\rEF" + (char) 0x01 + "GH" + (char) 0x1F + "IJ" + (char) 0x7F + "KL").name);
        // leading/trailing controls and spaces trimmed, internal space kept
        assertEquals("X5 ABC",
            dev("" + (char) 0x00 + (char) 0x1F + "  X5 ABC \t" + (char) 0x7F + " ").name);
        assertEquals("X5 AB12 CD", dev("X5 AB12 CD").name);
        // chars >= 0x80 kept (only < 0x20 and 0x7F stripped)
        assertEquals("X5 caf" + (char) 0xE9, dev("X5 caf" + (char) 0xE9).name);
        // address/rssi untouched by sanitization
        assertEquals("00:11:22:33:44:55", dev("X5\tABC").address);
        assertEquals(-50, dev("X5\tABC").rssi);
    }

    private static String repeat(char c, int n) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(c);
        return sb.toString();
    }

    @Test public void deviceNameSanitizationCapsAt64() {
        String a100 = repeat('A', 100);
        assertEquals(64, dev(a100).name.length());
        assertEquals(a100.substring(0, 64), dev(a100).name);
        // exactly 64 kept unchanged; 65 capped to 64
        assertEquals(repeat('B', 64), dev(repeat('B', 64)).name);
        assertEquals(repeat('C', 64), dev(repeat('C', 65)).name);
        assertEquals(64, dev(repeat('C', 65)).name.length());
        // stripped controls do not count toward the cap
        StringBuilder mixed = new StringBuilder();
        for (int i = 0; i < 70; i++) mixed.append('\t').append('A');
        assertEquals(repeat('A', 64), dev(mixed.toString()).name);
        // prefix included in cap: first 64 chars of the cleaned name survive
        String prefixed = "X5 " + repeat('D', 100);
        assertEquals(64, dev(prefixed).name.length());
        assertEquals(prefixed.substring(0, 64), dev(prefixed).name);
    }
}
