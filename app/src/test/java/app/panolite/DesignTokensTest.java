// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class DesignTokensTest {
    @Test public void touchTargetsAtLeast48dp() {
        assertTrue(DesignTokens.BUTTON_MIN_HEIGHT_DP >= 48);
        assertTrue(DesignTokens.FIELD_MIN_HEIGHT_DP >= 48);
        assertTrue(DesignTokens.TEXT_BUTTON_MIN_HEIGHT_DP >= 48);
    }

    @Test public void typeScaleOrderedAndLargeEnough() {
        assertTrue(DesignTokens.TITLE_SP > DesignTokens.HEADING_SP);
        assertTrue(DesignTokens.HEADING_SP > DesignTokens.BODY_SP);
        assertTrue(DesignTokens.BODY_SP >= 16f);
        assertTrue(DesignTokens.BUTTON_SP >= 16f);
    }

    @Test public void bannerContrastDayAndNight() {
        assertTrue("day banner", DesignTokens.contrastRatio(
            DesignTokens.BANNER_FG, DesignTokens.BANNER_BG) >= 4.5);
        assertTrue("night banner", DesignTokens.contrastRatio(
            DesignTokens.NIGHT_BANNER_FG, DesignTokens.NIGHT_BANNER_BG) >= 4.5);
        assertTrue("day info", DesignTokens.contrastRatio(
            DesignTokens.INFO_FG, DesignTokens.INFO_BG) >= 4.5);
        assertTrue("night info", DesignTokens.contrastRatio(
            DesignTokens.NIGHT_INFO_FG, DesignTokens.NIGHT_INFO_BG) >= 4.5);
    }

    @Test public void primaryAndTextContrast() {
        assertTrue("white on primary", DesignTokens.contrastRatio(
            DesignTokens.ON_PRIMARY, DesignTokens.PRIMARY) >= 4.5);
        assertTrue("day text on window", DesignTokens.contrastRatio(
            DesignTokens.TEXT, DesignTokens.WINDOW_BG) >= 7.0);
        assertTrue("night text on window", DesignTokens.contrastRatio(
            DesignTokens.NIGHT_TEXT, DesignTokens.NIGHT_WINDOW_BG) >= 7.0);
        assertTrue("day hint on surface", DesignTokens.contrastRatio(
            DesignTokens.HINT, DesignTokens.SURFACE) >= 4.5);
    }
}
