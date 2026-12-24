// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.Surface;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.util.Locale;

/** Equirectangular viewer: demo bitmap, SAF image, or SAF/ACTION_VIEW video. */
public final class ViewerActivity extends Activity implements SphereRenderer.Listener {
    public static final String EXTRA_DEMO = "app.panolite.extra.DEMO";

    private SphereView sphereView;
    private SphereRenderer renderer;
    private MediaPlayer player;
    private Button playPauseBtn;
    private TextView hintChip;
    private TextView errorView;
    private final Runnable hideHint = () -> {
        if (hintChip != null) hintChip.setVisibility(View.GONE);
    };
    private boolean isDemo;
    private boolean userTouched = false;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable autoRotate = new Runnable() {
        @Override public void run() {
            if (isDemo && !userTouched && sphereView != null && renderer != null) {
                renderer.yaw = Matrix.wrapPi(renderer.yaw + (float) Math.toRadians(10.0) * 0.05f);
                sphereView.requestRender();
                handler.postDelayed(this, 50);
            }
        }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        isDemo = getIntent().getBooleanExtra(EXTRA_DEMO, false);
        Uri uri = getIntent().getData();
        Settings s = new PrefsStore(this).snapshot();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.windowBg(this));

        // Panorama fills the screen; banner + hint float over it as chips.
        FrameLayout frame = new FrameLayout(this);
        frame.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(frame);

        // Raw dual-fisheye containers (X5 .insv/.insp) are not equirectangular:
        // detect by sniffed display name / uri path and label honestly.
        boolean rawDualFisheye = false;
        if (!isDemo && uri != null) {
            String p = String.valueOf(uri).toLowerCase(Locale.ROOT);
            rawDualFisheye = p.contains(".insv") || p.contains(".insp");
        }

