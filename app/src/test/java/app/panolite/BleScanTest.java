// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class BleScanTest {
    @Test public void cameraNamesMatch() {
        assertTrue(BleScan.looksLikeCamera("X5 AB12CD"));
        assertTrue(BleScan.looksLikeCamera("Insta360 X4 001122"));
        assertTrue(BleScan.looksLikeCamera("GO 3 ABC123"));
        assertTrue(BleScan.looksLikeCamera("Ace Pro 2 XYZ"));
        assertTrue(BleScan.looksLikeCamera("ONE RS 99AA99"));
        assertTrue(BleScan.looksLikeCamera("Sphere 36FGXR"));
    }

    @Test public void nonCameraNamesDoNotMatch() {
        assertFalse(BleScan.looksLikeCamera(null));
        assertFalse(BleScan.looksLikeCamera(""));
        assertFalse(BleScan.looksLikeCamera("   "));
        assertFalse(BleScan.looksLikeCamera("Pixel Buds"));
        assertFalse(BleScan.looksLikeCamera("00:11:22:33:44:55"));
        assertFalse(BleScan.looksLikeCamera("Keyboard K380"));
    }

    @Test public void caseInsensitiveAndTurkishLocaleSafe() {
        assertTrue(BleScan.looksLikeCamera("x5 ab12cd"));
        assertTrue(BleScan.looksLikeCamera("insta360 ace"));
    }
}
