// SPDX-License-Identifier: Apache-2.0
package app.open360;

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
        assertTrue(DesignTokens.BODY_SP >= 17f);
        assertTrue(DesignTokens.BUTTON_SP >= 17f);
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

    @Test public void tokensPassed() {
        assertTrue(DesignTokens.TAB_BAR_MIN_HEIGHT_DP >= 56);
        assertTrue(DesignTokens.SHUTTER_TOUCH_DP >= 72);
        assertTrue(DesignTokens.SETTINGS_ROW_MIN_HEIGHT_DP >= 48);
        assertTrue(DesignTokens.RADIUS_BANNER_DP < DesignTokens.RADIUS_BUTTON_DP);
        assertTrue(DesignTokens.RADIUS_BUTTON_DP <= DesignTokens.RADIUS_CARD_DP);
        assertTrue(DesignTokens.RADIUS_PILL_DP >= DesignTokens.RADIUS_BUTTON_DP);
    }

    @Test public void typeOrder() {
        assertTrue(DesignTokens.HERO_TITLE_SP > DesignTokens.TITLE_SP);
        assertTrue(DesignTokens.TITLE_SP > DesignTokens.HEADING_SP);
        assertTrue(DesignTokens.HEADING_SP > DesignTokens.BODY_SP);
        assertTrue(DesignTokens.BODY_SP > DesignTokens.LIST_ROW_SP);
        assertTrue(DesignTokens.LIST_ROW_SP > DesignTokens.SECTION_HEADER_SP);
        assertTrue(DesignTokens.SECTION_HEADER_SP >= DesignTokens.TAB_LABEL_SP);
    }

    @Test public void nightContrast() {
        assertTrue("black on yellow", DesignTokens.contrastRatio(
            DesignTokens.NIGHT_ON_PRIMARY, DesignTokens.NIGHT_PRIMARY) >= 4.5);
        assertTrue("yellow on window", DesignTokens.contrastRatio(
            DesignTokens.NIGHT_TEXT_BUTTON, DesignTokens.NIGHT_WINDOW_BG) >= 4.5);
        assertTrue("white on record", DesignTokens.contrastRatio(
            DesignTokens.ON_RECORD, DesignTokens.RECORD) >= 4.5);
        assertTrue("night text on window", DesignTokens.contrastRatio(
            DesignTokens.NIGHT_TEXT, DesignTokens.NIGHT_WINDOW_BG) >= 7.0);
        assertTrue("night secondary on surface", DesignTokens.contrastRatio(
            DesignTokens.NIGHT_TEXT_SECONDARY, DesignTokens.NIGHT_SURFACE) >= 4.5);
    }

    @Test public void nightYellowTextButtonOnBlackContrast() {
        assertTrue("yellow on black text button", DesignTokens.contrastRatio(
            DesignTokens.NIGHT_TEXT_BUTTON, DesignTokens.NIGHT_WINDOW_BG) >= 4.5);
    }

    @Test public void blackOnYellowContrast() {
        assertTrue("black on yellow", DesignTokens.contrastRatio(
            DesignTokens.NIGHT_ON_PRIMARY, DesignTokens.NIGHT_PRIMARY) >= 7.0);
    }

    @Test public void whiteOnRecordContrast() {
        assertTrue("white on record", DesignTokens.contrastRatio(
            DesignTokens.ON_RECORD, DesignTokens.RECORD) >= 4.5);
    }

    @Test public void recordOnWindowNonTextContrast() {
        assertTrue("record on window", DesignTokens.contrastRatio(
            DesignTokens.RECORD, DesignTokens.NIGHT_WINDOW_BG) >= 3.0);
    }

    @Test public void nightTertiaryOnWindowContrast() {
        assertTrue("night tertiary on window", DesignTokens.contrastRatio(
            DesignTokens.NIGHT_TEXT_TERTIARY, DesignTokens.NIGHT_WINDOW_BG) >= 4.5);
    }

    @Test public void shutterTabSettingsTargetsAtLeast48dp() {
        assertTrue(DesignTokens.SHUTTER_TOUCH_DP >= 48);
        assertTrue(DesignTokens.TAB_BAR_MIN_HEIGHT_DP >= 48);
        assertTrue(DesignTokens.SETTINGS_ROW_MIN_HEIGHT_DP >= 48);
    }

    @Test public void radiiOrdering() {
        assertTrue(DesignTokens.RADIUS_BANNER_DP < DesignTokens.RADIUS_BUTTON_DP);
        assertTrue(DesignTokens.RADIUS_BUTTON_DP < DesignTokens.RADIUS_CARD_DP);
        assertTrue(DesignTokens.RADIUS_CARD_DP <= DesignTokens.RADIUS_PILL_DP);
    }
}
