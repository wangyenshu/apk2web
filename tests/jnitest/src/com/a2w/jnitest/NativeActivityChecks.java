package com.a2w.jnitest;

import android.app.Activity;
import android.app.Application;
import android.app.Instrumentation;
import android.app.NativeActivity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

/**
 * A NativeActivity (libnatest.so: the NDK's native_app_glue and natest.c): its library's entry and thread, the
 * lifecycle, the window (GL, then a software buffer the window shows), input (a touch, a key it handles, back, which
 * it does not, so the activity finishes), assets, the configuration, the looper and choreographer, window flags.
 */
final class NativeActivityChecks {
  static final String TITLE = "Native activity: glue thread, lifecycle, window (GL, software), input, assets, looper";
  static final String TITLE_GL3 = "Native OpenGL ES 3.0: context, instanced VAO draw, pixel buffers, mapped ranges, fence, ETC2, no Vulkan";

  static final String TITLE_AUDIO = "Native audio: OpenSL ES (buffer queue, fd player, decoder, recorder), AAudio from dlopen (callback, write, read)";

  static final String TITLE_CAMERA = "Native camera: camera2 NDK (ids, characteristics, open, session, repeating and still requests), AImageReader YUV frames";

  static native String nativeLog();
  static native void nativeCamera();
  static native void nativeMedia(android.content.res.AssetManager assets, String dir);
  static final String TITLE_MEDIA = "Native media: libmediandk formats, extractor (fd, data source), decoders (sync, async), muxer, ClearKey, encoder";
  static native void nativeAudio(android.content.res.AssetManager assets);
  static volatile Activity activity;

