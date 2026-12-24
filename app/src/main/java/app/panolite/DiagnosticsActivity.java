// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.DhcpInfo;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.wifi.WifiManager;
import android.os.Bundle;
import android.text.InputType;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Honest camera probing: candidates tried, results shown verbatim. No pairing/control. */
public final class DiagnosticsActivity extends Activity {
    private PrefsStore prefs;
    private TextView reportView;
    private EditText ipField;
    private Button probeBtn;
    private final ExecutorService exec = Executors.newSingleThreadExecutor();
    private volatile boolean probing = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        prefs = new PrefsStore(this);
        Settings s = prefs.snapshot();

        LinearLayout root = Ui.screen(this);
        root.addView(Ui.title(this, getString(R.string.diag_title)));
        root.addView(Ui.body(this, getString(R.string.diag_intro)));

        ipField = new EditText(this);
        ipField.setHint(R.string.diag_ip_hint);
        ipField.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        if (s.lastManualIp != null) ipField.setText(s.lastManualIp);
        root.addView(ipField);

        probeBtn = Ui.button(this, getString(R.string.diag_probe), v -> startProbe());
        root.addView(probeBtn);

        Button copyBtn = Ui.button(this, getString(R.string.common_copy_report), v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText("panolite-diagnostics", reportView.getText()));
                Toast.makeText(this, R.string.diag_copied, Toast.LENGTH_SHORT).show();
            }
        });
        root.addView(copyBtn);

        reportView = new TextView(this);
        reportView.setTextSize(13);
        reportView.setTextIsSelectable(true);
        root.addView(reportView);
        reportView.setText(radioSummary());

        ScrollView scroll = new ScrollView(this);
        scroll.addView(root);
        setContentView(scroll);
    }

    @Override protected void onDestroy() {
        exec.shutdownNow();
        super.onDestroy();
    }

    private String radioSummary() {
        StringBuilder sb = new StringBuilder("PanoLite diagnostics\n");
        WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
        sb.append("wifi_enabled=").append(wm != null && wm.isWifiEnabled()).append('\n');
        BluetoothManager bm = (BluetoothManager) getSystemService(BLUETOOTH_SERVICE);
        BluetoothAdapter ba = bm == null ? null : bm.getAdapter();
        sb.append("bluetooth_enabled=").append(ba != null && ba.isEnabled()).append('\n');
        sb.append("ble_permissions_granted=").append(BleScan.hasPermissions(this)).append('\n');
        String gw = gatewayIp();
        sb.append("gateway=").append(gw == null ? "-" : gw).append('\n');
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (cm != null) {
            Network active = cm.getActiveNetwork();
            if (active != null) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(active);
                sb.append("active_transport_wifi=").append(caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)).append('\n');
            }
        }
        ConnectionChecker.Snapshot snap = ConnectionChecker.check(this, prefs.snapshot().lastCameraSsid);
        sb.append("wifi_check=").append(ConnectionChecker.describe(this, snap)).append('\n');
        sb.append("note=addresses/ports are unverified candidates until tested on real hardware\n");
        return sb.toString();
    }

    private String gatewayIp() {
        try {
            WifiManager wm = (WifiManager) getApplicationContext().getSystemService(WIFI_SERVICE);
            if (wm != null) {
                DhcpInfo d = wm.getDhcpInfo();
                if (d != null && d.gateway != 0) return intToIp(d.gateway);
            }
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            Network active = cm == null ? null : cm.getActiveNetwork();
            if (active != null) {
                LinkProperties lp = cm.getLinkProperties(active);
                if (lp != null) {
                    for (android.net.RouteInfo r : lp.getRoutes()) {
                        if (r.getGateway() != null && !r.getGateway().toString().equals("\0")) {
                            return r.getGateway().getHostAddress();
                        }
                    }
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    private static String intToIp(int ip) {
        return (ip & 0xff) + "." + ((ip >> 8) & 0xff) + "." + ((ip >> 16) & 0xff) + "." + ((ip >> 24) & 0xff);
    }

    private void startProbe() {
        if (probing) return;
        final String manual = Settings.clean(ipField.getText().toString());
        if (manual != null && !ProbeTargets.isIpv4(manual)) {
            ipField.setError(getString(R.string.diag_ip_invalid));
            ipField.requestFocus();
            return;
        }
        if (manual != null) {
            Settings prev = prefs.snapshot();
            prefs.setLastCamera(prev.lastCameraSsid, prev.lastCameraName, manual);
        }
        probing = true;
        probeBtn.setText(R.string.diag_probing);
        final String base = radioSummary();
        exec.execute(() -> {
            StringBuilder sb = new StringBuilder(base);
            List<String> targets = ProbeTargets.targets(manual, gatewayIp());
            boolean anyOpen = false;
            for (String ip : targets) {
                sb.append("\n== ").append(ip).append(" ==\n");
                for (int port : ProbeTargets.CANDIDATE_PORTS) {
                    String r = probeTcp(ip, port);
                    sb.append("tcp/").append(port).append(' ').append(r).append('\n');
                    if (r.startsWith("open")) anyOpen = true;
                }
                String http = probeHttp(ip);
                if (http != null) {
                    sb.append(http).append('\n');
                    if (!http.contains("blocked")) anyOpen = true;
                }
                String osc = probeOscInfo(ip);
                if (osc != null) {
                    sb.append(osc).append('\n');
                    if (!osc.contains("blocked")) anyOpen = true;
                }
            }
            if (!anyOpen) sb.append('\n').append(getString(R.string.diag_timeout)).append('\n');
            final String out = sb.toString();
            runOnUiThread(() -> {
                reportView.setText(out);
                probeBtn.setText(R.string.diag_probe);
                probing = false;
            });
        });
    }

    private static String probeTcp(String ip, int port) {
        long t0 = System.nanoTime();
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(ip, port), 1200);
            long ms = (System.nanoTime() - t0) / 1_000_000;
            return "open (" + ms + " ms)";
        } catch (Exception e) {
            return "closed/timeout";
        }
    }

    /**
     * Read-only OSC identity check: GET /osc/info (official Insta360 OSC spec:
     * camera AP at 192.168.42.1, HTTP port 80, headers below). Only the
     * manufacturer/model identity fields are extracted; serialNumber and any
     * other fields are never shown or copied.
     */
    private static String probeOscInfo(String ip) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL("http://" + ip + "/osc/info").openConnection();
            conn.setConnectTimeout(1500);
            conn.setReadTimeout(1500);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Content-Type", "application/json;charset=utf-8");
            conn.setRequestProperty("X-XSRF-Protected", "1");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) return "osc GET /osc/info -> " + code;
            StringBuilder body = new StringBuilder();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(
                    conn.getInputStream(), StandardCharsets.UTF_8))) {
                char[] buf = new char[1024];
                int n;
                while (body.length() < 8192 && (n = r.read(buf)) != -1) body.append(buf, 0, n);
            }
            String identity = OscInfoParser.identitySummary(body.toString());
            if (identity != null) return identity;
            return "osc GET /osc/info -> " + code + " (no OSC identity fields)";
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("leartext")) {
                return "osc http blocked: cleartext not permitted for this IP (release build)";
            }
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String probeHttp(String ip) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(ProbeTargets.httpUrl(ip)).openConnection();
            conn.setConnectTimeout(1500);
            conn.setReadTimeout(1500);
            conn.setRequestMethod("GET");
            int code = conn.getResponseCode();
            String snippet = "";
            InputStream in = code >= 200 && code < 400 ? conn.getInputStream() : conn.getErrorStream();
            if (in != null) {
                BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                String first = r.readLine();
                if (first != null) {
                    // Sanitize untrusted LAN response before it lands in a copyable report.
                    String clean = first.replaceAll("[^\\p{Print}]", " ").trim();
                    snippet = clean.length() > 80 ? clean.substring(0, 80) : clean;
                }
                r.close();
            }
            return "http GET / -> " + code + (snippet.isEmpty() ? "" : " \"" + snippet + "\"");
        } catch (Exception e) {
            if (e.getMessage() != null && e.getMessage().contains("leartext")) {
                return "http blocked: cleartext not permitted for this IP (release build; debug builds allow any IP)";
            }
            return null;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
