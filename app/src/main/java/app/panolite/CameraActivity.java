// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Camera remote over the documented OSC API (X5 primary target):
 * connect (info/state) -> capture mode -> take picture / start+stop
 * capture -> list files. All network work on one background thread,
 * strictly sequential; status polling happens inside OscClient.
 * Experimental: unverified on hardware until tested with a real X5.
 */
public final class CameraActivity extends Activity {
    private PrefsStore prefs;
    private EditText ipField;
    private TextView statusView;
    private Button connectBtn;
    private Button photoModeBtn;
    private Button videoModeBtn;
    private Button captureBtn;
    private Button videoCaptureBtn;
    private Button listBtn;
    private ArrayAdapter<OscClient.FileEntry> filesAdapter;
    private final List<OscClient.FileEntry> downloadable = new ArrayList<>();
    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private final AtomicReference<OscClient> client = new AtomicReference<>();
    private volatile boolean capturing = false;
    private volatile boolean busy = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new PrefsStore(this);
        Settings s = prefs.snapshot();

        LinearLayout root = Ui.screen(this);
        root.addView(Ui.title(this, getString(R.string.camera_title)));
        root.addView(Ui.body(this, getString(R.string.camera_intro)));

        root.addView(Ui.caption(this, getString(R.string.camera_address_label)));
        ipField = Ui.field(this, R.string.diag_ip_hint);
        ipField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        ipField.setText(s.lastManualIp != null ? s.lastManualIp : "192.168.42.1");
        root.addView(ipField);

        statusView = Ui.status(this);
        statusView.setText(getString(R.string.camera_not_connected));
        root.addView(statusView);

        connectBtn = Ui.primaryButton(this, getString(R.string.camera_connect), v -> connect());
        root.addView(connectBtn);

        photoModeBtn = Ui.secondaryButton(this, getString(R.string.camera_mode_photo), v -> setMode("image"));
        root.addView(photoModeBtn);

        videoModeBtn = Ui.secondaryButton(this, getString(R.string.camera_mode_video), v -> setMode("video"));
        root.addView(videoModeBtn);

        captureBtn = Ui.primaryButton(this, getString(R.string.camera_take_picture), v -> takePicture());
        root.addView(captureBtn);

        videoCaptureBtn = Ui.secondaryButton(this, getString(R.string.camera_start_capture), v -> onVideoCapturePressed());
        root.addView(videoCaptureBtn);

        listBtn = Ui.secondaryButton(this, getString(R.string.camera_list_files), v -> listFiles());
        root.addView(listBtn);

