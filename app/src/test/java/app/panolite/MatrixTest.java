// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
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

    @Test public void identityFullyOnesAndFreshInstance() {
        float[] a = Matrix.identity();
        a[0] = 9f;
        assertEquals(1f, Matrix.identity()[0], 0f);
        assertNotSame(Matrix.identity(), Matrix.identity());
        float[] id = Matrix.identity();
        for (int i = 0; i < 16; i++) {
            float expected = (i % 5 == 0) ? 1f : 0f; // diagonal indices 0,5,10,15
            assertEquals("index " + i, expected, id[i], 0f);
        }
    }

    @Test public void perspectiveHasExpectedTerms() {
        float[] p = Matrix.perspective(90f, 1f, 0.1f, 10f);
        assertEquals(1f, p[0], 1e-4f); // f = 1/tan(45deg) = 1, aspect 1
        assertEquals(1f, p[5], 1e-4f);
        assertEquals(-1f, p[11], 1e-6f);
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

    @Test public void perspectiveDepthTermsAndZeroTerms() {
        float[] p = Matrix.perspective(90f, 1f, 0.1f, 10f);
        assertEquals(-1.020202f, p[10], 1e-5f); // (far+near)/(near-far)
        assertEquals(-0.202020f, p[14], 1e-5f); // 2*far*near/(near-far)
        for (int i : new int[]{1, 2, 3, 4, 6, 7, 8, 9, 12, 13, 15}) {
            assertEquals("index " + i, 0f, p[i], 1e-6f);
        }
    }

    @Test public void rotY90MapsZToX() {
        float[] m = Matrix.rotY((float) (Math.PI / 2));
        // column-major: multiplying (0,0,1) gives (m[8], m[9], m[10]) = (sin, 0, cos)
        assertEquals(1f, m[8], 1e-5f);
        assertEquals(0f, m[9], 1e-5f);
        assertEquals(0f, m[10], 1e-5f);
        assertEquals(-1f, m[2], 1e-5f); // m[2] = -sin
        assertEquals(0f, m[0], 1e-5f);
        assertEquals(1f, m[5], 1e-5f);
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

    @Test public void wrapPiRange() {
        assertEquals(0f, Matrix.wrapPi(0f), 1e-6f);
        assertEquals((float) Math.PI, Math.abs(Matrix.wrapPi((float) Math.PI)), 1e-5f);
        float w = Matrix.wrapPi((float) (3 * Math.PI));
        assertTrue(w >= -(float) Math.PI - 1e-4f && w <= (float) Math.PI + 1e-4f);
        assertEquals((float) (Math.PI / 2), Matrix.wrapPi((float) (Math.PI / 2 + 2 * Math.PI)), 1e-4f);
    }

    @Test public void wrapPiNegativeAndSeam() {
        // Boundary sign is float-implementation detail (pi and -pi are the same angle).
        assertEquals((float) Math.PI, Math.abs(Matrix.wrapPi((float) Math.PI)), 1e-4f);
        assertEquals((float) Math.PI, Math.abs(Matrix.wrapPi(-(float) Math.PI)), 1e-4f);
        assertEquals(-(float) Math.PI + 0.1f, Matrix.wrapPi((float) Math.PI + 0.1f), 1e-4f);
        assertEquals((float) (Math.PI / 2), Matrix.wrapPi((float) (-3 * Math.PI / 2)), 1e-4f);
        assertEquals(-(float) (Math.PI / 2), Matrix.wrapPi((float) (-Math.PI / 2 - 2 * Math.PI)), 1e-4f); // -pi/2-2pi == -pi/2 (mod 2pi)
    }

    @Test public void multiplyIdentityNeutralAndOrderMatters() {
        float[] a = Matrix.multiply(Matrix.rotY(0.7f), Matrix.rotX(-0.3f));
        assertArrayEquals(a, Matrix.multiply(a, Matrix.identity()), 1e-6f);
        assertArrayEquals(a, Matrix.multiply(Matrix.identity(), a), 1e-6f);
        float[] r90 = Matrix.rotY((float) (Math.PI / 2));
        float[] r180 = Matrix.multiply(r90, r90);
        assertEquals(-1f, r180[0], 1e-5f);
        assertEquals(-1f, r180[10], 1e-5f);
        assertEquals(0f, r180[8], 1e-5f);
        assertEquals(0f, r180[2], 1e-5f);
        // non-commutativity: Ry90*Rx90 != Rx90*Ry90 somewhere
        float[] xy = Matrix.multiply(Matrix.rotY((float) (Math.PI / 2)), Matrix.rotX((float) (Math.PI / 2)));
        float[] yx = Matrix.multiply(Matrix.rotX((float) (Math.PI / 2)), Matrix.rotY((float) (Math.PI / 2)));
        boolean differs = false;
        for (int i = 0; i < 16; i++) if (Math.abs(xy[i] - yx[i]) > 1e-4f) differs = true;
        assertTrue(differs);
    }

    @Test public void yawPitchComposeFinite() {
        float[] v = Matrix.multiply(Matrix.rotY(0.7f), Matrix.rotX(-0.3f));
        assertEquals(16, v.length);
        for (float f : v) assertTrue(Float.isFinite(f));
    }
}
