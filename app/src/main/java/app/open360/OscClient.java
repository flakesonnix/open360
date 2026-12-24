// SPDX-License-Identifier: Apache-2.0
package app.open360;

import android.net.Network;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Minimal client for the Insta360 OSC API (Open Spherical Camera spec,
 * as documented by Insta360Develop for ONE X/X2/R/RS/X3/X4/X5, AP IP
 * 192.168.42.1, HTTP port 80). Read/control only; commands are sent
 * strictly sequentially, status polled at ~1 Hz. Serial numbers are
 * never retained (presence boolean only).
 */
public final class OscClient {

    public static final class OscException extends Exception {
        public final String code;
        public OscException(String code, String message) {
            super(message);
            this.code = code;
        }
    }

    public static final class CameraInfo {
        public String manufacturer;
        public String model;
        public String firmwareVersion;
        public int httpPort = 80;
        public boolean serialPresent = false;
    }

    public static final class OscState {
        public String cardState;
        public double batteryLevel = -1; // 0..1, -1 unknown
    }

    public static final class FileEntry {
        public String name;
        public String fileUrl;
        public long size = -1;
        @Override public String toString() {
            if (size >= 0) return name + "  (" + String.format(java.util.Locale.US, "%.1f MB", size / 1048576.0) + ")";
            return name == null ? "" : name;
        }
    }

    public interface Progress {
        void onProgress(long bytesDone, long bytesTotal);
    }

