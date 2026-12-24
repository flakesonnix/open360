// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public final class MatrixTest {
    @Test public void identityTimesIdentityIsIdentity() {
        float[] r = Matrix.multiply(Matrix.identity(), Matrix.identity());
        assertEquals(1f, r[0], 1e-6f);
        assertEquals(1f, r[5], 1e-6f);
        assertEquals(1f, r[10], 1e-6f);
        assertEquals(1f, r[15], 1e-6f);
        assertEquals(0f, r[1], 1e-6f);
    }

    @Test public void perspectiveHasExpectedTerms() {
        float[] p = Matrix.perspective(90f, 1f, 0.1f, 10f);
        assertEquals(1f, p[0], 1e-4f); // f = 1/tan(45deg) = 1, aspect 1
        assertEquals(1f, p[5], 1e-4f);
        assertEquals(-1f, p[11], 1e-6f);
    }

    @Test public void rotY90MapsZToX() {
        float[] m = Matrix.rotY((float) (Math.PI / 2));
        // column-major: multiplying (0,0,1) gives (m[8], m[9], m[10]) = (sin, 0, cos)
        assertEquals(1f, m[8], 1e-5f);
        assertEquals(0f, m[9], 1e-5f);
        assertEquals(0f, m[10], 1e-5f);
    }

    @Test public void wrapPiRange() {
        assertEquals(0f, Matrix.wrapPi(0f), 1e-6f);
        assertEquals((float) Math.PI, Math.abs(Matrix.wrapPi((float) Math.PI)), 1e-5f);
        float w = Matrix.wrapPi((float) (3 * Math.PI));
        assertTrue(w >= -(float) Math.PI - 1e-4f && w <= (float) Math.PI + 1e-4f);
        assertEquals((float) (Math.PI / 2), Matrix.wrapPi((float) (Math.PI / 2 + 2 * Math.PI)), 1e-4f);
    }

    @Test public void perspectiveScalesXByInverseAspectOnly() {
        float[] p = Matrix.perspective(90f, 2f, 0.1f, 10f);
        assertEquals(0.5f, p[0], 1e-4f);
        assertEquals(1f, p[5], 1e-4f);
        p = Matrix.perspective(90f, 0.5f, 0.1f, 10f);
        assertEquals(2f, p[0], 1e-4f);
        assertEquals(1f, p[5], 1e-4f);
        p = Matrix.perspective(60f, 2f, 0.1f, 10f);
        assertEquals(1.73205f, p[5], 1e-4f);
        assertEquals(0.866f, p[0], 1e-4f);
    }

    @Test public void rotX90TermsAndSigns() {
        float[] x = Matrix.rotX((float) (Math.PI / 2));
        assertEquals(0f, x[5], 1e-5f);
        assertEquals(-1f, x[9], 1e-5f);
        assertEquals(1f, x[6], 1e-5f);
        assertEquals(0f, x[10], 1e-5f);
        assertEquals(1f, x[0], 1e-6f);
        assertEquals(1f, x[15], 1e-6f);
    }

    @Test public void yawPitchComposeFinite() {
        float[] v = Matrix.multiply(Matrix.rotY(0.7f), Matrix.rotX(-0.3f));
        for (float f : v) assertTrue(Float.isFinite(f));
    }
}
