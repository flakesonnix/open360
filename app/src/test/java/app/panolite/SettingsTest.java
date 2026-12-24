// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public final class SettingsTest {
    @Test public void defaultsWhenEmpty() {
        Settings s = new Settings();
        assertEquals(false, s.onboarded);
        assertEquals(false, s.demoSeen);
        assertEquals(85f, s.clampedFov(), 0.001f);
        assertNull(s.lastManualIp);
    }

    @Test public void cleanTrimsAndNullsBlank() {
        assertNull(Settings.clean(null));
        assertNull(Settings.clean("   "));
        assertEquals("x", Settings.clean("  x "));
    }

    @Test public void fovClampsAndNaNFallsBack() {
        Settings s = new Settings();
        s.defaultFovDeg = Float.NaN;
        assertEquals(85f, s.clampedFov(), 0.001f);
        s.defaultFovDeg = 500f;
        assertEquals(110f, s.clampedFov(), 0.001f);
        s.defaultFovDeg = 1f;
        assertEquals(30f, s.clampedFov(), 0.001f);
    }
}
