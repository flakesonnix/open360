// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.content.Context;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Hero card for the saved camera (or the connect prompt when none is saved). */
public final class HeroCardView {
    private HeroCardView() {}

    public static LinearLayout create(Context c, String cameraNameOrNull,
                                      View.OnClickListener l) {
        boolean saved = cameraNameOrNull != null && !cameraNameOrNull.trim().isEmpty();
        String eyebrowText = c.getString(R.string.home_my_camera);
        String statusText = saved
            ? c.getString(R.string.home_status_saved_unchecked) : null;
        String noCameraText = saved ? null : c.getString(R.string.home_no_camera);

        LinearLayout card = Ui.card(c);
        card.setBackground(Ui.ripple(c,
            Ui.rounded(c, Ui.surface(c), Ui.stroke(c), DesignTokens.RADIUS_CARD_DP),
            0x14000000, DesignTokens.RADIUS_CARD_DP));
        if (l != null) {
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(l);
        }
        card.setContentDescription(saved
            ? eyebrowText + ", " + cameraNameOrNull + ", " + statusText
            : eyebrowText + ", " + noCameraText);
        // The card itself is the single a11y node; only descendants are hidden.
        card.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);

        TextView eyebrow = new TextView(c);
        eyebrow.setText(eyebrowText);
        eyebrow.setTextSize(TypedValue.COMPLEX_UNIT_SP, DesignTokens.SECTION_HEADER_SP);
        eyebrow.setTextColor(Ui.text3(c));
        eyebrow.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        eyebrow.setLetterSpacing(0.08f);
        noHide(eyebrow);
        LinearLayout.LayoutParams eyebrowLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        eyebrowLp.bottomMargin = Ui.dp(c, DesignTokens.SPACE_M_DP);
        eyebrow.setLayoutParams(eyebrowLp);
        card.addView(eyebrow);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        noHide(row);
        row.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(row);

        FrameLayout well = new FrameLayout(c);
        well.setBackground(Ui.rounded(c, Ui.surfaceAlt(c), 0, 24f));
        noHide(well);
        well.setLayoutParams(new LinearLayout.LayoutParams(
            Ui.dp(c, 48), Ui.dp(c, 48)));
        row.addView(well);

        ImageView glyph = new ImageView(c);
        glyph.setImageResource(R.drawable.ic_tab_camera);
        glyph.setColorFilter(Ui.text2(c));
        noHide(glyph);
        glyph.setLayoutParams(new FrameLayout.LayoutParams(
            Ui.dp(c, 24), Ui.dp(c, 24), Gravity.CENTER));
        well.addView(glyph);

        LinearLayout middle = new LinearLayout(c);
        middle.setOrientation(LinearLayout.VERTICAL);
        noHide(middle);
        LinearLayout.LayoutParams middleLp = new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        middleLp.leftMargin = Ui.dp(c, DesignTokens.SPACE_M_DP);
        middle.setLayoutParams(middleLp);
        row.addView(middle);

        TextView name = new TextView(c);
        noHide(name);
        name.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (saved) {
            name.setText(cameraNameOrNull);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
            name.setTextColor(Ui.text(c));
            name.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        } else {
            name.setText(noCameraText);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
            name.setTextColor(Ui.text2(c));
            name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        middle.addView(name);

        if (saved) {
            LinearLayout statusRow = new LinearLayout(c);
            statusRow.setOrientation(LinearLayout.HORIZONTAL);
            statusRow.setGravity(Gravity.CENTER_VERTICAL);
            noHide(statusRow);
            LinearLayout.LayoutParams statusRowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            statusRowLp.topMargin = Ui.dp(c, DesignTokens.SPACE_XS_DP);
            statusRow.setLayoutParams(statusRowLp);
            middle.addView(statusRow);

            TextView dot = new TextView(c);
            dot.setText("●");
            dot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
            dot.setTextColor(Ui.text3(c));
            noHide(dot);
            dot.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            statusRow.addView(dot);

            TextView status = new TextView(c);
            status.setText(statusText);
            status.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            status.setTextColor(Ui.text3(c));
            noHide(status);
            LinearLayout.LayoutParams statusLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            statusLp.leftMargin = Ui.dp(c, 6);
            status.setLayoutParams(statusLp);
            statusRow.addView(status);
        }

        TextView trailing = new TextView(c);
        noHide(trailing);
        LinearLayout.LayoutParams trailingLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trailingLp.leftMargin = Ui.dp(c, DesignTokens.SPACE_S_DP);
        trailing.setLayoutParams(trailingLp);
        if (saved) {
            trailing.setText("›");
            trailing.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24f);
            trailing.setTextColor(Ui.text3(c));
        } else {
            trailing.setText(c.getString(R.string.home_connect_cta));
            trailing.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
            trailing.setTextColor(Ui.textButtonColor(c));
            trailing.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        row.addView(trailing);

        return card;
    }

    private static void noHide(View v) {
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }
}
