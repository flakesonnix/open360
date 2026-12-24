// SPDX-License-Identifier: Apache-2.0
package app.open360;

/** Pure settings model. Defaults apply on empty/corrupt storage. */
public final class Settings {
    public boolean onboarded = false;
    public boolean demoSeen = false;
    public int wizardStep = 0; // index into WizardState.Step, clamped by caller
    public String lastCameraSsid;
    public String lastCameraName;
    public String lastManualIp;
    // Camera Wi-Fi passphrase, stored ONLY after the user types it once
    // (app-private prefs, backup disabled) so later joins are automatic
    // like the vendor app. Never logged or shown.
    public String lastCameraWifiPassword;
    public float defaultFovDeg = 85f;

    public static String clean(String s) {
        if (s == null) return null;
        s = s.trim();
        return s.isEmpty() ? null : s;
    }

    public float clampedFov() {
        if (Float.isNaN(defaultFovDeg)) return 85f;
        return Math.max(30f, Math.min(110f, defaultFovDeg));
    }
}
