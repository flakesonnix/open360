// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.DhcpInfo;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;

import java.net.Inet4Address;
import java.net.InetAddress;

/**
 * Verifies the phone is actually on the right Wi-Fi (camera AP):
 * transport is Wi-Fi, SSID matches the expected camera SSID, gateway known.
 * The verdict logic is pure and unit-tested; Android reads are best-effort
 * (SSID is redacted to "<unknown ssid>" without location/nearby permission).
 */
public final class ConnectionChecker {
    private ConnectionChecker() {}

    public enum Verdict { NO_WIFI, UNKNOWN_SSID, MATCH, MISMATCH, ANY_NETWORK }

    public static final class Snapshot {
        public boolean onWifi = false;
        public String ssid = null;      // cleaned, null when unknown
        public String gateway = null;   // IPv4 string or null
        public String expectedSsid = null;
        public Verdict verdict = Verdict.NO_WIFI;
    }

    /** Pure verdict logic. expected/actual are cleaned outside or inside. */
    public static Verdict evaluate(String expectedSsid, String actualSsid, boolean onWifi) {
        if (!onWifi) return Verdict.NO_WIFI;
        String actual = cleanSsid(actualSsid);
        if (actual == null) return Verdict.UNKNOWN_SSID;
        String expected = cleanSsid(expectedSsid);
        if (expected == null) return Verdict.ANY_NETWORK;
        return expected.equalsIgnoreCase(actual) ? Verdict.MATCH : Verdict.MISMATCH;
    }

    /** Strips surrounding quotes; maps empty/"<unknown ssid>"/null to null. */
    public static String cleanSsid(String raw) {
        if (raw == null) return null;
        String s = raw.trim();
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) {
            s = s.substring(1, s.length() - 1).trim();
        }
        if (s.isEmpty() || s.equalsIgnoreCase("<unknown ssid>")) return null;
        return s;
    }

    public static Snapshot check(Context ctx, String expectedSsid) {
        Snapshot snap = new Snapshot();
        snap.expectedSsid = cleanSsid(expectedSsid);
        try {
            ConnectivityManager cm = (ConnectivityManager) ctx.getSystemService(Context.CONNECTIVITY_SERVICE);
            Network active = cm == null ? null : cm.getActiveNetwork();
            NetworkCapabilities caps = (cm == null || active == null) ? null : cm.getNetworkCapabilities(active);
            snap.onWifi = caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
            if (active != null) {
                LinkProperties lp = cm.getLinkProperties(active);
                if (lp != null) {
                    for (RouteInfo r : lp.getRoutes()) {
                        if (!r.isDefaultRoute()) continue;
                        InetAddress gw = r.getGateway();
                        if (gw instanceof Inet4Address && !gw.isAnyLocalAddress()) {
                            snap.gateway = gw.getHostAddress();
                            break;
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm != null) {
                WifiInfo info = wm.getConnectionInfo();
                if (info != null) snap.ssid = cleanSsid(info.getSSID());
                if (snap.gateway == null) {
                    DhcpInfo dhcp = wm.getDhcpInfo();
                    if (dhcp != null && dhcp.gateway != 0) {
                        int g = dhcp.gateway;
                        String ip = (g & 0xff) + "." + ((g >> 8) & 0xff) + "." + ((g >> 16) & 0xff) + "." + ((g >> 24) & 0xff);
                        if (ProbeTargets.isIpv4(ip) && !"0.0.0.0".equals(ip)) snap.gateway = ip;
                    }
                }
            }
        } catch (Exception ignored) {}
        snap.verdict = evaluate(snap.expectedSsid, snap.ssid, snap.onWifi);
        return snap;
    }

    /** One-line human status for UI (localized via resources). */
    public static String describe(Context ctx, Snapshot s) {
        switch (s.verdict) {
            case NO_WIFI:
                return ctx.getString(R.string.wifi_check_nowifi);
            case UNKNOWN_SSID:
                return ctx.getString(R.string.wifi_check_unknown);
            case MATCH:
                return ctx.getString(R.string.wifi_check_match, s.ssid);
            case MISMATCH:
                return ctx.getString(R.string.wifi_check_mismatch, s.ssid, s.expectedSsid);
            case ANY_NETWORK:
            default:
                return ctx.getString(R.string.wifi_check_any, s.ssid);
        }
    }
}
