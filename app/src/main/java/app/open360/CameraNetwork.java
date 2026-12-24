// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.net.ConnectivityManager;
import android.net.Network;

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
