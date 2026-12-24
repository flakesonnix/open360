// SPDX-License-Identifier: Apache-2.0
package app.panolite;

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
}
