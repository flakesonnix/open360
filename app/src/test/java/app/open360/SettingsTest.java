// SPDX-License-Identifier: Apache-2.0
package app.open360;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public final class SettingsTest {
    @Test public void defaultsWhenEmpty() {
        Settings s = new Settings();
        assertEquals(false, s.onboarded);
        assertEquals(false, s.demoSeen);
        assertEquals(0, s.wizardStep);
        assertEquals(85f, s.clampedFov(), 0.001f);
        assertNull(s.lastCameraSsid);
        assertNull(s.lastCameraName);
        assertNull(s.lastManualIp);
    }

    @Test public void cleanTrimsAndNullsBlank() {
        assertNull(Settings.clean(null));
        assertNull(Settings.clean("   "));
        assertEquals("x", Settings.clean("  x "));
        assertEquals("a b", Settings.clean("  a b  ")); // inner spaces preserved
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

    @Test public void fovBoundariesIdentityAndInfinities() {
        Settings s = new Settings();
        s.defaultFovDeg = 30f;
        assertEquals(30f, s.clampedFov(), 0.001f);
        s.defaultFovDeg = 110f;
        assertEquals(110f, s.clampedFov(), 0.001f);
        s.defaultFovDeg = 70f;
        assertEquals(70f, s.clampedFov(), 0.001f);
        s.defaultFovDeg = Float.POSITIVE_INFINITY;
        assertEquals(110f, s.clampedFov(), 0.001f);
        s.defaultFovDeg = Float.NEGATIVE_INFINITY;
        assertEquals(30f, s.clampedFov(), 0.001f);
        s.defaultFovDeg = -5f;
        assertEquals(30f, s.clampedFov(), 0.001f);
    }

    @Test public void clampedFovJustOutsideAndAtBoundaries() {
        Settings s = new Settings();
        s.defaultFovDeg = 29.9f;
        assertEquals(30f, s.clampedFov(), 0.001f);
        s.defaultFovDeg = 30f;
        assertEquals(30f, s.clampedFov(), 0.001f);
        s.defaultFovDeg = 110f;
        assertEquals(110f, s.clampedFov(), 0.001f);
        s.defaultFovDeg = 110.1f;
        assertEquals(110f, s.clampedFov(), 0.001f);
    }

    @Test public void clampedFovNaNAndPositiveInfinity() {
        Settings s = new Settings();
        s.defaultFovDeg = Float.NaN;
        assertEquals(85f, s.clampedFov(), 0.001f);
        // Math.min(110f, +Inf) == 110f, so +Inf clamps to 110f (not NaN fallback).
        s.defaultFovDeg = Float.POSITIVE_INFINITY;
        assertEquals(110f, s.clampedFov(), 0.001f);
        s.defaultFovDeg = Float.NEGATIVE_INFINITY;
        assertEquals(30f, s.clampedFov(), 0.001f);
    }

    @Test public void cleanEmptyBlankTrimAndInternalSpaces() {
        assertNull(Settings.clean(null));
        assertNull(Settings.clean(""));
        assertNull(Settings.clean("   "));
        assertNull(Settings.clean(" \t\n "));
        assertEquals("x", Settings.clean("  x "));
        assertEquals("x", Settings.clean("\tx\n"));
        assertEquals("a b", Settings.clean("  a b  ")); // inner spaces preserved
        assertEquals("a  b", Settings.clean(" a  b ")); // inner spacing untouched
    }

    @Test public void defaultsSnapshotFields() {
        Settings s = new Settings();
        assertEquals(false, s.onboarded);
        assertEquals(false, s.demoSeen);
        assertEquals(0, s.wizardStep);
        assertEquals(85f, s.defaultFovDeg, 0.001f); // raw field, not clampedFov()
        assertNull(s.lastCameraSsid);
        assertNull(s.lastCameraName);
        assertNull(s.lastManualIp);
        assertNull(s.lastCameraWifiPassword);
    }

    @Test public void wifiPasswordFieldStoresCleanedValue() {
        Settings s = new Settings();
        s.lastCameraWifiPassword = Settings.clean(" secret1 ");
        assertEquals("secret1", s.lastCameraWifiPassword);
        s.lastCameraWifiPassword = Settings.clean("   ");
        assertNull(s.lastCameraWifiPassword);
    }
}
