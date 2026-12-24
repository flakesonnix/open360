// SPDX-License-Identifier: Apache-2.0
package app.open360;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public final class ProbeTargetsTest {
    @Test public void ipv4Validation() {
        assertTrue(ProbeTargets.isIpv4("192.168.42.1"));
        assertTrue(ProbeTargets.isIpv4("0.0.0.0"));
        assertTrue(ProbeTargets.isIpv4("255.255.255.255"));
        assertFalse(ProbeTargets.isIpv4("256.1.1.1"));
        assertFalse(ProbeTargets.isIpv4("1.2.3"));
        assertFalse(ProbeTargets.isIpv4("1.2.3.4.5"));
        assertFalse(ProbeTargets.isIpv4("a.b.c.d"));
        assertFalse(ProbeTargets.isIpv4(""));
        assertFalse(ProbeTargets.isIpv4(null));
        assertFalse(ProbeTargets.isIpv4("1.2.3.-1"));
    }

    @Test public void ipv4MalformedOctets() {
        assertFalse(ProbeTargets.isIpv4("1..2.3"));
        assertFalse(ProbeTargets.isIpv4("1.2.3.4."));
        assertFalse(ProbeTargets.isIpv4(".1.2.3"));
        assertFalse(ProbeTargets.isIpv4("1234.1.1.1"));
        assertFalse(ProbeTargets.isIpv4(" 1.2.3.4")); // isIpv4 itself does not trim (targets() cleans first)
        assertFalse(ProbeTargets.isIpv4("1.2.3.4 "));
        assertFalse(ProbeTargets.isIpv4("+1.2.3.4"));
        assertFalse(ProbeTargets.isIpv4("1.2.3.4x"));
        assertFalse(ProbeTargets.isIpv4("١.٢.٣.٤")); // Arabic-Indic digits must not pass as ASCII octets
        assertTrue(ProbeTargets.isIpv4("001.002.003.004")); // leading zeros tolerated (string form kept)
        assertTrue(ProbeTargets.isIpv4("01.2.3.4"));
    }

    @Test public void manualIpFirstAndDeduped() {
        List<String> t = ProbeTargets.targets("10.0.0.9", "192.168.42.1");
        assertEquals("10.0.0.9", t.get(0));
        assertEquals("192.168.42.1", t.get(1));
        assertEquals(t.size(), new java.util.LinkedHashSet<>(t).size());
    }

    @Test public void gatewayDedupedAgainstManualAndCandidates() {
        List<String> t = ProbeTargets.targets("192.168.42.1", "192.168.42.1");
        assertEquals(1, java.util.Collections.frequency(t, "192.168.42.1"));
        assertEquals("192.168.42.1", t.get(0));
        assertEquals(ProbeTargets.CANDIDATE_IPS.length, t.size());
        t = ProbeTargets.targets("10.0.0.9", "192.168.1.1");
        assertEquals("192.168.1.1", t.get(1));
        assertEquals(1, java.util.Collections.frequency(t, "192.168.1.1"));
        t = ProbeTargets.targets(" 10.0.0.9 ", "999.1.1.1");
        assertEquals("10.0.0.9", t.get(0));
        assertFalse(t.contains("999.1.1.1"));
    }

    @Test public void invalidManualIgnored() {
        List<String> t = ProbeTargets.targets("not-an-ip", null);
        assertFalse(t.contains("not-an-ip"));
        assertEquals("192.168.42.1", t.get(0));
    }

    @Test public void bothInvalidFallsBackToCandidatesInOrder() {
        assertEquals(Arrays.asList(ProbeTargets.CANDIDATE_IPS), ProbeTargets.targets(null, null));
        assertEquals(Arrays.asList(ProbeTargets.CANDIDATE_IPS), ProbeTargets.targets("bogus", ""));
        assertEquals(Arrays.asList(ProbeTargets.CANDIDATE_IPS), ProbeTargets.targets("  ", "999.1.1.1"));
    }

    @Test public void candidateConstantsPinned() {
        // Guards the documented probing surface (OSC :80, camera socket :6666 first).
        assertEquals(80, ProbeTargets.CANDIDATE_PORTS[0]);
        assertEquals(6666, ProbeTargets.CANDIDATE_PORTS[1]);
        assertEquals(5, ProbeTargets.CANDIDATE_PORTS.length);
        assertEquals("192.168.42.1", ProbeTargets.CANDIDATE_IPS[0]);
        assertEquals(6, ProbeTargets.CANDIDATE_IPS.length);
    }

    @Test public void unspecifiedAddressNeverProbed() {
        assertFalse(ProbeTargets.targets(null, "0.0.0.0").contains("0.0.0.0"));
        assertFalse(ProbeTargets.targets("0.0.0.0", null).contains("0.0.0.0"));
        assertEquals("192.168.42.1", ProbeTargets.targets("0.0.0.0", "192.168.42.1").get(0));
        assertTrue(ProbeTargets.targets("0.0.0.1", null).contains("0.0.0.1")); // only exact 0.0.0.0 rejected
    }

    @Test public void httpUrl() {
        assertEquals("http://192.168.42.1/", ProbeTargets.httpUrl("192.168.42.1"));
    }

    @Test public void ipv4EdgeMatrixBoundsAndLeadingZeros() {
        // 256+ rejected in every octet position (parseInt > 255).
        assertFalse(ProbeTargets.isIpv4("1.256.1.1"));
        assertFalse(ProbeTargets.isIpv4("1.1.256.1"));
        assertFalse(ProbeTargets.isIpv4("1.1.1.256"));
        assertFalse(ProbeTargets.isIpv4("1.1.1.300"));
        assertFalse(ProbeTargets.isIpv4("255.255.255.256"));
        assertFalse(ProbeTargets.isIpv4("999.999.999.999"));
        // 254/255 boundary accepted.
        assertTrue(ProbeTargets.isIpv4("255.254.255.254"));
        assertTrue(ProbeTargets.isIpv4("254.0.254.0"));
        // Leading zeros tolerated up to 3 chars per octet; 4 chars rejected on length.
        assertTrue(ProbeTargets.isIpv4("000.000.000.000"));
        assertTrue(ProbeTargets.isIpv4("00.0.0.1"));
        assertTrue(ProbeTargets.isIpv4("010.020.030.040"));
        assertTrue(ProbeTargets.isIpv4("192.168.042.001"));
        assertFalse(ProbeTargets.isIpv4("0001.1.1.1"));
        assertFalse(ProbeTargets.isIpv4("1.0001.1.1"));
        assertFalse(ProbeTargets.isIpv4("1.1.1.0001"));
    }

    @Test public void ipv4EdgeMatrixEmptyPartsSpacesHostnames() {
        // Empty parts: split(..., -1) preserves them, then empty octet rejected.
        assertFalse(ProbeTargets.isIpv4("..."));
        assertFalse(ProbeTargets.isIpv4("..1.2"));
        assertFalse(ProbeTargets.isIpv4("1..1.1"));
        assertFalse(ProbeTargets.isIpv4("1.1..1"));
        assertFalse(ProbeTargets.isIpv4("."));
        assertFalse(ProbeTargets.isIpv4(".."));
        assertFalse(ProbeTargets.isIpv4("1.1.1."));
        // Spaces/tabs/newlines: isIpv4 does not trim (targets() cleans first).
        assertFalse(ProbeTargets.isIpv4(" "));
        assertFalse(ProbeTargets.isIpv4("\t1.2.3.4"));
        assertFalse(ProbeTargets.isIpv4("1.2.3.4\t"));
        assertFalse(ProbeTargets.isIpv4("1.2.3.4\n"));
        assertFalse(ProbeTargets.isIpv4("1. 2.3.4"));
        assertFalse(ProbeTargets.isIpv4("1.2 .3.4"));
        assertFalse(ProbeTargets.isIpv4("1.2.3. 4"));
        assertFalse(ProbeTargets.isIpv4("1 .2.3.4"));
        assertFalse(ProbeTargets.isIpv4(" . . . "));
        // Hostnames / URLs / ports are not IPv4 literals.
        assertFalse(ProbeTargets.isIpv4("localhost"));
        assertFalse(ProbeTargets.isIpv4("camera.local"));
        assertFalse(ProbeTargets.isIpv4("my-camera.local"));
        assertFalse(ProbeTargets.isIpv4("my_camera.local"));
        assertFalse(ProbeTargets.isIpv4("192.168.42.1.local"));
        assertFalse(ProbeTargets.isIpv4("192.168.42.1:80"));
        assertFalse(ProbeTargets.isIpv4("http://192.168.42.1/"));
        assertFalse(ProbeTargets.isIpv4("::1"));
    }

    @Test public void targetsDedupWhenManualEqualsGateway() {
        // Same non-candidate IP for both: kept once, first; candidates follow.
        List<String> t = ProbeTargets.targets("10.0.0.9", "10.0.0.9");
        assertEquals(1, java.util.Collections.frequency(t, "10.0.0.9"));
        assertEquals("10.0.0.9", t.get(0));
        assertEquals(ProbeTargets.CANDIDATE_IPS.length + 1, t.size());
        assertEquals("192.168.42.1", t.get(1));
        assertEquals("192.168.0.1", t.get(t.size() - 1));

        // Dedup happens after Settings.clean, so padded forms collide too.
        t = ProbeTargets.targets(" 10.0.0.9 ", "\t10.0.0.9\n");
        assertEquals(1, java.util.Collections.frequency(t, "10.0.0.9"));
        assertEquals("10.0.0.9", t.get(0));
        assertEquals(ProbeTargets.CANDIDATE_IPS.length + 1, t.size());

        // Same candidate IP for both: no growth, manual position (first) wins.
        t = ProbeTargets.targets("192.168.43.1", "192.168.43.1");
        assertEquals(1, java.util.Collections.frequency(t, "192.168.43.1"));
        assertEquals("192.168.43.1", t.get(0));
        assertEquals("192.168.42.1", t.get(1));
        assertEquals(ProbeTargets.CANDIDATE_IPS.length, t.size());
    }

    @Test public void targetsManualNullVersusBlankUsesSettingsClean() {
        // Settings.clean: null -> null, trim(), empty-after-trim -> null; null/blank both "absent".
        List<String> candidates = Arrays.asList(ProbeTargets.CANDIDATE_IPS);
        assertEquals(candidates, ProbeTargets.targets("", null));
        assertEquals(candidates, ProbeTargets.targets(null, ""));
        assertEquals(candidates, ProbeTargets.targets("", ""));
        assertEquals(candidates, ProbeTargets.targets("   ", null));
        assertEquals(candidates, ProbeTargets.targets(null, "   "));
        assertEquals(candidates, ProbeTargets.targets(" \t\n ", "  "));
        // Blank gateway == absent gateway when manual is valid.
        assertEquals(ProbeTargets.targets("10.0.0.9", null), ProbeTargets.targets("10.0.0.9", ""));
        assertEquals(ProbeTargets.targets("10.0.0.9", null), ProbeTargets.targets("10.0.0.9", "   "));
        // Blank manual == absent manual when gateway is valid (gateway becomes first).
        assertEquals(ProbeTargets.targets(null, "10.0.0.9"), ProbeTargets.targets("", "10.0.0.9"));
        assertEquals(ProbeTargets.targets(null, "10.0.0.9"), ProbeTargets.targets("   ", "10.0.0.9"));
        assertEquals("10.0.0.9", ProbeTargets.targets("   ", "10.0.0.9").get(0));
        // Padded-but-valid is not blank: trimmed by clean() and kept.
        List<String> t = ProbeTargets.targets(" 10.0.0.9 ", null);
        assertEquals("10.0.0.9", t.get(0));
        assertEquals(ProbeTargets.CANDIDATE_IPS.length + 1, t.size());
        // Only outer whitespace is cleaned; interior space keeps it invalid.
        assertEquals(candidates, ProbeTargets.targets("10.0.0. 9", null));
        assertFalse(ProbeTargets.targets("10.0.0. 9", null).contains("10.0.0. 9"));
    }

    @Test public void targetsSizeAndOrderExact() {
        // Both new: manual, gateway, then all candidates in declared order.
        assertEquals(Arrays.asList(
                "10.0.0.9", "192.168.99.2",
                "192.168.42.1", "192.168.43.1", "192.168.49.1",
                "10.5.5.9", "192.168.1.1", "192.168.0.1"),
            ProbeTargets.targets("10.0.0.9", "192.168.99.2"));
        assertEquals(8, ProbeTargets.targets("10.0.0.9", "192.168.99.2").size());

        // Manual is a mid-list candidate: moves first, gateway second, rest follow without it.
        assertEquals(Arrays.asList(
                "192.168.49.1", "10.0.0.9",
                "192.168.42.1", "192.168.43.1",
                "10.5.5.9", "192.168.1.1", "192.168.0.1"),
            ProbeTargets.targets("192.168.49.1", "10.0.0.9"));

        // Gateway is the last candidate: moves to second, candidates otherwise in order.
        assertEquals(Arrays.asList(
                "10.0.0.9", "192.168.0.1",
                "192.168.42.1", "192.168.43.1", "192.168.49.1",
                "10.5.5.9", "192.168.1.1"),
            ProbeTargets.targets("10.0.0.9", "192.168.0.1"));

        // Both are candidates (reversed): first two win, list stays at candidate count.
        assertEquals(Arrays.asList(
                "192.168.0.1", "192.168.42.1", "192.168.43.1",
                "192.168.49.1", "10.5.5.9", "192.168.1.1"),
            ProbeTargets.targets("192.168.0.1", "192.168.42.1"));

        // Invalid manual: valid gateway is first, then candidates.
        assertEquals(Arrays.asList(
                "10.0.0.9",
                "192.168.42.1", "192.168.43.1", "192.168.49.1",
                "10.5.5.9", "192.168.1.1", "192.168.0.1"),
            ProbeTargets.targets("bogus", "10.0.0.9"));
    }

    @Test public void httpUrlFormatExact() {
        // Plain concatenation, no validation/trimming/parsing: "http://" + ip + "/".
        assertEquals("http://10.0.0.9/", ProbeTargets.httpUrl("10.0.0.9"));
        assertEquals("http://001.002.003.004/", ProbeTargets.httpUrl("001.002.003.004")); // leading zeros preserved
        assertEquals("http://camera.local/", ProbeTargets.httpUrl("camera.local")); // hostname passed through
        assertEquals("http://192.168.42.1:80/", ProbeTargets.httpUrl("192.168.42.1:80")); // port not stripped
        assertEquals("http:// 10.0.0.9 /", ProbeTargets.httpUrl(" 10.0.0.9 ")); // not trimmed (callers clean first)
        assertEquals("http:///", ProbeTargets.httpUrl(""));
        assertEquals("http://null/", ProbeTargets.httpUrl(null)); // null concatenated, no NPE
    }

    @Test public void candidatePortsExactValues() {
        assertEquals(5, ProbeTargets.CANDIDATE_PORTS.length);
        assertEquals(80, ProbeTargets.CANDIDATE_PORTS[0]);
        assertEquals(6666, ProbeTargets.CANDIDATE_PORTS[1]);
        assertEquals(8080, ProbeTargets.CANDIDATE_PORTS[2]);
        assertEquals(554, ProbeTargets.CANDIDATE_PORTS[3]);
        assertEquals(8554, ProbeTargets.CANDIDATE_PORTS[4]);
        assertTrue(Arrays.equals(new int[] {80, 6666, 8080, 554, 8554}, ProbeTargets.CANDIDATE_PORTS));
    }

    @Test public void candidateIpsExactOrder() {
        assertEquals(Arrays.asList(
                "192.168.42.1", "192.168.43.1", "192.168.49.1",
                "10.5.5.9", "192.168.1.1", "192.168.0.1"),
            Arrays.asList(ProbeTargets.CANDIDATE_IPS));
    }
}
