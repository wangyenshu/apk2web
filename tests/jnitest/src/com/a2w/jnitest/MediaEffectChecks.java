package com.a2w.jnitest;

import android.graphics.Bitmap;
import android.media.effect.Effect;
import android.media.effect.EffectContext;
import android.media.effect.EffectFactory;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLSurface;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.util.Log;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** android.media.effect in an offscreen GL context: color, geometry and size-changing effects, the factory's rules. */
final class MediaEffectChecks {
  static final String TITLE = "media effects: brightness, negative, sepia, flip, crop, rotate, autofix, factory rules";

  static void run(MainActivity t) { new Thread(() -> checks(t)).start(); }

  /** the RGBA of the texture's pixel (x, y) */
  static int[] pixel(int tex, int x, int y) {
    int[] fb = new int[1];
    GLES20.glGenFramebuffers(1, fb, 0);
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fb[0]);
    GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, tex, 0);
    ByteBuffer b = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder());
    GLES20.glReadPixels(x, y, 1, 1, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, b);
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0);
    GLES20.glDeleteFramebuffers(1, fb, 0);
    return new int[] {b.get(0) & 0xff, b.get(1) & 0xff, b.get(2) & 0xff, b.get(3) & 0xff};
  }
  static boolean near(int[] p, int r, int g, int bl) {
    return Math.abs(p[0] - r) <= 3 && Math.abs(p[1] - g) <= 3 && Math.abs(p[2] - bl) <= 3;
  }
  static String s(int[] p) { return p[0] + "," + p[1] + "," + p[2]; }

  static void checks(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean noContext = false;
    try {
      EffectContext.createWithCurrentGlContext();
    } catch (RuntimeException e) {
      noContext = "Attempting to initialize EffectContext with no active GL context!".equals(e.getMessage());
    }
    EGLDisplay dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
    int[] ver = new int[2];
    EGL14.eglInitialize(dpy, ver, 0, ver, 1);
    EGLConfig[] configs = new EGLConfig[1];
    int[] num = new int[1];
    EGL14.eglChooseConfig(dpy, new int[] {EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE},
        0, configs, 0, 1, num, 0);
    EGLContext ctx = EGL14.eglCreateContext(dpy, configs[0], EGL14.EGL_NO_CONTEXT, new int[] {EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE}, 0);
    EGLSurface surf = EGL14.eglCreatePbufferSurface(dpy, configs[0], new int[] {EGL14.EGL_WIDTH, 8, EGL14.EGL_HEIGHT, 8, EGL14.EGL_NONE}, 0);
    EGL14.eglMakeCurrent(dpy, surf, surf, ctx);
    try {
      EffectContext ec = EffectContext.createWithCurrentGlContext();
      EffectFactory f = ec.getFactory();
      // a 4x2 input: the left half (50,100,150), the right half (200,40,10)
      Bitmap bm = Bitmap.createBitmap(4, 2, Bitmap.Config.ARGB_8888);
      for (int y = 0; y < 2; y++) for (int x = 0; x < 4; x++) bm.setPixel(x, y, x < 2 ? 0xff326496 : 0xffc8280a);
      int[] tex = new int[3];
      GLES20.glGenTextures(3, tex, 0);
      GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0]);
      GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bm, 0);
      GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST);
      int in = tex[0], out = tex[1];

      Effect br = f.createEffect(EffectFactory.EFFECT_BRIGHTNESS);
      br.setParameter("brightness", 2.0f);
      br.apply(in, 4, 2, out);
      int[] p1 = pixel(out, 0, 0);
      Effect neg = f.createEffect(EffectFactory.EFFECT_NEGATIVE);
      neg.apply(in, 4, 2, out);
      int[] p2 = pixel(out, 3, 1);
      Effect sep = f.createEffect(EffectFactory.EFFECT_SEPIA);
      sep.apply(in, 4, 2, out);
      int[] p3 = pixel(out, 0, 0);
      boolean colors = near(p1, 100, 200, 255) && near(p2, 55, 215, 245) && p3[0] > p3[1] && p3[1] > p3[2]
          && "android.media.effect.effects.BrightnessEffect".equals(br.getName());
      b.append(colors ? " colors" : " colors?" + s(p1) + "|" + s(p2) + "|" + s(p3));

      Effect flip = f.createEffect(EffectFactory.EFFECT_FLIP);
      flip.setParameter("horizontal", true);
      flip.apply(in, 4, 2, out);
      int[] fl = pixel(out, 0, 0);
      Effect crop = f.createEffect(EffectFactory.EFFECT_CROP);
      crop.setParameter("xorigin", 2);
      crop.setParameter("yorigin", 0);
      crop.setParameter("width", 2);
      crop.setParameter("height", 2);
      crop.apply(in, 4, 2, tex[2]);
      int[] cr = pixel(tex[2], 0, 0);
      Effect rot = f.createEffect(EffectFactory.EFFECT_ROTATE);
      rot.setParameter("angle", 90);
      rot.apply(in, 4, 2, out);
      // (rotated, the output is 2 wide and 4 tall: its top row comes from a column of the input)
      int[] r0 = pixel(out, 0, 0), r3 = pixel(out, 0, 3);
      boolean geometry = near(fl, 200, 40, 10) && near(cr, 200, 40, 10)
          && (near(r0, 50, 100, 150) && near(r3, 200, 40, 10) || near(r0, 200, 40, 10) && near(r3, 50, 100, 150));
      b.append(geometry ? " geometry" : " geometry?" + s(fl) + "|" + s(cr) + "|" + s(r0) + "|" + s(r3));

      Effect fix = f.createEffect(EffectFactory.EFFECT_AUTOFIX);
      fix.setParameter("scale", 0.5f);
      fix.apply(in, 4, 2, out);
      Effect grain = f.createEffect(EffectFactory.EFFECT_GRAIN);
      grain.setParameter("strength", 0.5f);
      grain.apply(in, 4, 2, out);
      Effect same = f.createEffect("NegativeEffect");
      same.apply(in, 4, 2, in);   // (in place)
      int[] inPlace = pixel(in, 0, 0);
      boolean more = near(inPlace, 205, 155, 105) && GLES20.glGetError() == GLES20.GL_NO_ERROR;
      b.append(more ? " more" : " more?" + s(inPlace));

      boolean badParam = false, badEffect = false, badType = false;
      try { br.setParameter("nonsense", 1f); } catch (IllegalArgumentException e) { badParam = true; }
      try { f.createEffect("android.media.effect.effects.NoSuchEffect"); } catch (IllegalArgumentException e) { badEffect = true; }
      try { br.setParameter("brightness", "bright"); } catch (IllegalArgumentException e) { badType = true; }
      boolean rules = noContext && badParam && badEffect && badType && EffectFactory.isEffectSupported(EffectFactory.EFFECT_VIGNETTE)
          && !EffectFactory.isEffectSupported(EffectFactory.EFFECT_BACKDROPPER) && !EffectFactory.isEffectSupported("Nope");
      b.append(rules ? " rules" : " rules?" + noContext + badParam + badEffect + badType);
      for (Effect e : new Effect[] {br, neg, sep, flip, crop, rot, fix, grain, same}) e.release();
      ec.release();
      GLES20.glDeleteTextures(3, tex, 0);
      t.check(TITLE, colors && geometry && more && rules, b.toString());
    } catch (Throwable e) {
      Log.e("JNITEST", "effects", e);
      t.check(TITLE, false, b + " " + e);
    } finally {
      EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
      EGL14.eglDestroySurface(dpy, surf);
      EGL14.eglDestroyContext(dpy, ctx);
    }
  }
}
