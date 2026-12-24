// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.content.Context;
import android.graphics.Color;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Settings list rows and grouped card containers. */
public final class SettingsRows {
    private SettingsRows() {}

    public static LinearLayout row(Context c, String glyph, String label, String value,
                                   boolean chevron, boolean destructive, View.OnClickListener l) {
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.HORIZONTAL);
        root.setMinimumHeight(Ui.dp(c, DesignTokens.SETTINGS_ROW_MIN_HEIGHT_DP));
        int padH = Ui.dp(c, 16);
        int padV = Ui.dp(c, 10);
        root.setPadding(padH, padV, padH, padV);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        root.setBackground(Ui.ripple(c, Ui.rounded(c, Color.TRANSPARENT, 0, 16f),
            0x14000000, 16f));
        if (l != null) {
            root.setClickable(true);
            root.setFocusable(true);
            root.setOnClickListener(l);
        }

        // Announced as a single button; the root is important and the leaf
        // descendants below are not (NO_HIDE_DESCENDANTS on a leaf hides only it).
        root.setContentDescription((label == null ? "" : label)
            + (value != null ? ", " + value : ""));
        root.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        root.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                if (l != null) {
                    info.setClassName(Button.class.getName());
                }
            }
        });

        TextView glyphView = new TextView(c);
        glyphView.setText(glyph);
        glyphView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
        glyphView.setTextColor(destructive ? Ui.errorText(c) : Ui.text2(c));
        glyphView.setGravity(Gravity.CENTER);
        glyphView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        glyphView.setLayoutParams(new LinearLayout.LayoutParams(
            Ui.dp(c, 32), ViewGroup.LayoutParams.WRAP_CONTENT));
        if (glyph == null) glyphView.setVisibility(View.GONE);
        root.addView(glyphView);

        TextView labelView = new TextView(c);
        labelView.setText(label);
        labelView.setTextSize(TypedValue.COMPLEX_UNIT_SP, DesignTokens.LIST_ROW_SP);
        labelView.setTextColor(destructive ? Ui.errorText(c) : Ui.text(c));
        labelView.setSingleLine(true);
        labelView.setEllipsize(TextUtils.TruncateAt.END);
        labelView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        labelView.setLayoutParams(new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(labelView);

        if (value != null) {
            TextView valueView = new TextView(c);
            valueView.setText(value);
            valueView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            valueView.setTextColor(Ui.text3(c));
            valueView.setSingleLine(true);
            valueView.setEllipsize(TextUtils.TruncateAt.END);
            valueView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            valueView.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            root.addView(valueView);
        }

        if (chevron) {
            TextView chevronView = new TextView(c);
            chevronView.setText("\u203A");
            chevronView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f);
            chevronView.setTextColor(Ui.text3(c));
            chevronView.setGravity(Gravity.CENTER);
            chevronView.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            chevronView.setLayoutParams(new LinearLayout.LayoutParams(
                Ui.dp(c, 20), ViewGroup.LayoutParams.WRAP_CONTENT));
            root.addView(chevronView);
        }

        return root;
    }

    public static LinearLayout group(Context c, View... rows) {
        LinearLayout g = new LinearLayout(c);
        g.setOrientation(LinearLayout.VERTICAL);
        g.setBackground(Ui.rounded(c, Ui.surface(c), Ui.stroke(c), DesignTokens.RADIUS_CARD_DP));
        g.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(c, 16);
        g.setLayoutParams(lp);

        if (rows != null) {
            boolean first = true;
            for (View row : rows) {
                if (row == null) continue;
                if (!first) {
                    View divider = new View(c);
                    divider.setBackgroundColor(Ui.stroke(c));
                    LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 1));
                    dlp.setMargins(Ui.dp(c, 52), 0, Ui.dp(c, 16), 0);
                    divider.setLayoutParams(dlp);
                    g.addView(divider);
                }
                first = false;
                g.addView(row);
            }
        }
        return g;
    }
}
