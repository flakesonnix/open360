// SPDX-License-Identifier: Apache-2.0
package app.panolite;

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
}
