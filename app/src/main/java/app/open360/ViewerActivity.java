// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Insets;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Equirectangular viewer: demo bitmap, SAF image, or SAF/ACTION_VIEW video. */
public final class ViewerActivity extends Activity implements SphereRenderer.Listener {
    public static final String EXTRA_DEMO = "app.open360.extra.DEMO";

    private SphereView sphereView;
    private SphereRenderer renderer;
    private MediaPlayer player;
    private boolean playerPrepared;
    private boolean resumed;
    private Button playPauseBtn;
    private TextView fovChip;
    private TextView hintChip;
    private TextView errorView;
    private SeekTimelineView seekTimeline;
    private boolean isVideo;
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

    // Chrome (controls/back/demo chip/FOV chip) auto-hide; suppressed while video is paused.
    private boolean chromeVisible = true;
    private final List<View> chromeViews = new ArrayList<>();
    private final Runnable hideChrome = new Runnable() {
        @Override public void run() {
            boolean pausedVideo = false;
            try {
                pausedVideo = isVideo && player != null && !player.isPlaying();
            } catch (Exception ignored) {}
            if (pausedVideo) {
                handler.postDelayed(this, 3000);
                return;
            }
            chromeVisible = false;
            applyChromeVisibility();
        }
    };
    private final Runnable seekPoll = new Runnable() {
        @Override public void run() {
            if (!isVideo || player == null || seekTimeline == null) return;
            if (!seekTimeline.isScrubbing()) {
                try {
                    seekTimeline.setPositionMs(player.getCurrentPosition());
                } catch (Exception ignored) {}
            }
            handler.postDelayed(this, 250);
        }
    };

    // Tap-vs-drag detection on the sphere (set on ACTION_DOWN, judged on MOVE/UP).
    private float downX;
    private float downY;
    private long downTimeMs;
    private boolean multiTouchDown;

    // Max-seen system-bar insets (bars hide in immersive mode -> insets drop to 0;
    // keeping the max stops the frame padding from collapsing and shifting chips).
    private int insetLeftPx;
    private int insetTopPx;
    private int insetRightPx;
    private int insetBottomPx;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        isDemo = getIntent().getBooleanExtra(EXTRA_DEMO, false);
        Uri uri = getIntent().getData();
        Settings s = new PrefsStore(this).snapshot();

        // Single FrameLayout root: sphere MATCH_PARENT, all overlays float above it.
        // NOTE: configChanges (rotation etc.) is intentionally NOT handled here -
        // the manifest is owned separately; the activity still recreates on rotation.
        FrameLayout root = new FrameLayout(this);
        root.setLayoutParams(new ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.setBackgroundColor(Ui.windowBg(this));

        // Raw dual-fisheye containers (X5 .insv/.insp) are not equirectangular:
        // detect by sniffed display name / uri path and label honestly.
        boolean rawDualFisheye = false;
        if (!isDemo && uri != null) {
            String p = String.valueOf(uri).toLowerCase(Locale.ROOT);
            rawDualFisheye = p.contains(".insv") || p.contains(".insp");
        }

        // Persistent error bar (replaces vanishing Toasts), hidden until needed.
        // Created now (showError may fire during decode below) but added to the
        // frame after the GL surface, like every other overlay.
        errorView = Ui.banner(this, "", true);
        errorView.setVisibility(View.GONE);
        errorView.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE);

