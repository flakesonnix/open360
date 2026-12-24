// SPDX-License-Identifier: Apache-2.0
package app.panolite;

import android.graphics.Bitmap;
import android.graphics.SurfaceTexture;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.view.Surface;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.ShortBuffer;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Inverted-sphere equirect viewer. Two texture sources:
 *  - BITMAP: a decoded still image uploaded as a regular 2D texture.
 *  - OES: SurfaceTexture fed by MediaPlayer (video), sampled via samplerExternalOES.
 */
public final class SphereRenderer implements GLSurfaceView.Renderer {
    public interface Listener {
        void onVideoSurfaceReady(Surface surface);
        void onFrameAvailable();
    }

    public enum Mode { BITMAP, OES }

    private static final String VSH =
        "attribute vec4 aPos;\n" +
        "attribute vec2 aUv;\n" +
        "uniform mat4 uMVP;\n" +
        "uniform mat4 uTexM;\n" +
        "varying vec2 vUv;\n" +
        "void main(){ gl_Position = uMVP * aPos; vUv = (uTexM * vec4(aUv, 0.0, 1.0)).xy; }\n";

    private static final String FSH_2D =
        "precision mediump float;\n" +
        "varying vec2 vUv;\n" +
        "uniform sampler2D uSrc;\n" +
        "void main(){ gl_FragColor = texture2D(uSrc, vUv); }\n";

    private static final String FSH_OES =
        "#extension GL_OES_EGL_image_external : enable\n" +
        "precision mediump float;\n" +
        "varying vec2 vUv;\n" +
        "uniform samplerExternalOES uSrc;\n" +
        "void main(){ gl_FragColor = texture2D(uSrc, vUv); }\n";

    private final Listener listener;
    private final Mode mode;
    private Bitmap bitmap; // BITMAP mode only; uploaded once
    private boolean bitmapUploaded = false;

    private int prog = 0;
    private int texId = 0;
    private int maxTexSize = 2048; // queried in onSurfaceCreated (GL thread)
    private SurfaceTexture surfaceTexture;
    private FloatBuffer posBuf, uvBuf;
    private ShortBuffer idxBuf;
    private int indexCount = 0;
    private final float[] proj = Matrix.identity();
    private final float[] texM = Matrix.identity();
    private int viewW = 1, viewH = 1;

    public volatile float yaw = 0f;
    public volatile float pitch = 0f;
    public volatile float fovYDeg = 85f;
    private volatile boolean projDirty = true;

    public SphereRenderer(Listener listener, Mode mode, Bitmap bitmap) {
        this.listener = listener;
        this.mode = mode;
        this.bitmap = bitmap;
    }

    public void setBitmap(Bitmap b) {
        this.bitmap = b;
        this.bitmapUploaded = false;
    }

