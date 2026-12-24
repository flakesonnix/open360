// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.content.Context;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** Vertical seek bar with current/duration time labels for the viewer. */
public final class SeekTimelineView extends LinearLayout {

    public interface Listener {
        void onSeekTo(int ms);
    }

    private final Listener listener;
    private final SeekBar seekBar;
    private final TextView currentLabel;
    private final TextView durationLabel;
    private boolean scrubbing;

    public SeekTimelineView(Context c, Listener l) {
        super(c);
        listener = l;
        setOrientation(LinearLayout.VERTICAL);
        int padV = Ui.dp(c, 2);
        setPadding(0, padV, 0, padV);

        seekBar = new SeekBar(c);
        seekBar.setContentDescription(c.getString(R.string.viewer_seek_description));
        seekBar.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                if (fromUser) {
                    currentLabel.setText(TimeFormat.format(progress));
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) {
                scrubbing = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar sb) {
                scrubbing = false;
                if (listener != null) listener.onSeekTo(sb.getProgress());
            }
        });
        addView(seekBar);

        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        currentLabel = timeLabel(c, Gravity.START);
        durationLabel = timeLabel(c, Gravity.END);
        row.addView(currentLabel);
        row.addView(durationLabel);
        addView(row);
    }

    private static TextView timeLabel(Context c, int gravity) {
        TextView t = new TextView(c);
        t.setText(TimeFormat.format(0));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        t.setTextColor(Ui.text3(c));
        t.setGravity(gravity);
        t.setLayoutParams(new LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return t;
    }

    public void setDurationMs(int ms) {
        if (ms <= 0) return;
        seekBar.setMax(ms);
        durationLabel.setText(TimeFormat.format(ms));
    }

    public void setPositionMs(int ms) {
        if (scrubbing) return;
        int clamped = Math.max(0, ms);
        int max = seekBar.getMax();
        if (max > 0) clamped = Math.min(clamped, max);
        seekBar.setProgress(clamped);
        currentLabel.setText(TimeFormat.format(clamped));
    }

    public boolean isScrubbing() {
        return scrubbing;
    }
}
