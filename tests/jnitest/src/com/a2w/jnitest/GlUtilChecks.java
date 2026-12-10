package com.a2w.jnitest;

import android.hardware.SyncFence;
import android.mtp.MtpConstants;
import android.mtp.MtpObjectInfo;
import android.opengl.EGL14;
import android.opengl.EGL15;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLExt;
import android.opengl.EGLImage;
import android.opengl.EGLSurface;
import android.opengl.EGLSync;
import android.opengl.ETC1;
import android.opengl.ETC1Util;
import android.opengl.GLDebugHelper;
import android.opengl.GLException;
import android.opengl.Matrix;
import android.opengl.Visibility;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.StringWriter;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import javax.microedition.khronos.egl.EGL10;
import javax.microedition.khronos.opengles.GL;
import javax.microedition.khronos.opengles.GL10;

/** ETC1 textures, visibility tests, matrices, EGL 1.5 syncs and images, the GL debug wrappers; MTP's types. */
final class GlUtilChecks {
  private GlUtilChecks() {}

  static void run(MainActivity t) {
    t.runOnUiThread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        pass = checks(b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "gl utils", e);
        b.append(' ').append(e);
        pass = false;
      }
      t.check("OpenGL utilities: ETC1, visibility, matrices, EGL 1.5, GL wrappers; MTP types", pass, b.toString());
    });
  }

  private static boolean expect(StringBuilder b, String what, boolean ok) {
    if (!ok) b.append(" [").append(what).append(']');
    return ok;
  }

  private static ByteBuffer direct(int n) { return ByteBuffer.allocateDirect(n).order(ByteOrder.nativeOrder()); }

  private static boolean checks(StringBuilder b) throws Exception {
    boolean ok = true;

    // ---- ETC1: a smooth 8x8 RGB image round-trips closely (one luminance modifier per pixel); PKM headers
    int w = 8, h = 8, stride = w * 3;
    ByteBuffer img = direct(stride * h);
    for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
      img.put(y * stride + x * 3, (byte) (40 + x * 10));
      img.put(y * stride + x * 3 + 1, (byte) (120 + y * 8));
      img.put(y * stride + x * 3 + 2, (byte) 200);
    }
    int encSize = ETC1.getEncodedDataSize(w, h);
    ok &= expect(b, "encoded size " + encSize, encSize == 32 && ETC1.getEncodedDataSize(5, 7) == 32 && ETC1.getEncodedDataSize(4, 4) == 8);
    ByteBuffer enc = direct(encSize);
    ETC1.encodeImage(img, w, h, 3, stride, enc);
    ByteBuffer dec = direct(stride * h);
    ETC1.decodeImage(enc, dec, w, h, 3, stride);
    int maxErr = 0;
    for (int i = 0; i < stride * h; i++) maxErr = Math.max(maxErr, Math.abs((img.get(i) & 0xff) - (dec.get(i) & 0xff)));
    ok &= expect(b, "etc1 round trip error " + maxErr, maxErr <= 20);
    // a solid block: differential base colors 5-bit (24, 12, 6), table 0, modifier +2
    ByteBuffer block = direct(ETC1.DECODED_BLOCK_SIZE), eb = direct(ETC1.ENCODED_BLOCK_SIZE), db = direct(ETC1.DECODED_BLOCK_SIZE);
    for (int i = 0; i < 16; i++) { block.put(i * 3, (byte) 200); block.put(i * 3 + 1, (byte) 100); block.put(i * 3 + 2, (byte) 50); }
    ETC1.encodeImage(block, 4, 4, 3, 12, eb);
    ok &= expect(b, "solid encoding", eb.get(0) == (byte) 0xc0 && eb.get(1) == 0x60 && eb.get(2) == 0x30 && eb.get(3) == 0x02 && eb.get(7) == 0);
    ETC1.decodeBlock(eb, db);
    ok &= expect(b, "solid block " + (db.get(0) & 0xff) + "," + (db.get(1) & 0xff) + "," + (db.get(2) & 0xff),
        (db.get(0) & 0xff) == 200 && (db.get(1) & 0xff) == 101 && (db.get(2) & 0xff) == 51 && (db.get(45) & 0xff) == 200);
    // (the platform's block encoder takes masks up to 15: the first row)
    ETC1.encodeBlock(block, 15, eb);
    try {
      ETC1.encodeBlock(block, 16, eb);
      ok &= expect(b, "mask 16 accepted", false);
    } catch (IllegalArgumentException ex) {
      ok &= expect(b, "mask message", "validPixelMask".equals(ex.getMessage()));
    }
    // RGB 565
    ByteBuffer img565 = direct(4 * 4 * 2), out565 = direct(4 * 4 * 2), e565 = direct(8);
    for (int i = 0; i < 16; i++) img565.putShort(i * 2, (short) ((20 << 11) | (40 << 5) | 10));
    ETC1.encodeImage(img565, 4, 4, 2, 8, e565);
    ETC1.decodeImage(e565, out565, 4, 4, 2, 8);
    int p = out565.getShort(0) & 0xffff;
    ok &= expect(b, "565 pixel " + Integer.toHexString(p), Math.abs((p >> 11) - 20) <= 1 && Math.abs(((p >> 5) & 63) - 40) <= 2 && Math.abs((p & 31) - 10) <= 1);
    ByteBuffer header = direct(ETC1.ETC_PKM_HEADER_SIZE);
    ETC1.formatHeader(header, 5, 7);
    ok &= expect(b, "pkm header", ETC1.isValid(header) && ETC1.getWidth(header) == 5 && ETC1.getHeight(header) == 7
        && header.get(0) == 'P' && header.get(5) == '0' && header.get(9) == 8);
    header.put(0, (byte) 'X');
    ok &= expect(b, "pkm invalid", !ETC1.isValid(header));
    try {
      ETC1.decodeBlock(ByteBuffer.allocate(8), db);
      ok &= expect(b, "heap buffer accepted", false);
    } catch (IllegalArgumentException e) {
      ok &= expect(b, "heap buffer message " + e.getMessage(), "in".equals(e.getMessage()));
    }
    try {
      ETC1.encodeImage(img, w, h, 4, stride, enc);
      ok &= expect(b, "pixel size 4 accepted", false);
    } catch (IllegalArgumentException expected) {
    }
    // ETC1Util: compress, write a PKM stream, read it back
    img.position(0);
    ETC1Util.ETC1Texture tex = ETC1Util.compressTexture(img, w, h, 3, stride);
    ByteArrayOutputStream pkm = new ByteArrayOutputStream();
    ETC1Util.writeTexture(tex, pkm);
    ETC1Util.ETC1Texture back = ETC1Util.createTexture(new ByteArrayInputStream(pkm.toByteArray()));
    ok &= expect(b, "etc1util " + pkm.size() + " " + back.getWidth() + "x" + back.getHeight(),
        pkm.size() == 16 + encSize && back.getWidth() == w && back.getHeight() == h && back.getData().capacity() == encSize
            && back.getData().get(3) == tex.getData().get(3));

    // ---- Visibility: bounding spheres, frustum culling, triangle tests (identity transforms: the unit cube)
    float[] sphere = new float[4];
    Visibility.computeBoundingSphere(new float[] {0, 0, 0, 2, 0, 0, 0, 2, 0, 0, 0, 2}, 0, 4, sphere, 0);
    ok &= expect(b, "bounding sphere " + java.util.Arrays.toString(sphere),
        sphere[0] == 1 && sphere[1] == 1 && sphere[2] == 1 && Math.abs(sphere[3] - (float) Math.sqrt(12) / 2) < 1e-5f);
    float[] id = new float[16];
    Matrix.setIdentityM(id, 0);
    int[] results = new int[4];
    int n = Visibility.frustumCullSpheres(id, 0, new float[] {0, 0, 0, 0.5f, 5, 0, 0, 0.5f, 1.2f, 0, 0, 0.5f, 0, -3, 0, 1}, 0, 4,
        results, 0, 4);
    ok &= expect(b, "cull " + n + " " + results[0] + "," + results[1], n == 2 && results[0] == 0 && results[1] == 2);
    float[] pos = {-0.5f, -0.5f, 0, 0.5f, -0.5f, 0, 0, 0.5f, 0, 3, 3, 0, 4, 3, 0, 3, 4, 0, 0.5f, 0, 0, 3, 0, 0, 0.5f, 0.6f, 0};
    int in = Visibility.visibilityTest(id, 0, pos, 0, new char[] {0, 1, 2}, 0, 3);
    int out = Visibility.visibilityTest(id, 0, pos, 0, new char[] {3, 4, 5}, 0, 3);
    int part = Visibility.visibilityTest(id, 0, pos, 0, new char[] {6, 7, 8}, 0, 3);
    ok &= expect(b, "visibility " + in + "," + out + "," + part, in == 2 && out == 0 && part == 1);
    try {
      Visibility.computeBoundingSphere(new float[3], 0, 0, sphere, 0);
      ok &= expect(b, "zero positions accepted", false);
    } catch (IllegalArgumentException e) {
      ok &= expect(b, "positionsCount message", "positionsCount < 1".equals(e.getMessage()));
    }

    // ---- Matrix: Euler rotations
    float[] e = new float[16], r = new float[16];
    Matrix.setRotateEulerM2(e, 0, 90, 0, 0);
    Matrix.setRotateEulerM(r, 0, 90, 0, 0);   // (around x the two agree; both are setRotateM's transpose)
    float diff = 0;
    for (int i = 0; i < 16; i++) diff = Math.max(diff, Math.abs(e[i] - r[i]));
    ok &= expect(b, "euler " + diff, diff < 1e-5f && e[6] == -1 && e[9] == 1);
    try {
      Matrix.setRotateEulerM2(new float[15], 0, 1, 2, 3);
      ok &= expect(b, "euler short array", false);
    } catch (IllegalArgumentException expected) {
    }
    float[] v = {1, 2, 3, 1}, tv = new float[4], tr = new float[16];
    Matrix.translateM(tr, 0, id, 0, 1, 1, 1);
    Matrix.multiplyMV(tv, 0, tr, 0, v, 0);
    ok &= expect(b, "translate", tv[0] == 2 && tv[1] == 3 && tv[2] == 4 && tv[3] == 1);

    // ---- EGL 1.5 and EGL extensions
    EGLDisplay dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
    int[] ver = new int[2];
    EGL14.eglInitialize(dpy, ver, 0, ver, 1);
    EGLDisplay pd = EGL15.eglGetPlatformDisplay(EGL15.EGL_PLATFORM_ANDROID_KHR, 0, new long[] {EGL14.EGL_NONE}, 0);
    ok &= expect(b, "platform display", dpy.equals(pd));
    EGLDisplay bad = EGL15.eglGetPlatformDisplay(0x1234, 0, new long[] {EGL14.EGL_NONE}, 0);
    ok &= expect(b, "bad platform", EGL15.EGL_NO_DISPLAY.equals(bad) && EGL14.eglGetError() == EGL14.EGL_BAD_PARAMETER);
    EGLSync sync = EGL15.eglCreateSync(dpy, EGL15.EGL_SYNC_FENCE, new long[] {EGL14.EGL_NONE}, 0);
    long[] val = new long[2];
    ok &= expect(b, "sync made", sync != null && !EGL15.EGL_NO_SYNC.equals(sync) && EGL14.eglGetError() == EGL14.EGL_SUCCESS);
    ok &= expect(b, "client wait", EGL15.eglClientWaitSync(dpy, sync, EGL15.EGL_SYNC_FLUSH_COMMANDS_BIT, EGL15.EGL_FOREVER) == EGL15.EGL_CONDITION_SATISFIED);
    ok &= expect(b, "sync attribs", EGL15.eglGetSyncAttrib(dpy, sync, EGL15.EGL_SYNC_STATUS, val, 1) && val[1] == EGL15.EGL_SIGNALED
        && EGL15.eglGetSyncAttrib(dpy, sync, EGL15.EGL_SYNC_TYPE, val, 0) && val[0] == EGL15.EGL_SYNC_FENCE
        && EGL15.eglGetSyncAttrib(dpy, sync, EGL15.EGL_SYNC_CONDITION, val, 0) && val[0] == EGL15.EGL_SYNC_PRIOR_COMMANDS_COMPLETE);
    ok &= expect(b, "wait sync", EGL15.eglWaitSync(dpy, sync, 0));
    ok &= expect(b, "destroy sync", EGL15.eglDestroySync(dpy, sync) && !EGL15.eglDestroySync(dpy, sync)
        && EGL14.eglGetError() == EGL14.EGL_BAD_PARAMETER);
    try {
      EGL15.eglCreateSync(dpy, EGL15.EGL_SYNC_FENCE, null, 0);
      ok &= expect(b, "null attribs accepted", false);
    } catch (IllegalArgumentException ex) {
      ok &= expect(b, "null attribs message", "attrib_list == null".equals(ex.getMessage()));
    }
    EGLSync fence = EGL15.eglCreateSync(dpy, EGLExt.EGL_SYNC_NATIVE_FENCE_ANDROID,
        new long[] {EGLExt.EGL_SYNC_NATIVE_FENCE_FD_ANDROID, EGLExt.EGL_NO_NATIVE_FENCE_FD_ANDROID, EGL14.EGL_NONE}, 0);
    SyncFence sf = EGLExt.eglDupNativeFenceFDANDROID(dpy, fence);
    ok &= expect(b, "native fence", sf != null && !sf.isValid()
        && EGL15.eglGetSyncAttrib(dpy, fence, EGL15.EGL_SYNC_CONDITION, val, 0) && val[0] == EGLExt.EGL_SYNC_NATIVE_FENCE_SIGNALED_ANDROID);
    EGL15.eglDestroySync(dpy, fence);
    EGLConfig[] configs = new EGLConfig[1];
    int[] num = new int[1];
    EGL14.eglChooseConfig(dpy, new int[] {EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE}, 0, configs, 0, 1, num, 0);
    EGLSurface pbuf = EGL14.eglCreatePbufferSurface(dpy, configs[0], new int[] {EGL14.EGL_WIDTH, 16, EGL14.EGL_HEIGHT, 16, EGL14.EGL_NONE}, 0);
    ok &= expect(b, "presentation time", EGLExt.eglPresentationTimeANDROID(dpy, pbuf, 1_000_000L));
    ok &= expect(b, "bind tex image", !EGL14.eglBindTexImage(dpy, pbuf, EGL14.EGL_BACK_BUFFER) && EGL14.eglGetError() == EGL14.EGL_BAD_MATCH);
    try {
      EGL14.eglCopyBuffers(dpy, pbuf, 0);
      ok &= expect(b, "copy buffers", false);
    } catch (UnsupportedOperationException expected) {
    }
    try {
      EGL15.eglCreatePlatformPixmapSurface(dpy, configs[0], ByteBuffer.allocate(4), new long[] {EGL14.EGL_NONE}, 0);
      ok &= expect(b, "pixmap surface", false);
    } catch (UnsupportedOperationException expected) {
    }
    EGLSurface ws = EGL15.eglCreatePlatformWindowSurface(dpy, configs[0], ByteBuffer.allocateDirect(8), new long[] {EGL14.EGL_NONE}, 0);
    ok &= expect(b, "window from buffer", EGL15.EGL_NO_SURFACE.equals(ws) && EGL14.eglGetError() == EGL14.EGL_BAD_NATIVE_WINDOW);
    EGLContext ctx = EGL14.eglCreateContext(dpy, configs[0], EGL14.EGL_NO_CONTEXT, new int[] {EGL14.EGL_NONE}, 0);
    EGLImage image = EGL15.eglCreateImage(dpy, ctx, EGL15.EGL_GL_TEXTURE_2D, 1, new long[] {EGL15.EGL_GL_TEXTURE_LEVEL, 0, EGL14.EGL_NONE}, 0);
    ok &= expect(b, "image", !EGL15.EGL_NO_IMAGE.equals(image) && EGL15.eglDestroyImage(dpy, image) && !EGL15.eglDestroyImage(dpy, image));
    EGLImage noCtx = EGL15.eglCreateImage(dpy, EGL15.EGL_NO_CONTEXT, EGL15.EGL_GL_TEXTURE_2D, 1, new long[] {EGL14.EGL_NONE}, 0);
    ok &= expect(b, "image without context", EGL15.EGL_NO_IMAGE.equals(noCtx) && EGL14.eglGetError() == EGL14.EGL_BAD_CONTEXT);
    EGL14.eglDestroySurface(dpy, pbuf);

    // ---- GL debug wrappers: argument logging, error checks
    GL gl = ((EGL10) javax.microedition.khronos.egl.EGLContext.getEGL()).eglGetCurrentContext().getGL();
    GL10 raw = (GL10) gl;
    for (int i = 0; i < 8 && raw.glGetError() != 0; i++) { }
    StringWriter log = new StringWriter();
    GL10 logged = (GL10) GLDebugHelper.wrap(gl, GLDebugHelper.CONFIG_LOG_ARGUMENT_NAMES, log);
    logged.glClearColor(0.25f, 0.5f, 0.75f, 1f);
    String l = log.toString();
    ok &= expect(b, "gl log " + l.trim(), l.contains("glClearColor(") && l.contains("red=0.25") && l.contains("alpha=1.0"));
    GL10 checked = (GL10) GLDebugHelper.wrap(gl, GLDebugHelper.CONFIG_CHECK_GL_ERROR, null);
    try {
      checked.glEnable(0x1234);
      ok &= expect(b, "gl error unchecked", false);
    } catch (GLException ex) {
      ok &= expect(b, "gl error " + ex.getMessage(), "invalid enum".equals(ex.getMessage()));
    }
    GLException ge = new GLException(GL10.GL_OUT_OF_MEMORY);
    ok &= expect(b, "glexception " + ge.getMessage(), "out of memory".equals(ge.getMessage())
        && "custom".equals(new GLException(GL10.GL_INVALID_VALUE, "custom").getMessage()));

    // ---- MTP: constants and object info builders (no MTP device reaches the page)
    ok &= expect(b, "mtp abstract", MtpConstants.isAbstractObject(MtpConstants.FORMAT_ABSTRACT_AV_PLAYLIST)
        && !MtpConstants.isAbstractObject(MtpConstants.FORMAT_EXIF_JPEG));
    MtpObjectInfo info = new MtpObjectInfo.Builder().setName("pic.jpg").setFormat(MtpConstants.FORMAT_EXIF_JPEG)
        .setCompressedSize(4_000_000_000L).setImagePixWidth(640).setStorageId(0x10001).build();
    ok &= expect(b, "mtp info", "pic.jpg".equals(info.getName()) && info.getFormat() == MtpConstants.FORMAT_EXIF_JPEG
        && info.getCompressedSizeLong() == 4_000_000_000L && info.getImagePixWidth() == 640 && info.getStorageId() == 0x10001);
    try {
      info.getCompressedSize();   // (past an int: the platform's state check)
      ok &= expect(b, "mtp int size", false);
    } catch (IllegalStateException expected) {
    }
    try {
      new MtpObjectInfo.Builder().setCompressedSize(5_000_000_000L);
      ok &= expect(b, "mtp uint32", false);
    } catch (IllegalArgumentException expected) {
    }
    return ok;
  }
}
