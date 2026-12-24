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
        return create(c, cameraNameOrNull, l, null, null);
    }

    public static LinearLayout create(Context c, String name,
                                      View.OnClickListener cardClick,
                                      View.OnClickListener albumClick,
                                      View.OnClickListener demoClick) {
        boolean saved = name != null && !name.trim().isEmpty();
        String eyebrowText = c.getString(R.string.home_my_camera);
        String statusText = saved
            ? c.getString(R.string.home_status_saved_unchecked) : null;
        String noCameraText = saved ? null : c.getString(R.string.home_no_camera);

        LinearLayout card = Ui.card(c);
        card.setBackground(Ui.ripple(c,
            Ui.rounded(c, Ui.surface(c), Ui.stroke(c), DesignTokens.RADIUS_CARD_DP),
            0x14000000, DesignTokens.RADIUS_CARD_DP));
        if (cardClick != null) {
            card.setClickable(true);
            card.setFocusable(true);
            card.setOnClickListener(cardClick);
        }
        card.setContentDescription(saved
            ? eyebrowText + ", " + name + ", " + statusText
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

        TextView nameView = new TextView(c);
        noHide(nameView);
        nameView.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        if (saved) {
            nameView.setText(name);
            nameView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
            nameView.setTextColor(Ui.text(c));
            nameView.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        } else {
            nameView.setText(noCameraText);
            nameView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
            nameView.setTextColor(Ui.text2(c));
            nameView.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }
        middle.addView(nameView);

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

        if (albumClick != null || demoClick != null) {
            View divider = new View(c);
            divider.setBackgroundColor(Ui.stroke(c));
            LinearLayout.LayoutParams dividerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 1));
            dividerLp.setMargins(0, Ui.dp(c, 12), 0, Ui.dp(c, 12));
            divider.setLayoutParams(dividerLp);
            card.addView(divider);

            LinearLayout actionRow = new LinearLayout(c);
            actionRow.setOrientation(LinearLayout.HORIZONTAL);
            actionRow.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            card.addView(actionRow);

            if (albumClick != null) {
                actionRow.addView(actionCell(c, "🖼", 22f, false,
                    R.string.tab_gallery, albumClick));
            }
            if (demoClick != null) {
                actionRow.addView(actionCell(c, "▶", 20f, true,
                    R.string.home_demo_cell, demoClick));
            }
        }

        return card;
    }

    private static LinearLayout actionCell(Context c, String glyphText, float glyphSp,
                                           boolean tintGlyph, int labelRes,
                                           View.OnClickListener listener) {
        String label = c.getString(labelRes);

        LinearLayout cell = new LinearLayout(c);
        cell.setOrientation(LinearLayout.VERTICAL);
        cell.setGravity(Gravity.CENTER);
        cell.setPadding(0, Ui.dp(c, 10), 0, Ui.dp(c, 10));
        cell.setClickable(true);
        cell.setFocusable(true);
        cell.setOnClickListener(listener);
        cell.setContentDescription(label);
        cell.setLayoutParams(new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView glyph = new TextView(c);
        glyph.setText(glyphText);
        glyph.setTextSize(TypedValue.COMPLEX_UNIT_SP, glyphSp);
        if (tintGlyph) {
            glyph.setTextColor(Ui.textButtonColor(c));
        }
        noHide(glyph);
        glyph.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        cell.addView(glyph);

        TextView labelView = new TextView(c);
        labelView.setText(label);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        labelView.setTextColor(Ui.text2(c));
        noHide(labelView);
        labelView.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        cell.addView(labelView);

        return cell;
    }

    private static void noHide(View v) {
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }
}
