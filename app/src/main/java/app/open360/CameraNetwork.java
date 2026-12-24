// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSuggestion;

import java.util.Collections;

/**
 * Owns the ephemeral camera-Wi-Fi network request across activities.
 * WifiNetworkSpecifier networks exist only while the request is held and
 * are bound to the requesting app, so the callback must stay registered
 * (and OscClient sockets bound to the Network) from pairing through the
 * camera screen. Ownership transfers Setup -> Camera; release on leaving.
 */
public final class CameraNetwork {
    private CameraNetwork() {}

    private static ConnectivityManager cm;
    private static ConnectivityManager.NetworkCallback callback;
    private static Network network;

    public static synchronized void adopt(ConnectivityManager connectivity,
                                          ConnectivityManager.NetworkCallback cb,
                                          Network n) {
        // Re-adopting the callback already owned (e.g. onAvailable delivered
        // twice for one request): releaseLocked() would unregister it and
        // store a dead registration, tearing down the network being kept.
        if (cb != null && cb == callback) {
            network = n;
            return;
        }
        releaseLocked();
        // Without both a registering manager and a callback there is
        // nothing that keeps the network alive or can unregister later.
        if (connectivity == null || cb == null) return;
        cm = connectivity;
        callback = cb;
        network = n;
    }

    public static synchronized Network network() { return network; }

    /**
     * Suggest the camera AP (with passphrase) so Android auto-joins it in
     * future without a dialog, after the user approves the suggestion once.
     * Best-effort: failures are silent.
     */
    public static void suggest(Context c, String ssid, String pw) {
        if (c == null || ssid == null || pw == null || pw.isEmpty()) return;
        try {
            WifiManager wm = (WifiManager) c.getApplicationContext()
                .getSystemService(Context.WIFI_SERVICE);
            if (wm == null) return;
            WifiNetworkSuggestion s = new WifiNetworkSuggestion.Builder()
                .setSsid(ssid).setWpa2Passphrase(pw).build();
            wm.addNetworkSuggestions(Collections.singletonList(s));
        } catch (Exception ignored) {}
    }

    public static synchronized void release() { releaseLocked(); }

    private static void releaseLocked() {
        if (callback != null && cm != null) {
            try { cm.unregisterNetworkCallback(callback); } catch (Exception ignored) {}
        }
        callback = null;
        network = null;
        cm = null;
    }
}
