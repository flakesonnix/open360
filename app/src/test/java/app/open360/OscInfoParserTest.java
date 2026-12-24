// SPDX-License-Identifier: Apache-2.0
package app.open360;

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
        assertTrue(FIXTURE.contains("FAKE-SERIAL-DO-NOT-USE-0000000000")); // precondition non-vacuous
    }

    @Test public void serialFirstStillRedacted() {
        String j = "{\"serialNumber\":\"FAKE-SERIAL-DO-NOT-USE-0000000000\",\"manufacturer\":\"Insta360\",\"model\":\"Insta360 X5\"}";
        String summary = OscInfoParser.identitySummary(j);
        assertTrue(summary.contains("Insta360 X5"));
        assertFalse(summary.contains("FAKE-SERIAL"));
    }

    @Test public void nullAndNonStringValuesYieldNullNotNextKey() {
        assertNull(OscInfoParser.manufacturer("{\"manufacturer\":null,\"model\":\"Insta360 X5\"}"));
        assertEquals("Insta360 X5", OscInfoParser.model("{\"manufacturer\":null,\"model\":\"Insta360 X5\"}"));
        assertNull(OscInfoParser.model("{\"model\":null,\"firmwareVersion\":\"v1\"}"));
        assertNull(OscInfoParser.model("{\"model\":123}"));
        assertNull(OscInfoParser.model("{\"model\":true}"));
        assertNull(OscInfoParser.model("{\"model\":{\"x\":1}}"));
        assertNull(OscInfoParser.model("{\"model\":[\"X5\"]}"));
    }

    @Test public void nestedEndpointsCannotShadowTopLevel() {
        String j = "{\"endpoints\":{\"model\":\"DECOY\"},\"model\":\"Insta360 X5\"}";
        assertEquals("Insta360 X5", OscInfoParser.model(j));
        String j2 = "{\"model\":\"Insta360 X5\",\"endpoints\":{\"model\":\"DECOY\"}}";
        assertEquals("Insta360 X5", OscInfoParser.model(j2));
        // Decoy key that merely contains the field name must not match.
        assertEquals("Insta360 X5", OscInfoParser.model("{\"modelName\":\"DECOY\",\"model\":\"Insta360 X5\"}"));
    }

    @Test public void escapesDecodedAndControlCharsSanitized() {
        assertEquals("Insta\"360\" Labs", OscInfoParser.model("{\"model\":\"Insta\\\"360\\\" Labs\"}"));
        assertEquals("X5", OscInfoParser.model("{\"model\":\"\\u0058\\u0035\"}"));
        String withNewline = OscInfoParser.model("{\"model\":\"X5\\nINJECTED\"}");
        assertEquals("X5 INJECTED", withNewline);
        assertFalse(withNewline.contains("\n"));
        assertEquals("a\\b", OscInfoParser.model("{\"model\":\"a\\\\b\"}"));
    }

    @Test public void malformedInputs() {
        assertNull(OscInfoParser.model(null));
        assertNull(OscInfoParser.model(""));
        assertNull(OscInfoParser.model("not json"));
        assertNull(OscInfoParser.model("{\"model\":\"X5}")); // unterminated value string
        assertNull(OscInfoParser.model("{\"model\" \"X5\"}")); // no colon
        assertNull(OscInfoParser.model("{}"));
    }

    @Test public void prettyPrintedAndDuplicateKeys() {
        String pretty = "{\n  \"manufacturer\" : \"Insta360\",\n  \"model\" : \"Insta360 X5\"\n}";
        assertEquals("Insta360 X5", OscInfoParser.model(pretty));
        // Duplicate keys: first occurrence wins (documented behaviour).
        assertEquals("FIRST", OscInfoParser.model("{\"model\":\"FIRST\",\"model\":\"SECOND\"}"));
    }

    @Test public void longValuesTruncatedTo60() {
        StringBuilder sb = new StringBuilder("{\"model\":\"");
        for (int i = 0; i < 100; i++) sb.append('A');
        sb.append("\"}");
        String v = OscInfoParser.model(sb.toString());
        assertEquals(60, v.length());
    }

    @Test public void emptyStringValueReturnsEmpty() {
        assertEquals("", OscInfoParser.model("{\"model\":\"\"}"));
    }

    @Test public void identitySummaryNullWhenNoIdentity() {
        assertNull(OscInfoParser.identitySummary("{}"));
        assertNull(OscInfoParser.identitySummary(null));
        assertEquals("osc identity: manufacturer=null model=Insta360 X5 (serial redacted)",
            OscInfoParser.identitySummary("{\"model\":\"Insta360 X5\"}"));
        assertEquals("osc identity: manufacturer=Insta360 model=null (serial redacted)",
            OscInfoParser.identitySummary("{\"manufacturer\":\"Insta360\"}"));
    }

    @Test public void depthGreaterThanOneDecoysIgnored() {
        // Only nested occurrences (depth >= 2): there is no top-level identity.
        String nestedOnly = "{\"endpoints\":{\"manufacturer\":\"DECOY-MFR\",\"model\":\"DECOY\"}}";
        assertNull(OscInfoParser.manufacturer(nestedOnly));
        assertNull(OscInfoParser.model(nestedOnly));
        assertNull(OscInfoParser.identitySummary(nestedOnly));

        // Depth 3 and deeper.
        assertNull(OscInfoParser.model("{\"a\":{\"b\":{\"model\":\"DECOY\"}}}"));
        assertNull(OscInfoParser.manufacturer("{\"a\":{\"b\":{\"c\":{\"manufacturer\":\"DECOY\"}}}}"));
        assertNull(OscInfoParser.identitySummary(
            "{\"a\":{\"b\":{\"manufacturer\":\"DECOY\",\"model\":\"DECOY\"}}}"));

        // Arrays increase depth too.
        assertNull(OscInfoParser.model("{\"items\":[{\"model\":\"DECOY\"}]}"));
        assertNull(OscInfoParser.model("{\"items\":[[{\"model\":\"DECOY\"}]]}"));
        assertNull(OscInfoParser.manufacturer("{\"items\":[\"x\",{\"manufacturer\":\"DECOY\"}]}"));

        // Deep decoys before and after the real top-level values.
        assertEquals("Insta360 X5", OscInfoParser.model(
            "{\"a\":{\"b\":{\"model\":\"DECOY\"}},\"model\":\"Insta360 X5\"}"));
        assertEquals("Insta360 X5", OscInfoParser.model(
            "{\"model\":\"Insta360 X5\",\"a\":{\"b\":{\"model\":\"DECOY\"}}}"));
        assertEquals("Insta360", OscInfoParser.manufacturer(
            "{\"items\":[{\"manufacturer\":\"DECOY\"}],\"manufacturer\":\"Insta360\"}"));
        assertEquals("Insta360", OscInfoParser.manufacturer(
            "{\"manufacturer\":\"Insta360\",\"items\":[{\"manufacturer\":\"DECOY\"}]}"));
    }

    @Test public void escapedQuotesAndUnicodeInValues() {
        assertEquals("a\"b\"c", OscInfoParser.model("{\"model\":\"a\\\"b\\\"c\"}"));
        assertEquals("a\\b", OscInfoParser.model("{\"model\":\"a\\\\b\"}"));
        assertEquals("a/b", OscInfoParser.model("{\"model\":\"a\\/b\"}"));
        assertEquals("aqb", OscInfoParser.model("{\"model\":\"a\\qb\"}"));

        assertEquals("Insta360 X5", OscInfoParser.model("{\"model\":\"\\u0049nsta\\u003360 \\u00585\"}"));
        assertEquals("Caf" + (char) 0xE9, OscInfoParser.model("{\"model\":\"Caf\\u00e9\"}"));
        assertEquals("Caf" + (char) 0xE9, OscInfoParser.model("{\"model\":\"Caf\\u00E9\"}"));

        // A unicode-escaped quote is data, not the string terminator.
        assertEquals("a\"b", OscInfoParser.model("{\"model\":\"a\\u0022b\"}"));
        // Surrogate pair decoded via two unicode escapes.
        assertEquals(new String(Character.toChars(0x1F600)),
            OscInfoParser.model("{\"model\":\"\\uD83D\\uDE00\"}"));

        // Invalid hex in a unicode escape becomes a single space.
        assertEquals("A B", OscInfoParser.model("{\"model\":\"A\\u00ZZB\"}"));

        // Escaped backslash immediately before the closing quote.
        assertEquals("a\\", OscInfoParser.model("{\"model\":\"a\\\\\",\"manufacturer\":\"Insta360\"}"));

        // Escapes apply to manufacturer too.
        assertEquals("Insta\"360\"", OscInfoParser.manufacturer("{\"manufacturer\":\"Insta\\\"360\\\"\"}"));

        // Escaped quotes inside a preceding value do not create a fake key.
        String noteWithFakeKey =
            "{\"note\":\"x \\\"model\\\":\\\"DECOY\\\"\",\"model\":\"Real\"}";
        assertEquals("Real", OscInfoParser.model(noteWithFakeKey));
    }

    @Test public void controlCharactersSanitizedToSpace() {
        // Named escapes in the JSON text: newline, tab, CR, backspace, form feed.
        assertEquals("A B C D E F", OscInfoParser.model("{\"model\":\"A\\nB\\tC\\rD\\bE\\fF\"}"));
        assertEquals("A B", OscInfoParser.manufacturer("{\"manufacturer\":\"A\\tB\"}"));

        // Unicode escapes for control code points, including NUL and unit separator.
        assertEquals("A B C D", OscInfoParser.model("{\"model\":\"A\\u0000B\\u0009C\\u001fD\"}"));

        // Raw control characters embedded directly in the JSON string.
        assertEquals("A B", OscInfoParser.model("{\"model\":\"A\tB\"}"));
        assertEquals("A B", OscInfoParser.model("{\"model\":\"A\nB\"}"));
        assertEquals("A B", OscInfoParser.model("{\"model\":\"A\rB\"}"));
        String rawControls = "{\"model\":\"A" + (char) 0x01 + "B" + (char) 0x1F + "C\"}";
        assertEquals("A B C", OscInfoParser.model(rawControls));
        String rawNul = "{\"model\":\"A" + (char) 0x00 + "B\"}";
        assertEquals("A B", OscInfoParser.model(rawNul));

        // No control character survives sanitization.
        String sanitized = OscInfoParser.model("{\"model\":\"A\\nB\\u0001C\"}");
        assertEquals("A B C", sanitized);
        for (int i = 0; i < sanitized.length(); i++) {
            assertTrue(sanitized.charAt(i) >= 0x20);
        }
    }

    @Test public void nonStringValuesReturnNull() {
        assertNull(OscInfoParser.model("{\"model\":0}"));
        assertNull(OscInfoParser.model("{\"model\":-42}"));
        assertNull(OscInfoParser.model("{\"model\":3.14}"));
        assertNull(OscInfoParser.model("{\"model\":1e3}"));
        assertNull(OscInfoParser.model("{\"model\":true}"));
        assertNull(OscInfoParser.model("{\"model\":false}"));
        assertNull(OscInfoParser.model("{\"model\":null}"));
        assertNull(OscInfoParser.model("{\"model\":{}}"));
        assertNull(OscInfoParser.model("{\"model\":[]}"));
        assertNull(OscInfoParser.model("{\"model\":{\"model\":\"DECOY\"}}"));
        assertNull(OscInfoParser.model("{\"model\":[\"X5\"]}"));
        assertNull(OscInfoParser.manufacturer("{\"manufacturer\":123}"));
        assertNull(OscInfoParser.manufacturer("{\"manufacturer\":null}"));
        assertNull(OscInfoParser.manufacturer("{\"manufacturer\":true}"));
        assertNull(OscInfoParser.manufacturer("{\"manufacturer\":{}}"));
        assertNull(OscInfoParser.manufacturer("{\"manufacturer\":[]}"));

        // Whitespace before a non-string value does not change the result,
        // and the value is not taken from the next key.
        assertNull(OscInfoParser.model("{\"model\" : 123}"));
        assertNull(OscInfoParser.model("{\"model\":}"));
        assertEquals("Insta360", OscInfoParser.manufacturer("{\"model\":123,\"manufacturer\":\"Insta360\"}"));
        assertEquals("Insta360 X5", OscInfoParser.model("{\"manufacturer\":null,\"model\":\"Insta360 X5\"}"));
    }

    @Test public void unterminatedStringsReturnNull() {
        assertNull(OscInfoParser.model("{\"model\":\"X5"));
        assertNull(OscInfoParser.model("{\"model\":\"X5}"));
        assertNull(OscInfoParser.manufacturer("{\"manufacturer\":\"Insta360"));
        assertNull(OscInfoParser.model("{\"mod"));
        assertNull(OscInfoParser.model("{\"model\":\"\\u00"));
        assertNull(OscInfoParser.model("{\"model\":\"\\u0"));

        // Escaped quote at EOF: the escaped quote is data, not the terminator.
        String escapedQuoteAtEof = "{\"model\":\"X5\\" + "\"";
        assertNull(OscInfoParser.model(escapedQuoteAtEof));

        // Trailing backslash at EOF.
        String trailingBackslash = "{\"model\":\"X5\\";
        assertNull(OscInfoParser.model(trailingBackslash));
    }

    @Test public void identitySummaryNeverContainsTopLevelSerial() {
        String serial = "SECRET-SERIAL-9Z9Z-1234567890";
        String[] variants = {
            "{\"serialNumber\":\"" + serial + "\",\"manufacturer\":\"Insta360\",\"model\":\"Insta360 X5\"}",
            "{\"manufacturer\":\"Insta360\",\"serialNumber\":\"" + serial + "\",\"model\":\"Insta360 X5\"}",
            "{\"manufacturer\":\"Insta360\",\"model\":\"Insta360 X5\",\"serialNumber\":\"" + serial + "\"}",
            "{\"serialNumber\":\"" + serial + "\",\"model\":\"Insta360 X5\"}",
            "{\"serialNumber\":\"" + serial + "\",\"manufacturer\":\"Insta360\"}"
        };
        for (String variant : variants) {
            assertTrue(variant.contains(serial)); // precondition: serial really is present
            String summary = OscInfoParser.identitySummary(variant);
            assertTrue(summary != null);
            assertFalse(summary.contains(serial));
            assertFalse(summary.contains("SECRET-SERIAL"));
            assertFalse(summary.contains("9Z9Z-1234567890"));
            assertTrue(summary.contains("(serial redacted)"));
        }

        assertEquals("osc identity: manufacturer=Insta360 model=Insta360 X5 (serial redacted)",
            OscInfoParser.identitySummary(
                "{\"serialNumber\":\"" + serial + "\",\"manufacturer\":\"Insta360\",\"model\":\"Insta360 X5\"}"));

        // Serial-only: no identity, so the summary is null rather than leaking it.
        assertNull(OscInfoParser.identitySummary("{\"serialNumber\":\"" + serial + "\"}"));

        // Numeric and nested serial values likewise never appear.
        String numericSummary = OscInfoParser.identitySummary(
            "{\"serialNumber\":987654321,\"manufacturer\":\"Insta360\",\"model\":\"Insta360 X5\"}");
        assertTrue(numericSummary != null);
        assertFalse(numericSummary.contains("987654321"));
        String nestedSerialSummary = OscInfoParser.identitySummary(
            "{\"serialNumber\":{\"value\":\"" + serial + "\"},\"manufacturer\":\"Insta360\",\"model\":\"Insta360 X5\"}");
        assertTrue(nestedSerialSummary != null);
        assertFalse(nestedSerialSummary.contains(serial));
    }

    @Test public void truncationBoundaryAt60And61Chars() {
        String fiftyNine = repeat('A', 59);
        String sixty = repeat('A', 60);
        String sixtyOne = repeat('A', 61);

        String v59 = OscInfoParser.model("{\"model\":\"" + fiftyNine + "\"}");
        assertEquals(fiftyNine, v59);
        assertEquals(59, v59.length());

        // Exactly 60 chars: unchanged.
        String v60 = OscInfoParser.model("{\"model\":\"" + sixty + "\"}");
        assertEquals(sixty, v60);
        assertEquals(60, v60.length());

        // Exactly 60 chars with a distinct final char: still unchanged.
        String sixtyDistinctEnd = repeat('A', 59) + "B";
        assertEquals(sixtyDistinctEnd, OscInfoParser.model("{\"model\":\"" + sixtyDistinctEnd + "\"}"));

        // 61 chars: truncated to the first 60, the 61st char is dropped.
        String v61 = OscInfoParser.model("{\"model\":\"" + sixtyOne + "\"}");
        assertEquals(sixty, v61);
        assertEquals(60, v61.length());

        String sixtyAplusB = sixty + "B";
        String truncated = OscInfoParser.model("{\"model\":\"" + sixtyAplusB + "\"}");
        assertEquals(sixty, truncated);
        assertFalse(truncated.contains("B"));
        assertEquals('A', truncated.charAt(59));

        // Manufacturer truncates the same way, including via the summary.
        assertEquals(repeat('M', 60),
            OscInfoParser.manufacturer("{\"manufacturer\":\"" + repeat('M', 61) + "\"}"));
        String summary = OscInfoParser.identitySummary(
            "{\"manufacturer\":\"Insta360\",\"model\":\"" + sixtyOne + "\"}");
        assertTrue(summary != null);
        assertTrue(summary.contains(sixty));
        assertFalse(summary.contains(sixtyOne));
    }

    @Test public void identitySummaryManufacturerOnlyModelOnlyBothAndNeither() {
        // Manufacturer only.
        String mfrOnly = "{\"manufacturer\":\"Insta360\"}";
        assertEquals("Insta360", OscInfoParser.manufacturer(mfrOnly));
        assertNull(OscInfoParser.model(mfrOnly));
        assertEquals("osc identity: manufacturer=Insta360 model=null (serial redacted)",
            OscInfoParser.identitySummary(mfrOnly));

        // Model only.
        String modelOnly = "{\"model\":\"Insta360 X5\"}";
        assertNull(OscInfoParser.manufacturer(modelOnly));
        assertEquals("Insta360 X5", OscInfoParser.model(modelOnly));
        assertEquals("osc identity: manufacturer=null model=Insta360 X5 (serial redacted)",
            OscInfoParser.identitySummary(modelOnly));

        // Both present.
        String both = "{\"manufacturer\":\"Insta360\",\"model\":\"Insta360 X5\"}";
        assertEquals("Insta360", OscInfoParser.manufacturer(both));
        assertEquals("Insta360 X5", OscInfoParser.model(both));
        assertEquals("osc identity: manufacturer=Insta360 model=Insta360 X5 (serial redacted)",
            OscInfoParser.identitySummary(both));

        // Both null: absent, explicit JSON nulls, non-string types, unrelated
        // keys, serial-only, nested-only, empty and null inputs.
        String[] neither = {
            "{}",
            "",
            "{\"manufacturer\":null,\"model\":null}",
            "{\"manufacturer\":123,\"model\":true}",
            "{\"other\":\"x\"}",
            "{\"serialNumber\":\"SECRET\"}",
            "{\"nested\":{\"manufacturer\":\"Insta360\",\"model\":\"Insta360 X5\"}}",
            "{\"manufacturer\":{},\"model\":[]}"
        };
        for (String json : neither) {
            assertNull(OscInfoParser.manufacturer(json));
            assertNull(OscInfoParser.model(json));
            assertNull(OscInfoParser.identitySummary(json));
        }
        assertNull(OscInfoParser.manufacturer(null));
        assertNull(OscInfoParser.model(null));
        assertNull(OscInfoParser.identitySummary(null));

        // One side null-typed in JSON, the other side still provides identity.
        assertEquals("osc identity: manufacturer=Insta360 model=null (serial redacted)",
            OscInfoParser.identitySummary("{\"manufacturer\":\"Insta360\",\"model\":null}"));
        assertEquals("osc identity: manufacturer=null model=Insta360 X5 (serial redacted)",
            OscInfoParser.identitySummary("{\"manufacturer\":42,\"model\":\"Insta360 X5\"}"));
    }

    private static String repeat(char c, int count) {
        StringBuilder sb = new StringBuilder(count);
        for (int i = 0; i < count; i++) {
            sb.append(c);
        }
        return sb.toString();
    }
}
