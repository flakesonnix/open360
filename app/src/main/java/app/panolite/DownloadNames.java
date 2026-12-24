// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import java.util.Locale;

/** Pure helpers for downloaded camera files: MIME type + safe file names. Unit-tested. */
public final class DownloadNames {
    private DownloadNames() {}

    public static String mimeFor(String name) {
        String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (n.endsWith(".mp4") || n.endsWith(".lrv")) return "video/mp4";
        if (n.endsWith(".jpg") || n.endsWith(".insp") || n.endsWith(".jpeg")) return "image/jpeg";
        if (n.endsWith(".mov")) return "video/quicktime";
        return "application/octet-stream";
    }

    public static String sanitizeFileName(String name) {
        String n = name == null ? "file" : name;
        int slash = Math.max(n.lastIndexOf('/'), n.lastIndexOf('\\'));
        if (slash >= 0) n = n.substring(slash + 1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n.length(); i++) {
            char ch = n.charAt(i);
            if (ch >= 0x20 && ch != 0x7F) sb.append(ch);
        }
        String clean = sb.toString().trim();
        if (clean.isEmpty() || clean.equals(".") || clean.equals("..")) return "file";
        return clean;
    }
}
