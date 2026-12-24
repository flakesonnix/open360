// SPDX-License-Identifier: Apache-2.0
package app.panolite;

/**
 * Pure design tokens (no Android imports, unit-tested). Ui.java binds these
 * to framework views; day/night palettes are selected there via uiMode.
 */
public final class DesignTokens {
    private DesignTokens() {}

    // --- spacing (dp) ---------------------------------------------------------
    public static final int PAD_H_DP = 20;
    public static final int PAD_TOP_DP = 24;
    public static final int PAD_BOTTOM_DP = 32;
    public static final int SPACE_XS_DP = 4;
    public static final int SPACE_S_DP = 8;
    public static final int SPACE_M_DP = 12;
    public static final int SPACE_L_DP = 16;
    public static final int SPACE_XL_DP = 24;

    // --- type (sp) ------------------------------------------------------------
    public static final float TITLE_SP = 28f;
    public static final float HEADING_SP = 20f;
    public static final float BODY_SP = 17f;
    public static final float BUTTON_SP = 17f;
    public static final float CAPTION_SP = 14f;

    // --- components ------------------------------------------------------------
    public static final int BUTTON_MIN_HEIGHT_DP = 56; // >= 48dp touch target
    public static final int FIELD_MIN_HEIGHT_DP = 56;
    public static final int TEXT_BUTTON_MIN_HEIGHT_DP = 48;
    public static final float RADIUS_BUTTON_DP = 14f;
    public static final float RADIUS_CARD_DP = 16f;
    public static final float RADIUS_BANNER_DP = 12f;

    // --- day palette ------------------------------------------------------------
    public static final int PRIMARY = 0xFF2563EB;
    public static final int PRIMARY_PRESSED = 0xFF1D4ED8;
    public static final int ON_PRIMARY = 0xFFFFFFFF;
    public static final int TEXT = 0xFF111827;
    public static final int TEXT_SECONDARY = 0xFF374151;
    public static final int TEXT_TERTIARY = 0xFF616161;
    public static final int HINT = 0xFF616161;
    public static final int SURFACE = 0xFFFFFFFF;
    public static final int SURFACE_ALT = 0xFFF1F5F9;
    public static final int STROKE = 0xFFCBD5E1;
    public static final int WINDOW_BG = 0xFFF7F8FA;
    public static final int DISABLED_BG = 0xFFE5E7EB;
    public static final int DISABLED_TEXT = 0xFF757575;
    public static final int TEXT_BUTTON = 0xFF2563EB;
    public static final int SUCCESS = 0xFF137333;
    public static final int WARNING_TEXT = 0xFF9A3412;
    public static final int ERROR_TEXT = 0xFFB91C1C;
    public static final int BANNER_BG = 0xFFFFF3E0;
    public static final int BANNER_FG = 0xFF212121;
    public static final int INFO_BG = 0xFFE8F0FE;
    public static final int INFO_FG = 0xFF174EA6;

    // --- night palette ------------------------------------------------------------
    public static final int NIGHT_PRIMARY = 0xFF2563EB;
    public static final int NIGHT_PRIMARY_PRESSED = 0xFF1D4ED8;
    public static final int NIGHT_ON_PRIMARY = 0xFFFFFFFF;
    public static final int NIGHT_TEXT = 0xFFF3F4F6;
    public static final int NIGHT_TEXT_SECONDARY = 0xFFD1D5DB;
    public static final int NIGHT_TEXT_TERTIARY = 0xFF9CA3AF;
    public static final int NIGHT_HINT = 0xFF9CA3AF;
    public static final int NIGHT_SURFACE = 0xFF1E2430;
    public static final int NIGHT_SURFACE_ALT = 0xFF2A3242;
    public static final int NIGHT_STROKE = 0xFF3A4457;
    public static final int NIGHT_WINDOW_BG = 0xFF111418;
    public static final int NIGHT_DISABLED_BG = 0xFF374151;
    public static final int NIGHT_DISABLED_TEXT = 0xFF9CA3AF;
    public static final int NIGHT_TEXT_BUTTON = 0xFFA8C7FA;
    public static final int NIGHT_SUCCESS = 0xFF81C995;
    public static final int NIGHT_WARNING_TEXT = 0xFFF2A93B;
    public static final int NIGHT_ERROR_TEXT = 0xFFF28B82;
    public static final int NIGHT_BANNER_BG = 0xFF4A2F0B;
    public static final int NIGHT_BANNER_FG = 0xFFFFE0B2;
    public static final int NIGHT_INFO_BG = 0xFF24334D;
    public static final int NIGHT_INFO_FG = 0xFFA8C7FA;

    /** WCAG relative luminance of an opaque ARGB color. */
    public static double luminance(int argb) {
        double r = channel((argb >> 16) & 0xFF);
        double g = channel((argb >> 8) & 0xFF);
        double b = channel(argb & 0xFF);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double channel(int v) {
        double c = v / 255.0;
        return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    /** WCAG contrast ratio (1..21). */
    public static double contrastRatio(int fg, int bg) {
        double l1 = luminance(fg);
        double l2 = luminance(bg);
        double hi = Math.max(l1, l2);
        double lo = Math.min(l1, l2);
        return (hi + 0.05) / (lo + 0.05);
    }
}
