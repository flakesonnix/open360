// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Candidate camera addresses for diagnostics probing.
 * These are CANDIDATES to try and report honestly — none are claimed as
 * verified Insta360 endpoints (hardware capture pending, see README).
 */
public final class ProbeTargets {
    /**
     * Ports probed with a bare TCP connect.
     * 80 = documented OSC HTTP port (192.168.42.1, official OSC docs).
     * 6666 = camera socket channel port from the reference APK's per-device
     * connection configs (X5 `a3` included: 192.168.42.1:6666, protocol "UCD"
     * — framing/handshake unverified, we only TCP-probe, never send payloads).
     * 554/8554 = RTSP guesses (unverified, no complete URL literal in the APK).
     */
    public static final int[] CANDIDATE_PORTS = {80, 6666, 8080, 554, 8554};

    /**
     * Well-known action-cam gateway guesses + common private ranges.
     * 192.168.42.1 / 192.168.43.1 / 192.168.49.1 appear as strings in the
     * reference APK (camera AP / phone-hotspot fallback subnets).
     */
    public static final String[] CANDIDATE_IPS = {
        "192.168.42.1",
        "192.168.43.1",
        "192.168.49.1",
        "10.5.5.9",
        "192.168.1.1",
        "192.168.0.1",
    };

    private ProbeTargets() {}

    /** Ordered, de-duplicated target list: manual IP first, then gateway, then candidates. */
    public static List<String> targets(String manualIp, String gatewayIp) {
        LinkedHashSet<String> out = new LinkedHashSet<>();
        addValid(out, manualIp);
        addValid(out, gatewayIp);
        for (String ip : CANDIDATE_IPS) out.add(ip);
        return new ArrayList<>(out);
    }

    private static void addValid(LinkedHashSet<String> out, String ip) {
        ip = Settings.clean(ip);
        // 0.0.0.0 is the unspecified address: probing it means probing ourselves.
        if (ip != null && isIpv4(ip) && !"0.0.0.0".equals(ip)) out.add(ip);
    }

    public static boolean isIpv4(String s) {
        if (s == null) return false;
        String[] parts = s.split("\\.", -1);
        if (parts.length != 4) return false;
        for (String p : parts) {
            if (p.isEmpty() || p.length() > 3) return false;
            for (int i = 0; i < p.length(); i++) {
                char ch = p.charAt(i);
                if (ch < '0' || ch > '9') return false; // ASCII only (Character.isDigit admits non-ASCII digits)
            }
            int v;
            try { v = Integer.parseInt(p); } catch (NumberFormatException e) { return false; }
            if (v < 0 || v > 255) return false;
        }
        return true;
    }

    public static String httpUrl(String ip) { return "http://" + ip + "/"; }
}
