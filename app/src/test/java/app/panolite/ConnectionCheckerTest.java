// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public final class ConnectionCheckerTest {
    private static final ConnectionChecker.Verdict MATCH = ConnectionChecker.Verdict.MATCH;
    private static final ConnectionChecker.Verdict MISMATCH = ConnectionChecker.Verdict.MISMATCH;
    private static final ConnectionChecker.Verdict NO_WIFI = ConnectionChecker.Verdict.NO_WIFI;
    private static final ConnectionChecker.Verdict UNKNOWN = ConnectionChecker.Verdict.UNKNOWN_SSID;
    private static final ConnectionChecker.Verdict ANY = ConnectionChecker.Verdict.ANY_NETWORK;

    @Test public void cleanSsidStripsQuotesAndUnknown() {
        assertEquals("X5 8HJ96U.OSC", ConnectionChecker.cleanSsid("\"X5 8HJ96U.OSC\""));
        assertEquals("X5 8HJ96U.OSC", ConnectionChecker.cleanSsid("X5 8HJ96U.OSC"));
        assertEquals("X5 8HJ96U.OSC", ConnectionChecker.cleanSsid("  \"X5 8HJ96U.OSC\"  "));
        assertNull(ConnectionChecker.cleanSsid("<unknown ssid>"));
        assertNull(ConnectionChecker.cleanSsid("\"<unknown ssid>\""));
        assertNull(ConnectionChecker.cleanSsid(""));
        assertNull(ConnectionChecker.cleanSsid("   "));
        assertNull(ConnectionChecker.cleanSsid(null));
    }

    @Test public void cleanSsidEdgeShapes() {
        assertEquals("X5", ConnectionChecker.cleanSsid("\"  X5  \""));
        assertNull(ConnectionChecker.cleanSsid("\"\""));
        assertNull(ConnectionChecker.cleanSsid("\" \""));
        assertEquals("\"X5", ConnectionChecker.cleanSsid("\"X5"));   // unbalanced: retained verbatim
        assertEquals("X5\"", ConnectionChecker.cleanSsid("X5\""));
        assertEquals("\"X5\"", ConnectionChecker.cleanSsid("\"\"X5\"\"")); // strips one layer only
        assertNull(ConnectionChecker.cleanSsid("\" <UNKNOWN SSID> \""));
    }

    @Test public void evaluateMatrix() {
        // No Wi-Fi at all wins over everything.
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("X5 8HJ96U.OSC", "X5 8HJ96U.OSC", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate(null, null, false));
        // On Wi-Fi but SSID redacted/unknown.
        assertEquals(UNKNOWN, ConnectionChecker.evaluate("X5 8HJ96U.OSC", null, true));
        assertEquals(UNKNOWN, ConnectionChecker.evaluate("X5 8HJ96U.OSC", "<unknown ssid>", true));
        assertEquals(UNKNOWN, ConnectionChecker.evaluate(null, "\"<unknown ssid>\"", true));
        // No expectation -> any network is fine.
        assertEquals(ANY, ConnectionChecker.evaluate(null, "berlin.freifunk.net", true));
        assertEquals(ANY, ConnectionChecker.evaluate("", "X5 8HJ96U.OSC", true));
        // Exact match (quote/case-insensitive).
        assertEquals(MATCH, ConnectionChecker.evaluate("X5 8HJ96U.OSC", "\"X5 8HJ96U.OSC\"", true));
        assertEquals(MATCH, ConnectionChecker.evaluate("x5 8hj96u.osc", "X5 8HJ96U.OSC", true));
        // Wrong network (e.g. home/freifunk instead of camera AP).
        assertEquals(MISMATCH, ConnectionChecker.evaluate("X5 8HJ96U.OSC", "berlin.freifunk.net", true));
        assertEquals(MISMATCH, ConnectionChecker.evaluate("X5 8HJ96U.OSC", "X5 8HJ96U", true)); // missing .OSC suffix
    }
}
