// SPDX-License-Identifier: Apache-2.0
package app.open360;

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

    @Test public void evaluateOnWifiFalseWinsOverAnySsidShape() {
        // Even exact / case-insensitive / quoted matches lose to !onWifi.
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("X5 8HJ96U.OSC", "X5 8HJ96U.OSC", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("X5 8HJ96U.OSC", "x5 8hj96u.osc", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("\"X5 8HJ96U.OSC\"", "\"x5 8hj96u.osc\"", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("  \"X5 8HJ96U.OSC\"  ", "X5 8HJ96U.OSC", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("\"  X5 8HJ96U.OSC  \"", "x5 8hj96u.osc", false));
        // Null/blank/unknown on either side still NO_WIFI, never UNKNOWN/ANY/MATCH/MISMATCH.
        assertEquals(NO_WIFI, ConnectionChecker.evaluate(null, null, false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate(null, "berlin.freifunk.net", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("", "X5 8HJ96U.OSC", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("   ", "\"X5 8HJ96U.OSC\"", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("\"\"", "X5 8HJ96U.OSC", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("<unknown ssid>", "X5 8HJ96U.OSC", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("X5 8HJ96U.OSC", null, false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("X5 8HJ96U.OSC", "", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("X5 8HJ96U.OSC", "   ", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("X5 8HJ96U.OSC", "\"\"", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("X5 8HJ96U.OSC", "\"   \"", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("X5 8HJ96U.OSC", "<unknown ssid>", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("X5 8HJ96U.OSC", "\"<UNKNOWN SSID>\"", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("X5 8HJ96U.OSC", "berlin.freifunk.net", false));
        assertEquals(NO_WIFI, ConnectionChecker.evaluate("X5 8HJ96U.OSC", "x5 other", false));
    }

    @Test public void evaluateActualNullBlankQuotedUnknownIsUnknown() {
        // On Wi-Fi: actual cleaned to null wins over every expected shape, incl. null (-> not ANY).
        String[] expectedShapes = {null, "", "   ", "\"\"", "\"  \"", "<unknown ssid>",
                "\"<UNKNOWN SSID>\"", "X5 8HJ96U.OSC", "\"x5 8hj96u.osc\""};
        String[] actualNullShapes = {null, "", "   ", "\t", "\"\"", "\"   \"", "\" \"",
                "<unknown ssid>", "<UNKNOWN SSID>", "<Unknown Ssid>", "<uNkNoWn sSiD>",
                "\"<unknown ssid>\"", "\"<UNKNOWN SSID>\"", "  \"<UnKnOwN SsId>\"  ",
                "\" <unknown ssid> \"", "  <unknown ssid>  "};
        for (String e : expectedShapes) {
            for (String a : actualNullShapes) {
                assertEquals(UNKNOWN, ConnectionChecker.evaluate(e, a, true));
            }
        }
    }

    @Test public void evaluateExpectedNullBlankQuotedUnknownGivesAnyNetwork() {
        // On Wi-Fi with a real actual SSID: expected cleaned to null -> ANY_NETWORK.
        String[] expectedNullShapes = {null, "", "   ", "\t", "\"\"", "\"   \"", "\" \"",
                "<unknown ssid>", "<UNKNOWN SSID>", "<Unknown Ssid>", "\"<unknown ssid>\"",
                "\"<UNKNOWN SSID>\"", "  \"<UnKnOwN SsId>\"  ", "\" <unknown ssid> \"",
                "  <unknown ssid>  "};
        String[] actualRealShapes = {"X5 8HJ96U.OSC", "\"X5 8HJ96U.OSC\"",
                "  \"X5 8HJ96U.OSC\"  ", "berlin.freifunk.net", "\"berlin.freifunk.net\""};
        for (String e : expectedNullShapes) {
            for (String a : actualRealShapes) {
                assertEquals(ANY, ConnectionChecker.evaluate(e, a, true));
            }
        }
    }

    @Test public void evaluateCaseInsensitiveMatch() {
        // Case-only differences match, in both directions and with quotes/outer+inner spaces.
        assertEquals(MATCH, ConnectionChecker.evaluate("X5 8HJ96U.OSC", "x5 8hj96u.osc", true));
        assertEquals(MATCH, ConnectionChecker.evaluate("x5 8hj96u.osc", "X5 8HJ96U.OSC", true));
        assertEquals(MATCH, ConnectionChecker.evaluate("X5 AbC dEf", "x5 aBc DeF", true));
        assertEquals(MATCH, ConnectionChecker.evaluate("berlin.freifunk.net", "BERLIN.FREIFUNK.NET", true));
        assertEquals(MATCH, ConnectionChecker.evaluate("BERLIN.FREIFUNK.NET", "berlin.freifunk.net", true));
        assertEquals(MATCH, ConnectionChecker.evaluate("\"X5 AbC\"", "x5 abc", true));
        assertEquals(MATCH, ConnectionChecker.evaluate("X5 AbC", "\"x5 abc\"", true));
        assertEquals(MATCH, ConnectionChecker.evaluate("\"x5 abc\"", "\"X5 ABC\"", true));
        assertEquals(MATCH, ConnectionChecker.evaluate("  X5 ABC  ", "  \"x5 abc\"  ", true));
        assertEquals(MATCH, ConnectionChecker.evaluate("\"  X5 ABC  \"", "x5 abc", true));
        assertEquals(MATCH, ConnectionChecker.evaluate("x5 abc", "\"  X5 ABC  \"", true));
        assertEquals(MATCH, ConnectionChecker.evaluate("\"  x5 abc  \"", "\"  X5 ABC  \"", true));
        assertEquals(MATCH, ConnectionChecker.evaluate("X5  ABC", "\"x5  abc\"", true)); // inner double space kept on both sides
    }

    @Test public void evaluateCaseInsensitiveMismatch() {
        assertEquals(MISMATCH, ConnectionChecker.evaluate("X5 ABC", "x5 ABD", true));
        assertEquals(MISMATCH, ConnectionChecker.evaluate("X5 ABC", "X5 AB", true));      // truncated
        assertEquals(MISMATCH, ConnectionChecker.evaluate("X5 ABC", "X5 ABCD", true));    // extended
        assertEquals(MISMATCH, ConnectionChecker.evaluate("X5 ABC", "X5  ABC", true));   // inner double space != single
        assertEquals(MISMATCH, ConnectionChecker.evaluate("X5  ABC", "x5 abc", true));    // ... either direction
        assertEquals(MISMATCH, ConnectionChecker.evaluate("X5 ABC", "\"x5 abd\"", true));
        assertEquals(MISMATCH, ConnectionChecker.evaluate("\"X5 ABC\"", "x5 abd", true));
        assertEquals(MISMATCH, ConnectionChecker.evaluate("berlin.freifunk.net", "BERLIN.FREIFUNK.NET2", true));
        assertEquals(MISMATCH, ConnectionChecker.evaluate("X5 ABC", "X5-ABC", true));
        // Near-unknown actuals are real SSIDs, so mismatch (not UNKNOWN) when expected differs.
        assertEquals(MISMATCH, ConnectionChecker.evaluate("X5 ABC", "<unknown  ssid>", true));
        assertEquals(MISMATCH, ConnectionChecker.evaluate("X5 ABC", "<unknown ssid", true));
    }

    @Test public void cleanSsidQuoteStrippingPreservesInnerSpaces() {
        assertEquals("X5 8HJ96U.OSC", ConnectionChecker.cleanSsid("\"X5 8HJ96U.OSC\""));
        assertEquals("X5 8HJ96U.OSC", ConnectionChecker.cleanSsid("\"  X5 8HJ96U.OSC  \""));
        assertEquals("X5  8HJ96U.OSC", ConnectionChecker.cleanSsid("\"X5  8HJ96U.OSC\"")); // inner double space preserved
        assertEquals("X5   ABC", ConnectionChecker.cleanSsid("\"  X5   ABC  \""));         // edges trimmed, middle kept
        assertEquals("X5\tABC", ConnectionChecker.cleanSsid("\"X5\tABC\""));               // inner tab preserved
        assertEquals("X5 ABC", ConnectionChecker.cleanSsid("  \"  X5 ABC  \"  "));         // outer + inner trim
        assertEquals("X5 ABC", ConnectionChecker.cleanSsid("  X5 ABC  "));                 // unquoted outer trim only
        assertEquals("X5  ABC", ConnectionChecker.cleanSsid("X5  ABC"));                   // unquoted inner kept
        // Only one quote layer stripped; unbalanced/single quotes retained verbatim.
        assertEquals("\"X5\"", ConnectionChecker.cleanSsid("\"\"X5\"\""));
        assertEquals("\"X5 ABC", ConnectionChecker.cleanSsid("\"X5 ABC"));
        assertEquals("X5 ABC\"", ConnectionChecker.cleanSsid("X5 ABC\""));
        assertEquals("\"", ConnectionChecker.cleanSsid("\""));
        assertEquals("\"", ConnectionChecker.cleanSsid("\" "));
        // Empty/blank quoted shapes.
        assertNull(ConnectionChecker.cleanSsid("\"\""));
        assertNull(ConnectionChecker.cleanSsid("\"   \""));
        assertNull(ConnectionChecker.cleanSsid("\" \""));
        assertNull(ConnectionChecker.cleanSsid("\" \t \""));
    }

    @Test public void cleanSsidUnknownSsidVariantsCaseInsensitive() {
        // Every case permutation + quoting/spacing wrapper maps to null.
        assertNull(ConnectionChecker.cleanSsid("<unknown ssid>"));
        assertNull(ConnectionChecker.cleanSsid("<UNKNOWN SSID>"));
        assertNull(ConnectionChecker.cleanSsid("<Unknown Ssid>"));
        assertNull(ConnectionChecker.cleanSsid("<uNkNoWn SsId>"));
        assertNull(ConnectionChecker.cleanSsid("  <unknown ssid>  "));
        assertNull(ConnectionChecker.cleanSsid("\"<unknown ssid>\""));
        assertNull(ConnectionChecker.cleanSsid("\"<UNKNOWN SSID>\""));
        assertNull(ConnectionChecker.cleanSsid("\"<UnKnOwN sSiD>\""));
        assertNull(ConnectionChecker.cleanSsid("\" <unknown ssid> \""));
        assertNull(ConnectionChecker.cleanSsid("  \"  <UNKNOWN SSID>  \"  "));
        assertNull(ConnectionChecker.cleanSsid(" \" <Unknown Ssid> \" "));
        // Near misses are NOT unknown: retained verbatim (after quote/outer trim).
        assertEquals("<unknown  ssid>", ConnectionChecker.cleanSsid("<unknown  ssid>")); // double inner space
        assertEquals("<unknown ssid", ConnectionChecker.cleanSsid("<unknown ssid"));
        assertEquals("unknown ssid>", ConnectionChecker.cleanSsid("unknown ssid>"));
        assertEquals("<unknown ssidx>", ConnectionChecker.cleanSsid("<unknown ssidx>"));
        assertEquals("x<unknown ssid>", ConnectionChecker.cleanSsid("\"x<unknown ssid>\""));
        assertEquals("<unknown ssid>x", ConnectionChecker.cleanSsid("<unknown ssid>x"));
    }
}