        isVideo = false;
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
        final int touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        sphereView.setOnTouchListener((v, e) -> {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                downX = e.getX();
                downY = e.getY();
                downTimeMs = e.getEventTime();
                multiTouchDown = false;
            } else if (action == MotionEvent.ACTION_POINTER_DOWN) {
                multiTouchDown = true;
            } else if (action == MotionEvent.ACTION_MOVE) {
                float dx = e.getX() - downX;
                float dy = e.getY() - downY;
                if (dx * dx + dy * dy > (float) touchSlop * touchSlop) {
                    // Real drag (past slop): stop demo auto-rotate + dismiss hint.
                    userTouched = true;
                    handler.removeCallbacks(hideHint);
                    if (hintChip != null) hintChip.setVisibility(View.GONE);
                }
            } else if (action == MotionEvent.ACTION_UP) {
                float dx = e.getX() - downX;
                float dy = e.getY() - downY;
                boolean isTap = !multiTouchDown
                    && dx * dx + dy * dy < (float) touchSlop * touchSlop
                    && e.getEventTime() - downTimeMs < 300
                    && e.getPointerCount() == 1;
                if (isTap) toggleChrome();
            }
            return false;
        });
        sphereView.setOnFovChangedListener(fov -> updateFovChip(fov));
        root.addView(sphereView);

        // Overlay chips (added after the GL surface so they draw on top)
        if (isDemo || rawDualFisheye) {
            TextView topChip = Ui.banner(this, getString(isDemo
                ? R.string.demo_banner : R.string.viewer_raw_needs_stitch), !isDemo);
            FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            cp.gravity = Gravity.TOP | Gravity.START;
            int m = Ui.dp(this, 12);
            cp.setMargins(m, m, m, m);
            topChip.setLayoutParams(cp);
            root.addView(topChip);
            chromeViews.add(topChip);
        }

        if (!isDemo && uri != null) {
            TextView titleChip = Ui.chip(this,
                DownloadNames.sanitizeFileName(uri.getLastPathSegment()));
            titleChip.setSingleLine(true);
            titleChip.setEllipsize(TextUtils.TruncateAt.END);
            FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            int m = Ui.dp(this, 12);
            tp.setMargins(m, m, m, 0);
            titleChip.setLayoutParams(tp);
            root.addView(titleChip);
            chromeViews.add(titleChip);
        }

        if (!isDemo && !rawDualFisheye) {
            TextView badgeChip = Ui.chip(this, getString(R.string.viewer_badge_360));
            FrameLayout.LayoutParams bdp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            bdp.gravity = Gravity.TOP | Gravity.START;
            int m = Ui.dp(this, 12);
            bdp.setMargins(m, m, m, m);
            badgeChip.setLayoutParams(bdp);
            root.addView(badgeChip);
            chromeViews.add(badgeChip);
        }

        // Persistent error above the controls bar (below-center, never under the pill).
        {
            FrameLayout.LayoutParams ep = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ep.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
            int m = Ui.dp(this, 12);
            ep.setMargins(m, 0, m, Ui.dp(this, 150));
            errorView.setLayoutParams(ep);
            root.addView(errorView);
        }

        hintChip = Ui.chip(this, getString(isDemo
            ? R.string.viewer_demo_moving : R.string.viewer_drag_hint));
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        hp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        int hm = Ui.dp(this, 12);
        hp.setMargins(hm, 0, hm, Ui.dp(this, 150));
        hintChip.setLayoutParams(hp);
        root.addView(hintChip);
        handler.postDelayed(hideHint, 3500);

        // FOV chip: live zoom readout, tap resets the view.
        fovChip = Ui.chip(this, "85°");
        fovChip.setContentDescription(getString(R.string.viewer_fov_description));
        fovChip.setOnClickListener(v -> {
            showChrome();
            resetViewAndDemo();
        });
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        fp.gravity = Gravity.BOTTOM | Gravity.END;
        int fm = Ui.dp(this, 12);
        fp.setMargins(0, 0, fm, Ui.dp(this, 150));
        fovChip.setLayoutParams(fp);
        root.addView(fovChip);
        chromeViews.add(fovChip);
        updateFovChip(renderer.fovYDeg);

        // Back pill (top-end, part of the chrome group).
        TextView backPill = Ui.chip(this, getString(R.string.common_back));
        backPill.setOnClickListener(v -> {
            showChrome();
            finish();
        });
        FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.gravity = Gravity.TOP | Gravity.END;
        int bm = Ui.dp(this, 12);
        bp.setMargins(bm, bm, bm, bm);
        backPill.setLayoutParams(bp);
        root.addView(backPill);
        chromeViews.add(backPill);

        // Controls bar: dark pill with [seek timeline][play | reset] stacked.
        LinearLayout controlsBar = new LinearLayout(this);
        controlsBar.setOrientation(LinearLayout.VERTICAL);
        controlsBar.setBackground(Ui.rounded(this, 0xB3000000, 0, 24f));
        int pad = Ui.dp(this, 8);
        controlsBar.setPadding(pad, pad, pad, pad);
        if (isVideo) {
            seekTimeline = new SeekTimelineView(this, ms -> {
                if (player != null) {
                    try { player.seekTo(ms); } catch (Exception ignored) {}
                }
            });
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            sp.setMargins(0, 0, 0, Ui.dp(this, 4));
            seekTimeline.setLayoutParams(sp);
            controlsBar.addView(seekTimeline);
        }
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_HORIZONTAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        controlsBar.addView(row);
        if (isVideo) {
            playPauseBtn = Ui.primaryButton(this, getString(R.string.viewer_pause), v -> {
                showChrome();
                togglePlay();
            });
            playPauseBtn.setMinWidth(Ui.dp(this, 120));
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            playPauseBtn.setLayoutParams(pp);
            row.addView(playPauseBtn);
        }
        Button reset = Ui.secondaryButton(this, getString(R.string.viewer_reset), v -> {
            showChrome();
            resetViewAndDemo();
        });
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        reset.setLayoutParams(rp);
        row.addView(reset);

        FrameLayout.LayoutParams cbp = new FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cbp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        int cm = Ui.dp(this, 12);
        cbp.setMargins(cm, 0, cm, cm);
        controlsBar.setLayoutParams(cbp);
        root.addView(controlsBar);
        chromeViews.add(controlsBar);

        installMaxInsets(root);
        setContentView(root);
        Ui.hideSystemBars(this);
        showChrome();
        // autoRotate is started in onResume only (posting here too would double it)
    }

    /**
     * API 30+ only: pad the frame by system-bar insets, keeping the max ever seen
     * (immersive hiding drops insets to 0, which would otherwise collapse the padding
     * and shift every overlay). API 29 keeps zero padding.
     */
    private void installMaxInsets(FrameLayout root) {
        if (Build.VERSION.SDK_INT < 30) return;
        getWindow().setDecorFitsSystemWindows(false);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            Insets cut = insets.getInsets(WindowInsets.Type.systemBars());
            insetLeftPx = Math.max(insetLeftPx, cut.left);
            insetTopPx = Math.max(insetTopPx, cut.top);
            insetRightPx = Math.max(insetRightPx, cut.right);
            insetBottomPx = Math.max(insetBottomPx, cut.bottom);
            view.setPadding(insetLeftPx, insetTopPx, insetRightPx, insetBottomPx);
            return insets;
        });
        root.requestApplyInsets();
    }

    /** Reset yaw/pitch/FOV to start and restart demo auto-rotate (used by Reset + FOV chip). */
    private void resetViewAndDemo() {
        if (sphereView != null) sphereView.resetView();
        userTouched = false;
        handler.removeCallbacks(autoRotate);
        if (isDemo) handler.post(autoRotate);
    }

    private void updateFovChip(float fov) {
        if (fovChip != null) fovChip.setText(FovLabel.format(fov));
    }

    private void applyChromeVisibility() {
        int vis = chromeVisible ? View.VISIBLE : View.GONE;
        for (View v : chromeViews) {
            if (v != null) v.setVisibility(vis);
        }
    }

    /** Show chrome and (re)schedule its auto-hide; controls clicks route through here. */
    private void showChrome() {
        handler.removeCallbacks(hideChrome);
        if (!chromeVisible) {
            chromeVisible = true;
            applyChromeVisibility();
        }
        handler.postDelayed(hideChrome, 3000);
    }

    private void toggleChrome() {
        chromeVisible = !chromeVisible;
        applyChromeVisibility();
        if (chromeVisible) {
            handler.removeCallbacks(hideChrome);
            handler.postDelayed(hideChrome, 3000);
        } else {
            handler.removeCallbacks(hideChrome);
        }
    }

    private void startSeekPoll() {
        handler.removeCallbacks(seekPoll);
        handler.post(seekPoll);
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
                if (player != null) {
                    try { player.release(); } catch (Exception ignored) {}
                    player = null;
                    playerPrepared = false;
                    handler.removeCallbacks(seekPoll);
                }
                player = new MediaPlayer();
                player.setSurface(surface);
                // MediaPlayer with content URI: use file descriptor path via data source Uri overload.
                player.setDataSource(ViewerActivity.this, uri);
                player.setLooping(true);
                player.setOnPreparedListener(mp -> {
                    if (mp != player) return;
                    playerPrepared = true;
                    if (seekTimeline != null) {
                        seekTimeline.setDurationMs(mp.getDuration());
                        seekTimeline.setPositionMs(mp.getCurrentPosition());
                    }
                    if (!resumed) {
                        if (playPauseBtn != null) playPauseBtn.setText(R.string.viewer_play);
                        return;
                    }
                    mp.start();
                    if (playPauseBtn != null) playPauseBtn.setText(R.string.viewer_pause);
                    startSeekPoll();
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
        try {
            if (player.isPlaying()) {
                player.pause();
                if (playPauseBtn != null) playPauseBtn.setText(R.string.viewer_play);
            } else {
                player.start();
                if (playPauseBtn != null) playPauseBtn.setText(R.string.viewer_pause);
            }
        } catch (Exception ignored) {}
    }

    @Override protected void onPause() {
        super.onPause();
        resumed = false;
        handler.removeCallbacks(autoRotate);
        handler.removeCallbacks(seekPoll);
        handler.removeCallbacks(hideChrome);
        if (sphereView != null) sphereView.onPause();
        if (player != null) {
            try {
                if (player.isPlaying()) {
                    player.pause();
                    if (playPauseBtn != null) playPauseBtn.setText(R.string.viewer_play);
                }
            } catch (Exception ignored) {}
        }
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        Ui.hideSystemBars(this);
        if (sphereView != null) sphereView.onResume();
        handler.removeCallbacks(autoRotate);
        if (isDemo && !userTouched) handler.post(autoRotate);
        if (isVideo && player != null && playerPrepared) startSeekPoll();
        handler.removeCallbacks(hideChrome);
        if (chromeVisible) handler.postDelayed(hideChrome, 3000);
    }

    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) Ui.hideSystemBars(this);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(hideHint);
        handler.removeCallbacks(autoRotate);
        handler.removeCallbacks(hideChrome);
        handler.removeCallbacks(seekPoll);
        if (player != null) { try { player.release(); } catch (Exception ignored) {} player = null; }
        super.onDestroy();
    }
}