        root.addView(Ui.body(this, getString(R.string.camera_download_hint)));
        ListView filesView = new ListView(this);
        filesView.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 240)));
        filesAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, downloadable);
        filesView.setAdapter(filesAdapter);
        filesView.setOnItemClickListener((parent, view, pos, id) -> {
            OscClient.FileEntry e = filesAdapter.getItem(pos);
            if (e != null) downloadEntry(e);
        });
        root.addView(filesView);

        root.addView(Ui.textButton(this, getString(R.string.common_back), v -> finish()));

        setControlsEnabled(false);

        ScrollView scroll = Ui.scroll(this, root);
        Ui.edgeToEdge(this, scroll);
        setContentView(scroll);
    }

    @Override protected void onDestroy() {
        exec.shutdownNow();
        super.onDestroy();
    }

    private void setControlsEnabled(boolean enabled) {
        if (photoModeBtn != null) photoModeBtn.setEnabled(enabled && !busy);
        if (videoModeBtn != null) videoModeBtn.setEnabled(enabled && !busy);
        if (captureBtn != null) captureBtn.setEnabled(enabled && !busy);
        if (videoCaptureBtn != null) videoCaptureBtn.setEnabled(enabled && !busy);
        if (listBtn != null) listBtn.setEnabled(enabled && !busy);
        if (connectBtn != null) connectBtn.setEnabled(!busy);
    }

    private void setStatus(String text) {
        runOnUiThread(() -> statusView.setText(text));
    }

    private void runBusy(Runnable work) {
        if (busy) return;
        busy = true;
        setControlsEnabled(client.get() != null);
        exec.execute(() -> {
            try {
                work.run();
            } finally {
                busy = false;
                runOnUiThread(() -> setControlsEnabled(client.get() != null));
            }
        });
    }

    private OscClient requireClient() throws OscClient.OscException {
        OscClient c = client.get();
        if (c == null) throw new OscClient.OscException("not_connected", getString(R.string.camera_not_connected));
        return c;
    }

    private void connect() {
        final String ip = Settings.clean(ipField.getText().toString());
        if (ip == null || !ProbeTargets.isIpv4(ip)) {
            ipField.setError(getString(R.string.diag_ip_invalid));
            ipField.requestFocus();
            return;
        }
        Settings cur = prefs.snapshot();
        prefs.setLastCamera(cur.lastCameraSsid, cur.lastCameraName, ip);
        runBusy(() -> {
            ConnectionChecker.Snapshot snap = ConnectionChecker.check(
                CameraActivity.this, prefs.snapshot().lastCameraSsid);
            String wifiLine = ConnectionChecker.describe(CameraActivity.this, snap)
                + (snap.gateway != null ? " • GW " + snap.gateway : "");
            try {
                OscClient c = new OscClient(ip, 80);
                OscClient.CameraInfo info = c.getInfo();
                OscClient.OscState state = c.getState();
                client.set(c);
                StringBuilder sb = new StringBuilder();
                sb.append(wifiLine).append('\n');
                sb.append(getString(R.string.camera_connected)).append('\n');
                if (info.model != null) sb.append(info.model).append('\n');
                if (info.manufacturer != null) sb.append(info.manufacturer).append('\n');
                if (info.firmwareVersion != null) sb.append(info.firmwareVersion).append('\n');
                if (state.batteryLevel >= 0) {
                    sb.append("🔋 ").append(Math.round(state.batteryLevel * 100)).append("%\n");
                }
                if (state.cardState != null) sb.append("💾 ").append(state.cardState).append('\n');
                setStatus(sb.toString().trim());
            } catch (OscClient.OscException e) {
                client.set(null);
                setStatus(wifiLine + "\n" + getString(R.string.camera_error_prefix, e.code, String.valueOf(e.getMessage())));
            }
        });
    }

    private void setMode(String mode) {
        runBusy(() -> {
            try {
                OscClient c = requireClient();
                c.setCaptureMode(mode);
                setStatus(getString("image".equals(mode) ? R.string.camera_mode_photo_set : R.string.camera_mode_video_set));
            } catch (OscClient.OscException e) {
                setStatus(getString(R.string.camera_error_prefix, e.code, String.valueOf(e.getMessage())));
            }
        });
    }

    private void takePicture() {
        runBusy(() -> {
            try {
                OscClient c = requireClient();
                c.setCaptureMode("image");
                OscClient.CommandResult r = c.takePicture();
                String out = r.fileUrl != null ? r.fileUrl
                    : (r.fileUrls.isEmpty() ? getString(R.string.camera_capture_done_no_url) : r.fileUrls.get(0));
                setStatus(getString(R.string.camera_picture_done));
            } catch (OscClient.OscException e) {
                setStatus(getString(R.string.camera_error_prefix, e.code, String.valueOf(e.getMessage())));
            }
        });
    }

    private void onVideoCapturePressed() {
        if (!capturing) {
            runBusy(() -> {
                try {
                    OscClient c = requireClient();
                    c.setCaptureMode("video");
                    c.startCapture();
                    capturing = true;
                    runOnUiThread(() -> videoCaptureBtn.setText(R.string.camera_stop_capture));
                    setStatus(getString(R.string.camera_capturing));
                } catch (OscClient.OscException e) {
                    setStatus(getString(R.string.camera_error_prefix, e.code, String.valueOf(e.getMessage())));
                }
            });
        } else {
            runBusy(() -> {
                try {
                    OscClient c = requireClient();
                    OscClient.CommandResult r = c.stopCapture();
                    capturing = false;
                    runOnUiThread(() -> videoCaptureBtn.setText(R.string.camera_start_capture));
                    StringBuilder sb = new StringBuilder(getString(R.string.camera_capture_stopped));
                    for (String u : r.fileUrls) sb.append('\n').append(u);
                    if (r.fileUrl != null) sb.append('\n').append(r.fileUrl);
                    setStatus(sb.toString());
                } catch (OscClient.OscException e) {
                    setStatus(getString(R.string.camera_error_prefix, e.code, String.valueOf(e.getMessage())));
                }
            });
        }
    }

    private void downloadEntry(final OscClient.FileEntry entry) {
        if (entry.fileUrl == null) {
            setStatus(getString(R.string.camera_error_prefix, "no_url", String.valueOf(entry.name)));
            return;
        }
        runBusy(() -> {
            OscClient c;
            try {
                c = requireClient();
            } catch (OscClient.OscException e) {
                setStatus(getString(R.string.camera_error_prefix, e.code, String.valueOf(e.getMessage())));
                return;
            }
            String displayName = DownloadNames.sanitizeFileName(entry.name);
            ContentResolver resolver = getContentResolver();
            ContentValues values = new ContentValues();
            values.put(MediaStore.MediaColumns.DISPLAY_NAME, displayName);
            values.put(MediaStore.MediaColumns.MIME_TYPE, DownloadNames.mimeFor(displayName));
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, "DCIM/PanoLite");
            values.put(MediaStore.MediaColumns.IS_PENDING, 1);
            Uri uri;
            try {
                uri = resolver.insert(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values);
            } catch (Exception e) {
                setStatus(getString(R.string.camera_error_prefix, "mediastore", String.valueOf(e.getMessage())));
                return;
            }
            if (uri == null) {
                setStatus(getString(R.string.camera_error_prefix, "mediastore", "insert failed"));
                return;
            }
            setStatus(getString(R.string.camera_downloading, "0.0"));
            long copied;
            PowerManager.WakeLock wl = ((PowerManager) getSystemService(POWER_SERVICE))
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "panolite:download");
            wl.acquire(600_000L); // transfer can exceed screen timeout; keep CPU/network awake
            try (OutputStream out = resolver.openOutputStream(uri)) {
                if (out == null) throw new IllegalStateException("no output stream");
                final long[] lastMb = {-1};
                copied = c.download(entry.fileUrl, out, (done, total) -> {
                    long mb = done / 1048576;
                    if (mb != lastMb[0]) { // throttle UI posts to ~1 MB steps
                        lastMb[0] = mb;
                        setStatus(getString(R.string.camera_downloading,
                            String.format(Locale.US, "%.1f", done / 1048576.0)));
                    }
                });
            } catch (Exception e) {
                try { resolver.delete(uri, null, null); } catch (Exception ignored) {}
                setStatus(getString(R.string.camera_error_prefix, "io", String.valueOf(e.getMessage())));
                return;
            } finally {
                if (wl.isHeld()) wl.release();
            }
            if (entry.size >= 0 && copied != entry.size) {
                try { resolver.delete(uri, null, null); } catch (Exception ignored) {}
                setStatus(getString(R.string.camera_error_prefix, "truncated",
                    copied + " of " + entry.size + " bytes"));
                return;
            }
            ContentValues doneValues = new ContentValues();
            doneValues.put(MediaStore.MediaColumns.IS_PENDING, 0);
            int published = resolver.update(uri, doneValues, null, null);
            if (published != 1) {
                setStatus(getString(R.string.camera_error_prefix, "mediastore", "publish failed"));
                return;
            }
            setStatus(getString(R.string.camera_download_done, displayName));
        });
    }

    private void listFiles() {
        downloadable.clear();
        if (filesAdapter != null) filesAdapter.notifyDataSetChanged();
        runBusy(() -> {
            StringBuilder sb = new StringBuilder();
            try {
                OscClient c = requireClient();
                appendList(sb, c, "image");
                appendList(sb, c, "video");
            } catch (OscClient.OscException e) {
                sb.append(getString(R.string.camera_error_prefix, e.code, String.valueOf(e.getMessage())));
            }
            setStatus(sb.toString().trim());
        });
    }

    private void appendList(StringBuilder sb, OscClient c, String type) {
        try {
            OscClient.CommandResult r = c.listFiles(type, 20);
            sb.append("== ").append(type).append(" ==");
            if (r.totalEntries >= 0) sb.append(" (").append(r.totalEntries).append(')');
            sb.append('\n');
            if (r.entries.isEmpty()) sb.append(getString(R.string.camera_list_empty)).append('\n');
            for (OscClient.FileEntry e : r.entries) {
                if (e.name != null) sb.append(e.name);
                if (e.size >= 0) sb.append("  (").append(e.size).append(')');
                sb.append('\n');
            }
            downloadable.addAll(r.entries);
            runOnUiThread(() -> { if (filesAdapter != null) filesAdapter.notifyDataSetChanged(); });
        } catch (OscClient.OscException e) {
            sb.append(type).append(": ").append(e.code).append(" — ").append(e.getMessage()).append('\n');
        }
    }
}
