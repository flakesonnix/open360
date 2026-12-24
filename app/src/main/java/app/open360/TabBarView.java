// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.os.Build;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Bottom tab bar: hairline + surface row of icon/label tabs. The wrapper
 * owns the bottom system-bar inset (row bottom padding = 8dp + inset), so
 * hosts must not call {@link Ui#edgeToEdge} on it.
 */
public final class TabBarView {
    private TabBarView() {}

    public interface Listener {
        void onTabSelected(Tab t);
    }

    public static LinearLayout create(Context c, Tab selected, Listener l) {
        Tab sel = selected == null ? Tab.HOME : selected;

        LinearLayout wrapper = new LinearLayout(c);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View hairline = new View(c);
        hairline.setBackgroundColor(Ui.stroke(c));
        hairline.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(c, 1)));
        wrapper.addView(hairline);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setBackgroundColor(Ui.surface(c));
        row.setMinimumHeight(Ui.dp(c, DesignTokens.TAB_BAR_MIN_HEIGHT_DP));
        int baseBottomPx = Ui.dp(c, 8);
        row.setPadding(0, 0, 0, baseBottomPx);
        row.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        for (Tab tab : Tab.values()) {
            row.addView(tabView(c, tab, tab == sel, l));
        }
        wrapper.addView(row);

        if (Build.VERSION.SDK_INT >= 30) {
            wrapper.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets cut = insets.getInsets(WindowInsets.Type.systemBars());
                row.setPadding(row.getPaddingLeft(), row.getPaddingTop(),
                    row.getPaddingRight(), baseBottomPx + cut.bottom);
                return insets;
            });
            wrapper.requestApplyInsets();
        }
        return wrapper;
    }

    private static LinearLayout tabView(Context c, Tab tab, boolean isSelected, Listener l) {
        int iconRes;
        int labelRes;
        switch (tab) {
            case CAMERA:
                iconRes = R.drawable.ic_tab_camera;
                labelRes = R.string.tab_camera;
                break;
            case GALLERY:
                iconRes = R.drawable.ic_tab_album;
                labelRes = R.string.tab_gallery;
                break;
            case MORE:
                iconRes = R.drawable.ic_tab_more;
                labelRes = R.string.home_more;
                break;
            case HOME:
            default:
                iconRes = R.drawable.ic_tab_home;
                labelRes = R.string.tab_home;
                break;
        }
        String label = c.getString(labelRes);
        int tint = isSelected ? Ui.textButtonColor(c) : Ui.text3(c);

        LinearLayout container = new LinearLayout(c);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setGravity(Gravity.CENTER);
        container.setClickable(true);
        container.setFocusable(true);
        container.setMinimumHeight(Ui.dp(c, 64));
        container.setPadding(0, Ui.dp(c, 8), 0, Ui.dp(c, 8));
        container.setBackground(Ui.ripple(c,
            Ui.rounded(c, Color.TRANSPARENT, 0, 16f), 0x14000000, 16f));
        container.setLayoutParams(new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        container.setTag(tab);
        container.setContentDescription(label);
        container.setSelected(isSelected);
        container.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
                info.setSelected(isSelected);
                if (isSelected && Build.VERSION.SDK_INT >= 30) {
                    info.setStateDescription(c.getString(R.string.tab_selected));
                }
            }
        });
        if (isSelected && Build.VERSION.SDK_INT >= 30) {
            container.setStateDescription(c.getString(R.string.tab_selected));
        }
        container.setOnClickListener(v -> {
            if (l != null) l.onTabSelected(tab);
        });

        ImageView icon = new ImageView(c);
        icon.setImageResource(iconRes);
        icon.setColorFilter(tint);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        int iconPx = Ui.dp(c, DesignTokens.TAB_ICON_DP);
        LinearLayout.LayoutParams iconLp = new LinearLayout.LayoutParams(iconPx, iconPx);
        iconLp.gravity = Gravity.CENTER_HORIZONTAL;
        icon.setLayoutParams(iconLp);
        container.addView(icon);

        TextView text = new TextView(c);
        text.setText(label);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, DesignTokens.TAB_LABEL_SP);
        text.setSingleLine(true);
        text.setEllipsize(TextUtils.TruncateAt.END);
        text.setGravity(Gravity.CENTER_HORIZONTAL);
        text.setTextColor(tint);
        text.setTypeface(isSelected
            ? Typeface.create("sans-serif-medium", Typeface.NORMAL)
            : Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        text.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        // MATCH_PARENT (not WRAP_CONTENT) bounds the label to its equal-weight
        // tab cell, so END ellipsize engages on narrow screens / large font scales.
        LinearLayout.LayoutParams textLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textLp.gravity = Gravity.CENTER_HORIZONTAL;
        text.setLayoutParams(textLp);
        container.addView(text);

        return container;
    }
}
