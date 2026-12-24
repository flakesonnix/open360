// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class OscInfoParserTest {
    private static final String FIXTURE =
        "{\"manufacturer\":\"Insta360\",\"model\":\"Insta360 X5\","
        + "\"serialNumber\":\"FAKE-SERIAL-DO-NOT-USE-0000000000\","
        + "\"firmwareVersion\":\"v0.0.0-SYNTHETIC-FIXTURE\","
        + "\"endpoints\":{\"httpPort\":80,\"httpUpdatesPort\":80},\"gps\":true}";

    @Test public void canonicalIdentityExtractedSerialNeverExposed() {
        assertEquals("Insta360", OscInfoParser.manufacturer(FIXTURE));
        assertEquals("Insta360 X5", OscInfoParser.model(FIXTURE));
        String summary = OscInfoParser.identitySummary(FIXTURE);
        assertTrue(summary.contains("Insta360 X5"));
        assertTrue(summary.contains("(serial redacted)"));
        assertFalse(summary.contains("FAKE-SERIAL"));
        assertFalse(summary.contains("SYNTHETIC-FIXTURE"));
        // precondition (non-vacuous): fake serial really is in the input
        assertTrue(FIXTURE.contains("FAKE-SERIAL-DO-NOT-USE-0000000000"));
    }

    @Test public void nullAndNonStringValuesYieldNullNotNextKey() {
        assertNull(OscInfoParser.manufacturer("{\"manufacturer\":null,\"model\":\"Insta360 X5\"}"));
        assertEquals("Insta360 X5", OscInfoParser.model("{\"manufacturer\":null,\"model\":\"Insta360 X5\"}"));
        assertNull(OscInfoParser.model("{\"model\":null,\"firmwareVersion\":\"v1\"}"));
        assertNull(OscInfoParser.model("{\"model\":123}"));
        assertNull(OscInfoParser.model("{\"model\":true}"));
        assertNull(OscInfoParser.model("{\"model\":{\"x\":1}}"));
    }

    @Test public void nestedEndpointsCannotShadowTopLevel() {
        String j = "{\"endpoints\":{\"model\":\"DECOY\"},\"model\":\"Insta360 X5\"}";
        assertEquals("Insta360 X5", OscInfoParser.model(j));
        String j2 = "{\"model\":\"Insta360 X5\",\"endpoints\":{\"model\":\"DECOY\"}}";
        assertEquals("Insta360 X5", OscInfoParser.model(j2));
    }

    @Test public void escapesDecodedAndControlCharsSanitized() {
        assertEquals("Insta\"360\" Labs", OscInfoParser.model("{\"model\":\"Insta\\\"360\\\" Labs\"}"));
        assertEquals("X5", OscInfoParser.model("{\"model\":\"\\u0058\\u0035\"}"));
        String withNewline = OscInfoParser.model("{\"model\":\"X5\\nINJECTED\"}");
        assertEquals("X5 INJECTED", withNewline);
        assertFalse(withNewline.contains("\n"));
    }

    @Test public void malformedInputs() {
        assertNull(OscInfoParser.model(null));
        assertNull(OscInfoParser.model(""));
        assertNull(OscInfoParser.model("not json"));
        assertNull(OscInfoParser.model("{\"model\":\"X5}")); // unterminated value string
        assertNull(OscInfoParser.model("{\"model\" \"X5\"}")); // no colon
    }

    @Test public void identitySummaryNullWhenNoIdentity() {
        assertNull(OscInfoParser.identitySummary("{}"));
        assertNull(OscInfoParser.identitySummary(null));
        assertEquals("osc identity: manufacturer=null model=Insta360 X5 (serial redacted)",
            OscInfoParser.identitySummary("{\"model\":\"Insta360 X5\"}"));
    }
}
