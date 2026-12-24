// SPDX-License-Identifier: Apache-2.0
package app.open360;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class SamplePanoMathTest {
    @Test public void bearingZeroAtCentreSouthAtSeam() {
        assertEquals(1024f, SamplePano.xForLon(0, SamplePano.W), 0.001f);
        assertEquals(0f, SamplePano.xForLon(-180, SamplePano.W), 0.001f);
        assertEquals(2048f, SamplePano.xForLon(180, SamplePano.W), 0.001f);
        assertEquals(1536f, SamplePano.xForLon(90, SamplePano.W), 0.001f);
    }

    @Test public void horizonAtMiddleZenithTopNadirBottom() {
        assertEquals(512f, SamplePano.yForLat(0, SamplePano.H), 0.001f);
        assertEquals(0f, SamplePano.yForLat(90, SamplePano.H), 0.001f);
        assertEquals(1024f, SamplePano.yForLat(-90, SamplePano.H), 0.001f);
    }

    @Test public void sunPosition() {
        assertEquals(1280f, SamplePano.xForLon(45, SamplePano.W), 0.001f);
        assertEquals(312.89f, SamplePano.yForLat(35, SamplePano.H), 0.01f); // (90-35)/180*1024
    }

    @Test public void westAndSouthQuadrants() {
        assertEquals(512f, SamplePano.xForLon(-90, SamplePano.W), 0.001f);
        assertEquals(768f, SamplePano.xForLon(-45, SamplePano.W), 0.001f);
        assertEquals(256f, SamplePano.yForLat(45, SamplePano.H), 0.001f);
        assertEquals(768f, SamplePano.yForLat(-45, SamplePano.H), 0.001f);
    }

    @Test public void customSizesScale() {
        assertEquals(75f, SamplePano.xForLon(90, 100), 0.001f);
        assertEquals(50f, SamplePano.yForLat(45, 200), 0.001f);
        assertEquals(500f, SamplePano.xForLon(0, 1000), 0.001f);
    }

    @Test public void symmetryAroundCentre() {
        for (float lon : new float[]{10f, 45f, 90f, 179f}) {
            assertEquals(SamplePano.W, SamplePano.xForLon(lon, SamplePano.W) + SamplePano.xForLon(-lon, SamplePano.W), 0.01f);
        }
        for (float lat : new float[]{15f, 45f, 89f}) {
            assertEquals(SamplePano.H, SamplePano.yForLat(lat, SamplePano.H) + SamplePano.yForLat(-lat, SamplePano.H), 0.01f);
        }
    }

    @Test public void cornersAndCentre() {
        // Top-left (-180, +90)
        assertEquals(0f, SamplePano.xForLon(-180, SamplePano.W), 0.001f);
        assertEquals(0f, SamplePano.yForLat(90, SamplePano.H), 0.001f);
        // Top-right (+180, +90)
        assertEquals((float) SamplePano.W, SamplePano.xForLon(180, SamplePano.W), 0.001f);
        assertEquals(0f, SamplePano.yForLat(90, SamplePano.H), 0.001f);
        // Bottom-left (-180, -90)
        assertEquals(0f, SamplePano.xForLon(-180, SamplePano.W), 0.001f);
        assertEquals((float) SamplePano.H, SamplePano.yForLat(-90, SamplePano.H), 0.001f);
        // Bottom-right (+180, -90)
        assertEquals((float) SamplePano.W, SamplePano.xForLon(180, SamplePano.W), 0.001f);
        assertEquals((float) SamplePano.H, SamplePano.yForLat(-90, SamplePano.H), 0.001f);
        // Centre (0, 0)
        assertEquals(SamplePano.W / 2f, SamplePano.xForLon(0, SamplePano.W), 0.001f);
        assertEquals(SamplePano.H / 2f, SamplePano.yForLat(0, SamplePano.H), 0.001f);
    }

    @Test public void seamContinuityModuloWidth() {
        // Impl is unwrapped/linear: -180 -> 0 and +180 -> W. Same meridian at the
        // seam, so values are equal modulo W (not equal as floats) for any W > 0.
        for (int w : new int[]{1, 3, 101, SamplePano.W}) {
            float westEdge = SamplePano.xForLon(-180, w);
            float eastEdge = SamplePano.xForLon(180, w);
            assertEquals((float) w, eastEdge - westEdge, 0.001f);
            assertEquals(westEdge % w, eastEdge % w, 0.001f);
        }
        // Periodicity of the unwrapped formula: +360 deg in lon shifts x by exactly W.
        for (float lon : new float[]{-180f, -90f, 0f, 90f, 179f}) {
            assertEquals((float) SamplePano.W,
                    SamplePano.xForLon(lon + 360f, SamplePano.W) - SamplePano.xForLon(lon, SamplePano.W), 0.001f);
        }
    }

    @Test public void unitSizeMapping() {
        assertEquals(0f, SamplePano.xForLon(-180, 1), 0.001f);
        assertEquals(1f, SamplePano.xForLon(180, 1), 0.001f);
        assertEquals(0.5f, SamplePano.xForLon(0, 1), 0.001f);
        assertEquals(0.75f, SamplePano.xForLon(90, 1), 0.001f);
        assertEquals(0.25f, SamplePano.xForLon(-90, 1), 0.001f);
        assertEquals(0f, SamplePano.yForLat(90, 1), 0.001f);
        assertEquals(1f, SamplePano.yForLat(-90, 1), 0.001f);
        assertEquals(0.5f, SamplePano.yForLat(0, 1), 0.001f);
        assertEquals(0.25f, SamplePano.yForLat(45, 1), 0.001f);
        assertEquals(0.75f, SamplePano.yForLat(-45, 1), 0.001f);
    }

    @Test public void oddSizeMapping() {
        assertEquals(50.5f, SamplePano.xForLon(0, 101), 0.001f);
        assertEquals(75.75f, SamplePano.xForLon(90, 101), 0.001f);
        assertEquals(25.25f, SamplePano.xForLon(-90, 101), 0.001f);
        assertEquals(101f, SamplePano.xForLon(180, 101), 0.001f);
        assertEquals(25.5f, SamplePano.yForLat(0, 51), 0.001f);
        assertEquals(12.75f, SamplePano.yForLat(45, 51), 0.001f);
        assertEquals(38.25f, SamplePano.yForLat(-45, 51), 0.001f);
        assertEquals(51f, SamplePano.yForLat(-90, 51), 0.001f);
        assertEquals(499.5f, SamplePano.xForLon(0, 999), 0.001f);
        assertEquals(511.5f, SamplePano.yForLat(0, 1023), 0.001f);
    }

    @Test public void tinyAndOddSizesStayInBounds() {
        // No crash (calls above/below return) and in-range lon/lat stay inside the
        // image extent for every positive size, including 1 and odd dimensions.
        for (int w : new int[]{1, 2, 3, 101, 999}) {
            for (float lon = -180f; lon <= 180f; lon += 45f) {
                float x = SamplePano.xForLon(lon, w);
                assertTrue(x >= 0f && x <= w);
            }
        }
        for (int h : new int[]{1, 2, 3, 51, 1023}) {
            for (float lat = -90f; lat <= 90f; lat += 45f) {
                float y = SamplePano.yForLat(lat, h);
                assertTrue(y >= 0f && y <= h);
            }
        }
    }

    @Test public void xIncreasesLinearlyWithLon() {
        // Positive constant gradient (W/360 per degree): strictly increasing, equal
        // 15-degree steps (W/24) everywhere, for any W > 0.
        for (int w : new int[]{1, 3, 101, SamplePano.W}) {
            float prev = SamplePano.xForLon(-180, w);
            for (float lon = -165f; lon <= 180f; lon += 15f) {
                float x = SamplePano.xForLon(lon, w);
                assertTrue(x > prev);
                assertEquals(w / 24f, x - prev, 0.001f);
                prev = x;
            }
        }
    }

    @Test public void yDecreasesLinearlyWithLat() {
        // Negative constant gradient (-H/180 per degree): strictly decreasing,
        // equal 15-degree steps (H/12) everywhere, for any H > 0.
        for (int h : new int[]{1, 3, 51, SamplePano.H}) {
            float prev = SamplePano.yForLat(-90, h);
            for (float lat = -75f; lat <= 90f; lat += 15f) {
                float y = SamplePano.yForLat(lat, h);
                assertTrue(y < prev);
                assertEquals(h / 12f, prev - y, 0.001f);
                prev = y;
            }
        }
    }
}
