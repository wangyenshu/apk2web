package com.a2w.jnitest;

import android.app.WallpaperColors;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Bundle;
import android.service.wallpaper.WallpaperService;
import android.view.MotionEvent;
import android.view.SurfaceHolder;

/** A live wallpaper that logs its engine's calls (LiveWallpaperChecks) and draws a color; AppOddsChecks describes it. */
public class TestWallpaperService extends WallpaperService {
  static final StringBuffer LOG = new StringBuffer();
  static volatile Engine sLast;

  static synchronized void log(String s) { LOG.append(s).append(' '); }

  @Override public Engine onCreateEngine() {
    Engine e = new TestEngine();
    sLast = e;
    return e;
  }

  class TestEngine extends Engine {
    @Override public void onCreate(SurfaceHolder holder) {
      log("create:" + (holder == getSurfaceHolder()) + ":" + (isPreview() ? "preview" : "system"));
      setTouchEventsEnabled(true);
      holder.addCallback(new SurfaceHolder.Callback() {
        @Override public void surfaceCreated(SurfaceHolder h) { log("cb-created"); }
        @Override public void surfaceChanged(SurfaceHolder h, int format, int width, int height) { }
        @Override public void surfaceDestroyed(SurfaceHolder h) { log("cb-destroyed"); }
      });
    }
    @Override public void onSurfaceCreated(SurfaceHolder holder) { log("surface"); }
    @Override public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) {
      log("size:" + (width == getResources().getDisplayMetrics().widthPixels && height > 0));
      draw(holder);
    }
    @Override public void onSurfaceRedrawNeeded(SurfaceHolder holder) { log("redraw"); }
    @Override public void onVisibilityChanged(boolean visible) {
      log("visible:" + visible);
      if (visible) notifyColorsChanged();
    }
    @Override public void onOffsetsChanged(float x, float y, float xs, float ys, int xp, int yp) { log("offsets:" + x + "," + y); }
    @Override public Bundle onCommand(String action, int x, int y, int z, Bundle extras, boolean resultRequested) {
      log("command:" + action + ":" + x + "," + y);
      return null;
    }
    @Override public void onTouchEvent(MotionEvent event) {
      if (event.getActionMasked() == MotionEvent.ACTION_DOWN) log("touch");
    }
    @Override public WallpaperColors onComputeColors() {
      return new WallpaperColors(Color.valueOf(Color.RED), Color.valueOf(Color.BLUE), null);
    }
    @Override public void onSurfaceDestroyed(SurfaceHolder holder) { log("surface-destroyed"); }
    @Override public void onDestroy() { log("destroy"); }

    private void draw(SurfaceHolder holder) {
      Canvas c = holder.lockCanvas();
      if (c == null) return;
      c.drawColor(Color.rgb(30, 90, 160));
      holder.unlockCanvasAndPost(c);
    }
  }
}
