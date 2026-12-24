// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.wifi.WifiNetworkSpecifier;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * First-setup wizard: welcome -> permissions -> source -> pairing -> test -> done.
 * Pairing is automatic-first: entering the step starts a BLE scan when possible,
 * a single camera-like result is auto-selected, and Wi-Fi join advances on success.
 * Skippable and resumable at every step.
 */
public final class SetupActivity extends Activity {
    private static final int REQ_PERMS = 42;
    private static final int REQ_ENABLE_BT = 43;
    private static final long SCAN_MS = 12_000;

    private PrefsStore prefs;
    private WizardState state;
    private LinearLayout content;
    private BleScan bleScan;
    private ArrayAdapter<BleScan.Device> pairAdapter;
    private TextView pairStatus;
    private TextView pairWifiStatus;
    private Button pairScanBtn;
    private EditText pairSsidField;
    private List<BleScan.Device> lastScanDevices = new ArrayList<>();
    private boolean permFromPairing = false;
    private ConnectivityManager.NetworkCallback wifiCallback;
    private ConnectivityManager connectivity;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new PrefsStore(this);
        state = new WizardState(prefs.snapshot().wizardStep);
        bleScan = new BleScan(this);
        connectivity = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);

        content = Ui.screen(this);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        setContentView(scroll);
        showStep();
    }

    @Override protected void onResume() {
        super.onResume();
        // Coming back (e.g. from Diagnostics or the BT-enable dialog): resume scanning.
        if (state != null && state.step() == WizardState.Step.PAIRING && content != null) {
            content.post(() -> { refreshWifiStatus(); maybeAutoScan(); });
        }
    }

    @Override protected void onPause() {
        super.onPause();
        if (bleScan != null) bleScan.stop();
    }

    @Override protected void onDestroy() {
        if (bleScan != null) bleScan.stop();
        unregisterWifi();
        super.onDestroy();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_ENABLE_BT) {
            if (resultCode == RESULT_OK) {
                maybeAutoScan();
            } else {
                setPairStatus(getString(R.string.pair_bt_off));
            }
        }
    }

    /** Source-aware back: demo users never chose PAIRING, so TEST goes back to SOURCE for them. */
    private void goBackSmart() {
        if (state.step() == WizardState.Step.TEST && state.source() == WizardState.Source.DEMO) {
            state.goTo(WizardState.Step.SOURCE);
        } else {
            state.back();
        }
        persistStep(); showStep();
    }

    private void persistStep() { prefs.setWizardStep(state.stepIndex()); }

    private void showStep() {
        bleScan.stop();
        unregisterWifi();
        pairAdapter = null;
        pairStatus = null;
        pairWifiStatus = null;
        pairScanBtn = null;
        pairSsidField = null;
        lastScanDevices = new ArrayList<>();
        content.removeAllViews();
        switch (state.step()) {
            case WELCOME: showWelcome(); break;
            case PERMISSIONS: showPermissions(); break;
            case SOURCE: showSource(); break;
            case PAIRING: showPairing(); break;
            case TEST: showTest(); break;
            case DONE: showDone(); break;
        }
        addNavRow();
    }

    private void addNavRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        if (state.canGoBack()) {
            Button back = Ui.button(this, getString(R.string.common_back), v -> goBackSmart());
            row.addView(back);
        }
        if (state.canSkip()) {
            Button skip = Ui.button(this, getString(R.string.common_skip), v -> {
                state.finish();
                prefs.setOnboarded(true);
                persistStep(); showStep();
            });
            row.addView(skip);
        }
        content.addView(row);
    }

    // --- steps ---------------------------------------------------------------

    private void showWelcome() {
        content.addView(Ui.title(this, getString(R.string.welcome_title)));
        content.addView(Ui.body(this, getString(R.string.welcome_body)));
        content.addView(Ui.button(this, getString(R.string.welcome_cta), v -> {
            state.next(); persistStep(); showStep();
        }));
    }

    private void showPermissions() {
        content.addView(Ui.title(this, getString(R.string.perm_title)));
        content.addView(Ui.body(this, getString(R.string.perm_body)));
        content.addView(Ui.button(this, getString(R.string.perm_cta), v -> requestNearbyPermissions(false)));
        content.addView(Ui.button(this, getString(R.string.perm_without), v -> {
            state.next(); persistStep(); showStep();
        }));
    }

    private void requestNearbyPermissions(boolean fromPairing) {
        permFromPairing = fromPairing;
        List<String> perms = new ArrayList<>();
        for (String p : BleScan.requiredPermissions()) perms.add(p);
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.NEARBY_WIFI_DEVICES);
        requestPermissions(perms.toArray(new String[0]), REQ_PERMS);
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQ_PERMS) return;
        if (grantResults == null || grantResults.length == 0) { showStep(); return; }
        boolean allGranted = true;
        for (int r : grantResults) if (r != android.content.pm.PackageManager.PERMISSION_GRANTED) allGranted = false;
        Toast.makeText(this, allGranted ? R.string.perm_granted : R.string.perm_denied, Toast.LENGTH_LONG).show();
        if (permFromPairing) {
            // Stay on PAIRING; showPairing/maybeAutoScan resumes scanning automatically if granted.
            permFromPairing = false;
            showStep();
            return;
        }
        // Wizard-originated request: never block on denial; demo/file mode stays usable.
        if (state.step() == WizardState.Step.PERMISSIONS) {
            state.next(); persistStep();
        }
        showStep();
    }

    private void showSource() {
        content.addView(Ui.title(this, getString(R.string.source_title)));
        content.addView(Ui.body(this, getString(R.string.source_body)));
        content.addView(Ui.button(this, getString(R.string.source_camera), v -> {
            state.setSource(WizardState.Source.CAMERA);
            state.goTo(WizardState.Step.PAIRING); persistStep(); showStep();
        }));
        content.addView(Ui.button(this, getString(R.string.source_demo), v -> {
            state.setSource(WizardState.Source.DEMO);
            prefs.setDemoSeen(true);
            state.goTo(WizardState.Step.TEST); persistStep(); showStep();
        }));
    }

    // --- pairing (automatic-first) -------------------------------------------

    @SuppressLint("MissingPermission") // system BT-enable dialog; failures fall back to BT settings
    private void requestEnableBluetooth() {
        try {
            startActivityForResult(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE), REQ_ENABLE_BT);
        } catch (Exception e) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_BLUETOOTH_SETTINGS));
            } catch (Exception ignored) {}
        }
    }

    private boolean isBluetoothOn() {
        BluetoothManager bm = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
        BluetoothAdapter adapter = bm == null ? null : bm.getAdapter();
        if (adapter == null) return false;
        try {
            return adapter.isEnabled();
        } catch (SecurityException e) {
            return false;
        }
    }

    private void setPairStatus(String text) {
        if (pairStatus != null) pairStatus.setText(text);
    }

    /** Start scanning automatically when prerequisites are met; otherwise explain what's missing. */
    private void maybeAutoScan() {
        if (state.step() != WizardState.Step.PAIRING || pairScanBtn == null || isDestroyed()) return;
        if (bleScan.isScanning()) return;
        if (!BleScan.hasBle(this)) { setPairStatus(getString(R.string.pair_none)); return; }
        if (!BleScan.hasPermissions(this)) {
            setPairStatus(getString(R.string.pair_need_perm));
            return;
        }
        if (!isBluetoothOn()) {
            setPairStatus(getString(R.string.pair_bt_off));
            return;
        }
        startBleScan();
    }

    private void showPairing() {
        Settings s = prefs.snapshot();
        content.addView(Ui.title(this, getString(R.string.pair_title)));
        content.addView(Ui.body(this, getString(R.string.pair_body)));

        EditText ssid = new EditText(this);
        ssid.setHint(R.string.pair_ssid_hint);
        ssid.setInputType(InputType.TYPE_CLASS_TEXT);
        if (s.lastCameraSsid != null) ssid.setText(s.lastCameraSsid);
        pairSsidField = ssid;
        content.addView(ssid);

        EditText password = new EditText(this);
        password.setHint(R.string.pair_password_hint);
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        content.addView(password);

        pairWifiStatus = new TextView(this);
        pairWifiStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        pairWifiStatus.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        content.addView(pairWifiStatus);
        ssid.setOnFocusChangeListener((v, hasFocus) -> { if (!hasFocus) refreshWifiStatus(); });

        pairStatus = new TextView(this);
        pairStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        pairStatus.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        content.addView(pairStatus);

        if (!isBluetoothOn()) {
            content.addView(Ui.button(this, getString(R.string.pair_bt_enable), v -> requestEnableBluetooth()));
        }

        Button scanBtn = Ui.button(this, getString(R.string.pair_scan), v -> {
            if (bleScan.isScanning()) {
                bleScan.stop();
                ((Button) v).setText(R.string.pair_scan);
                setPairStatus(getString(R.string.pair_found_count, lastScanDevices.size()));
                return;
            }
            if (!BleScan.hasBle(this)) { setPairStatus(getString(R.string.pair_none)); return; }
            if (!isBluetoothOn()) {
                setPairStatus(getString(R.string.pair_bt_off));
                requestEnableBluetooth();
                return;
            }
            if (!BleScan.hasPermissions(this)) { requestNearbyPermissions(true); return; }
            startBleScan();
        });
        pairScanBtn = scanBtn;
        content.addView(scanBtn);

        ListView list = new ListView(this);
        list.setLayoutParams(new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 180)));
        ArrayAdapter<BleScan.Device> adapter = new ArrayAdapter<>(this,
            android.R.layout.simple_list_item_1, new ArrayList<>());
        pairAdapter = adapter;
        list.setAdapter(adapter);
        content.addView(list);
        list.setOnItemClickListener((parent, view, pos, id) -> {
            BleScan.Device d = adapter.getItem(pos);
            if (d != null) selectAndAdvance(d);
        });

        content.addView(Ui.button(this, getString(R.string.pair_join_wifi), v -> {
            String name = ssid.getText().toString().trim();
            if (name.isEmpty()) { ssid.setError(getString(R.string.pair_ssid_hint)); ssid.requestFocus(); return; }
            joinCameraWifi(name, password.getText().toString()); // saved only on onAvailable
        }));

        content.addView(Ui.button(this, getString(R.string.pair_diag),
            v -> startActivity(new Intent(this, DiagnosticsActivity.class))));
        content.addView(Ui.button(this, getString(R.string.pair_later), v -> {
            state.next(); persistStep(); showStep();
        }));

        // Automatic-first: scan right away when allowed.
        content.post(() -> { refreshWifiStatus(); maybeAutoScan(); });
    }

    /** Live Wi-Fi checker line: are we on the expected camera SSID right now? */
    private void refreshWifiStatus() {
        if (pairWifiStatus == null) return;
        String typed = pairSsidField == null ? "" : pairSsidField.getText().toString().trim();
        String expected = typed.isEmpty() ? prefs.snapshot().lastCameraSsid : typed;
        ConnectionChecker.Snapshot snap = ConnectionChecker.check(this, expected);
        String line = ConnectionChecker.describe(this, snap);
        if (snap.gateway != null) line += " • GW " + snap.gateway;
        pairWifiStatus.setText(line);
    }

    /** Save the picked camera (SSID field wins, else device name as SSID guess) and continue. */
    private void selectAndAdvance(BleScan.Device d) {
        String typed = pairSsidField == null ? "" : pairSsidField.getText().toString().trim();
        String ssidGuess = typed.isEmpty() ? BleScan.guessWifiSsid(d.name) : typed;
        prefs.setLastCamera(ssidGuess, d.name, prefs.snapshot().lastManualIp);
        bleScan.stop();
        Toast.makeText(this, getString(R.string.pair_saved, d.toString()), Toast.LENGTH_LONG).show();
        state.goTo(WizardState.Step.TEST); persistStep(); showStep();
    }

    private void startBleScan() {
        if (pairScanBtn == null || bleScan.isScanning()) return;
        pairScanBtn.setText(R.string.pair_stop_scan);
        setPairStatus(getString(R.string.pair_scanning));
        final boolean[] failed = {false};
        bleScan.scan(new BleScan.Callback() {
            @Override public void onResults(List<BleScan.Device> devices) {
                lastScanDevices = devices;
                if (pairAdapter != null) {
                    pairAdapter.clear();
                    pairAdapter.addAll(devices);
                    pairAdapter.notifyDataSetChanged();
                }
                setPairStatus(getString(R.string.pair_found_count, devices.size()));
            }
            @Override public void onError(String key) {
                failed[0] = true;
                int res = "bt_off".equals(key) ? R.string.pair_bt_off : R.string.pair_none;
                setPairStatus(getString(res));
                if (pairScanBtn != null) pairScanBtn.setText(R.string.pair_scan);
            }
            @Override public void onFinished() {
                if (pairScanBtn != null) pairScanBtn.setText(R.string.pair_scan);
                if (failed[0] || isDestroyed()) return;
                if (state.step() != WizardState.Step.PAIRING) return;
                // Auto-select only when exactly one result looks like a camera.
                BleScan.Device only = BleScan.onlyCameraLike(lastScanDevices);
                if (only != null) {
                    Toast.makeText(SetupActivity.this,
                        getString(R.string.pair_auto_selected, only.toString()), Toast.LENGTH_LONG).show();
                    selectAndAdvance(only);
                } else if (lastScanDevices.isEmpty()) {
                    setPairStatus(getString(R.string.pair_none));
                }
            }
        }, SCAN_MS);
    }

    private void joinCameraWifi(String ssidName, String password) {
        if (connectivity == null) { // minSdk 29: WifiNetworkSpecifier always available
            Toast.makeText(this, R.string.pair_wifi_denied, Toast.LENGTH_LONG).show();
            return;
        }
        unregisterWifi();
        WifiNetworkSpecifier.Builder specBuilder = new WifiNetworkSpecifier.Builder().setSsid(ssidName);
        String pw = password == null ? "" : password.trim();
        if (!pw.isEmpty()) specBuilder.setWpa2Passphrase(pw);
        WifiNetworkSpecifier specifier;
        try {
            specifier = specBuilder.build();
        } catch (IllegalArgumentException e) {
            Toast.makeText(this, R.string.pair_wifi_denied, Toast.LENGTH_LONG).show();
            return;
        }
        NetworkRequest request = new NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .setNetworkSpecifier(specifier)
            .build();
        wifiCallback = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(Network network) {
                unregisterWifi();
                Settings cur = prefs.snapshot();
                prefs.setLastCamera(ssidName, cur.lastCameraName, cur.lastManualIp);
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    refreshWifiStatus();
                    Toast.makeText(SetupActivity.this,
                        getString(R.string.pair_saved, ssidName), Toast.LENGTH_LONG).show();
                    if (state.step() == WizardState.Step.PAIRING) {
                        state.goTo(WizardState.Step.TEST); persistStep(); showStep();
                    }
                });
            }
            @Override public void onUnavailable() {
                unregisterWifi();
                runOnUiThread(() -> { if (!isDestroyed()) {
                    setPairStatus(getString(R.string.pair_wifi_denied));
                    Toast.makeText(SetupActivity.this,
                        R.string.pair_wifi_denied, Toast.LENGTH_LONG).show();
                }});
            }
        };
        try {
            connectivity.requestNetwork(request, wifiCallback, 30_000);
            setPairStatus(getString(R.string.pair_wifi_requested));
        } catch (Exception e) {
            wifiCallback = null;
            Toast.makeText(this, R.string.pair_wifi_denied, Toast.LENGTH_LONG).show();
        }
    }

    private void unregisterWifi() {
        if (wifiCallback != null && connectivity != null) {
            try { connectivity.unregisterNetworkCallback(wifiCallback); } catch (Exception ignored) {}
            wifiCallback = null;
        }
    }

    private void showTest() {
        content.addView(Ui.title(this, getString(R.string.test_title)));
        content.addView(Ui.banner(this, getString(R.string.demo_banner)));
        content.addView(Ui.body(this, getString(R.string.test_body)));
        content.addView(Ui.button(this, getString(R.string.test_cta), v -> {
            state.markTestDone();
            Intent i = new Intent(this, ViewerActivity.class);
            i.putExtra(ViewerActivity.EXTRA_DEMO, true);
            startActivity(i);
        }));
        content.addView(Ui.button(this, getString(R.string.common_next), v -> {
            state.next(); persistStep(); showStep();
        }));
    }

    private void showDone() {
        content.addView(Ui.title(this, getString(R.string.done_title)));
        content.addView(Ui.body(this, getString(R.string.done_body)));
        content.addView(Ui.button(this, getString(R.string.done_cta), v -> {
            prefs.setOnboarded(true);
            prefs.setWizardStep(0);
            Intent i = new Intent(this, MainActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(i);
            finish();
        }));
    }

    @Override public void onBackPressed() {
        if (state.canGoBack()) {
            goBackSmart();
        } else {
            super.onBackPressed();
        }
    }
}
