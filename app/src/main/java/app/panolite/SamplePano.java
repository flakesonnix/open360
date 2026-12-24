// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;

/**
 * Synthetic equirectangular demo panorama, generated in code (no assets).
 * Convention (pinned by unit tests): bearing 0=N at centre (x=W/2), 180=S at seam.
 */
public final class SamplePano {
    public static final int W = 2048;
    public static final int H = 1024;

    private SamplePano() {}

    public static float xForLon(float lonDeg, int w) { return (lonDeg + 180f) / 360f * w; }
    public static float yForLat(float latDeg, int h) { return (90f - latDeg) / 180f * h; }

    public static Bitmap generate() {
        Bitmap bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        p.setShader(new LinearGradient(0, 0, 0, H / 2f, 0xFF123C8C, 0xFFA5D7FF, Shader.TileMode.CLAMP));
        c.drawRect(0, 0, W, H / 2f, p);
        p.setShader(new LinearGradient(0, H / 2f, 0, H, 0xFF69A569, 0xFF194623, Shader.TileMode.CLAMP));
        c.drawRect(0, H / 2f, W, H, p);
        p.setShader(null);

        p.setColor(0x55FFFFFF);
        for (int lat = -75; lat < 0; lat += 15) {
            for (int lon = -180; lon < 180; lon += 30) {
                if ((((lon + 180) / 30) + ((-lat) / 15)) % 2 != 0) continue;
                c.drawRect(xForLon(lon, W), yForLat(lat + 15, H), xForLon(lon + 30, W), yForLat(lat, H), p);
            }
        }

        p.setColor(0xAAFFFFFF);
        p.setStrokeWidth(2f);
        for (int lon = -180; lon < 180; lon += 30) c.drawLine(xForLon(lon, W), 0, xForLon(lon, W), H, p);
        for (int lat = -60; lat <= 60; lat += 30) {
            if (lat != 0) c.drawLine(0, yForLat(lat, H), W, yForLat(lat, H), p);
        }

        float sx = xForLon(45, W), sy = yForLat(35, H);
        p.setShader(new RadialGradient(sx, sy, 160, 0xFFFFF3B0, 0x00FFF3B0, Shader.TileMode.CLAMP));
        c.drawCircle(sx, sy, 160, p);
        p.setShader(null);
        p.setColor(0xFFFFE27A);
        c.drawCircle(sx, sy, 48, p);
        p.setColor(0xFFFFFBEB);
        c.drawCircle(sx, sy, 28, p);

        p.setColor(Color.WHITE);
        p.setStrokeWidth(6f);
        c.drawLine(0, H / 2f, W, H / 2f, p);

        p.reset();
        p.setAntiAlias(true);
        p.setColor(Color.WHITE);
        p.setTextSize(54f);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextAlign(Paint.Align.CENTER);
        p.setShadowLayer(8, 0, 0, Color.BLACK);
        for (int b = 0; b < 360; b += 30) {
            float lx = (((b + 180) % 360) / 360f) * W;
            String s = b == 0 ? "0° N" : b == 90 ? "90° E" : b == 180 ? "180° S" : b == 270 ? "270° W" : b + "°";
            for (float dx = -W; dx <= W; dx += W) c.drawText(s, lx + dx, H / 2f - 24, p);
        }
        return bmp;
    }
}
