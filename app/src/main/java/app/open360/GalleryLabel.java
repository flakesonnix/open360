// SPDX-License-Identifier: Apache-2.0
package app.open360;

import java.util.Locale;

/** Pure gallery labels: badge, glyph, size and display name. Unit-testable. */
public final class GalleryLabel {
    private GalleryLabel() {}

    public static String badge(String name) {
        String n = name == null ? "" : name.toLowerCase(Locale.ROOT);
        if (n.endsWith(".insv") || n.endsWith(".insp")) return "RAW";
        String mime = DownloadNames.mimeFor(name);
        if (mime.startsWith("image")) return "PHOTO";
        if (mime.startsWith("video")) return "VIDEO";
        return "FILE";
    }

    public static String glyph(String name) {
        switch (badge(name)) {
            case "RAW":
                return "◎";
            case "PHOTO":
                return "📷";
            case "VIDEO":
                return "🎬";
            default:
                return "📄";
        }
    }

    public static String sizeLabel(long size) {
        if (size < 0) return "—";
        return String.format(Locale.US, "%.1f MB", size / 1048576.0);
    }

    public static String displayName(String name) {
        return DownloadNames.sanitizeFileName(name);
    }

    public static boolean downloadable(String fileUrl) {
        return fileUrl != null && !fileUrl.trim().isEmpty();
    }
}
