package com.a2w.jnitest;

import android.content.res.ColorStateList;
import android.graphics.BlendMode;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Matrix;
import android.graphics.Path;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.os.Handler;
import android.os.Looper;
import android.view.Choreographer;
import android.view.DisplayCutout;
import android.view.KeyEvent;
import android.view.MenuItem;
import android.view.PixelCopy;
import android.view.Surface;
import android.view.SurfaceView;
import android.view.TextureView;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.PopupMenu;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * SurfaceTexture with a canvas producer, its frames in an external GL texture; TextureView; PixelCopy; the tree
 * observer's window attach, frame commit and gesture exclusion listeners; Choreographer's frame timelines; menu item
 * tints and shortcut modifiers; DisplayCutout.Builder.
 */
final class SurfaceChecks {
  private SurfaceChecks() {}

  static final String TITLE = "surfaces: SurfaceTexture, TextureView, external textures, PixelCopy, tree observer, frame timelines";

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok;
    final List<String> log = new ArrayList<>();
    Handler main = new Handler(Looper.getMainLooper());
    try {
      // a canvas producer and its frames: listener, timestamp, external texture
      SurfaceTexture st = new SurfaceTexture(false);
      st.setDefaultBufferSize(4, 4);
      st.setOnFrameAvailableListener(s -> log.add("frame"), main);
      Surface s = new Surface(st);
      Canvas c = s.lockCanvas(null);
      String doubleLock;
      try { s.lockCanvas(null); doubleLock = "locked twice"; } catch (IllegalArgumentException e) { doubleLock = "refused"; }
      c.drawColor(Color.BLUE);
      s.unlockCanvasAndPost(c);
      String detached;
      try { st.updateTexImage(); detached = "updated"; } catch (IllegalStateException e) { detached = "refused"; }
      float[] m = new float[16];
      st.getTransformMatrix(m);
      int[] tex = new int[1];
      GLES20.glGenTextures(1, tex, 0);
      st.attachToGLContext(tex[0]);
      st.updateTexImage();
      int sampled = sample(tex[0]);
      boolean producer = s.isValid() && doubleLock.equals("refused") && detached.equals("refused") && m[5] == -1 && m[13] == 1
          && st.getTimestamp() > 0 && sampled == 0xff0000ff;
      b.append(" producer=").append(producer);
      if (!producer) b.append(" [").append(doubleLock).append(' ').append(detached).append(" sampled=").append(Integer.toHexString(sampled)).append(']');

      // PixelCopy of the surface (its latest frame)
      Bitmap fromSurface = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
      int[] copied = {-1, -1, -1};
      PixelCopy.request(s, fromSurface, r -> copied[0] = r, main);
      PixelCopy.request(t.getWindow(), Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888), r -> copied[1] = r, main);
      PixelCopy.Request req = PixelCopy.Request.Builder.ofWindow(t.getWindow().getDecorView()).setSourceRect(new Rect(0, 0, 30, 20)).build();
      Bitmap[] reqBitmap = new Bitmap[1];
      PixelCopy.request(req, main::post, res -> { copied[2] = res.getStatus(); reqBitmap[0] = res.getBitmap(); });
      String badHdr;
      try { new SurfaceView(t).setDesiredHdrHeadroom(0.5f); badHdr = "taken"; } catch (IllegalArgumentException e) { badHdr = "refused"; }

      // frame timelines, cutout builder, menu items
      Choreographer.FrameData[] fd = new Choreographer.FrameData[1];
      Choreographer.getInstance().postVsyncCallback(d -> fd[0] = d);
      DisplayCutout dc = new DisplayCutout.Builder().setSafeInsets(Insets.of(0, 50, 0, 0)).setBoundingRectTop(new Rect(10, 0, 40, 50))
          .setCutoutPath(rectPath()).build();
      MenuItem item = new PopupMenu(t, t.getWindow().getDecorView()).getMenu().add("x");
      item.setAlphabeticShortcut('a', KeyEvent.META_ALT_ON);
      item.setIconTintList(ColorStateList.valueOf(Color.RED));
      boolean noMode = item.getIconTintBlendMode() == null;
      item.setIconTintMode(PorterDuff.Mode.SRC_IN);
      boolean misc = dc.getSafeInsetTop() == 50 && dc.getCutoutPath() != null && dc.getBoundingRects().size() == 1
          && item.getAlphabeticModifiers() == KeyEvent.META_ALT_ON && item.getNumericModifiers() == KeyEvent.META_CTRL_ON && item.getIconTintList() != null
          && noMode && item.getIconTintBlendMode() == BlendMode.SRC_IN && badHdr.equals("refused");
      b.append(" misc=").append(misc);