        // Persistent error bar (replaces vanishing Toasts), hidden until needed.
        errorView = Ui.banner(this, "", true);
        errorView.setVisibility(View.GONE);
        errorView.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE);
        root.addView(errorView);

        boolean isVideo = false;
        if (!isDemo && uri != null) {
            String type = getContentResolver().getType(uri);
            if (type != null && type.startsWith("video/")) isVideo = true;
            if (type == null) {
                String path = String.valueOf(uri).toLowerCase(Locale.ROOT);
                isVideo = path.endsWith(".mp4") || path.endsWith(".mov") || path.endsWith(".webm") || path.endsWith(".mkv") || path.endsWith(".insv");
            }
        }

        if (isDemo) {
            Bitmap bmp = SamplePano.generate();
            renderer = new SphereRenderer(this, SphereRenderer.Mode.BITMAP, bmp);
            renderer.fovYDeg = s.clampedFov();
        } else if (isVideo) {
            renderer = new SphereRenderer(this, SphereRenderer.Mode.OES, null);
            renderer.fovYDeg = s.clampedFov();
        } else {
            Bitmap bmp = decodeSampled(uri);
            if (bmp == null) {
                // Never silently substitute: say so persistently, show example only as fallback.
                showError(uri == null ? R.string.viewer_error_none : R.string.viewer_error_file_example);
                bmp = SamplePano.generate();
                if (uri != null) isDemo = false; // still show something honest: fall through as bitmap
            }
            renderer = new SphereRenderer(this, SphereRenderer.Mode.BITMAP, bmp);
            renderer.fovYDeg = s.clampedFov();
        }
        if (isDemo) {
            renderer.yaw = 0f;
        }

        sphereView = new SphereView(this, renderer);
        sphereView.setLayoutParams(new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        sphereView.setOnTouchListener((v, e) -> {
            userTouched = true;
            handler.removeCallbacks(hideHint);
            if (hintChip != null) hintChip.setVisibility(View.GONE);
            return false;
        });
        frame.addView(sphereView);

        // Overlay chips (added after the GL surface so they draw on top)
        if (isDemo || rawDualFisheye) {
            TextView chip = Ui.banner(this, getString(isDemo
                ? R.string.demo_banner : R.string.viewer_raw_needs_stitch), !isDemo);
            FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.gravity = Gravity.TOP | Gravity.START;
            int m = Ui.dp(this, 12);
            cp.setMargins(m, m, m, m);
            chip.setLayoutParams(cp);
            frame.addView(chip);
        }
        hintChip = Ui.chip(this, getString(isDemo
            ? R.string.viewer_demo_moving : R.string.viewer_drag_hint));
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        int hm = Ui.dp(this, 16);
        hp.setMargins(hm, hm, hm, hm + Ui.dp(this, 8));
        hintChip.setLayoutParams(hp);
        frame.addView(hintChip);
        handler.postDelayed(hideHint, 3500);

        // Controls row: Play/Pause + Back-to-start side by side
        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        int cm = Ui.dp(this, 8);
        controls.setPadding(cm, 0, cm, 0);
        if (isVideo) {
            playPauseBtn = Ui.primaryButton(this, getString(R.string.viewer_pause), v -> togglePlay());
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            pp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            playPauseBtn.setLayoutParams(pp);
            controls.addView(playPauseBtn);
        }
        Button reset = Ui.secondaryButton(this, getString(R.string.viewer_reset), v -> {
            sphereView.resetView();
            userTouched = false;
            handler.removeCallbacks(autoRotate);
            if (isDemo) handler.post(autoRotate);
        });
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        rp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        reset.setLayoutParams(rp);
        controls.addView(reset);
        root.addView(controls);

        root.addView(Ui.textButton(this, getString(R.string.common_back), v -> finish()));

        Ui.edgeToEdge(this, root);
        setContentView(root);
        // autoRotate is started in onResume only (posting here too would double it)
    }

    /** Persistent error bar (assertive live region) — never a vanishing Toast alone. */
    private void showError(int resId) {
        if (errorView == null) return;
        runOnUiThread(() -> {
            errorView.setText(resId);
            errorView.setVisibility(View.VISIBLE);
        });
    }

    private Bitmap decodeSampled(Uri uri) {
        if (uri == null) return null;
        try {
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) return null;
                BitmapFactory.decodeStream(in, null, bounds);
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;
            int sample = 1;
            int maxDim = Math.max(bounds.outWidth, bounds.outHeight);
            while (maxDim / sample > 4096) sample *= 2;
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inSampleSize = sample;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) return null;
                return BitmapFactory.decodeStream(in, null, opts);
            }
        } catch (Exception e) {
            return null;
        }
    }

    @Override public void onVideoSurfaceReady(Surface surface) {
        Uri uri = getIntent().getData();
        if (uri == null) return;
        runOnUiThread(() -> {
            try {
                player = new MediaPlayer();
                player.setSurface(surface);
                // MediaPlayer with content URI: use file descriptor path via data source Uri overload.
                player.setDataSource(ViewerActivity.this, uri);
                player.setLooping(true);
                player.setOnPreparedListener(mp -> {
                    mp.start();
                    if (playPauseBtn != null) playPauseBtn.setText(R.string.viewer_pause);
                });
                player.setOnErrorListener((mp, what, extra) -> {
                    showError(R.string.viewer_error_codec);
                    return true;
                });
                player.prepareAsync();
            } catch (Exception e) {
                showError(R.string.viewer_error_generic);
            }
        });
    }

    @Override public void onFrameAvailable() {
        if (sphereView != null) sphereView.requestRender();
    }

    private void togglePlay() {
        if (player == null) return;
        if (player.isPlaying()) {
            player.pause();
            playPauseBtn.setText(R.string.viewer_play);
        } else {
            player.start();
            playPauseBtn.setText(R.string.viewer_pause);
        }
    }

    @Override protected void onPause() {
        super.onPause();
        handler.removeCallbacks(autoRotate);
        if (sphereView != null) sphereView.onPause();
        if (player != null && player.isPlaying()) {
            player.pause();
            if (playPauseBtn != null) playPauseBtn.setText(R.string.viewer_play);
        }
    }

    @Override protected void onResume() {
        super.onResume();
        if (sphereView != null) sphereView.onResume();
        handler.removeCallbacks(autoRotate);
        if (isDemo && !userTouched) handler.post(autoRotate);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(hideHint);
        handler.removeCallbacks(autoRotate);
        if (player != null) { try { player.release(); } catch (Exception ignored) {} player = null; }
        super.onDestroy();
    }
}
