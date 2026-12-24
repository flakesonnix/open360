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
}
