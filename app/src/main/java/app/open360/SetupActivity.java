// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiManager;
import android.net.wifi.WifiNetworkSpecifier;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * First-setup wizard: welcome -> permissions -> source -> pairing -> test -> done.
 * Pairing is automatic-first: entering the step starts a BLE scan when possible,
 * a single camera-like result is auto-selected, and Wi-Fi join advances on success.
 * Skippable and resumable at every step. Progress header and Back/Skip footer are
 * fixed outside the scrollable step content.
 */
public final class SetupActivity extends Activity {
    private static final int REQ_PERMS = 42;
    private static final int REQ_ENABLE_BT = 43;
    private static final long SCAN_MS = 12_000;

    private PrefsStore prefs;
    private WizardState state;
    private LinearLayout content;
    private LinearLayout footerRow;
    private LinearLayout footerBox;
    private TextView progressLabel;
    private ProgressBar progressBar;
    private BleScan bleScan;
    private TextView pairStatus;
    private TextView pairWifiStatus;
    private Button pairScanBtn;
    private Button testOpenBtn;
    private EditText pairSsidField;
    private EditText pairPasswordField;
    private Button pairJoinBtn;
    private LinearLayout pairManual;
    private Button pairManualToggle;
    private LinearLayout pairDevices;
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
        ScrollView scroll = Ui.scroll(this, content);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        // Fixed progress header
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(Ui.windowBg(this));
        int hp = Ui.dp(this, DesignTokens.PAD_H_DP);
        header.setPadding(hp, Ui.dp(this, 16), hp, Ui.dp(this, 4));
        progressLabel = new TextView(this);
        progressLabel.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, DesignTokens.CAPTION_SP);
        progressLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        progressLabel.setTextColor(Ui.text3(this));
        progressLabel.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        llp.setMargins(0, 0, 0, Ui.dp(this, 6));
        progressLabel.setLayoutParams(llp);
        header.addView(progressLabel);
        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(WizardState.Step.values().length);
        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 6));
        progressBar.setLayoutParams(blp);
        header.addView(progressBar);

        // Fixed Back/Skip footer (quiet text actions, always reachable)
        footerBox = new LinearLayout(this);
        footerBox.setOrientation(LinearLayout.VERTICAL);
        footerBox.setBackgroundColor(Ui.windowBg(this));
        footerBox.setPadding(hp, Ui.dp(this, 4), hp, Ui.dp(this, 8));
        footerRow = new LinearLayout(this);
        footerRow.setOrientation(LinearLayout.HORIZONTAL);
        footerBox.addView(footerRow);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(Ui.windowBg(this));
        outer.addView(header);
        outer.addView(scroll);
        outer.addView(footerBox);
        Ui.edgeToEdge(this, outer);
        setContentView(outer);
        showStep();
    }

    @Override protected void onResume() {
        super.onResume();
        // Coming back (e.g. from Diagnostics or the BT-enable dialog): resume scanning.
        if (state != null && state.step() == WizardState.Step.PAIRING && content != null) {
            content.post(() -> { refreshWifiStatus(); maybeAutoScan(); });
        }
        if (state != null && state.step() == WizardState.Step.TEST && state.testDone()
                && testOpenBtn != null) {
            testOpenBtn.setText(R.string.test_cta_again);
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

    private void updateHeader() {
        String label = getString(R.string.setup_step_of, state.progressShown(), state.progressTotal());
        progressLabel.setText(label);
        progressBar.setMax(state.progressTotal());
        progressBar.setProgress(state.progressShown());
        progressBar.setContentDescription(label);
    }

    /** Move TalkBack/keyboard focus to the first new step heading after rebuild. */
    private boolean focusHeading(View v) {
        if (v instanceof TextView && ((TextView) v).isAccessibilityHeading()) {
            v.setFocusable(true);
            return v.requestFocus();
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                if (focusHeading(g.getChildAt(i))) return true;
            }
        }
        return false;
    }

    private void showStep() {
        bleScan.stop();
        unregisterWifi();
        pairStatus = null;
        pairWifiStatus = null;
        pairScanBtn = null;
        pairSsidField = null;
        pairPasswordField = null;
        pairJoinBtn = null;
        pairManual = null;
        pairManualToggle = null;
        pairDevices = null;
        testOpenBtn = null;
        lastScanDevices = new ArrayList<>();
        content.removeAllViews();
        updateHeader();
        switch (state.step()) {
            case WELCOME: showWelcome(); break;
            case PERMISSIONS: showPermissions(); break;
            case SOURCE: showSource(); break;
            case PAIRING: showPairing(); break;
            case TEST: showTest(); break;
            case DONE: showDone(); break;
        }
        addNavRow();
        content.post(() -> focusHeading(content));
    }

    private Button footerButton(String text, View.OnClickListener l, boolean startAligned) {
        Button b = Ui.textButton(this, text, l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMargins(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        b.setLayoutParams(lp);
        b.setGravity(Gravity.CENTER_VERTICAL | (startAligned ? Gravity.START : Gravity.END));
        return b;
    }

    private void addNavRow() {
        footerRow.removeAllViews();
        if (state.canGoBack()) {
            footerRow.addView(footerButton(getString(R.string.common_back),
                v -> goBackSmart(), true));
        }
        // PERMISSIONS already offers "Not now" in-body; the generic Skip would duplicate exits.
        if (state.canSkip() && state.step() != WizardState.Step.PERMISSIONS) {
            footerRow.addView(footerButton(getString(R.string.setup_skip), v -> {
                state.finish();
                prefs.setOnboarded(true);
                persistStep(); showStep();
            }, false));
        }
        footerBox.setVisibility(footerRow.getChildCount() > 0 ? View.VISIBLE : View.GONE);
    }

    // --- steps ---------------------------------------------------------------

    private void showWelcome() {
        content.addView(Ui.title(this, getString(R.string.welcome_title)));
        content.addView(Ui.body(this, getString(R.string.welcome_body)));
        content.addView(Ui.primaryButton(this, getString(R.string.welcome_cta), v -> {
            state.next(); persistStep(); showStep();
        }));
    }

    private void showPermissions() {
        content.addView(Ui.title(this, getString(R.string.perm_title)));
        content.addView(Ui.body(this, getString(R.string.perm_body)));
        content.addView(Ui.primaryButton(this, getString(R.string.perm_cta),
            v -> requestNearbyPermissions(false)));
        content.addView(Ui.textButton(this, getString(R.string.perm_without), v -> {
            state.next(); persistStep(); showStep();
        }));
        content.addView(Ui.caption(this, getString(R.string.perm_footnote)));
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

    private RadioButton sourceOption(RadioGroup group, int id, String text) {
        RadioButton rb = new RadioButton(this);
        rb.setId(id);
        rb.setText(text);
        rb.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, DesignTokens.BODY_SP);
        rb.setTextColor(Ui.text(this));
        rb.setMinHeight(Ui.dp(this, 56));
        rb.setPadding(Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12));
        rb.setBackground(Ui.rounded(this, Ui.surfaceAlt(this), Ui.stroke(this), 16f));
        group.addView(rb);
        return rb;
    }

    private void showSource() {
        content.addView(Ui.title(this, getString(R.string.source_title)));
        content.addView(Ui.body(this, getString(R.string.source_body)));
        RadioGroup group = new RadioGroup(this);
        group.setOrientation(LinearLayout.VERTICAL);
        int idCamera = View.generateViewId();
        int idDemo = View.generateViewId();
        sourceOption(group, idCamera, getString(R.string.source_camera));
        sourceOption(group, idDemo, getString(R.string.source_demo));
        // Demo is the safe default (works with no hardware, reversible via Back).
        group.check(state.source() == WizardState.Source.CAMERA ? idCamera : idDemo);
        content.addView(group);
        content.addView(Ui.primaryButton(this, getString(R.string.common_next), v -> {
            if (group.getCheckedRadioButtonId() == idCamera) {
                state.setSource(WizardState.Source.CAMERA);
                state.goTo(WizardState.Step.PAIRING);
            } else {
                state.setSource(WizardState.Source.DEMO);
                prefs.setDemoSeen(true);
                state.goTo(WizardState.Step.TEST);
            }
            persistStep(); showStep();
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

    private void expandManual() {
        if (pairManual != null) pairManual.setVisibility(View.VISIBLE);
        if (pairManualToggle != null) pairManualToggle.setVisibility(View.GONE);
    }

    /** Start scanning automatically when prerequisites are met; otherwise explain what's missing. */
    private void maybeAutoScan() {
        if (state.step() != WizardState.Step.PAIRING || pairScanBtn == null || isDestroyed()) return;
        if (bleScan.isScanning()) return;
        if (!BleScan.hasBle(this)) { setPairStatus(getString(R.string.pair_no_ble)); expandManual(); return; }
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

        LinearLayout card = Ui.card(this);
        TextView t = Ui.body(this, getString(R.string.pair_tutorial_step1));
        t.setPadding(0, 0, 0, 0);
        card.addView(t);
        content.addView(card);

        pairStatus = Ui.status(this);
        content.addView(pairStatus);

        String lastCameraName = s.lastCameraName != null ? s.lastCameraName : s.lastCameraSsid;
        if (lastCameraName != null) {
            content.addView(Ui.caption(this, getString(R.string.pair_last_connected, lastCameraName)));
        }

        if (!isBluetoothOn()) {
            content.addView(Ui.primaryButton(this, getString(R.string.pair_bt_enable),
                v -> requestEnableBluetooth()));
        }

        Button scanBtn = Ui.primaryButton(this, getString(R.string.pair_scan), v -> {
            if (bleScan.isScanning()) {
                bleScan.stop();
                ((Button) v).setText(R.string.pair_scan);
                setPairStatus(lastScanDevices.isEmpty()
                    ? getString(R.string.pair_none)
                    : getString(R.string.pair_found_count, lastScanDevices.size()));
                return;
            }
            if (!BleScan.hasBle(this)) { setPairStatus(getString(R.string.pair_no_ble)); expandManual(); return; }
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

        // Scan results: one large button per device (no nested ListView in the page scroll)
        pairDevices = new LinearLayout(this);
        pairDevices.setOrientation(LinearLayout.VERTICAL);
        pairDevices.setVisibility(View.GONE);
        content.addView(pairDevices);

        // Manual Wi-Fi entry, collapsed until asked for (or auto-expanded as fallback)
        pairManualToggle = Ui.textButton(this, getString(R.string.pair_manual_enter), v -> expandManual());
        content.addView(pairManualToggle);

        pairManual = new LinearLayout(this);
        pairManual.setOrientation(LinearLayout.VERTICAL);
        pairManual.setVisibility(View.GONE);

        pairManual.addView(Ui.caption(this, getString(R.string.pair_ssid_hint)));
        EditText ssid = Ui.field(this, R.string.pair_ssid_hint);
        ssid.setInputType(InputType.TYPE_CLASS_TEXT);
        if (s.lastCameraSsid != null) ssid.setText(s.lastCameraSsid);
        pairSsidField = ssid;
        pairManual.addView(ssid);
        ssid.setOnFocusChangeListener((v, hasFocus) -> { if (!hasFocus) refreshWifiStatus(); });

        pairManual.addView(Ui.caption(this, getString(R.string.pair_password_hint)));
        EditText password = Ui.field(this, R.string.pair_password_hint);
        password.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        password.setImeOptions(EditorInfo.IME_ACTION_DONE);
        pairPasswordField = password;
        pairManual.addView(password);

        pairWifiStatus = Ui.status(this);
        pairManual.addView(pairWifiStatus);

        Button joinBtn = Ui.secondaryButton(this, getString(R.string.pair_join_wifi), v -> {
            String name = ssid.getText().toString().trim();
            if (name.isEmpty()) { ssid.setError(getString(R.string.pair_ssid_required)); ssid.requestFocus(); return; }
            joinCameraWifi(name, password.getText().toString()); // saved only on onAvailable
        });
        pairJoinBtn = joinBtn;
        pairManual.addView(joinBtn);
        password.setOnEditorActionListener((v, actionId, event) -> {
            boolean done = actionId == EditorInfo.IME_ACTION_DONE
                || (event != null && event.getAction() == KeyEvent.ACTION_DOWN
                    && event.getKeyCode() == KeyEvent.KEYCODE_ENTER);
            if (!done) return false;
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
            if (pairJoinBtn != null) pairJoinBtn.performClick();
            return true;
        });
        content.addView(pairManual);

        content.addView(Ui.caption(this, getString(R.string.pair_more_options)));
        content.addView(Ui.textButton(this, getString(R.string.pair_diag),
            v -> startActivity(new Intent(this, DiagnosticsActivity.class))));
        content.addView(Ui.secondaryButton(this, getString(R.string.pair_later), v -> {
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
        pairWifiStatus.setText(ConnectionChecker.describe(this, snap));
    }

    /**
     * Save the picked camera (SSID field wins, else device name as SSID guess),
     * then automatically join the camera Wi-Fi (system dialog confirms).
     * joinCameraWifi advances to TEST on success; failures expand the manual
     * section (SSID prefilled) so only the password may be missing.
     */
    private void selectAndAdvance(BleScan.Device d) {
        String typed = pairSsidField == null ? "" : pairSsidField.getText().toString().trim();
        String ssidGuess = typed.isEmpty() ? BleScan.guessWifiSsid(d.name) : typed;
        prefs.setLastCamera(ssidGuess, d.name, prefs.snapshot().lastManualIp);
        bleScan.stop();
        if (ssidGuess == null || ssidGuess.isEmpty()) {
            expandManual();
            setPairStatus(getString(R.string.pair_ssid_required));
            return;
        }
        if (pairSsidField != null) pairSsidField.setText(ssidGuess);
        String pw = pairPasswordField == null ? "" : pairPasswordField.getText().toString();
        if (pw == null || pw.trim().isEmpty()) {
            // Reuse the passphrase typed once before (same SSID) — automatic
            // like the vendor app; only the first ever join needs typing.
            Settings curPw = prefs.snapshot();
            if (ssidGuess.equals(curPw.lastCameraSsid)
                    && curPw.lastCameraWifiPassword != null) {
                pw = curPw.lastCameraWifiPassword;
            }
        }
        // Android's join dialog cannot find a WPA2-secured AP when the
        // specifier carries no passphrase (verified on device: "No devices
        // found"), and we cannot read the camera's password without the
        // vendor BLE auth protocol. So: secured AP + no typed password ->
        // skip the dead-end dialog, expand manual entry and focus password.
        if ((pw == null || pw.trim().isEmpty())
                && (ssidGuess.endsWith(".OSC") || isSecuredWifi(ssidGuess))) {
            expandManual();
            setPairStatus(getString(R.string.pair_wifi_password_needed));
            if (pairPasswordField != null) {
                // Container was GONE until expandManual() above: defer focus
                // (and IME) so it runs after the visibility change, not in
                // the same frame. Capture the field: showStep() may null it.
                final EditText passwordField = pairPasswordField;
                passwordField.post(() -> {
                    if (pairPasswordField != passwordField || isDestroyed()) return;
                    passwordField.requestFocus();
                    InputMethodManager imm = (InputMethodManager)
                        getSystemService(INPUT_METHOD_SERVICE);
                    if (imm != null) imm.showSoftInput(passwordField, 0);
                });
            }
            return;
        }
        joinCameraWifi(ssidGuess, pw);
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

    private void renderDevices(List<BleScan.Device> devices) {
        if (pairDevices == null) return;
        pairDevices.removeAllViews();
        for (BleScan.Device d : devices) {
            String label = d.name != null ? d.name : d.address;
            int signalLevel = SignalLabel.level(d.rssi);
            String signalWord = getString(signalLevel == 3 ? R.string.pair_signal_strong
                : signalLevel == 2 ? R.string.pair_signal_good : R.string.pair_signal_weak);
            String text = (BleScan.looksLikeCamera(d.name) ? "📷 " : "") + label + "  "
                + SignalLabel.bars(signalLevel) + signalWord;
            Button b = Ui.secondaryButton(this, text, v -> selectAndAdvance(d));
            b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
            b.setContentDescription(label + " (" + d.rssi + " dBm)");
            pairDevices.addView(b);
        }
        pairDevices.setVisibility(devices.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void startBleScan() {
        if (pairScanBtn == null || bleScan.isScanning()) return;
        pairScanBtn.setText(R.string.pair_stop_scan);
        setPairStatus(getString(R.string.pair_scanning));
        final boolean[] failed = {false};
        bleScan.scan(new BleScan.Callback() {
            @Override public void onResults(List<BleScan.Device> devices) {
                lastScanDevices = devices;
                renderDevices(devices);
                if (!devices.isEmpty()) {
                    setPairStatus(getString(R.string.pair_found_count, devices.size()));
                }
            }
            @Override public void onError(String key) {
                failed[0] = true;
                int res;
                if ("bt_off".equals(key)) {
                    res = R.string.pair_bt_off;
                } else if ("no_scanner".equals(key)) {
                    res = R.string.pair_no_ble;
                } else if (key != null && key.startsWith("failed")) {
                    res = R.string.pair_scan_failed;
                } else {
                    res = R.string.pair_none;
                }
                setPairStatus(getString(res));
                if (res == R.string.pair_no_ble || res == R.string.pair_scan_failed) expandManual();
                if (pairScanBtn != null) pairScanBtn.setText(R.string.pair_scan);
            }
            @Override public void onFinished() {
                if (pairScanBtn != null) pairScanBtn.setText(R.string.pair_scan);
                if (failed[0] || isDestroyed()) return;
                if (state.step() != WizardState.Step.PAIRING) return;
                // Auto-select only when exactly one result looks like a camera.
                BleScan.Device only = BleScan.onlyCameraLike(lastScanDevices);
                if (only != null) {
                    selectAndAdvance(only);
                } else if (lastScanDevices.isEmpty()) {
                    setPairStatus(getString(R.string.pair_none));
                    expandManual();
                }
            }
        }, SCAN_MS);
    }

    private void joinCameraWifi(String ssidName, String password) {
        if (connectivity == null) { // minSdk 29: WifiNetworkSpecifier always available
            expandManual();
            setPairStatus(getString(R.string.pair_wifi_denied, ssidName));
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
            expandManual();
            setPairStatus(getString(R.string.pair_wifi_denied, ssidName));
            return;
        }
        NetworkRequest request = new NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .setNetworkSpecifier(specifier)
            .build();
        wifiCallback = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(Network network) {
                // Keep the ephemeral network alive (owned by CameraNetwork)
                // so the camera screen can bind its OSC traffic to it.
                CameraNetwork.adopt(connectivity, wifiCallback, network);
                wifiCallback = null;
                if (pw != null && !pw.trim().isEmpty()) {
                    prefs.setLastCameraWifiPassword(pw);
                    CameraNetwork.suggest(SetupActivity.this, ssidName, pw);
                }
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
                    expandManual();
                    setPairStatus(getString(R.string.pair_wifi_denied, ssidName));
                }});
            }
        };
        try {
            connectivity.requestNetwork(request, wifiCallback, 30_000);
            setPairStatus(getString(R.string.pair_wifi_requested));
        } catch (Exception e) {
            wifiCallback = null;
            expandManual();
            setPairStatus(getString(R.string.pair_wifi_denied, ssidName));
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
        content.addView(Ui.banner(this, getString(R.string.demo_banner), false));
        content.addView(Ui.body(this, getString(R.string.test_body)));
        testOpenBtn = Ui.secondaryButton(this,
            state.testDone() ? getString(R.string.test_cta_again) : getString(R.string.test_cta), v -> {
            state.markTestDone();
            Intent i = new Intent(this, ViewerActivity.class);
            i.putExtra(ViewerActivity.EXTRA_DEMO, true);
            startActivity(i);
        });
        content.addView(testOpenBtn);
        content.addView(Ui.primaryButton(this, getString(R.string.common_next), v -> {
            state.next(); persistStep(); showStep();
        }));
    }

    private void showDone() {
        boolean skipped = state.source() == WizardState.Source.UNSET && !state.testDone();

        TextView check = new TextView(this);
        check.setText("✓");
        check.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 34f);
        check.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        check.setGravity(Gravity.CENTER);
        check.setTextColor(skipped ? Color.WHITE : (Ui.isNight(this) ? 0xFF111418 : Color.WHITE));
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(skipped ? Ui.text3(this) : Ui.success(this));
        check.setBackground(circle);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
            Ui.dp(this, 72), Ui.dp(this, 72));
        clp.gravity = Gravity.CENTER_HORIZONTAL;
        clp.setMargins(0, Ui.dp(this, 16), 0, Ui.dp(this, 16));
        check.setLayoutParams(clp);
        check.setContentDescription(skipped ? getString(R.string.setup_skip) : getString(R.string.done_title));
        content.addView(check);

        TextView t = Ui.title(this, getString(R.string.done_title));
        t.setGravity(Gravity.CENTER);
        content.addView(t);
        TextView b = Ui.body(this, getString(skipped ? R.string.done_skipped_body : R.string.done_body));
        b.setGravity(Gravity.CENTER);
        content.addView(b);
        content.addView(Ui.primaryButton(this, getString(R.string.done_cta), v -> {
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
