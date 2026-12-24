// SPDX-License-Identifier: Apache-2.0
package app.panolite;

/**
 * Minimal top-level OSC /osc/info identity extraction. No Android imports.
 * Only manufacturer/model are ever exposed — serialNumber has no accessor
 * (redaction by construction). Depth-aware: nested objects (e.g. endpoints)
 * cannot shadow top-level identity fields. Non-string values yield null.
 */
public final class OscInfoParser {
    private OscInfoParser() {}

    public static String manufacturer(String json) { return topLevelString(json, "manufacturer"); }
    public static String model(String json) { return topLevelString(json, "model"); }

    public static String identitySummary(String json) {
        String mfr = manufacturer(json);
        String model = model(json);
        if (mfr == null && model == null) return null;
        return "osc identity: manufacturer=" + mfr + " model=" + model + " (serial redacted)";
    }

    public static String topLevelString(String json, String field) {
        if (json == null || field == null) return null;
        int n = json.length();
        int depth = 0;
        int i = 0;
        while (i < n) {
            char c = json.charAt(i);
            if (c == '{' || c == '[') { depth++; i++; continue; }
            if (c == '}' || c == ']') { depth--; i++; continue; }
            if (c != '"') { i++; continue; }
            // Parse a string literal starting at i.
            StringBuilder sb = new StringBuilder();
            int j = i + 1;
            boolean terminated = false;
            while (j < n) {
                char ch = json.charAt(j);
                if (ch == '\\' && j + 1 < n) {
                    char e = json.charAt(j + 1);
                    switch (e) {
                        case '"': sb.append('"'); j += 2; break;
                        case '\\': sb.append('\\'); j += 2; break;
                        case '/': sb.append('/'); j += 2; break;
                        case 'n': sb.append(' '); j += 2; break;
                        case 't': sb.append(' '); j += 2; break;
                        case 'r': sb.append(' '); j += 2; break;
                        case 'b': sb.append(' '); j += 2; break;
                        case 'f': sb.append(' '); j += 2; break;
                        case 'u':
                            if (j + 5 < n) {
                                try {
                                    int code = Integer.parseInt(json.substring(j + 2, j + 6), 16);
                                    sb.append(code < 0x20 ? ' ' : (char) code);
                                } catch (NumberFormatException ex) {
                                    sb.append(' ');
                                }
                                j += 6;
                            } else { j = n; }
                            break;
                        default: sb.append(e); j += 2; break;
                    }
                    continue;
                }
                if (ch == '"') { terminated = true; break; }
                sb.append(ch < 0x20 ? ' ' : ch);
                j++;
            }
            if (!terminated) return null;
            String token = sb.toString();
            if (depth == 1 && token.equals(field)) {
                // Expect ':' then a value.
                int k = j + 1;
                while (k < n && Character.isWhitespace(json.charAt(k))) k++;
                if (k >= n || json.charAt(k) != ':') return null;
                k++;
                while (k < n && Character.isWhitespace(json.charAt(k))) k++;
                if (k >= n || json.charAt(k) != '"') return null; // non-string value
                StringBuilder val = new StringBuilder();
                int v = k + 1;
                boolean vTerm = false;
                while (v < n) {
                    char ch = json.charAt(v);
                    if (ch == '\\' && v + 1 < n) {
                        char e = json.charAt(v + 1);
                        switch (e) {
                            case '"': val.append('"'); v += 2; break;
                            case '\\': val.append('\\'); v += 2; break;
                            case '/': val.append('/'); v += 2; break;
                            case 'n': case 't': case 'r': case 'b': case 'f':
                                val.append(' '); v += 2; break;
                            case 'u':
                                if (v + 5 < n) {
                                    try {
                                        int code = Integer.parseInt(json.substring(v + 2, v + 6), 16);
                                        val.append(code < 0x20 ? ' ' : (char) code);
                                    } catch (NumberFormatException ex) {
                                        val.append(' ');
                                    }
                                    v += 6;
                                } else { v = n; }
                                break;
                            default: val.append(e); v += 2; break;
                        }
                        continue;
                    }
                    if (ch == '"') { vTerm = true; break; }
                    val.append(ch < 0x20 ? ' ' : ch);
                    v++;
                }
                if (!vTerm) return null;
                String out = val.toString();
                return out.length() > 60 ? out.substring(0, 60) : out;
            }
            i = j + 1;
        }
        return null;
    }
}
