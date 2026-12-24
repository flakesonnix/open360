// SPDX-License-Identifier: Apache-2.0
package app.panolite;

/** Minimal column-major 4x4 helpers (no android.opengl.Matrix dependency in tests). */
public final class Matrix {
    private Matrix() {}

    public static float[] identity() {
        float[] m = new float[16];
        m[0] = m[5] = m[10] = m[15] = 1f;
        return m;
    }

    /** Perspective projection, OpenGL clip space. fovyDeg vertical FOV. */
    public static float[] perspective(float fovyDeg, float aspect, float near, float far) {
        float f = (float) (1.0 / Math.tan(Math.toRadians(fovyDeg) / 2.0));
        float[] m = new float[16];
        m[0] = f / aspect;
        m[5] = f;
        m[10] = (far + near) / (near - far);
        m[11] = -1f;
        m[14] = (2f * far * near) / (near - far);
        return m;
    }

    public static float[] rotY(float rad) {
        float[] m = identity();
        float c = (float) Math.cos(rad), s = (float) Math.sin(rad);
        m[0] = c; m[8] = s; m[2] = -s; m[10] = c;
        return m;
    }

    public static float[] rotX(float rad) {
        float[] m = identity();
        float c = (float) Math.cos(rad), s = (float) Math.sin(rad);
        m[5] = c; m[9] = -s; m[6] = s; m[10] = c;
        return m;
    }

    /** Returns a*b (column-major). */
    public static float[] multiply(float[] a, float[] b) {
        float[] r = new float[16];
        for (int col = 0; col < 4; col++) {
            for (int row = 0; row < 4; row++) {
                float sum = 0f;
                for (int k = 0; k < 4; k++) {
                    sum += a[k * 4 + row] * b[col * 4 + k];
                }
                r[col * 4 + row] = sum;
            }
        }
        return r;
    }

    public static float wrapPi(float a) {
        double twoPi = Math.PI * 2.0;
        double r = ((a + Math.PI) % twoPi + twoPi) % twoPi - Math.PI;
        return (float) r;
    }
}
