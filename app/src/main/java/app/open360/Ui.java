// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.Locale;

/**
 * Programmatic modern UI helpers (framework only, zero dependencies).
 * Palette comes from DesignTokens; vendor dark-first (always night). Legacy
 * button() keeps working as the primary style for unmigrated screens.
 */
public final class Ui {
    private Ui() {}

    public static boolean isNight(Context c) {
        return true; // vendor dark-first
    }

    // Palette accessors (night dark-first; day palette dormant) ------------------
    public static int primary(Context c)    { return isNight(c) ? DesignTokens.NIGHT_PRIMARY : DesignTokens.PRIMARY; }
    public static int pressed(Context c)    { return isNight(c) ? DesignTokens.NIGHT_PRIMARY_PRESSED : DesignTokens.PRIMARY_PRESSED; }
    public static int onPrimary(Context c)  { return isNight(c) ? DesignTokens.NIGHT_ON_PRIMARY : DesignTokens.ON_PRIMARY; }
    public static int text(Context c)       { return isNight(c) ? DesignTokens.NIGHT_TEXT : DesignTokens.TEXT; }
    public static int text2(Context c)      { return isNight(c) ? DesignTokens.NIGHT_TEXT_SECONDARY : DesignTokens.TEXT_SECONDARY; }
    public static int text3(Context c)      { return isNight(c) ? DesignTokens.NIGHT_TEXT_TERTIARY : DesignTokens.TEXT_TERTIARY; }
    public static int hint(Context c)       { return isNight(c) ? DesignTokens.NIGHT_HINT : DesignTokens.HINT; }
    public static int surface(Context c)    { return isNight(c) ? DesignTokens.NIGHT_SURFACE : DesignTokens.SURFACE; }
    public static int surfaceAlt(Context c) { return isNight(c) ? DesignTokens.NIGHT_SURFACE_ALT : DesignTokens.SURFACE_ALT; }
    public static int stroke(Context c)     { return isNight(c) ? DesignTokens.NIGHT_STROKE : DesignTokens.STROKE; }
    public static int windowBg(Context c)   { return isNight(c) ? DesignTokens.NIGHT_WINDOW_BG : DesignTokens.WINDOW_BG; }
    public static int disabledBg(Context c) { return isNight(c) ? DesignTokens.NIGHT_DISABLED_BG : DesignTokens.DISABLED_BG; }
    public static int disabledText(Context c) { return isNight(c) ? DesignTokens.NIGHT_DISABLED_TEXT : DesignTokens.DISABLED_TEXT; }
    public static int textButtonColor(Context c) { return isNight(c) ? DesignTokens.NIGHT_TEXT_BUTTON : DesignTokens.TEXT_BUTTON; }
    public static int success(Context c)    { return isNight(c) ? DesignTokens.NIGHT_SUCCESS : DesignTokens.SUCCESS; }
    public static int warningText(Context c) { return isNight(c) ? DesignTokens.NIGHT_WARNING_TEXT : DesignTokens.WARNING_TEXT; }
    public static int errorText(Context c)  { return isNight(c) ? DesignTokens.NIGHT_ERROR_TEXT : DesignTokens.ERROR_TEXT; }

    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
            c.getResources().getDisplayMetrics());
    }

    private static LinearLayout.LayoutParams matchWrap(int topMarginDp, int bottomMarginDp, Context c) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(c, topMarginDp), 0, dp(c, bottomMarginDp));
        return lp;
    }

    /** Screen column: responsive side padding, wider screens get a centered column. */
    public static LinearLayout screen(Context c) {
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        int smallest = c.getResources().getConfiguration().smallestScreenWidthDp;
        int padH = DesignTokens.PAD_H_DP;
        if (smallest >= 600) {
            padH = Math.min(64, Math.max(DesignTokens.PAD_H_DP,
                DesignTokens.PAD_H_DP + (smallest - 600) / 2));
        }
        int padHpx = dp(c, padH);
        root.setPadding(padHpx, dp(c, DesignTokens.PAD_TOP_DP), padHpx, dp(c, DesignTokens.PAD_BOTTOM_DP));
        root.setBackgroundColor(windowBg(c));
        root.setLayoutParams(new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return root;
    }

    /** Scroll wrapper with fillViewport so short screens still fill the window bg. */
    public static ScrollView scroll(Context c, View child) {
        ScrollView s = new ScrollView(c);
        s.setFillViewport(true);
        s.setBackgroundColor(windowBg(c));
        s.addView(child);
        return s;
    }

    /**
     * Edge-to-edge insets for targetSdk 35 (API 30+; API 29 keeps default fitting).
     * Pads view with systemBars insets; IME excluded (manifest adjustResize handles it).
     */
    public static void edgeToEdge(Activity a, View v) {
        if (Build.VERSION.SDK_INT < 30 || a == null || v == null) return;
        a.getWindow().setDecorFitsSystemWindows(false);
        boolean night = isNight(a);
        if (!night) {
            a.getWindow().getInsetsController().setSystemBarsAppearance(
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        }
        v.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets cut = insets.getInsets(WindowInsets.Type.systemBars());
            view.setPadding(cut.left, cut.top, cut.right, cut.bottom);
            return insets;
        });
        v.requestApplyInsets();
    }

    /** Hide system bars (immersive): API 30+ InsetsController, API 29 legacy flags. */
    public static void hideSystemBars(Activity a) {
        if (a == null || a.getWindow() == null) return;
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController ctrl = a.getWindow().getInsetsController();
            if (ctrl == null) return;
            ctrl.setSystemBarsBehavior(
                WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            ctrl.setSystemBarsAppearance(0,
                WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            ctrl.hide(WindowInsets.Type.systemBars());
        } else {
            a.getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    /** Show system bars again (undoes hideSystemBars). */
    public static void showSystemBars(Activity a) {
        if (a == null || a.getWindow() == null) return;
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController ctrl = a.getWindow().getInsetsController();
            if (ctrl == null) return;
            ctrl.setSystemBarsBehavior(
                WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            ctrl.show(WindowInsets.Type.systemBars());
        } else {
            a.getWindow().getDecorView().setSystemUiVisibility(0);
        }
    }

    public static GradientDrawable rounded(Context c, int fill, int strokeColor, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        d.setColor(fill);
        d.setCornerRadius(dp(c, radiusDp));
        if (strokeColor != 0) d.setStroke(dp(c, 1), strokeColor);
        return d;
    }

    public static GradientDrawable oval(Context c, int fill, int strokeColor, float strokeDp) {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(fill);
        if (strokeColor != 0) d.setStroke(dp(c, strokeDp), strokeColor);
        return d;
    }

    public static Drawable ripple(Context c, Drawable content, int rippleColor, float radiusDp) {
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.RECTANGLE);
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(dp(c, radiusDp));
        return new RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask);
    }

    private static Drawable buttonBg(Context c, int normal, int pressedColor, int disabled,
                                     int strokeColor, float radiusDp, int rippleColor) {
        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed},
            rounded(c, pressedColor, strokeColor, radiusDp));
        states.addState(new int[]{-android.R.attr.state_enabled},
            rounded(c, disabled, strokeColor, radiusDp));
        states.addState(new int[]{}, rounded(c, normal, strokeColor, radiusDp));
        return ripple(c, states, rippleColor, radiusDp);
    }

    private static ColorStateList textColors(Context c, int enabled, int disabled) {
        return new ColorStateList(
            new int[][]{{-android.R.attr.state_enabled}, {}},
            new int[]{disabled, enabled});
    }

    private static Button baseButton(Context c, String text, View.OnClickListener l,
                                     Drawable bg, int fg, int disabledFg, int minHeightDp,
                                     int marginTopDp) {
        Button b = new Button(c);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, DesignTokens.BUTTON_SP);
        b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        b.setMinHeight(dp(c, minHeightDp));
        b.setMinWidth(0);
        b.setSingleLine(false);
        b.setPadding(dp(c, 20), dp(c, 10), dp(c, 20), dp(c, 10));
        b.setBackground(bg);
        b.setTextColor(textColors(c, fg, disabledFg));
        b.setElevation(0);
        b.setStateListAnimator(null);
        b.setOnClickListener(l);
        b.setLayoutParams(matchWrap(marginTopDp, DesignTokens.SPACE_S_DP, c));
        return b;
    }

    /** Sole filled primary action per screen. */
    public static Button primaryButton(Context c, String text, View.OnClickListener l) {
        int rippleColor = isNight(c) ? 0x26000000 : 0x33FFFFFF;
        Drawable bg = buttonBg(c, primary(c), pressed(c), disabledBg(c), 0,
            DesignTokens.RADIUS_BUTTON_DP, rippleColor);
        return baseButton(c, text, l, bg, onPrimary(c), disabledText(c),
            DesignTokens.BUTTON_MIN_HEIGHT_DP, DesignTokens.SPACE_S_DP);
    }

    /** Quiet outlined secondary action. */
    public static Button secondaryButton(Context c, String text, View.OnClickListener l) {
        int rippleColor = isNight(c) ? 0x33FFFFFF : 0x14000000;
        Drawable bg = buttonBg(c, surfaceAlt(c), surface(c), disabledBg(c), stroke(c),
            DesignTokens.RADIUS_BUTTON_DP, rippleColor);
        return baseButton(c, text, l, bg, text(c), disabledText(c),
            DesignTokens.BUTTON_MIN_HEIGHT_DP, DesignTokens.SPACE_S_DP);
    }

    /** Borderless tertiary action (Back/Skip/More rows/demote). */
    public static Button textButton(Context c, String text, View.OnClickListener l) {
        float r = DesignTokens.RADIUS_BUTTON_DP;
        Drawable shape = rounded(c, Color.TRANSPARENT, 0, r);
        int rippleColor = isNight(c) ? 0x33FFFFFF : 0x14000000;
        Button b = baseButton(c, text, l, ripple(c, shape, rippleColor, r),
            textButtonColor(c), disabledText(c),
            DesignTokens.TEXT_BUTTON_MIN_HEIGHT_DP, DesignTokens.SPACE_XS_DP);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        b.setBackgroundTintList(null);
        return b;
    }

    /** Legacy alias: primary style (keeps unmigrated screens modern automatically). */
    public static Button button(Context c, String text, View.OnClickListener l) {
        return primaryButton(c, text, l);
    }

    public static TextView title(Context c, String text) {
        TextView t = new TextView(c);
        t.setAccessibilityHeading(true);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, DesignTokens.TITLE_SP);
        t.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        t.setTextColor(text(c));
        t.setLineSpacing(0, 1.15f);
        t.setPadding(0, 0, 0, dp(c, DesignTokens.SPACE_M_DP));
        return t;
    }

    /** Top app bar: optional 56dp back affordance + weighted single-line heading. */
    public static LinearLayout topBar(Context c, String title, View.OnClickListener back) {
        LinearLayout bar = new LinearLayout(c);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(c, 4), dp(c, 8), dp(c, 4), dp(c, 8));
        bar.setLayoutParams(matchWrap(0, 8, c));
        if (back != null) {
            TextView backView = new TextView(c);
            backView.setText("‹");
            if (c.getResources().getConfiguration().getLayoutDirection()
                    == View.LAYOUT_DIRECTION_RTL) {
                // U+2039 has the Unicode Bidi_Mirrored property, so bidi
                // layout mirrors it to U+203A at odd (RTL) embedding level.
                backView.setTextDirection(View.TEXT_DIRECTION_RTL);
            }
            backView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 28f);
            backView.setTextColor(text(c));
            backView.setMinimumWidth(dp(c, 56));
            backView.setMinimumHeight(dp(c, 56));
            backView.setGravity(Gravity.CENTER);
            backView.setClickable(true);
            backView.setFocusable(true);
            backView.setContentDescription(c.getString(R.string.common_back));
            backView.setOnClickListener(back);
            backView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            bar.addView(backView);
        } else {
            View spacer = new View(c);
            spacer.setLayoutParams(new LinearLayout.LayoutParams(
                dp(c, 56), dp(c, 56)));
            bar.addView(spacer);
        }
        TextView t = new TextView(c);
        t.setText(title);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        t.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        t.setTextColor(text(c));
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        t.setPaddingRelative(dp(c, 4), 0, 0, 0);
        t.setAccessibilityHeading(true);
        t.setLayoutParams(new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bar.addView(t);
        return bar;
    }

    public static TextView heroTitle(Context c, String text) {
        TextView t = new TextView(c);
        t.setAccessibilityHeading(true);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, DesignTokens.HERO_TITLE_SP);
        t.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        t.setTextColor(text(c));
        t.setLineSpacing(0, 1.08f);
        t.setLetterSpacing(-0.01f); // API 21+ (minSdk 29)
        t.setPadding(0, 0, 0, dp(c, DesignTokens.SPACE_M_DP));
        return t;
    }

    public static TextView sectionHeading(Context c, String text) {
        TextView t = new TextView(c);
        t.setAccessibilityHeading(true);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, DesignTokens.HEADING_SP);
        t.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        t.setTextColor(text(c));
        t.setLineSpacing(0, 1.2f);
        t.setPadding(0, dp(c, DesignTokens.SPACE_L_DP), 0, dp(c, DesignTokens.SPACE_S_DP));
        return t;
    }

    /** Small uppercase section label (not an accessibility heading). */
    public static TextView sectionLabel(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(text == null ? "" : text.toUpperCase(Locale.ROOT));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, DesignTokens.SECTION_HEADER_SP);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setLetterSpacing(0.06f);
        t.setTextColor(text3(c));
        t.setPadding(0, dp(c, DesignTokens.SPACE_XL_DP), 0, dp(c, DesignTokens.SPACE_S_DP));
        return t;
    }

    public static TextView body(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, DesignTokens.BODY_SP);
        t.setTextColor(text2(c));
        t.setLineSpacing(dp(c, 2), 1.35f);
        t.setPadding(0, 0, 0, dp(c, DesignTokens.SPACE_L_DP));
        return t;
    }

    /** Small secondary text (hints, field labels, footnotes). */
    public static TextView caption(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, DesignTokens.CAPTION_SP);
        t.setTextColor(text3(c));
        t.setLineSpacing(0, 1.3f);
        t.setPadding(0, dp(c, DesignTokens.SPACE_M_DP), 0, dp(c, DesignTokens.SPACE_XS_DP));
        return t;
    }

    /** Polite live-region status line (what happened / what to do next). */
    public static TextView status(Context c) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, DesignTokens.BODY_SP);
        t.setTextColor(text2(c));
        t.setLineSpacing(0, 1.3f);
        t.setPadding(0, dp(c, DesignTokens.SPACE_S_DP), 0, dp(c, DesignTokens.SPACE_S_DP));
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        return t;
    }

    /** Large labelled text field (56dp, 17sp, persistent hint color). Caller sets hint/type. */
    public static EditText field(Context c, int hintRes) {
        EditText e = new EditText(c);
        e.setHint(hintRes);
        e.setContentDescription(c.getString(hintRes));
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, DesignTokens.BODY_SP);
        e.setTextColor(text(c));
        e.setHintTextColor(hint(c));
        e.setMinHeight(dp(c, DesignTokens.FIELD_MIN_HEIGHT_DP));
        e.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(c, DesignTokens.SPACE_XS_DP), 0, dp(c, DesignTokens.SPACE_S_DP));
        e.setLayoutParams(lp);
        return e;
    }

    /** Flat rounded card container (padding included, 16dp bottom margin). */
    public static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(rounded(c, surface(c), stroke(c), DesignTokens.RADIUS_CARD_DP));
        int p = dp(c, DesignTokens.SPACE_L_DP);
        l.setPadding(p, p, p, p);
        l.setLayoutParams(matchWrap(0, 16, c));
        return l;
    }

    /** Dark overlay pill for the viewer (white text on translucent black). */
    public static TextView chip(Context c, String text) {
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setTextColor(0xFFFFFFFF);
        t.setLineSpacing(0, 1.3f);
        t.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
        t.setBackground(rounded(c, 0xB3000000, 0, DesignTokens.RADIUS_PILL_DP));
        return t;
    }

    public static TextView banner(Context c, String text) {
        return banner(c, text, true);
    }

    /** warning=true amber (demo/warning), false blue-grey info. */
    public static TextView banner(Context c, String text, boolean warning) {
        boolean night = isNight(c);
        int bg = warning ? (night ? DesignTokens.NIGHT_BANNER_BG : DesignTokens.BANNER_BG)
                         : (night ? DesignTokens.NIGHT_INFO_BG : DesignTokens.INFO_BG);
        int fg = warning ? (night ? DesignTokens.NIGHT_BANNER_FG : DesignTokens.BANNER_FG)
                         : (night ? DesignTokens.NIGHT_INFO_FG : DesignTokens.INFO_FG);
        TextView t = new TextView(c);
        t.setText(text);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        t.setTextColor(fg);
        t.setLineSpacing(0, 1.3f);
        t.setGravity(Gravity.START);
        t.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
        t.setBackground(rounded(c, bg, 0, DesignTokens.RADIUS_BANNER_DP));
        t.setLayoutParams(matchWrap(0, DesignTokens.SPACE_L_DP, c));
        return t;
    }
}
