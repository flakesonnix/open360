// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.content.Context;
import android.content.SharedPreferences;

/** SharedPreferences-backed store. File name kept neutral (open360_settings). */
public final class PrefsStore {
    private static final String FILE = "open360_settings";
    private static final String K_ONBOARDED = "onboarded";
    private static final String K_DEMO_SEEN = "demo_seen";
    private static final String K_WIZARD_STEP = "wizard_step";
    private static final String K_SSID = "last_camera_ssid";
    private static final String K_NAME = "last_camera_name";
    private static final String K_IP = "last_manual_ip";
    private static final String K_WIFI_PW = "last_camera_wifi_password";
    private static final String K_FOV = "default_fov_deg";

    private final SharedPreferences prefs;

    public PrefsStore(Context context) {
        this.prefs = context.getApplicationContext()
            .getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    public Settings snapshot() {
        try {
            return snapshotInternal();
        } catch (ClassCastException corrupt) {
            // Corrupt/legacy typed keys must never crash-loop: reset to defaults once.
            prefs.edit().clear().apply();
            return new Settings();
        }
    }

    private Settings snapshotInternal() {
        Settings s = new Settings();
        s.onboarded = prefs.getBoolean(K_ONBOARDED, false);
        s.demoSeen = prefs.getBoolean(K_DEMO_SEEN, false);
        s.wizardStep = prefs.getInt(K_WIZARD_STEP, 0);
        s.lastCameraSsid = Settings.clean(prefs.getString(K_SSID, null));
        s.lastCameraName = Settings.clean(prefs.getString(K_NAME, null));
        s.lastManualIp = Settings.clean(prefs.getString(K_IP, null));
        s.lastCameraWifiPassword = Settings.clean(prefs.getString(K_WIFI_PW, null));
        float fov = prefs.getFloat(K_FOV, 85f);
        s.defaultFovDeg = Float.isNaN(fov) ? 85f : fov;
        return s;
    }

    public void setOnboarded(boolean v) { prefs.edit().putBoolean(K_ONBOARDED, v).apply(); }
    public void setDemoSeen(boolean v) { prefs.edit().putBoolean(K_DEMO_SEEN, v).apply(); }
    public void setWizardStep(int v) { prefs.edit().putInt(K_WIZARD_STEP, v).apply(); }
    public void setFov(float v) { prefs.edit().putFloat(K_FOV, v).apply(); }

    public void setLastCamera(String ssid, String name, String manualIp) {
        SharedPreferences.Editor e = prefs.edit();
        putOrRemove(e, K_SSID, Settings.clean(ssid));
        putOrRemove(e, K_NAME, Settings.clean(name));
        putOrRemove(e, K_IP, Settings.clean(manualIp));
        e.apply();
    }

    public void setLastCameraWifiPassword(String password) {
        SharedPreferences.Editor e = prefs.edit();
        putOrRemove(e, K_WIFI_PW, Settings.clean(password));
        e.apply();
    }

    public void resetWizard() {
        prefs.edit().putBoolean(K_ONBOARDED, false).putInt(K_WIZARD_STEP, 0).apply();
    }

    private static void putOrRemove(SharedPreferences.Editor e, String key, String v) {
        if (v == null) e.remove(key); else e.putString(key, v);
    }
}
