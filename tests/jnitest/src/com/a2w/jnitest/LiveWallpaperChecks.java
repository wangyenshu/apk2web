package com.a2w.jnitest;

import android.app.Instrumentation;
import android.app.WallpaperColors;
import android.app.WallpaperInfo;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.MotionEvent;
import android.view.WindowManager;

/**
 * Live wallpapers: the picker's preview of the app's wallpaper (an engine of its own, touches, back), "Set wallpaper",
 * and the wallpaper behind a window that shows it (offsets, commands, colors), then cleared.
 */
final class LiveWallpaperChecks {
  static final String TITLE = "Live wallpapers: preview, set, shown behind windows, offsets, commands, colors";

  static void run(MainActivity t) {
    new Thread(() -> {
      // after the dreams check: a dream's window covers the activity that shows the wallpaper
      try { DreamChecks.DONE.await(250, java.util.concurrent.TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
      checks(t);
    }).start();
  }

  static boolean waitFor(String what, long ms) {
    long end = SystemClock.uptimeMillis() + ms;
    while (SystemClock.uptimeMillis() < end) {
      if (TestWallpaperService.LOG.indexOf(what) >= 0) return true;
      SystemClock.sleep(50);
    }
    return false;
  }
  static String take() {
    synchronized (TestWallpaperService.class) {
      String s = TestWallpaperService.LOG.toString().trim();
      TestWallpaperService.LOG.setLength(0);
      return s;
    }
  }
  static void tap(Instrumentation inst, float x, float y) {
    long now = SystemClock.uptimeMillis();
    inst.sendPointerSync(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0));
    inst.sendPointerSync(MotionEvent.obtain(now, now + 50, MotionEvent.ACTION_UP, x, y, 0));
  }

  static void checks(MainActivity t) {
    StringBuilder b = new StringBuilder();
    Instrumentation inst = new Instrumentation();
    WallpaperManager wm = WallpaperManager.getInstance(t);
    ComponentName cn = new ComponentName(t, TestWallpaperService.class);
    DisplayMetrics dm = t.getResources().getDisplayMetrics();
    try {
      take();
      // the preview: its own engine, a touch, back cancels it
      t.startActivity(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, cn));
      boolean shown = waitFor("offsets:", 5000);
      tap(inst, dm.widthPixels / 2f, dm.heightPixels / 3f);
      boolean touched = waitFor("touch", 2000);
      String previewLog = take();
      inst.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
      boolean closed = waitFor("destroy", 3000);
      String closeLog = take();
      boolean preview = shown && touched && closed && wm.getWallpaperInfo() == null
          && previewLog.startsWith("create:true:preview surface cb-created size:true")
          && previewLog.contains("visible:true") && previewLog.contains("offsets:0.5,0.5") && previewLog.contains("redraw")
          && closeLog.contains("visible:false") && closeLog.indexOf("surface-destroyed") < closeLog.indexOf("destroy")
          && closeLog.contains("cb-destroyed");
      b.append(preview ? " preview" : " preview?" + previewLog + "|" + closeLog);

      // "Set wallpaper" (the preview's bar, at the bottom)
      t.startActivity(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, cn));
      waitFor("offsets:", 5000);
      SystemClock.sleep(300);
      // ("Set wallpaper", right of "Settings": the wallpaper's metadata names a settings activity)
      tap(inst, dm.widthPixels / 2f + 50 * dm.density, dm.heightPixels - 36 * dm.density);
      if (!waitFor("destroy", 3000)) {
        // (a window that covered the preview for a moment took the tap)
        tap(inst, dm.widthPixels / 2f + 50 * dm.density, dm.heightPixels - 36 * dm.density);
        waitFor("destroy", 3000);
      }
      SystemClock.sleep(200);
      take();
      WallpaperInfo info = wm.getWallpaperInfo();
      boolean set = info != null && cn.equals(info.getComponent()) && "com.a2w.jnitest.MainActivity".equals(info.getSettingsActivity())
          && wm.getWallpaperId(WallpaperManager.FLAG_SYSTEM) > 0;
      b.append(set ? " set" : " set?" + info);

      // behind an activity whose theme shows the wallpaper (Theme.Wallpaper)
      final WallpaperColors[] heard = new WallpaperColors[1];
      WallpaperManager.OnColorsChangedListener colorsListener = (colors, which) -> { if ((which & WallpaperManager.FLAG_SYSTEM) != 0) heard[0] = colors; };
      wm.addOnColorsChangedListener(colorsListener, new Handler(Looper.getMainLooper()));
      WallpaperActivity.sInstance = null;
      t.startActivity(new Intent(t, WallpaperActivity.class));
      boolean behind = waitFor("visible:true", 5000);
      SystemClock.sleep(300);
      WallpaperActivity wa = WallpaperActivity.sInstance;
      boolean flagged = wa != null && (wa.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER) != 0;
      android.os.IBinder token = wa != null ? wa.getWindow().getDecorView().getWindowToken() : null;
      wm.setWallpaperOffsets(token, 0.25f, 0f);
      wm.sendWallpaperCommand(token, WallpaperManager.COMMAND_TAP, 10, 20, 0, null);
      waitFor("command:", 2000);
      SystemClock.sleep(300);
      boolean colors = heard[0] != null && heard[0].getPrimaryColor().toArgb() == android.graphics.Color.RED
          && wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) != null;
      String behindLog = take();
      if (wa != null) wa.finish();
      // hidden when the activity goes, or already (another check's activity started over it meanwhile)
      boolean hidden = waitFor("visible:false", 3000) || behindLog.contains("visible:false");
      TestWallpaperService.Engine engine = TestWallpaperService.sLast;
      boolean system = behind && flagged && hidden && colors && behindLog.startsWith("create:true:system")
          && behindLog.contains("offsets:0.25,0.0") && behindLog.contains("command:android.wallpaper.tap:10,20")
          && engine != null && !engine.isPreview() && !engine.isVisible()
          && (engine.getWallpaperFlags() & WallpaperManager.FLAG_SYSTEM) != 0 && engine.getDisplayContext() != null;
      b.append(system ? " behind" : " behind?" + behind + flagged + hidden + colors + "|" + behindLog);
      wm.removeOnColorsChangedListener(colorsListener);

      // an image for the system wallpaper replaces the live one, whose engine goes
      take();
      wm.clear();
      boolean cleared = waitFor("destroy", 3000) && wm.getWallpaperInfo() == null;
      b.append(cleared ? " cleared" : " cleared?" + take());
      wm.clearWallpaperOffsets(token);
      t.check(TITLE, preview && set && system && cleared, b.toString());
    } catch (Throwable e) {
      Log.e("JNITEST", "wallpaper", e);
      t.check(TITLE, false, b + " " + e);
    }
  }
}