    public float[] projectionForTest() { return proj.clone(); }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        bitmapUploaded = false; // EGL context recreated: previous texture IDs are invalid
        int[] maxTex = new int[1];
        GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxTex, 0);
        if (maxTex[0] > 0) maxTexSize = maxTex[0];
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glFrontFace(GLES20.GL_CW); // inside-out sphere
        GLES20.glDisable(GLES20.GL_CULL_FACE);

        int[] tex = new int[1];
        GLES20.glGenTextures(1, tex, 0);
        texId = tex[0];
        int target = mode == Mode.OES ? GLES11Ext.GL_TEXTURE_EXTERNAL_OES : GLES20.GL_TEXTURE_2D;
        GLES20.glBindTexture(target, texId);
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR);
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);

        prog = buildProgram(mode == Mode.OES ? FSH_OES : FSH_2D);
        buildSphere(64, 32);

        if (mode == Mode.OES) {
            surfaceTexture = new SurfaceTexture(texId);
            surfaceTexture.setOnFrameAvailableListener(st -> {
                if (listener != null) listener.onFrameAvailable();
            });
            if (listener != null) listener.onVideoSurfaceReady(new Surface(surfaceTexture));
        } else {
            uploadBitmapIfNeeded(target);
        }
    }

    private void uploadBitmapIfNeeded(int target) {
        if (bitmapUploaded || bitmap == null || bitmap.isRecycled()) return;
        // Downscale (pow2 halving) until within this device's texture limit.
        // Renderer owns the bitmap; recycle superseded copies.
        while (bitmap.getWidth() > maxTexSize || bitmap.getHeight() > maxTexSize) {
            int nw = Math.max(1, bitmap.getWidth() / 2);
            int nh = Math.max(1, bitmap.getHeight() / 2);
            Bitmap scaled = Bitmap.createScaledBitmap(bitmap, nw, nh, true);
            if (scaled == bitmap) break;
            Bitmap old = bitmap;
            bitmap = scaled;
            old.recycle();
        }
        android.opengl.GLUtils.texImage2D(target, 0, bitmap, 0);
        if (GLES20.glGetError() == GLES20.GL_NO_ERROR) {
            bitmapUploaded = true;
        }
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        viewW = Math.max(1, width);
        viewH = Math.max(1, height);
        GLES20.glViewport(0, 0, viewW, viewH);
        projDirty = true;
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        if (projDirty) {
            float[] p = Matrix.perspective(fovYDeg, (float) viewW / viewH, 0.1f, 10f);
            System.arraycopy(p, 0, proj, 0, 16);
            projDirty = false;
        }
        int target = mode == Mode.OES ? GLES11Ext.GL_TEXTURE_EXTERNAL_OES : GLES20.GL_TEXTURE_2D;
        if (mode == Mode.OES) {
            if (surfaceTexture != null) {
                surfaceTexture.updateTexImage();
                surfaceTexture.getTransformMatrix(texM);
            }
        } else {
            uploadBitmapIfNeeded(target);
            // Flip both texture axes for stills: GLUtils uploads bitmaps with
            // v=0 at the top row, and the interior sphere view mirrors
            // longitude. (Verified on emulator: sky was down, text mirrored.)
            // OES video is unaffected — SurfaceTexture supplies its own matrix.
            java.util.Arrays.fill(texM, 0f);
            texM[0] = -1f; texM[5] = -1f; texM[10] = 1f; texM[15] = 1f;
            texM[12] = 1f; texM[13] = 1f;
        }

        float[] view = Matrix.multiply(Matrix.rotY(yaw), Matrix.rotX(pitch));
        float[] mvp = Matrix.multiply(proj, view);

        GLES20.glClearColor(0f, 0f, 0f, 1f);
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        GLES20.glUseProgram(prog);

        int aPos = GLES20.glGetAttribLocation(prog, "aPos");
        int aUv = GLES20.glGetAttribLocation(prog, "aUv");
        int uMVP = GLES20.glGetUniformLocation(prog, "uMVP");
        int uTexM = GLES20.glGetUniformLocation(prog, "uTexM");
        int uSrc = GLES20.glGetUniformLocation(prog, "uSrc");

        GLES20.glUniformMatrix4fv(uMVP, 1, false, mvp, 0);
        GLES20.glUniformMatrix4fv(uTexM, 1, false, texM, 0);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        GLES20.glBindTexture(target, texId);
        GLES20.glUniform1i(uSrc, 0);

        GLES20.glEnableVertexAttribArray(aPos);
        GLES20.glEnableVertexAttribArray(aUv);
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, posBuf);
        GLES20.glVertexAttribPointer(aUv, 2, GLES20.GL_FLOAT, false, 0, uvBuf);
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, idxBuf);
        GLES20.glDisableVertexAttribArray(aPos);
        GLES20.glDisableVertexAttribArray(aUv);
    }

    public void markProjDirty() { projDirty = true; }

    private void buildSphere(int segments, int rings) {
        int vertsPerRing = segments + 1;
        int vertCount = vertsPerRing * (rings + 1);
        float[] pos = new float[vertCount * 3];
        float[] uv = new float[vertCount * 2];
        int vi = 0;
        for (int r = 0; r <= rings; r++) {
            float lat = (float) (-Math.PI / 2.0 + Math.PI * r / rings); // -90..90 deg in rad
            float cl = (float) Math.sin(lat);
            float sl = (float) Math.cos(lat);
            for (int s = 0; s <= segments; s++) {
                float lon = (float) Math.PI * 2f * s / segments; // 0..2pi
                pos[vi * 3] = sl * (float) Math.sin(lon);
                pos[vi * 3 + 1] = cl;
                pos[vi * 3 + 2] = sl * (float) Math.cos(lon);
                uv[vi * 2] = (float) s / segments;
                uv[vi * 2 + 1] = (float) r / rings;
                vi++;
            }
        }
        short[] idx = new short[segments * rings * 6];
        int ii = 0;
        for (int r = 0; r < rings; r++) {
            for (int s = 0; s < segments; s++) {
                int a = r * vertsPerRing + s;
                int b = a + 1;
                int c = a + vertsPerRing;
                int d = c + 1;
                idx[ii++] = (short) a; idx[ii++] = (short) c; idx[ii++] = (short) b;
                idx[ii++] = (short) b; idx[ii++] = (short) c; idx[ii++] = (short) d;
            }
        }
        indexCount = idx.length;
        posBuf = floatBuffer(pos);
        uvBuf = floatBuffer(uv);
        idxBuf = shortBuffer(idx);
    }

    private static FloatBuffer floatBuffer(float[] data) {
        FloatBuffer b = ByteBuffer.allocateDirect(data.length * 4)
            .order(ByteOrder.nativeOrder()).asFloatBuffer();
        b.put(data); b.position(0);
        return b;
    }

    private static ShortBuffer shortBuffer(short[] data) {
        ShortBuffer b = ByteBuffer.allocateDirect(data.length * 2)
            .order(ByteOrder.nativeOrder()).asShortBuffer();
        b.put(data); b.position(0);
        return b;
    }

    private static int buildProgram(String frag) {
        int vs = compile(GLES20.GL_VERTEX_SHADER, VSH);
        int fs = compile(GLES20.GL_FRAGMENT_SHADER, frag);
        int p = GLES20.glCreateProgram();
        GLES20.glAttachShader(p, vs);
        GLES20.glAttachShader(p, fs);
        GLES20.glLinkProgram(p);
        int[] ok = new int[1];
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) {
            throw new IllegalStateException("GL link failed: " + GLES20.glGetProgramInfoLog(p));
        }
        GLES20.glDeleteShader(vs);
        GLES20.glDeleteShader(fs);
        return p;
    }

    private static int compile(int type, String src) {
        int s = GLES20.glCreateShader(type);
        GLES20.glShaderSource(s, src);
        GLES20.glCompileShader(s);
        int[] ok = new int[1];
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) {
            throw new IllegalStateException("GL compile failed: " + GLES20.glGetShaderInfoLog(s));
        }
        return s;
    }
}
