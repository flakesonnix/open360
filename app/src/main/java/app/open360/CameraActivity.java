// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.Uri;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSpecifier;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.MediaStore;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.LinearLayout;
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
    private ModeSelectorView modeSelector;
    private ShutterView shutter;
    private TextView shutterLabel;
    private Button listBtn;
    private GalleryAdapter filesAdapter;
    private TextView galleryStateView;
    private CameraModeState.Mode selectedMode = CameraModeState.Mode.PHOTO;
    private final List<OscClient.FileEntry> downloadable = new ArrayList<>();
    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private final AtomicReference<OscClient> client = new AtomicReference<>();
    private volatile boolean capturing = false;
    private volatile boolean busy = false;
    private ConnectivityManager connectivity;
    private ConnectivityManager.NetworkCallback wifiCallback;
    private Network cameraNetwork;
    private volatile boolean wifiJoinInFlight = false;
    private volatile boolean joinRetriedForConnect = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new PrefsStore(this);
        Settings s = prefs.snapshot();
        if (!s.onboarded) {
            startActivity(new Intent(this, SetupActivity.class));
            finish();
            return;
        }
        connectivity = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);

        LinearLayout root = Ui.screen(this);
        root.addView(Ui.title(this, getString(R.string.camera_title)));
        root.addView(Ui.caption(this, getString(R.string.camera_intro)));

        // Device card: status first, then address field + connect.
        LinearLayout deviceCard = Ui.card(this);
        statusView = Ui.status(this);
        statusView.setText(getString(R.string.camera_not_connected));
        deviceCard.addView(statusView);
        deviceCard.addView(Ui.caption(this, getString(R.string.camera_address_label)));
        ipField = Ui.field(this, R.string.diag_ip_hint);
        ipField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        ipField.setText(s.lastManualIp != null ? s.lastManualIp : "192.168.42.1");
        deviceCard.addView(ipField);
        connectBtn = Ui.secondaryButton(this, getString(R.string.camera_connect), v -> connect());
        deviceCard.addView(connectBtn);
        LinearLayout deviceLinks = new LinearLayout(this);
        deviceLinks.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams linksLp = new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        linksLp.setMargins(0, Ui.dp(this, 4), 0, 0);
        deviceLinks.setLayoutParams(linksLp);
        Button diagBtn = Ui.textButton(this, getString(R.string.diag_title),
            v -> startActivity(new Intent(this, DeviceInfoActivity.class)));
        diagBtn.setLayoutParams(new LinearLayout.LayoutParams(0,
            LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        deviceLinks.addView(diagBtn);
        Button galleryBtn = Ui.textButton(this, getString(R.string.tab_gallery),
            v -> startActivity(new Intent(this, GalleryActivity.class)));
        galleryBtn.setLayoutParams(new LinearLayout.LayoutParams(0,
            LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        deviceLinks.addView(galleryBtn);
        deviceCard.addView(deviceLinks);
        root.addView(deviceCard);

        // Capture card: honest no-preview panel, local mode selector, shutter.
        LinearLayout captureCard = Ui.card(this);
        TextView noPreview = new TextView(this);
        noPreview.setText(getString(R.string.camera_no_preview));
        noPreview.setGravity(Gravity.CENTER);
        noPreview.setTextColor(Ui.text2(this));
        noPreview.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        noPreview.setPadding(0, 0, 0, Ui.dp(this, 12));
        captureCard.addView(noPreview);

        modeSelector = new ModeSelectorView(this, m -> {
            selectedMode = m;
            updateShutter();
        });
        captureCard.addView(modeSelector);

        LinearLayout shutterWrap = new LinearLayout(this);
        shutterWrap.setGravity(Gravity.CENTER_HORIZONTAL);
        shutter = new ShutterView(this, v -> onShutterPressed());
        shutterWrap.addView(shutter);
        captureCard.addView(shutterWrap);

        shutterLabel = new TextView(this);
        shutterLabel.setGravity(Gravity.CENTER);
        shutterLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f);
        shutterLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        shutterLabel.setTextColor(Ui.text(this));
        shutterLabel.setText(getString(R.string.camera_take_picture));
        shutterLabel.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        captureCard.addView(shutterLabel);
        root.addView(captureCard);

        // Files card: list action, loading/empty state line, gallery grid.
        LinearLayout filesCard = Ui.card(this);
        filesCard.addView(Ui.sectionLabel(this, getString(R.string.camera_files_heading)));
        listBtn = Ui.secondaryButton(this, getString(R.string.camera_list_files), v -> listFiles());
        filesCard.addView(listBtn);
        galleryStateView = Ui.caption(this, "");
        galleryStateView.setVisibility(View.GONE);
        filesCard.addView(galleryStateView);
        filesCard.addView(Ui.caption(this, getString(R.string.camera_download_hint)));
        GridView grid = new GridView(this);
        grid.setNumColumns(3);
        grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grid.setColumnWidth(Ui.dp(this, 110));
        int spacing = Ui.dp(this, 8);
        grid.setHorizontalSpacing(spacing);
        grid.setVerticalSpacing(spacing);
        grid.setFastScrollEnabled(false);
        grid.setSelector(new ColorDrawable(Color.TRANSPARENT));
        grid.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 360)));
        filesAdapter = new GalleryAdapter(this, downloadable);
        grid.setAdapter(filesAdapter);
        grid.setOnItemClickListener((parent, view, pos, id) -> {
            OscClient.FileEntry e = filesAdapter.getItem(pos);
            if (e != null) downloadEntry(e);
        });
        filesCard.addView(grid);
        root.addView(filesCard);

        setControlsEnabled(false);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.windowBg(this));

        ScrollView scroll = Ui.scroll(this, root);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(scroll);

        View tabBar = TabBarView.create(this, Tab.CAMERA, t -> {
            if (capturing) {
                setStatus(getString(R.string.camera_capturing));
                return;
            }
            if (busy) return;
            Nav.openTab(this, t);
        });
        tabBar.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        outer.addView(tabBar);

        // Edge-to-edge (Ui.edgeToEdge pattern) but bottom=0: TabBarView owns the
        // bottom inset, outer only takes top/left/right system bars.
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            if (!Ui.isNight(this)) {
                getWindow().getInsetsController().setSystemBarsAppearance(
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
            outer.setOnApplyWindowInsetsListener((view, insets) -> {
                Insets cut = insets.getInsets(WindowInsets.Type.systemBars());
                view.setPadding(cut.left, cut.top, cut.right, 0);
                return insets;
            });
            outer.requestApplyInsets();
        }

        setContentView(outer);
        maybeAutoConnect();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // Preserve the live OSC client across singleTop tab re-selection.
    }

    @Override protected void onDestroy() {
        CameraNetwork.release();
        unregisterWifi();
        exec.shutdownNow();
        super.onDestroy();
    }

    private void setControlsEnabled(boolean enabled) {
        if (connectBtn != null) connectBtn.setEnabled(!busy);
        if (listBtn != null) listBtn.setEnabled(enabled && !busy);
        updateShutter();
    }

    private void updateShutter() {
        CameraModeState.Phase phase = CameraModeState.phase(capturing, selectedMode);
        boolean ready = client.get() != null && !busy;
        if (shutter != null) shutter.setPhase(phase, ready);
        if (shutterLabel != null) {
            int res;
            switch (phase) {
                case RECORDING:
                    res = R.string.camera_stop_capture;
                    break;
                case VIDEO_IDLE:
                    res = R.string.camera_start_capture;
                    break;
                default: // PHOTO_IDLE
                    res = R.string.camera_take_picture;
                    break;
            }
            shutterLabel.setText(getString(res));
        }
        if (modeSelector != null) modeSelector.setSelectorEnabled(ready && !capturing);
    }

    private void updateGalleryState() {
        if (galleryStateView == null) return;
        if (CameraGalleryState.resolve(false, downloadable.size())
                == CameraGalleryState.UiState.CONTENT) {
            galleryStateView.setVisibility(View.GONE);
        } else {
            galleryStateView.setVisibility(View.VISIBLE);
            galleryStateView.setText(getString(R.string.camera_list_empty));
        }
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
        if (wifiJoinInFlight) return;
        Settings cur = prefs.snapshot();
        prefs.setLastCamera(cur.lastCameraSsid, cur.lastCameraName, ip);
        // Always try OSC first: the SSID verdict is unreliable (UNKNOWN_SSID
        // e.g. on networks joined by another app), and a working route to
        // the camera needs no join at all. Only if OSC fails do we try to
        // join the saved camera Wi-Fi once (see connectOsc catch), and for
        // secured APs we guide to the setup password entry instead of the
        // join dialog, which cannot find them without a passphrase.
        joinRetriedForConnect = false;
        connectOsc(ip);
    }

    /** Silently connect over OSC when already on the saved camera Wi-Fi. */
    private void maybeAutoConnect() {
        if (busy || wifiJoinInFlight) return;
        Settings s = prefs.snapshot();
        if (s.lastCameraSsid == null) return;
        if (CameraNetwork.network() != null) {
            cameraNetwork = CameraNetwork.network();
            String ip0 = Settings.clean(ipField.getText().toString());
            if (ip0 != null && ProbeTargets.isIpv4(ip0)) connectOsc(ip0);
            return;
        }
        ConnectionChecker.Snapshot snap = ConnectionChecker.check(this, s.lastCameraSsid);
        // MATCH = known camera Wi-Fi. UNKNOWN_SSID = SSID unreadable (e.g.
        // network joined by another app); try OSC anyway — it fails harmlessly.
        if (snap.verdict == ConnectionChecker.Verdict.MATCH
                || snap.verdict == ConnectionChecker.Verdict.UNKNOWN_SSID) {
            String ip = Settings.clean(ipField.getText().toString());
            if (ip != null && ProbeTargets.isIpv4(ip)) connectOsc(ip);
        }
    }

    private void joinCameraWifiThenConnect(final String ssidName, final String ip, final String pw) {
        if (connectivity == null) { connectOsc(ip); return; }
        unregisterWifi();
        WifiNetworkSpecifier specifier;
        try {
            WifiNetworkSpecifier.Builder specBuilder =
                new WifiNetworkSpecifier.Builder().setSsid(ssidName);
            if (pw != null && !pw.trim().isEmpty()) {
                specBuilder.setWpa2Passphrase(pw.trim());
            }
            specifier = specBuilder.build();
        } catch (IllegalArgumentException e) {
            connectOsc(ip);
            return;
        }
        wifiJoinInFlight = true;
        NetworkRequest request = new NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .setNetworkSpecifier(specifier)
            .build();
        wifiCallback = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(Network network) {
                // Keep the request alive and bind OSC traffic to this network.
                CameraNetwork.adopt(connectivity, wifiCallback, network);
                wifiCallback = null;
                cameraNetwork = network;
                if (pw != null && !pw.trim().isEmpty()) {
                    prefs.setLastCameraWifiPassword(pw);
                    CameraNetwork.suggest(CameraActivity.this, ssidName, pw);
                }
                wifiJoinInFlight = false;
                runOnUiThread(() -> { if (!isDestroyed()) connectOsc(ip); });
            }
            @Override public void onUnavailable() {
                unregisterWifi();
                wifiJoinInFlight = false;
                runOnUiThread(() -> { if (!isDestroyed()) {
                    ConnectionChecker.Snapshot snap = ConnectionChecker.check(
                        CameraActivity.this, ssidName);
                    setStatus(ConnectionChecker.describe(CameraActivity.this, snap)
                        + "\n" + getString(R.string.pair_wifi_denied, ssidName));
                }});
            }
        };
        try {
            connectivity.requestNetwork(request, wifiCallback, 30_000);
            setStatus(getString(R.string.pair_wifi_requested));
        } catch (Exception e) {
            wifiCallback = null;
            wifiJoinInFlight = false;
            connectOsc(ip);
        }
    }

    /** True if a scan result for ssid advertises WPA/WEP/SAE security. */
    private boolean isSecuredWifi(String ssid) {
        try {
            WifiManager wm = (WifiManager) getApplicationContext()
                .getSystemService(WIFI_SERVICE);
            if (wm == null) return false;
            List<ScanResult> results = wm.getScanResults();
            if (results == null) return false;
            for (ScanResult r : results) {
                if (ssid.equals(r.SSID) && r.capabilities != null) {
                    String c = r.capabilities;
                    return c.contains("WPA") || c.contains("WEP") || c.contains("SAE");
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    private void unregisterWifi() {
        if (wifiCallback != null && connectivity != null) {
            try { connectivity.unregisterNetworkCallback(wifiCallback); } catch (Exception ignored) {}
            wifiCallback = null;
        }
    }

    private void connectOsc(final String ip) {
        runBusy(() -> {
            ConnectionChecker.Snapshot snap = ConnectionChecker.check(
                CameraActivity.this, prefs.snapshot().lastCameraSsid);
            String wifiLine = ConnectionChecker.describe(CameraActivity.this, snap)
                + (snap.gateway != null ? " • GW " + snap.gateway : "");
            try {
                OscClient c = new OscClient(ip, 80);
                Network bound = cameraNetwork != null ? cameraNetwork : CameraNetwork.network();
                if (bound != null) c.setNetwork(bound);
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
                String expected = prefs.snapshot().lastCameraSsid;
                boolean canRetryJoin = expected != null && !joinRetriedForConnect
                    && snap.verdict != ConnectionChecker.Verdict.MATCH
                    && snap.verdict != ConnectionChecker.Verdict.ANY_NETWORK;
                if (canRetryJoin) {
                    joinRetriedForConnect = true;
                    runOnUiThread(() -> { if (!isDestroyed()) {
                        String storedPw = prefs.snapshot().lastCameraWifiPassword;
                        boolean secured = expected.endsWith(".OSC") || isSecuredWifi(expected);
                        if (secured && (storedPw == null || storedPw.isEmpty())) {
                            setStatus(wifiLine + "\n"
                                + getString(R.string.camera_wifi_password_needed));
                        } else {
                            joinCameraWifiThenConnect(expected, ip,
                                storedPw == null ? "" : storedPw);
                        }
                    }});
                } else {
                    setStatus(wifiLine + "\n" + getString(R.string.camera_error_prefix, e.code, String.valueOf(e.getMessage())));
                }
            }
        });
    }

    private void onShutterPressed() {
        if (capturing) {
            onVideoCapturePressed();
        } else if (selectedMode == CameraModeState.Mode.VIDEO) {
            onVideoCapturePressed();
        } else {
            takePicture();
        }
    }

    private void takePicture() {
        runBusy(() -> {
            try {
                OscClient c = requireClient();
                c.setCaptureMode("image");
                c.takePicture();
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
                    runOnUiThread(this::updateShutter);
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
                    runOnUiThread(this::updateShutter);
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
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, "DCIM/Open360");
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
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "open360:download");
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
        if (!busy && galleryStateView != null) {
            galleryStateView.setVisibility(View.VISIBLE);
            galleryStateView.setText(getString(R.string.camera_gallery_loading));
        }
        runBusy(() -> {
            StringBuilder sb = new StringBuilder();
            try {
                OscClient c = requireClient();
                appendList(sb, c, "image");
                appendList(sb, c, "video");
            } catch (OscClient.OscException e) {
                sb.append(getString(R.string.camera_error_prefix, e.code, String.valueOf(e.getMessage())));
            } finally {
                runOnUiThread(this::updateGalleryState);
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
