// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanResult;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Minimal framework-only BLE scan for camera discovery. No connection performed here. */
public final class BleScan {
    public static final class Device {
        public final String name;
        public final String address;
        public final int rssi;
        Device(String name, String address, int rssi) {
            // Advertised names are attacker-controlled bytes: strip controls, cap length.
            String clean = null;
            if (name != null) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < name.length() && sb.length() < 64; i++) {
                    char c = name.charAt(i);
                    if (c >= 0x20 && c != 0x7F) sb.append(c);
                }
                clean = sb.toString().trim();
                if (clean.isEmpty()) clean = null;
            }
            this.name = clean; this.address = address; this.rssi = rssi;
        }
        @Override public String toString() {
            return (name == null || name.isEmpty() ? address : name) + "  (" + address + ", " + rssi + " dBm)";
        }
    }

    /**
     * Heuristic: does an advertised BLE name look like a camera?
     * Pure logic (unit-testable). Camera names are model prefix + serial
     * suffix (e.g. "X5 AB12CD", "GO 3 ABC123") per reference-app strings.
     * Used only to auto-select when exactly one match was found.
     */
    public static boolean looksLikeCamera(String name) {
        if (name == null) return false;
        String n = name.trim().toUpperCase(java.util.Locale.ROOT);
        if (n.isEmpty()) return false;
        String[] hints = {"X5", "X6", "X4", "X3", "X2", "ONE", "GO 2", "GO2", "GO 3", "GO3",
            "GO ULTRA", "ACE", "SPHERE", "LUNA", "INSTA", "RS", "CAMERA"};
        for (String h : hints) if (n.contains(h)) return true;
        return false;
    }

    /**
     * Guess the camera Wi-Fi SSID from its BLE name. Verified on a real X5:
     * BLE name "X5 8HJ96U" -> AP SSID "X5 8HJ96U.OSC" (observed in Wi-Fi scan).
     * Pure logic, unit-tested.
     */
    public static String guessWifiSsid(String bleName) {
        if (bleName == null) return null;
        String n = bleName.trim();
        if (n.isEmpty()) return null;
        if (n.toUpperCase(java.util.Locale.ROOT).endsWith(".OSC")) return n;
        return looksLikeCamera(n) ? n + ".OSC" : n;
    }

    /**
     * Returns the single camera-like device from a scan result list, or null
     * when there are zero or multiple matches (auto-select safety rule).
     * Pure logic over already-collected results, unit-tested.
     */
    public static Device onlyCameraLike(List<Device> devices) {
        if (devices == null) return null;
        Device only = null;
        int count = 0;
        for (Device d : devices) {
            if (d != null && looksLikeCamera(d.name)) {
                only = d;
                count++;
            }
        }
        return count == 1 ? only : null;
    }

    public interface Callback {
        void onResults(List<Device> devices);
        void onError(String messageKey); // "bt_off" | "no_scanner" | "failed:<code>"
        void onFinished();
    }

    private final Context ctx;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private BluetoothLeScanner scanner;
    private ScanCallback activeCallback;
    private boolean scanning = false;
    private int generation = 0;

    public BleScan(Context ctx) { this.ctx = ctx.getApplicationContext(); }

    public static boolean hasBle(Context ctx) {
        return ctx.getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE);
    }

    public static String[] requiredPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return new String[]{
                android.Manifest.permission.BLUETOOTH_SCAN,
                android.Manifest.permission.BLUETOOTH_CONNECT
            };
        }
        return new String[]{android.Manifest.permission.ACCESS_FINE_LOCATION};
    }

    public static boolean hasPermissions(Context ctx) {
        for (String p : requiredPermissions()) {
            if (ctx.checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) return false;
        }
        return true;
    }

    @SuppressLint("MissingPermission")
    public void scan(Callback cb, long timeoutMs) {
        stop();
        BluetoothManager bm = (BluetoothManager) ctx.getSystemService(Context.BLUETOOTH_SERVICE);
        BluetoothAdapter adapter = bm == null ? null : bm.getAdapter();
        if (adapter == null || !adapter.isEnabled()) { cb.onError("bt_off"); cb.onFinished(); return; }
        scanner = adapter.getBluetoothLeScanner();
        if (scanner == null) { cb.onError("no_scanner"); cb.onFinished(); return; }

        final int gen = ++generation;
        Map<String, Device> found = new LinkedHashMap<>();
        activeCallback = new ScanCallback() {
            @Override public void onScanResult(int type, ScanResult result) {
                if (gen != generation) return;
                String addr = result.getDevice().getAddress();
                String name = null;
                try { name = result.getDevice().getName(); } catch (SecurityException ignored) {}
                if (name == null && result.getScanRecord() != null) name = result.getScanRecord().getDeviceName();
                found.put(addr, new Device(name, addr, result.getRssi()));
                List<Device> copy = new ArrayList<>(found.values());
                handler.post(() -> { if (gen == generation) cb.onResults(copy); });
            }
            @Override public void onScanFailed(int errorCode) {
                handler.post(() -> {
                    if (gen != generation) return;
                    generation++; // single-finish: cancel pending timeout runnable
                    handler.removeCallbacksAndMessages(null);
                    scanning = false;
                    cb.onError("failed:" + errorCode);
                    cb.onFinished();
                });
            }
        };
        scanning = true;
        try {
            scanner.startScan(activeCallback);
        } catch (SecurityException | IllegalStateException e) {
            scanning = false;
            cb.onError("failed:-1");
            cb.onFinished();
            return;
        }
        handler.postDelayed(() -> {
            if (gen != generation) return; // superseded/stopped scan must not kill a newer one
            stop();
            cb.onFinished();
        }, timeoutMs);
    }

    @SuppressLint("MissingPermission") // best-effort stop; SecurityException caught below
    public void stop() {
        generation++;
        handler.removeCallbacksAndMessages(null);
        if (scanning && scanner != null && activeCallback != null) {
            try { scanner.stopScan(activeCallback); } catch (Exception ignored) {}
        }
        scanning = false;
        activeCallback = null;
    }

    public boolean isScanning() { return scanning; }
}
