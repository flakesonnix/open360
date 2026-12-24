// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.RadioButton;
import android.widget.RadioGroup;

/**
 * Horizontal Photo/Video selector. RadioButtons are direct children of this
 * RadioGroup (required for grouping); a host that needs scrolling should wrap
 * this view in a HorizontalScrollView rather than inserting one inside.
 */
public final class ModeSelectorView extends RadioGroup {

    public interface Listener {
        void onModeSelected(CameraModeState.Mode m);
    }

    private final Listener listener;
    private final RadioButton photoButton;
    private final RadioButton videoButton;
    private boolean suppressListener;

    public ModeSelectorView(Context c, Listener l) {
        super(c);
        this.listener = l;
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER);
        setContentDescription(c.getString(R.string.camera_mode_label));

        photoButton = makeButton(c, R.string.camera_mode_photo);
        videoButton = makeButton(c, R.string.camera_mode_video);
        addView(photoButton);
        addView(videoButton);

        // Default PHOTO preselected without firing: check before attaching the listener.
        check(photoButton.getId());
        refreshStyles();
        setOnCheckedChangeListener((group, checkedId) -> {
            refreshStyles();
            if (!suppressListener && checkedId != -1 && listener != null) {
                listener.onModeSelected(selectedMode());
            }
        });
    }

    public CameraModeState.Mode selectedMode() {
        return getCheckedRadioButtonId() == videoButton.getId()
            ? CameraModeState.Mode.VIDEO : CameraModeState.Mode.PHOTO;
    }

    public void setModeSelected(CameraModeState.Mode m, boolean fire) {
        CameraModeState.Mode target = m == null ? CameraModeState.Mode.PHOTO : m;
        int targetId = target == CameraModeState.Mode.VIDEO
            ? videoButton.getId() : photoButton.getId();
        if (getCheckedRadioButtonId() == targetId) {
            refreshStyles();
            return;
        }
        // Checked id differs here, so check() fires the listener exactly once
        // when fire is set. (selectedMode() would mask a change from -1/other.)
        boolean previousSuppress = suppressListener;
        suppressListener = !fire;
        try {
            check(targetId);
        } finally {
            suppressListener = previousSuppress;
        }
        refreshStyles();
    }

    public void setSelectorEnabled(boolean e) {
        super.setEnabled(e);
        photoButton.setEnabled(e);
        videoButton.setEnabled(e);
    }

    private static RadioButton makeButton(Context c, int textRes) {
        RadioButton b = new RadioButton(c);
        b.setId(View.generateViewId());
        b.setText(textRes);
        b.setButtonDrawable(new ColorDrawable(Color.TRANSPARENT));
        b.setMinHeight(Ui.dp(c, 56));
        int padH = Ui.dp(c, 20);
        int padV = Ui.dp(c, 12);
        b.setPadding(padH, padV, padH, padV);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        b.setGravity(Gravity.CENTER);
        return b;
    }

    private void refreshStyles() {
        boolean videoSelected = selectedMode() == CameraModeState.Mode.VIDEO;
        styleButton(photoButton, !videoSelected);
        styleButton(videoButton, videoSelected);
    }

    private void styleButton(RadioButton b, boolean selected) {
        Context c = getContext();
        int enabledColor = selected ? Ui.textButtonColor(c) : Ui.text2(c);
        // Plain setTextColor(int) drops the disabled state; mirror Ui.textColors.
        b.setTextColor(new ColorStateList(
            new int[][]{{-android.R.attr.state_enabled}, {}},
            new int[]{Ui.disabledText(c), enabledColor}));
        if (selected) {
            b.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            b.setBackground(Ui.rounded(c, Ui.surfaceAlt(c), 0, 14f));
        } else {
            b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            b.setBackgroundColor(Color.TRANSPARENT);
        }
    }
}