    /** Streams a file URL (from listFiles results) to out. Returns bytes copied. */
    public long download(String url, java.io.OutputStream out, Progress progress) throws OscException {
        // Only fetch from the camera host we were configured for (no open redirects to other LAN hosts).
        try {
            java.net.URL u = new URL(url);
            java.net.URL base = new URL(baseUrl);
            if (!u.getProtocol().startsWith("http") || !u.getHost().equals(base.getHost())) {
                throw new OscException("bad_url", "file URL host does not match camera: " + u.getHost());
            }
        } catch (OscException e) {
            throw e;
        } catch (Exception e) {
            throw new OscException("bad_url", String.valueOf(e.getMessage()));
        }
        HttpURLConnection conn = null;
        try {
            conn = openHttp(new URL(url));
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestMethod("GET");
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new OscException("http_" + code, "download failed (HTTP " + code + ")");
            long total = conn.getContentLengthLong();
            long done = 0;
            try (InputStream in = conn.getInputStream()) {
                byte[] buf = new byte[65536];
                int n;
                while ((n = in.read(buf)) != -1) {
                    out.write(buf, 0, n);
                    done += n;
                    if (progress != null) progress.onProgress(done, total);
                }
            }
            out.flush();
            return done;
        } catch (OscException e) {
            throw e;
        } catch (Exception e) {
            throw new OscException("io", e.getMessage() == null ? e.toString() : e.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    public static final class CommandResult {
        public String state;
        public String fileUrl;
        public final List<String> fileUrls = new ArrayList<>();
        public final List<FileEntry> entries = new ArrayList<>();
        public int totalEntries = -1;
    }

    private final String baseUrl;
    private final Object reqLock = new Object();
    private long lastInfoMs = 0;
    private volatile Network network;

    /** Bind all traffic to a specific Network (ephemeral camera Wi-Fi). */
    public void setNetwork(Network n) { network = n; }

    private HttpURLConnection openHttp(URL u) throws IOException {
        Network n = network;
        return n != null ? (HttpURLConnection) n.openConnection(u)
                         : (HttpURLConnection) u.openConnection();
    }

    public OscClient(String ip, int port) {
        String clean = Settings.clean(ip);
        this.baseUrl = "http://" + (clean == null ? "192.168.42.1" : clean) + ":" + port;
    }

    public String baseUrl() { return baseUrl; }

    public CameraInfo getInfo() throws OscException {
        synchronized (reqLock) {
            long wait = 1000L - (System.currentTimeMillis() - lastInfoMs);
            if (lastInfoMs != 0 && wait > 0) {
                try { Thread.sleep(wait); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
            JSONObject json = unwrap(getJson("/osc/info"));
            lastInfoMs = System.currentTimeMillis();
            CameraInfo info = new CameraInfo();
            info.manufacturer = json.optString("manufacturer", null);
            info.model = json.optString("model", null);
            info.firmwareVersion = json.optString("firmwareVersion", null);
            info.serialPresent = json.has("serialNumber") && !json.isNull("serialNumber");
            JSONObject endpoints = json.optJSONObject("endpoints");
            if (endpoints != null) info.httpPort = endpoints.optInt("httpPort", 80);
            return info;
        }
    }

    public OscState getState() throws OscException {
        synchronized (reqLock) {
            JSONObject json = unwrap(postJson("/osc/state", new JSONObject()));
            JSONObject state = json.optJSONObject("state");
            OscState out = new OscState();
            if (state != null) {
                out.cardState = state.optString("_cardState", null);
                out.batteryLevel = state.optDouble("batteryLevel", -1);
            }
            return out;
        }
    }

    public JSONObject execute(String name, JSONObject parameters) throws OscException {
        synchronized (reqLock) {
            JSONObject body = new JSONObject();
            try {
                body.put("name", name);
                if (parameters != null) body.put("parameters", parameters);
            } catch (JSONException e) {
                throw new OscException("encode", e.getMessage());
            }
            JSONObject env = postJson("/osc/commands/execute", body);
            return unwrap(env);
        }
    }

    public JSONObject awaitStatus(String id, long timeoutMs) throws OscException {
        long deadline = System.currentTimeMillis() + timeoutMs;
        while (System.currentTimeMillis() < deadline) {
            JSONObject env;
            synchronized (reqLock) {
                JSONObject body = new JSONObject();
                try { body.put("id", id); } catch (JSONException ignored) {}
                env = postJson("/osc/commands/status", body);
            }
            if ("error".equals(env.optString("state"))) throw errorOf(env);
            if (!"inProgress".equals(env.optString("state"))) return env;
            try { Thread.sleep(1000); } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new OscException("interrupted", "polling interrupted");
            }
        }
        throw new OscException("timeout", "status polling timed out");
    }

    public CommandResult getOptions(String... names) throws OscException {
        JSONObject params = new JSONObject();
        JSONArray arr = new JSONArray();
        for (String n : names) arr.put(n);
        try { params.put("optionNames", arr); } catch (JSONException e) { throw new OscException("encode", e.getMessage()); }
        JSONObject env = execute("camera.getOptions", params);
        return toResult(env);
    }

    public CommandResult setCaptureMode(String mode) throws OscException {
        JSONObject options = new JSONObject();
        try { options.put("captureMode", mode); } catch (JSONException e) { throw new OscException("encode", e.getMessage()); }
        JSONObject params = new JSONObject();
        try { params.put("options", options); } catch (JSONException e) { throw new OscException("encode", e.getMessage()); }
        return toResult(execute("camera.setOptions", params));
    }

    public CommandResult takePicture() throws OscException {
        JSONObject env = execute("camera.takePicture", null);
        if ("inProgress".equals(env.optString("state"))) {
            String id = env.optString("id", null);
            if (id != null) env = awaitStatus(id, 60_000);
        }
        return toResult(env);
    }

    public CommandResult startCapture() throws OscException {
        JSONObject env = execute("camera.startCapture", null);
        if ("inProgress".equals(env.optString("state"))) {
            String id = env.optString("id", null);
            if (id != null) env = awaitStatus(id, 30_000);
        }
        return toResult(env);
    }

    public CommandResult stopCapture() throws OscException {
        return toResult(execute("camera.stopCapture", null));
    }

    public CommandResult listFiles(String fileType, int entryCount) throws OscException {
        JSONObject params = new JSONObject();
        try {
            params.put("fileType", fileType);
            params.put("entryCount", entryCount);
            // Required by X5 firmware (missingParameter without it); 0 = no thumbnails.
            params.put("maxThumbSize", 0);
        } catch (JSONException e) { throw new OscException("encode", e.getMessage()); }
        return toResult(execute("camera.listFiles", params));
    }

    // --- internals -------------------------------------------------------------

    private static OscException errorOf(JSONObject env) {
        JSONObject err = env.optJSONObject("error");
        String code = err == null ? "error" : err.optString("code", "error");
        String msg = err == null ? "command failed" : err.optString("message", "command failed");
        return new OscException(code, msg);
    }

    private static JSONObject unwrap(JSONObject env) throws OscException {
        if ("error".equals(env.optString("state"))) throw errorOf(env);
        return env;
    }

    private static CommandResult toResult(JSONObject env) {
        CommandResult r = new CommandResult();
        r.state = env.optString("state", null);
        JSONObject results = env.optJSONObject("results");
        if (results == null) return r;
        String fileUrl = results.optString("fileUrl", null);
        if (fileUrl != null && !fileUrl.isEmpty()) r.fileUrl = fileUrl;
        JSONArray urls = results.optJSONArray("fileUrls");
        if (urls != null) {
            for (int i = 0; i < urls.length(); i++) {
                String u = urls.optString(i, null);
                if (u != null && !u.isEmpty()) r.fileUrls.add(u);
            }
        }
        JSONArray entries = results.optJSONArray("entries");
        if (entries != null) {
            for (int i = 0; i < entries.length(); i++) {
                JSONObject e = entries.optJSONObject(i);
                if (e == null) continue;
                FileEntry fe = new FileEntry();
                fe.name = e.optString("name", null);
                fe.fileUrl = firstNonEmpty(e.optString("fileUrl", null), e.optString("_localFileUrl", null));
                fe.size = e.optLong("size", -1);
                r.entries.add(fe);
            }
        }
        if (results.has("totalEntries")) r.totalEntries = results.optInt("totalEntries", -1);
        return r;
    }

    private static String firstNonEmpty(String a, String b) {
        return (a != null && !a.isEmpty()) ? a : b;
    }

    private JSONObject getJson(String path) throws OscException {
        return request("GET", path, null);
    }

    private JSONObject postJson(String path, JSONObject body) throws OscException {
        return request("POST", path, body);
    }

    private JSONObject request(String method, String path, JSONObject body) throws OscException {
        HttpURLConnection conn = null;
        try {
            conn = openHttp(new URL(baseUrl + path));
            conn.setConnectTimeout(3000);
            conn.setReadTimeout(15000);
            conn.setInstanceFollowRedirects(false);
            conn.setUseCaches(false);
            conn.setRequestMethod(method);
            conn.setRequestProperty("Accept", "application/json");
            conn.setRequestProperty("X-XSRF-Protected", "1");
            if (body != null) {
                byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json;charset=utf-8");
                conn.setRequestProperty("Content-Length", String.valueOf(bytes.length));
                try (OutputStream out = conn.getOutputStream()) {
                    out.write(bytes);
                }
            }
            int code = conn.getResponseCode();
            String text = readBody(conn, code);
            if (text == null || text.trim().isEmpty()) {
                throw new OscException("http_" + code, "empty response (HTTP " + code + ")");
            }
            try {
                return new JSONObject(text);
            } catch (JSONException e) {
                throw new OscException("http_" + code, "non-JSON response (HTTP " + code + ")");
            }
        } catch (OscException e) {
            throw e;
        } catch (Exception e) {
            throw new OscException("io", e.getMessage() == null ? e.toString() : e.getMessage());
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String readBody(HttpURLConnection conn, int code) throws Exception {
        InputStream in = (code >= 200 && code < 400) ? conn.getInputStream() : conn.getErrorStream();
        if (in == null) return "";
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            char[] buf = new char[2048];
            int n;
            while (sb.length() < 65536 && (n = r.read(buf)) != -1) sb.append(buf, 0, n);
        }
        return sb.toString();
    }
}
