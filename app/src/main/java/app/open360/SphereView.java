// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.content.Context;
import android.opengl.GLSurfaceView;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;

public final class SphereView extends GLSurfaceView {
    public interface Listener {
        void onFovChanged(float fovDeg);
    }

    private static final float MAX_PITCH = 1.45f; // ~83 deg, avoids pole flip feel
    private final SphereRenderer renderer;
    private float lastX, lastY;
    private final ScaleGestureDetector scaleDetector;
    private Listener listener;

    public SphereView(Context context, SphereRenderer renderer) {
        super(context);
        this.renderer = renderer;
        setEGLContextClientVersion(2);
        setRenderer(renderer);
        setRenderMode(RENDERMODE_WHEN_DIRTY);
        setFocusable(true);
        setContentDescription(context.getString(R.string.viewer_pano_description));
        scaleDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(ScaleGestureDetector d) {
                float span = d.getCurrentSpan();
                float prev = d.getPreviousSpan();
                if (prev <= 0) return true;
                float fov = renderer.fovYDeg * (prev / span);
                setFov(fov);
                return true;
            }
        });
    }

    public void setOnFovChangedListener(Listener l) {
        listener = l;
    }

    public void setFov(float deg) {
        float clamped = Math.max(30f, Math.min(110f, deg));
        if (Math.abs(clamped - renderer.fovYDeg) > 0.01f) {
            renderer.fovYDeg = clamped;
            renderer.markProjDirty();
            requestRender();
            if (listener != null) listener.onFovChanged(clamped);
        }
    }

    public void resetView() {
        renderer.yaw = 0f;
        renderer.pitch = 0f;
        setFov(85f);
        requestRender();
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    /** Keyboard/DPAD panning for users who cannot drag (arrows = 15°, +/- = zoom). */
    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        float step = (float) Math.toRadians(15.0);
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT:
                renderer.yaw = Matrix.wrapPi(renderer.yaw + step); break;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                renderer.yaw = Matrix.wrapPi(renderer.yaw - step); break;
            case KeyEvent.KEYCODE_DPAD_UP:
                renderer.pitch = Math.max(-MAX_PITCH, Math.min(MAX_PITCH, renderer.pitch + step)); break;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                renderer.pitch = Math.max(-MAX_PITCH, Math.min(MAX_PITCH, renderer.pitch - step)); break;
            case KeyEvent.KEYCODE_PLUS:
            case KeyEvent.KEYCODE_NUMPAD_ADD:
                setFov(renderer.fovYDeg * 0.85f);
                return true;
            case KeyEvent.KEYCODE_MINUS:
            case KeyEvent.KEYCODE_NUMPAD_SUBTRACT:
                setFov(renderer.fovYDeg * 1.18f);
                return true;
            default:
                return super.onKeyDown(keyCode, event);
        }
        requestRender();
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        boolean pinchHandled = scaleDetector.onTouchEvent(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                performClick();
                lastX = e.getX(); lastY = e.getY();
                return true;
            case MotionEvent.ACTION_MOVE: {
                if (pinchHandled || scaleDetector.isInProgress()) break;
                float dx = e.getX() - lastX;
                float dy = e.getY() - lastY;
                lastX = e.getX(); lastY = e.getY();
                float sens = (float) Math.toRadians(renderer.fovYDeg) / Math.max(1, getHeight());
                renderer.yaw = Matrix.wrapPi(renderer.yaw - dx * sens);
                float p = renderer.pitch - dy * sens;
                renderer.pitch = Math.max(-MAX_PITCH, Math.min(MAX_PITCH, p));
                requestRender();
                return true;
            }
            default:
                break;
        }
        return true;
    }
}