  static void run(MainActivity t) {
    new Thread(() -> {
      // after the inline suggestion checks: this activity would cover theirs (and take the IME's focus)
      try { InlineChecks.DONE.await(120, java.util.concurrent.TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
      checks(t);
    }).start();
  }

  static String log() {
    try { return nativeLog(); } catch (Throwable e) { return ""; }
  }
  static boolean waitFor(String what, long ms) {
    long end = SystemClock.uptimeMillis() + ms;
    while (SystemClock.uptimeMillis() < end) {
      if (log().contains(what)) return true;
      SystemClock.sleep(50);
    }
    return false;
  }
  /** waits until the native activity has the window focus */
  static void waitFocus(long ms) {
    long end = SystemClock.uptimeMillis() + ms;
    while (SystemClock.uptimeMillis() < end) {
      Activity a = activity;
      if (a != null && a.hasWindowFocus()) return;
      SystemClock.sleep(50);
    }
  }
  /** runs on the main thread, waiting for it */
  static void onMain(Runnable r) {
    final boolean[] done = {false};
    new Handler(Looper.getMainLooper()).post(() -> { try { r.run(); } finally { done[0] = true; } });
    long end = SystemClock.uptimeMillis() + 3000;
    while (!done[0] && SystemClock.uptimeMillis() < end) SystemClock.sleep(20);
  }

  static void checks(MainActivity t) {
    StringBuilder b = new StringBuilder();
    Application.ActivityLifecycleCallbacks cb = new Application.ActivityLifecycleCallbacks() {
      public void onActivityCreated(Activity a, Bundle s) { if (a instanceof NativeActivity) activity = a; }
      public void onActivityStarted(Activity a) {}
      public void onActivityResumed(Activity a) {}
      public void onActivityPaused(Activity a) {}
      public void onActivityStopped(Activity a) {}
      public void onActivitySaveInstanceState(Activity a, Bundle s) {}
      public void onActivityDestroyed(Activity a) {}
    };
    try {
      System.loadLibrary("natest");
      t.getApplication().registerActivityLifecycleCallbacks(cb);
      t.startActivity(new Intent().setClassName(t, "android.app.NativeActivity"));
      boolean drawn = waitFor("drawn", 10000) && waitFor("cmd focus", 3000);
      SystemClock.sleep(300);
      // the window shows the buffer native code posted (16 x 16, red) where its surface is
      final int[] seen = {0, 0};
      onMain(() -> {
        Activity a = activity;
        if (a == null) return;
        View decor = a.getWindow().getDecorView();
        int w = decor.getWidth(), h = decor.getHeight();
        if (w <= 0 || h <= 0) return;
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        decor.draw(new Canvas(bm));
        seen[0] = bm.getPixel(w / 2, h * 2 / 3);
        seen[1] = a.getWindow().getAttributes().flags;
      });
      boolean red = (seen[0] & 0xffffff) == 0xff0000;
      boolean keepOn = (seen[1] & 0x80) != 0;
      // input: a touch, a key native code handles, back (which it does not: the activity finishes); each sent when
      // the activity has the window focus (another check's window may cover it for a moment), again if it was lost
      Instrumentation inst = new Instrumentation();
      boolean touched = false, keyed = false;
      for (int i = 0; i < 4 && !touched; i++) {
        waitFocus(5000);
        long now = SystemClock.uptimeMillis();
        inst.sendPointerSync(MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, 100, 150, 0));
        inst.sendPointerSync(MotionEvent.obtain(now, now + 40, MotionEvent.ACTION_UP, 100, 150, 0));
        touched = waitFor("motion 1 100,150", 2000);
      }
      for (int i = 0; i < 4 && !keyed; i++) {
        waitFocus(5000);
        inst.sendKeyDownUpSync(KeyEvent.KEYCODE_A);
        keyed = waitFor("key 1 29", 2000);
      }
      waitFocus(5000);
      inst.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
      boolean ended = waitFor("end ", 8000);
      String l = log();
      String[] want = {"main 1 1 1 1 1", "config 1 1 1 1", "asset 13 13 7 native asset/asset", "dir 1 0 1", "looper 1 1 1",
          "fd 1 1", "frame 1", "cmd start", "cmd resume", "cmd input", "cmd init-window", "window 1 1 4", "gl 1 1",
          "lock 0 0 16 16 16 16 1 16", "drawn 0", "motion 0 100,150 n1 id0 raw1 t1", "motion 1 100,150", "key 0 29",
          "key 1 29", "key 0 4", "key 1 4", "cmd pause", "cmd term-window", "cmd stop", "cmd destroy", "end 1 1"};
      StringBuilder missing = new StringBuilder();
      for (String s : want) if (!l.contains(s)) missing.append(" [").append(s).append(']');
      // (the order the glue saw things in)
      boolean order = l.indexOf("cmd start") < l.indexOf("cmd resume") && l.indexOf("cmd resume") < l.indexOf("cmd init-window")
          && l.indexOf("cmd pause") < l.indexOf("cmd stop") && l.indexOf("cmd stop") < l.indexOf("cmd destroy")
          && l.indexOf("cmd term-window") < l.indexOf("cmd destroy");
      boolean api = NativeActivity.META_DATA_LIB_NAME.equals("android.app.lib_name") && NativeActivity.META_DATA_FUNC_NAME.equals("android.app.func_name");
      b.append(drawn ? " drawn" : " drawn?").append(red ? " red" : " red?" + Integer.toHexString(seen[0]))
          .append(keepOn ? " flags" : " flags?" + Integer.toHexString(seen[1])).append(touched ? " touch" : " touch?")
          .append(keyed ? " key" : " key?").append(ended ? " back" : " back?").append(order ? " order" : " order?")
          .append(api ? "" : " api?").append(missing);
      boolean ok = drawn && red && keepOn && touched && keyed && ended && order && api && missing.length() == 0;
      t.check(TITLE, ok, ok ? b.toString().trim() : b.toString().trim() + " | " + l.replace('\n', ';'));
      // GLES 3.0 on the window's surface (natest.c gles3): each line's numbers are 1 where a part held
      String[] gl3 = {"gl3 context 1", "gl3 version 1 1 1 1 1 1 1", "gl3 program 1 1 1", "gl3 draw 1 1 1 1 1 1 0", "gl3 buffers 1 1 1",
          "gl3 etc2 1 0", "gl3 vulkan 1 -9"};
      StringBuilder g = new StringBuilder(), lines = new StringBuilder();
      for (String s : gl3) if (!l.contains(s)) g.append(" [").append(s).append(']');
      for (String s : l.split("\n")) if (s.startsWith("gl3 ")) lines.append(s).append(';');
      boolean gl3ok = g.length() == 0 && !l.contains("gl3 link") && !l.contains("gl3 texel") && !l.contains("gl3 error");
      t.check(TITLE_GL3, gl3ok, gl3ok ? "es3 context (3.1 refused), version strings, instanced draw from a VAO, pack buffer, map/flush, fence, "
          + "ETC2+EAC texels, Vulkan loader without a driver" : g + " | " + lines);
      // OpenSL ES and AAudio (natest.c audio_test, on a thread of its own): each line's numbers are 0 for a result,
      // else 1 where a part held
      nativeAudio(t.getAssets());
      waitFor("audio done", 60000);
      l = log();
      String[] audio = {"audio engine 0", "audio bq 0 1 1 1 1 1", "audio fd 0 1 1 1 1", "audio decode 0 1 1 1", "audio record 0 1 1",
          "audio aaudio 1 1 1 1", "audio done"};
      StringBuilder am = new StringBuilder(), al = new StringBuilder();
      for (String s : audio) if (!l.contains(s)) am.append(" [").append(s).append(']');
      for (String s : l.split("\n")) if (s.startsWith("audio ")) al.append(s).append(';');
      t.check(TITLE_AUDIO, am.length() == 0, am.length() == 0 ? "PCM paced to playback, Ogg fd played to its end, MP3 decoded to PCM, "
          + "microphone recorded, AAudio callback/blocking streams" : am + " | " + al);
      // the camera (natest.c camera_test, on a thread of its own, once the Java camera checks are done with it): each
      // line's numbers are 0 for a status, else 1 where a part held
      CameraChecks.DONE.await(90, java.util.concurrent.TimeUnit.SECONDS);
      nativeCamera();
      waitFor("cam done", 40000);
      l = log();
      String[] cam = {"cam ids 0 1", "cam meta 0 1 1 1 1 1 1 1", "cam reader 0 1 1", "cam open 0 1", "cam request 0 1 1 1",
          "cam frames 1 1 1 1 1 1 1", "cam session 1 1 1 1 1 1", "cam avail 1", "cam done"};
      StringBuilder cm = new StringBuilder(), cl = new StringBuilder();
      for (String s : cam) if (!l.contains(s)) cm.append(" [").append(s).append(']');
      for (String s : l.split("\n")) if (s.startsWith("cam ")) cl.append(s).append(';');
      t.check(TITLE_CAMERA, cm.length() == 0, cm.length() == 0 ? "characteristics as NDK tags, repeating preview into a YUV reader with "
          + "results, a still, stop, close" : cm + " | " + cl);
      // libmediandk (natest.c media_test, on a thread of its own)
      nativeMedia(t.getAssets(), t.getFilesDir().getPath());
      waitFor("media done", 90000);
      l = log();
      String[] media = {"media format 1", "media decode 0 1 1 1 1", "media async 0 0 1 1 1", "media mux 0 1 1 1", "media drm 1 0 1 0 1 1 1",
          "media encode 0 1 1 1", "media done"};
      StringBuilder mm = new StringBuilder(), ml = new StringBuilder();
      for (String s : media) if (!l.contains(s)) mm.append(" [").append(s).append(']');
      for (String s : l.split("\n")) if (s.startsWith("media ")) ml.append(s).append(';');
      t.check(TITLE_MEDIA, mm.length() == 0, mm.length() == 0 ? "MP3 from an fd decoded, Ogg from a data source decoded with callbacks, MP4 remuxed and "
          + "read back, CENC AAC decrypted with a ClearKey key, FLAC encoded" : mm + " | " + ml);
    } catch (Throwable e) {
      t.check(TITLE, false, e + " | " + log().replace('\n', ';'));
    } finally {
      t.getApplication().unregisterActivityLifecycleCallbacks(cb);
    }
  }
}