      // the texture view and the tree observer in the window in front
      android.app.Activity host = MainActivity.sResumed != null && !MainActivity.sResumed.isFinishing() ? MainActivity.sResumed : t;
      FrameLayout box = new FrameLayout(t);
      TextureView tv = new TextureView(t);
      tv.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
        @Override public void onSurfaceTextureAvailable(SurfaceTexture surface, int w, int h) { log.add("available " + w + "x" + h); }
        @Override public void onSurfaceTextureSizeChanged(SurfaceTexture surface, int w, int h) { log.add("size " + w + "x" + h); }
        @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture surface) { log.add("destroyed"); return true; }
        @Override public void onSurfaceTextureUpdated(SurfaceTexture surface) { log.add("updated"); }
      });
      box.addView(tv, new FrameLayout.LayoutParams(120, 60));
      View strip = new View(t);
      FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(50, 20);
      lp.topMargin = 70;
      box.addView(strip, lp);
      List<Rect> excluded = new ArrayList<>();
      ViewTreeObserver obs = host.getWindow().getDecorView().getViewTreeObserver();
      java.util.function.Consumer<List<Rect>> rectsListener = excluded::addAll;
      obs.addOnSystemGestureExclusionRectsChangedListener(rectsListener);
      boolean[] committed = {false};
      obs.registerFrameCommitCallback(() -> committed[0] = true);
      host.addContentView(box, new ViewGroup.LayoutParams(200, 100));
      final boolean before = producer && misc;
      main.postDelayed(() -> {
        boolean ok2 = before;
        try {
          strip.setSystemGestureExclusionRects(Arrays.asList(new Rect(0, 0, 10, 10)));
          int[] at = new int[2];
          strip.getLocationInWindow(at);
          boolean available = tv.isAvailable() && log.contains("available 120x60") && tv.getLayerType() == View.LAYER_TYPE_HARDWARE;
          Canvas tc = tv.lockCanvas();
          if (tc != null) { tc.drawColor(Color.RED); tv.unlockCanvasAndPost(tc); }
          Matrix flip = new Matrix();
          flip.setScale(1, 1);
          tv.setTransform(flip);
          main.postDelayed(() -> {
            boolean ok3 = ok2;
            try {
              Bitmap shot = tv.getBitmap();
              int px = shot == null ? 0 : shot.getPixel(60, 30);
              boolean updated = log.contains("updated");
              ((ViewGroup) box.getParent()).removeView(box);
              boolean destroyed = log.contains("destroyed") && !tv.isAvailable();
              obs.removeOnSystemGestureExclusionRectsChangedListener(rectsListener);
              Rect want = new Rect(at[0], at[1], at[0] + 10, at[1] + 10);
              boolean observer = committed[0] && excluded.contains(want);
              boolean copies = copied[0] == PixelCopy.SUCCESS && fromSurface.getPixel(1, 1) == Color.BLUE && copied[1] == PixelCopy.SUCCESS
                  && copied[2] == PixelCopy.SUCCESS && reqBitmap[0] != null && reqBitmap[0].getWidth() == 30 && reqBitmap[0].getHeight() == 20;
              boolean timelines = fd[0] != null && fd[0].getFrameTimelines().length >= 1
                  && fd[0].getPreferredFrameTimeline().getDeadlineNanos() > fd[0].getFrameTimeNanos()
                  && fd[0].getPreferredFrameTimeline().getExpectedPresentationTimeNanos() > fd[0].getPreferredFrameTimeline().getDeadlineNanos();
              boolean view = available && updated && px == Color.RED && destroyed;
              b.append(" view=").append(view).append(" observer=").append(observer).append(" copies=").append(copies).append(" timelines=").append(timelines);
              if (!view || !observer || !copies) {
                b.append(" log=").append(log).append(" px=").append(Integer.toHexString(px)).append(" excluded=").append(excluded).append(" want=").append(want)
                    .append(" committed=").append(committed[0]).append(" copied=").append(Arrays.toString(copied))
                    .append(" fromSurface=").append(Integer.toHexString(fromSurface.getPixel(1, 1)));
              }
              ok3 &= view && observer && copies && timelines;
            } catch (Exception e) {
              android.util.Log.e("JNITEST", "surfaces", e);
              ok3 = false;
              b.append(' ').append(e);
            }
            t.check(TITLE, ok3, b.toString());
          }, 300);
        } catch (Exception e) {
          android.util.Log.e("JNITEST", "surfaces", e);
          b.append(' ').append(e);
          t.check(TITLE, false, b.toString());
        }
      }, 300);
      return;
    } catch (Exception e) {
      android.util.Log.e("JNITEST", "surfaces", e);
      ok = false;
      b.append(' ').append(e);
    }
    t.check(TITLE, ok, b.toString());
  }

  private static Path rectPath() {
    Path p = new Path();
    p.addRect(10, 0, 40, 50, Path.Direction.CW);
    return p;
  }

  /** draws the external texture into a 4x4 framebuffer through a samplerExternalOES shader; the pixel read back */
  private static int sample(int external) {
    int[] prevFb = new int[1], prevProg = new int[1], prevView = new int[4], prevTex = new int[1], prevBuf = new int[1];
    GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, prevFb, 0);
    GLES20.glGetIntegerv(GLES20.GL_CURRENT_PROGRAM, prevProg, 0);
    GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, prevView, 0);
    GLES20.glGetIntegerv(GLES20.GL_TEXTURE_BINDING_2D, prevTex, 0);
    GLES20.glGetIntegerv(GLES20.GL_ARRAY_BUFFER_BINDING, prevBuf, 0);
    int[] target = new int[1], fb = new int[1];
    GLES20.glGenTextures(1, target, 0);
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, target[0]);
    GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, 4, 4, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null);
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST);
    GLES20.glGenFramebuffers(1, fb, 0);
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fb[0]);
    GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, target[0], 0);
    int prog = GLES20.glCreateProgram();
    GLES20.glAttachShader(prog, GLActivity.shader(GLES20.GL_VERTEX_SHADER,
        "attribute vec2 p; varying vec2 uv; void main() { uv = p * 0.5 + 0.5; gl_Position = vec4(p, 0.0, 1.0); }"));
    GLES20.glAttachShader(prog, GLActivity.shader(GLES20.GL_FRAGMENT_SHADER,
        "#extension GL_OES_EGL_image_external : require\nprecision mediump float; uniform samplerExternalOES tex; varying vec2 uv;\n"
            + "void main() { gl_FragColor = texture2D(tex, uv); }"));
    GLES20.glBindAttribLocation(prog, 0, "p");
    GLES20.glLinkProgram(prog);
    GLES20.glUseProgram(prog);
    GLES20.glViewport(0, 0, 4, 4);
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
    GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, external);
    GLES20.glUniform1i(GLES20.glGetUniformLocation(prog, "tex"), 0);
    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0);
    FloatBuffer quad = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer();
    quad.put(new float[] {-1, -1, 1, -1, -1, 1, 1, 1}).position(0);
    GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, quad);
    GLES20.glEnableVertexAttribArray(0);
    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4);
    ByteBuffer px = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder());
    GLES20.glReadPixels(1, 1, 1, 1, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, px);
    int color = Color.argb(px.get(3) & 0xff, px.get(0) & 0xff, px.get(1) & 0xff, px.get(2) & 0xff);
    GLES20.glDisableVertexAttribArray(0);
    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, prevFb[0]);
    GLES20.glUseProgram(prevProg[0]);
    GLES20.glViewport(prevView[0], prevView[1], prevView[2], prevView[3]);
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, prevTex[0]);
    GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, prevBuf[0]);
    GLES20.glDeleteFramebuffers(1, fb, 0);
    GLES20.glDeleteTextures(1, target, 0);
    GLES20.glDeleteProgram(prog);
    return color;
  }
}
