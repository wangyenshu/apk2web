package com.a2w.jnitest;

import android.app.Instrumentation;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.HardwareBufferRenderer;
import android.graphics.RecordingCanvas;
import android.graphics.RenderNode;
import android.hardware.HardwareBuffer;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcel;
import android.os.SystemClock;
import android.view.AttachedSurfaceControl;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.SurfaceControl;
import android.view.SurfaceControlViewHost;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.FrameLayout;
import android.window.SurfaceSyncGroup;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * SurfaceControl layers (a SurfaceView's children, a window's root layer), transactions and their listeners, buffers
 * and their release, trusted presentation, SurfaceControlViewHost's embedded window (drawn, touched, transferring a
 * gesture, released) and SurfaceSyncGroup.
 */
final class SurfaceControlChecks {
  private SurfaceControlChecks() {}

  static final String TITLE = "SurfaceControl: layers, transactions, buffers, SurfaceControlViewHost, SurfaceSyncGroup";

  static int pixel(View v, int x, int y) {
    Bitmap bm = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
    v.draw(new Canvas(bm));
    return bm.getPixel(x, y);
  }

  static void remove(View v) {
    if (v.getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) v.getParent()).removeView(v);
  }

  static Surface paint(SurfaceControl sc, int color) {
    Surface s = new Surface(sc);
    Canvas c = s.lockCanvas(null);
    c.drawColor(color);
    s.unlockCanvasAndPost(c);
    return s;
  }

  /** the check is over (the misc API check, which starts an activity, waits for it) */
  static final java.util.concurrent.CountDownLatch DONE = new java.util.concurrent.CountDownLatch(1);
  static void done(MainActivity t, boolean ok, String msg) {
    t.check(TITLE, ok, msg);
    DONE.countDown();
  }

  /** after the checks whose activities and dialogs would cover the window in front (the screen is checked) */
  static void run(MainActivity t) {
    new Thread(() -> {
      try {
        VoiceChecks.DONE.await(300, java.util.concurrent.TimeUnit.SECONDS);
        PrintServiceChecks.DONE.await(300, java.util.concurrent.TimeUnit.SECONDS);
        Thread.sleep(300);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      t.runOnUiThread(() -> runChecks(t));
    }).start();
  }

  static void runChecks(MainActivity t) {
    final StringBuilder b = new StringBuilder();
    final Handler main = new Handler(Looper.getMainLooper());
    final Executor exec = t.getMainExecutor();
    final List<String> log = new ArrayList<>();
    final boolean[] api = {false};
    try {
      // ---- the API's checks
      String noName, badSize, afterRelease, badThresholds;
      try { new SurfaceControl.Builder().build(); noName = "built"; } catch (IllegalArgumentException e) { noName = "refused"; }
      try { new SurfaceControl.Builder().setBufferSize(-1, 2); badSize = "taken"; } catch (IllegalArgumentException e) { badSize = "refused"; }
      SurfaceControl a = new SurfaceControl.Builder().setName("a").setBufferSize(8, 8).build();
      boolean valid = a.isValid() && a.toString().startsWith("Surface(name=a)/@0x");
      Parcel p = Parcel.obtain();
      a.writeToParcel(p, 0);
      p.setDataPosition(0);
      SurfaceControl copy = SurfaceControl.CREATOR.createFromParcel(p);
      p.recycle();
      a.release();
      try { new SurfaceControl.Transaction().setAlpha(a, 0.5f); afterRelease = "taken"; } catch (NullPointerException e) { afterRelease = "refused"; }
      try { new SurfaceControl.TrustedPresentationThresholds(0, 1, 1); badThresholds = "taken"; } catch (IllegalArgumentException e) { badThresholds = "refused"; }
      SurfaceControl.Transaction m1 = new SurfaceControl.Transaction(), m2 = new SurfaceControl.Transaction();
      m2.setAlpha(copy, 0.25f).addTransactionCommittedListener(exec, () -> log.add("merged"));
      m1.merge(m2);
      m2.apply();   // (empty now)
      m1.apply();
      api[0] = noName.equals("refused") && badSize.equals("refused") && valid && !a.isValid() && copy.isValid()
          && copy.toString().startsWith("Surface(name=a)") && afterRelease.equals("refused") && badThresholds.equals("refused");
      b.append(api[0] ? " api" : " api?" + noName + badSize + valid + afterRelease + badThresholds + copy.isValid());
    } catch (Throwable e) {
      android.util.Log.e("JNITEST", "surfacecontrol", e);
      done(t, false, b + " " + e);
      return;
    }

    // ---- a SurfaceView with layers in the window in front
    final android.app.Activity host = MainActivity.sResumed != null && !MainActivity.sResumed.isFinishing() ? MainActivity.sResumed : t;
    final FrameLayout box = new FrameLayout(t);
    final SurfaceView sv = new SurfaceView(t);
    box.addView(sv, new FrameLayout.LayoutParams(120, 80));
    final View decor = host.getWindow().getDecorView();
    sv.getHolder().addCallback(new SurfaceHolder.Callback() {
      boolean started;
      @Override public void surfaceCreated(SurfaceHolder h) { }
      @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) {
        if (started) return;
        started = true;
        main.post(() -> layers(t, host, box, sv, decor, main, exec, log, b, api[0]));
      }
      @Override public void surfaceDestroyed(SurfaceHolder h) { log.add("destroyed"); }
    });
    host.addContentView(box, new android.view.ViewGroup.LayoutParams(120, 80));
  }

  static void layers(MainActivity t, android.app.Activity host, FrameLayout box, SurfaceView sv, View decor, Handler main, Executor exec,
      List<String> log, StringBuilder b, boolean api) {
    try {
      SurfaceControl svc = sv.getSurfaceControl();
      // a red layer drawn through a Surface, on top (z 1), at 30,10
      SurfaceControl red = new SurfaceControl.Builder().setName("red").setBufferSize(20, 20).setParent(svc).build();
      paint(red, Color.RED);
      // a blue buffer at 80,40 (z 2), released (its callback) when replaced
      SurfaceControl blue = new SurfaceControl.Builder().setName("blue").setBufferSize(10, 10).setParent(svc).build();
      HardwareBuffer hb = HardwareBuffer.create(10, 10, HardwareBuffer.RGBA_8888, 1,
          HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE | HardwareBuffer.USAGE_GPU_COLOR_OUTPUT);
      HardwareBufferRenderer renderer = new HardwareBufferRenderer(hb);
      RenderNode node = new RenderNode("blue");
      node.setPosition(0, 0, 10, 10);
      RecordingCanvas rc = node.beginRecording();
      rc.drawColor(Color.BLUE);
      node.endRecording();
      renderer.setContentRoot(node);
      renderer.obtainRenderRequest().draw(exec, result -> log.add("rendered " + result.getStatus()));
      new SurfaceControl.Transaction()
          .setLayer(red, 1).setPosition(red, 30, 10).setVisibility(red, true)
          .setBuffer(blue, hb, null, fence -> log.add("released"))
          .setPosition(blue, 80, 40).setLayer(blue, 2)
          .addTransactionCommittedListener(exec, () -> log.add("committed"))
          .addTransactionCompletedListener(exec, stats -> log.add("completed " + (stats.getLatchTimeNanos() > 0) + " " + (stats.getPresentFence() != null)))
          .setTrustedPresentationCallback(red, new SurfaceControl.TrustedPresentationThresholds(0.5f, 0.5f, 50), exec, in -> log.add("trusted " + in))
          .apply();

      // an embedded window: a green view, clickable
      final SurfaceControlViewHost scvh = new SurfaceControlViewHost(t, t.getDisplay(), sv.getHostToken());
      final View green = new View(t);
      green.setBackgroundColor(Color.GREEN);
      green.setOnClickListener(v -> log.add("click"));
      green.setFocusable(View.NOT_FOCUSABLE);   // (no focus highlight out of touch mode)
      green.setOnTouchListener((v, e) -> { if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) log.add("cancel"); return false; });
      scvh.setView(green, 120, 80);
      SurfaceControlViewHost.SurfacePackage pkg = scvh.getSurfacePackage();
      sv.setChildSurfacePackage(pkg);
      final boolean pkgOk = pkg.getSurfaceControl() != null && pkg.getSurfaceControl().isValid() && pkg.getInputTransferToken() != null
          && scvh.getView() == green && new SurfaceControlViewHost.SurfacePackage(pkg).getSurfaceControl() != null;

      // a sync group with the window's next frame
      SurfaceSyncGroup sync = new SurfaceSyncGroup("check");
      AttachedSurfaceControl root = decor.getRootSurfaceControl();
      boolean added = sync.add(root, () -> log.add("sync added"));
      SurfaceControl.Transaction st = new SurfaceControl.Transaction().addTransactionCommittedListener(exec, () -> log.add("synced"));
      sync.addTransaction(st);
      sync.markSyncReady();
      boolean lateAdd = sync.add(root, null);

      // a yellow layer on the window's root at 10,100 (in the window), applied on its next draw
      SurfaceControl yellow = new SurfaceControl.Builder().setName("yellow").setBufferSize(12, 12).build();
      paint(yellow, Color.YELLOW);
      root.buildReparentTransaction(yellow).setPosition(yellow, 10, 100).apply();
      boolean onDraw = root.applyTransactionOnDraw(new SurfaceControl.Transaction().setScale(yellow, 2, 2)
          .addTransactionCommittedListener(exec, () -> log.add("on draw")));

      // (polled: the frames that show the layers may come a little later on a busy page)
      final int[] tries = {0};
      final Runnable[] probe = new Runnable[1];
      probe[0] = () -> {
        try {
          // what the view draws: green (embedded), red over it, blue
          int inRed = pixel(sv, 35, 15), inGreen = pixel(sv, 5, 5), inBlue = pixel(sv, 85, 45);
          boolean drawn = inRed == Color.RED && inGreen == Color.GREEN && inBlue == Color.BLUE;
          // the screen: the root layer (scaled 2x: 24x24 at 10,100 of the window)
          int[] at = new int[2];
          decor.getLocationOnScreen(at);
          Bitmap shot = new Instrumentation().getUiAutomation().takeScreenshot();
          int inYellow = shot == null ? 0 : shot.getPixel(at[0] + 30, at[1] + 120);
          boolean rootLayer = inYellow == Color.YELLOW && onDraw && root.getBufferTransformHint() == SurfaceControl.BUFFER_TRANSFORM_IDENTITY
              && root.getInputTransferToken() != null;
          if ((!drawn || !rootLayer) && ++tries[0] < 12) { main.postDelayed(probe[0], 250); return; }
          // a touch on the view goes to the embedded window
          long now = SystemClock.uptimeMillis();
          MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 10, 10, 0);
          MotionEvent up = MotionEvent.obtain(now, now + 10, MotionEvent.ACTION_UP, 10, 10, 0);
          sv.dispatchTouchEvent(down);
          sv.dispatchTouchEvent(up);
          // a second gesture, transferred to the host
          MotionEvent down2 = MotionEvent.obtain(now + 20, now + 20, MotionEvent.ACTION_DOWN, 10, 10, 0);
          sv.dispatchTouchEvent(down2);
          boolean transferred = scvh.transferTouchGestureToHost();
          boolean again = scvh.transferTouchGestureToHost();
          // the buffer replaced: the first one is released
          new SurfaceControl.Transaction().setBuffer(blue, null).apply();
          b.append(drawn ? " drawn" : " drawn?" + Integer.toHexString(inRed) + "/" + Integer.toHexString(inGreen) + "/" + Integer.toHexString(inBlue));
          b.append(rootLayer ? " root" : " root?" + Integer.toHexString(inYellow) + onDraw);
          b.append(pkgOk && added && !lateAdd ? " package" : " package?" + pkgOk + added + lateAdd);
          final boolean drawnF = drawn, rootF = rootLayer, transferF = transferred && !again, pkgF = pkgOk && added && !lateAdd;
          main.postDelayed(() -> {
            boolean listeners = log.contains("committed") && log.contains("completed true true") && log.contains("merged")
                && log.contains("sync added") && log.contains("synced") && log.contains("on draw") && log.contains("released")
                && log.contains("trusted true");
            boolean input = log.contains("click") && log.contains("cancel") && transferF;
            b.append(listeners ? " listeners" : " listeners?" + log);
            b.append(input ? " input" : " input?" + transferF + log);
            // released: the embedded window's view detaches
            scvh.release();
            boolean released = !green.isAttachedToWindow() && scvh.getSurfacePackage() == null;
            b.append(released ? " released" : " released?");
            remove(box);
            new SurfaceControl.Transaction().reparent(yellow, null).apply();
            done(t, api && drawnF && rootF && pkgF && listeners && input && released, b.toString());
          }, 400);
        } catch (Throwable e) {
          android.util.Log.e("JNITEST", "surfacecontrol", e);
          remove(box);
          done(t, false, b + " " + e);
        }
      };
      main.postDelayed(probe[0], 400);
    } catch (Throwable e) {
      android.util.Log.e("JNITEST", "surfacecontrol", e);
      remove(box);
      done(t, false, b + " " + e);
    }
  }
}
