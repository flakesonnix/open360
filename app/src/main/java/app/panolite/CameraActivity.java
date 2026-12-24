// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import android.app.Activity;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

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

    private void listFiles() {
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
        } catch (OscClient.OscException e) {
            sb.append(type).append(": ").append(e.code).append(" — ").append(e.getMessage()).append('\n');
        }
    }
}
