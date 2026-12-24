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
import android.view.Surface;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.InputStream;
import java.util.Locale;

/** Equirectangular viewer: demo bitmap, SAF image, or SAF/ACTION_VIEW video. */
public final class ViewerActivity extends Activity implements SphereRenderer.Listener {
    public static final String EXTRA_DEMO = "app.panolite.extra.DEMO";

    private SphereView sphereView;
    private SphereRenderer renderer;
    private MediaPlayer player;
    private Button playPauseBtn;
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

        if (isDemo) root.addView(Ui.banner(this, getString(R.string.demo_banner)));

        // Raw dual-fisheye containers (X5 .insv/.insp) are not equirectangular:
        // detect by sniffed display name / uri path and label honestly.
        boolean rawDualFisheye = false;
        if (!isDemo && uri != null) {
            String p = String.valueOf(uri).toLowerCase(Locale.ROOT);
            rawDualFisheye = p.contains(".insv") || p.contains(".insp");
        }
        if (rawDualFisheye) root.addView(Ui.banner(this, getString(R.string.viewer_raw_needs_stitch)));

        TextView hint = Ui.body(this, getString(R.string.viewer_drag_hint));
        hint.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        root.addView(hint);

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
                Toast.makeText(this, R.string.viewer_error_file, Toast.LENGTH_LONG).show();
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
        sphereView.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        sphereView.setOnTouchListener((v, e) -> { userTouched = true; return false; });
        root.addView(sphereView);

        if (isVideo) {
            playPauseBtn = Ui.button(this, getString(R.string.viewer_pause), v -> togglePlay());
            root.addView(playPauseBtn);
        }
        Button reset = Ui.button(this, getString(R.string.viewer_reset), v -> {
            sphereView.resetView();
            userTouched = false;
            handler.removeCallbacks(autoRotate);
            if (isDemo) handler.post(autoRotate);
        });
        root.addView(reset);

        setContentView(root);
        // autoRotate is started in onResume only (posting here too would double it)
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
                    Toast.makeText(ViewerActivity.this, R.string.viewer_error_codec, Toast.LENGTH_LONG).show();
                    return true;
                });
                player.prepareAsync();
            } catch (Exception e) {
                Toast.makeText(ViewerActivity.this, R.string.viewer_error_generic, Toast.LENGTH_LONG).show();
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
        if (player != null && player.isPlaying()) player.pause();
    }

    @Override protected void onResume() {
        super.onResume();
        if (sphereView != null) sphereView.onResume();
        handler.removeCallbacks(autoRotate);
        if (isDemo && !userTouched) handler.post(autoRotate);
    }

    @Override protected void onDestroy() {
        handler.removeCallbacks(autoRotate);
        if (player != null) { try { player.release(); } catch (Exception ignored) {} player = null; }
        super.onDestroy();
    }
}
