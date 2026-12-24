// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.FrameLayout;

/**
 * Large circular shutter button: white ring with a state-dependent inner
 * disc (photo), red disc (video idle) or red rounded square (recording,
 * pulsing while capture runs). Host centres this view in its own layout;
 * the touch target is exactly {@link DesignTokens#SHUTTER_TOUCH_DP} square.
 */
public final class ShutterView extends FrameLayout {

    private static final int RING_FILL = 0xFF111111;
    private static final int RING_STROKE_ENABLED = 0xFFFFFFFF;
    private static final int RING_STROKE_DP = 3;
    private static final int INNER_FILL_PHOTO = 0xFFFFFFFF;
    private static final float STOP_RADIUS_DP = 10f;
    private static final float DISABLED_ALPHA = 0.45f;
    private static final float PRESS_SCALE = 0.94f;
    private static final float PULSE_MIN_SCALE = 0.85f;
    private static final long PULSE_DURATION_MS = 550L;

    private final View ring;
    private final View inner;
    private ObjectAnimator pulseX;
    private ObjectAnimator pulseY;

    public ShutterView(Context c, View.OnClickListener l) {
        super(c);

        int touchPx = Ui.dp(c, DesignTokens.SHUTTER_TOUCH_DP);
        setLayoutParams(new ViewGroup.LayoutParams(touchPx, touchPx));
        setMinimumWidth(touchPx);
        setMinimumHeight(touchPx);

        setClickable(true);
        setFocusable(true);
        setFocusableInTouchMode(true);
        if (l != null) setOnClickListener(l);

        // Announce as a button; the ring/inner discs are decoration only.
        setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName(Button.class.getName());
            }
        });

        ring = new View(c);
        int ringPx = Ui.dp(c, DesignTokens.SHUTTER_RING_DP);
        ring.setLayoutParams(new FrameLayout.LayoutParams(ringPx, ringPx, Gravity.CENTER));
        ring.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(ring);

        inner = new View(c);
        int innerPx = Ui.dp(c, DesignTokens.SHUTTER_INNER_DP);
        inner.setLayoutParams(new FrameLayout.LayoutParams(innerPx, innerPx, Gravity.CENTER));
        inner.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(inner);

        // Oval white mask clips the ripple to the shutter circle (minSdk 29).
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(0xFFFFFFFF);
        setForeground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, mask));

        // Press feedback on the root; returning false lets the click fire.
        setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (isEnabled() && action == MotionEvent.ACTION_DOWN) {
                v.setScaleX(PRESS_SCALE);
                v.setScaleY(PRESS_SCALE);
            } else if (action == MotionEvent.ACTION_UP
                    || action == MotionEvent.ACTION_CANCEL
                    || action == MotionEvent.ACTION_OUTSIDE) {
                v.setScaleX(1f);
                v.setScaleY(1f);
            }
            return false;
        });

        setPhase(CameraModeState.Phase.PHOTO_IDLE, true);
    }

    public void setPhase(CameraModeState.Phase p, boolean enabled) {
        CameraModeState.Phase phase = p == null ? CameraModeState.Phase.PHOTO_IDLE : p;
        Context c = getContext();

        setEnabled(enabled);
        if (!enabled) {
            setScaleX(1f);
            setScaleY(1f);
        }

        int stroke = enabled ? RING_STROKE_ENABLED : DesignTokens.DISABLED_TEXT;
        ring.setBackground(Ui.oval(c, RING_FILL, stroke, RING_STROKE_DP));
        float alpha = enabled ? 1f : DISABLED_ALPHA;
        ring.setAlpha(alpha);
        inner.setAlpha(alpha);

        int innerPx;
        switch (phase) {
            case RECORDING:
                innerPx = Ui.dp(c, DesignTokens.SHUTTER_STOP_DP);
                inner.setBackground(Ui.rounded(c, DesignTokens.RECORD, 0, STOP_RADIUS_DP));
                setContentDescription(c.getString(R.string.camera_stop_capture));
                break;
            case VIDEO_IDLE:
                innerPx = Ui.dp(c, DesignTokens.SHUTTER_INNER_DP);
                inner.setBackground(Ui.oval(c, DesignTokens.RECORD, 0, 0));
                setContentDescription(c.getString(R.string.camera_start_capture));
                break;
            default: // PHOTO_IDLE
                innerPx = Ui.dp(c, DesignTokens.SHUTTER_INNER_DP);
                inner.setBackground(Ui.oval(c, INNER_FILL_PHOTO, 0, 0));
                setContentDescription(c.getString(R.string.camera_take_picture));
                break;
        }
        inner.setLayoutParams(new FrameLayout.LayoutParams(innerPx, innerPx, Gravity.CENTER));

        if (phase == CameraModeState.Phase.RECORDING && enabled) {
            startPulse();
        } else {
            stopPulse();
        }
    }

    private void startPulse() {
        if (!animationsEnabled()) {
            stopPulse();
            return;
        }
        if (pulseX != null && pulseX.isRunning()) return;
        if (pulseX == null) {
            pulseX = ObjectAnimator.ofFloat(inner, View.SCALE_X, 1f, PULSE_MIN_SCALE);
            pulseX.setDuration(PULSE_DURATION_MS);
            pulseX.setRepeatCount(ValueAnimator.INFINITE);
            pulseX.setRepeatMode(ValueAnimator.REVERSE);
            pulseY = ObjectAnimator.ofFloat(inner, View.SCALE_Y, 1f, PULSE_MIN_SCALE);
            pulseY.setDuration(PULSE_DURATION_MS);
            pulseY.setRepeatCount(ValueAnimator.INFINITE);
            pulseY.setRepeatMode(ValueAnimator.REVERSE);
        }
        pulseX.start();
        pulseY.start();
    }

    private void stopPulse() {
        if (pulseX != null) pulseX.cancel();
        if (pulseY != null) pulseY.cancel();
        inner.setScaleX(1f);
        inner.setScaleY(1f);
    }

    private boolean animationsEnabled() {
        try {
            float scale = Settings.Global.getFloat(getContext().getContentResolver(),
                Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
            return scale != 0f;
        } catch (RuntimeException e) {
            return true;
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        stopPulse();
        setScaleX(1f);
        setScaleY(1f);
        super.onDetachedFromWindow();
    }
}
