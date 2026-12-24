// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.app.Activity;
import android.graphics.Typeface;
import android.net.Network;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Vendor-style device-info page. Connection facts come from saved prefs and
 * a live Wi-Fi verdict; model/firmware/battery/card are filled only from a
 * live OSC reply — unreachable camera leaves honest dashes plus a hint.
 */
public final class DeviceInfoActivity extends Activity {
    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private TextView modelValue;
    private TextView manufacturerValue;
    private TextView firmwareValue;
    private TextView batteryValue;
    private TextView cardValue;
    private TextView hintView;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Settings prefs = new PrefsStore(this).snapshot();
        String ip = prefs.lastManualIp != null ? prefs.lastManualIp : "192.168.42.1";

        LinearLayout root = Ui.screen(this);
        root.addView(Ui.topBar(this, getString(R.string.deviceinfo_title), v -> finish()));

        root.addView(Ui.sectionLabel(this, getString(R.string.deviceinfo_connection)));
        LinearLayout connectionCard = Ui.card(this);
        addRow(connectionCard, R.string.diag_row_wifi,
            prefs.lastCameraSsid != null ? prefs.lastCameraSsid : "—");
        addRow(connectionCard, R.string.camera_address_label, ip);
        addRow(connectionCard, R.string.deviceinfo_connection,
            ConnectionChecker.describe(this,
                ConnectionChecker.check(this, prefs.lastCameraSsid)));
        root.addView(connectionCard);

        root.addView(Ui.sectionLabel(this, getString(R.string.deviceinfo_camera_section)));
        LinearLayout cameraCard = Ui.card(this);
        modelValue = addRow(cameraCard, R.string.deviceinfo_model,
            DeviceInfoFormatter.unknownDash(null));
        manufacturerValue = addRow(cameraCard, R.string.deviceinfo_manufacturer,
            DeviceInfoFormatter.unknownDash(null));
        firmwareValue = addRow(cameraCard, R.string.deviceinfo_firmware,
            DeviceInfoFormatter.unknownDash(null));
        batteryValue = addRow(cameraCard, R.string.deviceinfo_battery,
            DeviceInfoFormatter.unknownDash(null));
        cardValue = addRow(cameraCard, R.string.deviceinfo_card,
            DeviceInfoFormatter.unknownDash(null));
        root.addView(cameraCard);

        hintView = Ui.caption(this, getString(R.string.deviceinfo_not_connected_hint));
        hintView.setVisibility(View.GONE);
        root.addView(hintView);

        root.addView(Ui.secondaryButton(this, getString(R.string.common_back), v -> finish()));

        ScrollView scroll = Ui.scroll(this, root);
        Ui.edgeToEdge(this, scroll);
        setContentView(scroll);

        fetch(ip);
    }

    private void fetch(final String ip) {
        exec.execute(() -> {
            try {
                OscClient client = new OscClient(ip, 80);
                Network bound = CameraNetwork.network();
                if (bound != null) client.setNetwork(bound);
                OscClient.CameraInfo info = client.getInfo();
                OscClient.OscState state = client.getState();
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    modelValue.setText(DeviceInfoFormatter.unknownDash(info.model));
                    manufacturerValue.setText(DeviceInfoFormatter.unknownDash(info.manufacturer));
                    firmwareValue.setText(DeviceInfoFormatter.unknownDash(info.firmwareVersion));
                    batteryValue.setText(DeviceInfoFormatter.batteryLabel(state.batteryLevel));
                    cardValue.setText(DeviceInfoFormatter.unknownDash(state.cardState));
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isDestroyed()) return;
                    hintView.setVisibility(View.VISIBLE);
                });
            }
        });
    }

    private TextView addRow(LinearLayout card, int labelRes, String initialValue) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int padV = Ui.dp(this, 6);
        row.setPadding(0, padV, 0, padV);

        TextView label = new TextView(this);
        label.setText(labelRes);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        label.setTextColor(Ui.text3(this));
        label.setLayoutParams(new LinearLayout.LayoutParams(Ui.dp(this, 120),
            ViewGroup.LayoutParams.WRAP_CONTENT));
        row.addView(label);

        TextView value = new TextView(this);
        value.setText(initialValue);
        value.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f);
        value.setTextColor(Ui.text(this));
        value.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        value.setLayoutParams(new LinearLayout.LayoutParams(0,
            ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(value);

        card.addView(row);
        return value;
    }

    @Override protected void onDestroy() {
        exec.shutdownNow();
        super.onDestroy();
    }
}
