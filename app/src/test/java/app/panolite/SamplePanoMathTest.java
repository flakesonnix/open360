// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import static org.junit.Assert.assertEquals;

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
}
