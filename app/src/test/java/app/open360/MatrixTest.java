// SPDX-License-Identifier: Apache-2.0
package app.open360;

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

    @Test public void wrapPiEdgeCasesSignedBoundaries() {
        float pi = (float) Math.PI;
        // Impl: ((a+pi)%2pi+2pi)%2pi-pi folds +pi (and odd multiples of pi) to -pi.
        assertEquals(0f, Matrix.wrapPi(0f), 1e-5f);
        assertEquals(-pi, Matrix.wrapPi(pi), 1e-5f);
        assertEquals(pi, Matrix.wrapPi(-pi), 1e-5f);
        assertEquals(-pi, Matrix.wrapPi((float) (3 * Math.PI)), 1e-5f);
        assertEquals(pi, Matrix.wrapPi((float) (-3 * Math.PI)), 1e-5f);
        assertEquals(pi, Math.abs(Matrix.wrapPi(pi)), 1e-5f);
        assertEquals(pi, Math.abs(Matrix.wrapPi(-pi)), 1e-5f);
        assertEquals(pi, Math.abs(Matrix.wrapPi((float) (3 * Math.PI))), 1e-5f);
        assertEquals(pi, Math.abs(Matrix.wrapPi((float) (-3 * Math.PI))), 1e-5f);
        assertEquals(0f, Matrix.wrapPi((float) (2 * Math.PI)), 1e-5f);
        assertEquals(0f, Matrix.wrapPi((float) (-2 * Math.PI)), 1e-5f);
        for (float in : new float[]{0f, pi, -pi, (float) (3 * Math.PI), (float) (-3 * Math.PI)}) {
            float w = Matrix.wrapPi(in);
            assertTrue("wrapPi(" + in + ")=" + w, w >= -pi - 1e-5f && w <= pi + 1e-5f);
        }
    }

    @Test public void perspectiveAspectVariationsFovy90() {
        // fovy 90 => f=1/tan(45deg)=1, so p[0]=1/aspect and p[5]=f=1 for every aspect.
        float[][] cases = {
            {1f, 1f},
            {2f, 0.5f},
            {0.5f, 2f},
            {4f, 0.25f},
            {0.25f, 4f},
            {16f / 9f, 0.5625f},
            {3f, 0.333333f},
            {1.5f, 0.666667f},
        };
        for (float[] c : cases) {
            float[] p = Matrix.perspective(90f, c[0], 0.1f, 10f);
            assertEquals("aspect " + c[0] + " p[0]", c[1], p[0], 1e-5f);
            assertEquals("aspect " + c[0] + " p[5]", 1f, p[5], 1e-5f);
            assertEquals("aspect " + c[0] + " p[11]", -1f, p[11], 1e-5f);
            assertEquals("aspect " + c[0] + " p[10]", -1.020202f, p[10], 1e-5f);
            assertEquals("aspect " + c[0] + " p[14]", -0.202020f, p[14], 1e-5f);
        }
    }

    @Test public void perspectiveAspectVariationsOtherFovys() {
        // fovy 60 => f=1/tan(30deg)=1.732051; p[0]=f/aspect, p[5]=f.
        float[] p = Matrix.perspective(60f, 1f, 0.1f, 10f);
        assertEquals(1.732051f, p[5], 1e-5f);
        assertEquals(1.732051f, p[0], 1e-5f);
        p = Matrix.perspective(60f, 2f, 0.1f, 10f);
        assertEquals(0.866025f, p[0], 1e-5f);
        assertEquals(1.732051f, p[5], 1e-5f);
        p = Matrix.perspective(60f, 0.5f, 0.1f, 10f);
        assertEquals(3.464102f, p[0], 1e-5f);
        p = Matrix.perspective(60f, 3f, 0.1f, 10f);
        assertEquals(0.577350f, p[0], 1e-5f);
        // fovy 120 => f=1/tan(60deg)=0.577350; aspect 2 halves p[0] only.
        p = Matrix.perspective(120f, 2f, 0.1f, 10f);
        assertEquals(0.577350f, p[5], 1e-5f);
        assertEquals(0.288675f, p[0], 1e-5f);
        // fovy 45 => f=1/tan(22.5deg)=2.414214; aspect 2 => p[0]=1.207107.
        p = Matrix.perspective(45f, 2f, 0.1f, 10f);
        assertEquals(2.414214f, p[5], 1e-5f);
        assertEquals(1.207107f, p[0], 1e-5f);
        // Depth terms depend only on near/far, not aspect/fovy.
        assertEquals(-1.020202f, p[10], 1e-5f);
        assertEquals(-0.202020f, p[14], 1e-5f);
    }

    @Test public void rotYKnownValuesAt90Degrees() {
        // cos((float)pi/2)~-4.4e-8~0, sin~1; m[0]=m[10]=c, m[2]=-s, m[8]=s.
        float[] expected = {
            0f, 0f, -1f, 0f,
            0f, 1f, 0f, 0f,
            1f, 0f, 0f, 0f,
            0f, 0f, 0f, 1f,
        };
        float[] m = Matrix.rotY((float) (Math.PI / 2));
        assertArrayEquals(expected, m, 1e-5f);
        assertEquals(-1f, m[2], 1e-5f);
        assertEquals(1f, m[8], 1e-5f);
        assertEquals(0f, m[0], 1e-5f);
        assertEquals(0f, m[10], 1e-5f);
    }

    @Test public void rotXKnownValuesAt90Degrees() {
        // m[5]=m[10]=c~0, m[6]=s~1, m[9]=-s~-1.
        float[] expected = {
            1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f,
            0f, -1f, 0f, 0f,
            0f, 0f, 0f, 1f,
        };
        float[] x = Matrix.rotX((float) (Math.PI / 2));
        assertArrayEquals(expected, x, 1e-5f);
        assertEquals(1f, x[6], 1e-5f);
        assertEquals(-1f, x[9], 1e-5f);
        assertEquals(0f, x[5], 1e-5f);
        assertEquals(0f, x[10], 1e-5f);
    }

    @Test public void multiplyIdentitySpotChecks() {
        float[] id = Matrix.identity();
        assertArrayEquals(Matrix.identity(), Matrix.multiply(id, id), 1e-5f);
        float[] persp = Matrix.perspective(90f, 16f / 9f, 0.1f, 10f);
        assertArrayEquals(persp, Matrix.multiply(persp, Matrix.identity()), 1e-5f);
        assertArrayEquals(persp, Matrix.multiply(Matrix.identity(), persp), 1e-5f);
        float[] rx = Matrix.rotX(0.3f);
        assertArrayEquals(rx, Matrix.multiply(rx, Matrix.identity()), 1e-5f);
        assertArrayEquals(rx, Matrix.multiply(Matrix.identity(), rx), 1e-5f);
        float[] ry = Matrix.rotY(-1.1f);
        assertArrayEquals(ry, Matrix.multiply(ry, Matrix.identity()), 1e-5f);
        assertArrayEquals(ry, Matrix.multiply(Matrix.identity(), ry), 1e-5f);
    }

    @Test public void multiplyCommutativitySpotChecks() {
        float deg = (float) (Math.PI / 180);
        // Same-axis rotations commute and add: Ry(30)*Ry(60)==Ry(60)*Ry(30)==Ry(90).
        float[] y1 = Matrix.multiply(Matrix.rotY(30f * deg), Matrix.rotY(60f * deg));
        float[] y2 = Matrix.multiply(Matrix.rotY(60f * deg), Matrix.rotY(30f * deg));
        assertArrayEquals(y1, y2, 1e-5f);
        assertEquals(0f, y1[0], 1e-5f);
        assertEquals(-1f, y1[2], 1e-5f);
        assertEquals(1f, y1[8], 1e-5f);
        assertEquals(0f, y1[10], 1e-5f);
        // Rx(45)*Rx(45)==Rx(90): m[5]=m[10]=0, m[6]=1, m[9]=-1.
        float[] x = Matrix.multiply(Matrix.rotX(45f * deg), Matrix.rotX(45f * deg));
        assertArrayEquals(Matrix.rotX((float) (Math.PI / 2)), x, 1e-5f);
        assertEquals(0f, x[5], 1e-5f);
        assertEquals(1f, x[6], 1e-5f);
        assertEquals(-1f, x[9], 1e-5f);
        assertEquals(0f, x[10], 1e-5f);
        // Quarter turns squared are half turns.
        float halfPi = (float) (Math.PI / 2);
        float[] ry180 = Matrix.multiply(Matrix.rotY(halfPi), Matrix.rotY(halfPi));
        assertEquals(-1f, ry180[0], 1e-5f);
        assertEquals(0f, ry180[2], 1e-5f);
        assertEquals(0f, ry180[8], 1e-5f);
        assertEquals(-1f, ry180[10], 1e-5f);
        float[] rx180 = Matrix.multiply(Matrix.rotX(halfPi), Matrix.rotX(halfPi));
        assertEquals(-1f, rx180[5], 1e-5f);
        assertEquals(0f, rx180[6], 1e-5f);
        assertEquals(0f, rx180[9], 1e-5f);
        assertEquals(-1f, rx180[10], 1e-5f);
        // Different axes do not commute: pinned entries of Ry90*Rx90 vs Rx90*Ry90.
        float[] xy = Matrix.multiply(Matrix.rotY(halfPi), Matrix.rotX(halfPi));
        float[] yx = Matrix.multiply(Matrix.rotX(halfPi), Matrix.rotY(halfPi));
        assertEquals(-1f, xy[2], 1e-5f);
        assertEquals(1f, xy[4], 1e-5f);
        assertEquals(-1f, xy[9], 1e-5f);
        assertEquals(0f, xy[10], 1e-5f);
        assertEquals(1f, yx[1], 1e-5f);
        assertEquals(1f, yx[6], 1e-5f);
        assertEquals(1f, yx[8], 1e-5f);
        assertEquals(0f, yx[10], 1e-5f);
    }

    @Test public void multiplyAssociativitySpotCheck() {
        float[] a = Matrix.rotY(0.7f);
        float[] b = Matrix.rotX(-0.3f);
        float[] c = Matrix.rotY(1.1f);
        float[] left = Matrix.multiply(Matrix.multiply(a, b), c);
        float[] right = Matrix.multiply(a, Matrix.multiply(b, c));
        assertArrayEquals(left, right, 1e-5f);
        // Also with a perspective factor: (P*Ry)*Rx == P*(Ry*Rx).
        float[] p = Matrix.perspective(90f, 16f / 9f, 0.1f, 10f);
        float[] leftP = Matrix.multiply(Matrix.multiply(p, a), b);
        float[] rightP = Matrix.multiply(p, Matrix.multiply(a, b));
        assertArrayEquals(leftP, rightP, 1e-5f);
        for (float f : left) assertTrue(Float.isFinite(f));
        for (float f : leftP) assertTrue(Float.isFinite(f));
    }
}
