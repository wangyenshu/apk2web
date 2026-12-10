package com.a2w.jnitest;

import android.app.Instrumentation;
import android.app.Presentation;
import android.app.UiAutomation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.view.Display;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.Callable;

/** Virtual displays (presentations, display contexts), MediaProjection with its consent, UiAutomation and its shell. */
final class DisplayChecks {
  private DisplayChecks() {}

  static final String TITLE = "virtual displays: presentations and display contexts into a surface, MediaProjection consent and mirroring, UiAutomation";

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok = true;
      try { ok &= displays(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "displays", e); b.append(" displays=").append(e); ok = false; }
      try { ok &= automation(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "displays", e); b.append(" automation=").append(e); ok = false; }
      try { ok &= projection(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "displays", e); b.append(" projection=").append(e); ok = false; }
      final boolean pass = ok;
      new Handler(Looper.getMainLooper()).post(() -> t.check(TITLE, pass, b.toString()));
      StringBuilder cb = new StringBuilder();
      boolean cok;
      try { cok = capture(t, cb); } catch (Throwable e) { android.util.Log.e("JNITEST", "capture", e); cb.append(" capture=").append(e); cok = false; }
      final boolean cpass = cok;
      new Handler(Looper.getMainLooper()).post(() -> t.check(CAPTURE, cpass, cb.toString()));
      DONE.countDown();
    }, "display-checks").start();
  }

  /** the checks (and their consent dialogs) are done */
  static final java.util.concurrent.CountDownLatch DONE = new java.util.concurrent.CountDownLatch(1);
  static final String CAPTURE = "playback capture: AudioPlaybackCaptureConfiguration, AudioRecord of the app's media playback, usage rules";

  /** a sine at 440 Hz played on a track of the usage for the time */
  static Thread tone(int usage, long ms) {
    Thread th = new Thread(() -> {
      int rate = 16000;
      android.media.AudioTrack tr = new android.media.AudioTrack.Builder()
          .setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(usage).build())
          .setAudioFormat(new android.media.AudioFormat.Builder().setSampleRate(rate).setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
              .setChannelMask(android.media.AudioFormat.CHANNEL_OUT_MONO).build())
          .setBufferSizeInBytes(rate).build();
      short[] buf = new short[rate / 10];
      tr.play();
      long end = System.currentTimeMillis() + ms;
      int n = 0;
      while (System.currentTimeMillis() < end) {
        for (int i = 0; i < buf.length; i++, n++) buf[i] = (short) (12000 * Math.sin(2 * Math.PI * 440 * n / rate));
        tr.write(buf, 0, buf.length);
      }
      tr.stop();
      tr.release();
    }, "tone");
    th.start();
    return th;
  }
  /** the peak of what the recorder hears over the time (after the first part) */
  static int listen(android.media.AudioRecord rec, long ms) {
    short[] buf = new short[1600];
    int peak = 0;
    long start = System.currentTimeMillis();
    rec.startRecording();
    while (System.currentTimeMillis() - start < ms) {
      int n = rec.read(buf, 0, buf.length);
      if (System.currentTimeMillis() - start < 300) continue;
      for (int i = 0; i < n; i++) peak = Math.max(peak, Math.abs(buf[i]));
    }
    rec.stop();
    return peak;
  }
  static android.media.AudioRecord recorder(android.media.AudioPlaybackCaptureConfiguration config) {
    return new android.media.AudioRecord.Builder().setAudioPlaybackCaptureConfig(config)
        .setAudioFormat(new android.media.AudioFormat.Builder().setSampleRate(16000).setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(android.media.AudioFormat.CHANNEL_IN_MONO).build()).build();
  }

  static boolean capture(MainActivity t, StringBuilder b) throws Exception {
    UiAutomation ui = new Instrumentation().getUiAutomation();
    MediaProjectionManager pm = t.getSystemService(MediaProjectionManager.class);
    shell(ui, "appops set " + t.getPackageName() + " PROJECT_MEDIA allow");
    final Object[] r = new Object[2];
    main(() -> { t.startForResult(pm.createScreenCaptureIntent(), (code, data) -> { r[0] = code; r[1] = data; }); return null; });
    RoutingChecks.waitFor(() -> r[0] != null, 3000);
    shell(ui, "appops set " + t.getPackageName() + " PROJECT_MEDIA default");
    MediaProjection mp = r[0] == null ? null : pm.getMediaProjection((Integer) r[0], (Intent) r[1]);
    if (mp == null) { b.append(" projection?").append(r[0]); return false; }
    android.media.AudioPlaybackCaptureConfiguration media = new android.media.AudioPlaybackCaptureConfiguration.Builder(mp)
        .addMatchingUsage(android.media.AudioAttributes.USAGE_MEDIA).addMatchingUsage(android.media.AudioAttributes.USAGE_GAME).build();
    android.media.AudioPlaybackCaptureConfiguration noMedia = new android.media.AudioPlaybackCaptureConfiguration.Builder(mp)
        .excludeUsage(android.media.AudioAttributes.USAGE_MEDIA).excludeUid(12345).build();
    boolean mixed = false;
    try { new android.media.AudioPlaybackCaptureConfiguration.Builder(mp).addMatchingUsage(1).excludeUsage(14); } catch (IllegalStateException e) { mixed = true; }
    boolean config = media.getMediaProjection() == mp && java.util.Arrays.equals(media.getMatchingUsages(), new int[] {1, 14})
        && noMedia.getExcludeUsages().length == 1 && noMedia.getExcludeUids()[0] == 12345 && media.getMatchingUids().length == 0 && mixed;
    b.append(config ? " config" : " config?" + java.util.Arrays.toString(media.getMatchingUsages()) + mixed);

    // the media tone is heard; not by a capture excluding media; an alarm is not capturable
    android.media.AudioRecord rec = recorder(media);
    boolean source = rec.getState() == android.media.AudioRecord.STATE_INITIALIZED && rec.getAudioSource() == android.media.MediaRecorder.AudioSource.REMOTE_SUBMIX;
    Thread tone = tone(android.media.AudioAttributes.USAGE_MEDIA, 1600);
    Thread.sleep(200);
    int heard = listen(rec, 1200);
    tone.join();
    android.media.AudioRecord rec2 = recorder(noMedia);
    tone = tone(android.media.AudioAttributes.USAGE_MEDIA, 1400);
    Thread.sleep(200);
    int excluded = listen(rec2, 1000);
    tone.join();
    tone = tone(android.media.AudioAttributes.USAGE_ALARM, 1400);
    Thread.sleep(200);
    int alarm = listen(rec, 1000);
    tone.join();
    rec.release();
    rec2.release();
    boolean levels = source && heard > 2000 && excluded < 300 && alarm < 300;
    b.append(levels ? " levels" : " levels?" + source + "," + heard + "," + excluded + "," + alarm);
    // a stopped projection captures nothing
    mp.stop();
    boolean refused = false;
    try { recorder(media); } catch (UnsupportedOperationException e) { refused = true; }
    b.append(refused ? " stopped" : " stopped?");
    return config && levels && refused;
  }

  /** runs on the main thread and waits for the result */
  static <T> T main(Callable<T> c) throws Exception {
    final Object[] r = new Object[2];
    final boolean[] done = {false};
    new Handler(Looper.getMainLooper()).post(() -> {
      try { r[0] = c.call(); } catch (Throwable e) { r[1] = e; }
      synchronized (done) { done[0] = true; done.notifyAll(); }
    });
    synchronized (done) { while (!done[0]) done.wait(); }
    if (r[1] instanceof Exception) throw (Exception) r[1];
    if (r[1] != null) throw new RuntimeException((Throwable) r[1]);
    @SuppressWarnings("unchecked") T v = (T) r[0];
    return v;
  }

  /** the latest image's pixel (ARGB) at a fraction of its size, or 0 */
  static int pixel(Image im, float fx, float fy) {
    Image.Plane p = im.getPlanes()[0];
    ByteBuffer buf = p.getBuffer();
    int x = (int) (im.getWidth() * fx), y = (int) (im.getHeight() * fy);
    int off = y * p.getRowStride() + x * p.getPixelStride();
    int r = buf.get(off) & 0xff, g = buf.get(off + 1) & 0xff, bl = buf.get(off + 2) & 0xff, a = buf.get(off + 3) & 0xff;
    return Color.argb(a, r, g, bl);
  }
  /** waits for an image whose pixel there matches */
  static int waitPixel(ImageReader reader, float fx, float fy, java.util.function.IntPredicate want, long ms) throws InterruptedException {
    long until = System.currentTimeMillis() + ms;
    int last = 0;
    while (System.currentTimeMillis() < until) {
      Image im = reader.acquireLatestImage();
      if (im != null) {
        last = pixel(im, fx, fy);
        im.close();
        if (want.test(last)) return last;
      }
      Thread.sleep(30);
    }
    return last;
  }
  static boolean red(int c) { return Color.red(c) > 200 && Color.green(c) < 60 && Color.blue(c) < 60; }
  static boolean blue(int c) { return Color.blue(c) > 200 && Color.red(c) < 60 && Color.green(c) < 60; }

  static boolean displays(MainActivity t, StringBuilder b) throws Exception {
    boolean ok = true;
    DisplayManager dm = t.getSystemService(DisplayManager.class);
    HandlerThread ht = new HandlerThread("display-cb");
    ht.start();
    Handler h = new Handler(ht.getLooper());
    final StringBuilder events = new StringBuilder(), states = new StringBuilder();
    DisplayManager.DisplayListener l = new DisplayManager.DisplayListener() {
      @Override public void onDisplayAdded(int id) { synchronized (events) { events.append("a").append(id).append(' '); } }
      @Override public void onDisplayChanged(int id) { synchronized (events) { events.append("c").append(id).append(' '); } }
      @Override public void onDisplayRemoved(int id) { synchronized (events) { events.append("r").append(id).append(' '); } }
    };
    dm.registerDisplayListener(l, h);
    ImageReader reader = ImageReader.newInstance(200, 150, PixelFormat.RGBA_8888, 2);
    VirtualDisplay.Callback cb = new VirtualDisplay.Callback() {
      @Override public void onPaused() { synchronized (states) { states.append("paused "); } }
      @Override public void onResumed() { synchronized (states) { states.append("resumed "); } }
      @Override public void onStopped() { synchronized (states) { states.append("stopped "); } }
    };
    VirtualDisplay vd = dm.createVirtualDisplay("a2w-test", 200, 150, 160, reader.getSurface(),
        DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY | DisplayManager.VIRTUAL_DISPLAY_FLAG_PRESENTATION, cb, h);
    Display d = vd.getDisplay();
    int id = d.getDisplayId();
    android.util.DisplayMetrics m = new android.util.DisplayMetrics();
    d.getMetrics(m);
    boolean listed = false, presentations = false;
    for (Display x : dm.getDisplays()) if (x.getDisplayId() == id) listed = true;
    for (Display x : dm.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)) if (x.getDisplayId() == id) presentations = true;
    boolean created = id >= 2 && "a2w-test".equals(d.getName()) && d.getWidth() == 200 && d.getHeight() == 150 && m.densityDpi == 160
        && d.getFlags() == (Display.FLAG_PRIVATE | Display.FLAG_PRESENTATION) && d.isValid() && dm.getDisplay(id) == d && listed && presentations
        && vd.getSurface() == reader.getSurface()
        && RoutingChecks.waitFor(() -> events.toString().contains("a" + id + " ") && states.toString().startsWith("resumed"), 3000)
        && d.getState() == Display.STATE_ON;
    b.append(created ? " created" : " created?" + id + "," + d + "," + listed + presentations + "[" + events + "][" + states + "]");
    ok &= created;

    // mirroring needs a projection; a presentation needs a presentation display
    boolean mirror = false, publicMirror = false, onDefault = false;
    try { dm.createVirtualDisplay("m", 10, 10, 160, null, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR); } catch (SecurityException e) { mirror = true; }
    try { dm.createVirtualDisplay("p", 10, 10, 160, null, DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC); } catch (SecurityException e) { publicMirror = true; }
    onDefault = main(() -> {
      try { new Presentation(t, t.getDisplay()).show(); return false; } catch (WindowManager.InvalidDisplayException e) { return true; }
    });
    b.append(mirror && publicMirror && onDefault ? " rules" : " rules?" + mirror + publicMirror + onDefault);
    ok &= mirror && publicMirror && onDefault;

    // a presentation on the display: drawn into its surface
    final boolean[] removed = {false};
    final Presentation[] pres = new Presentation[1];
    main(() -> {
      Presentation p = new Presentation(t, d) {
        @Override public void onDisplayRemoved() { removed[0] = true; }
      };
      FrameLayout f = new FrameLayout(p.getContext());
      f.setBackgroundColor(Color.RED);
      p.setContentView(f);
      p.show();
      pres[0] = p;
      return null;
    });
    int px = waitPixel(reader, 0.5f, 0.5f, DisplayChecks::red, 3000);
    boolean presented = red(px) && pres[0].getDisplay() == d && pres[0].isShowing();
    b.append(presented ? " presentation" : " presentation?" + Integer.toHexString(px));
    ok &= presented;

    // a display context's window manager: a window on the display, over the presentation
    final View[] added = new View[1];
    main(() -> {
      Context dc = t.createDisplayContext(d);
      WindowManager wm = dc.getSystemService(WindowManager.class);
      TextView tv = new TextView(dc);
      tv.setBackgroundColor(Color.BLUE);
      WindowManager.LayoutParams lp = new WindowManager.LayoutParams(80, 60, WindowManager.LayoutParams.TYPE_PRIVATE_PRESENTATION, 0, PixelFormat.OPAQUE);
      lp.gravity = Gravity.TOP | Gravity.LEFT;
      wm.addView(tv, lp);
      added[0] = tv;
      return dc.getDisplay() == d && wm.getDefaultDisplay() == d;
    });
    int[] both = new int[2];
    long until = System.currentTimeMillis() + 3000;
    while (System.currentTimeMillis() < until) {
      Image im = reader.acquireLatestImage();
      if (im != null) {
        both[0] = pixel(im, 0.1f, 0.1f);
        both[1] = pixel(im, 0.75f, 0.75f);
        im.close();
        if (blue(both[0]) && red(both[1])) break;
      }
      Thread.sleep(30);
    }
    int corner = both[0], middle = both[1];
    boolean context = blue(corner) && red(middle);
    b.append(context ? " context" : " context?" + Integer.toHexString(corner) + "," + Integer.toHexString(middle));
    ok &= context;

    // resized, paused without a surface, resumed with it; released: removed, the presentation cancelled
    vd.resize(100, 80, 120);
    boolean resized = RoutingChecks.waitFor(() -> events.toString().contains("c" + id), 3000) && d.getWidth() == 100 && d.getHeight() == 80;
    vd.setSurface(null);
    boolean paused = RoutingChecks.waitFor(() -> states.toString().contains("paused"), 3000) && d.getState() == Display.STATE_OFF;
    vd.setSurface(reader.getSurface());
    boolean resumed = RoutingChecks.waitFor(() -> states.toString().endsWith("paused resumed "), 3000) && d.getState() == Display.STATE_ON;
    vd.release();
    boolean released = RoutingChecks.waitFor(() -> events.toString().contains("r" + id) && removed[0] && states.toString().endsWith("stopped "), 3000)
        && !d.isValid() && dm.getDisplay(id) == null && main(() -> !pres[0].isShowing() && added[0].getWindowToken() == null);
    b.append(resized && paused && resumed && released ? " lifecycle" : " lifecycle?" + resized + paused + resumed + released + "[" + events + "][" + states + "]");
    ok &= resized && paused && resumed && released;
    dm.unregisterDisplayListener(l);
    reader.close();
    ht.quitSafely();
    return ok;
  }

  static String shell(UiAutomation ui, String cmd) throws Exception {
    try (InputStream in = new android.os.ParcelFileDescriptor.AutoCloseInputStream(ui.executeShellCommand(cmd))) {
      java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[256];
      for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n);
      return o.toString("UTF-8").trim();
    }
  }

  static boolean automation(MainActivity t, StringBuilder b) throws Exception {
    UiAutomation ui = new Instrumentation().getUiAutomation();
    // the shell
    String echo = shell(ui, "echo hello 'two words'");
    String size = shell(ui, "wm size");
    String put = shell(ui, "settings put global a2w_test_key 42");
    String get = shell(ui, "settings get global a2w_test_key");
    String missing = shell(ui, "no-such-command");
    String id = shell(ui, "id");
    boolean shellOk = "hello two words".equals(echo) && size.startsWith("Physical size: ") && put.isEmpty() && "42".equals(get) && missing.isEmpty()
        && id.startsWith("uid=") && "42".equals(android.provider.Settings.Global.getString(t.getContentResolver(), "a2w_test_key"));
    b.append(shellOk ? " shell" : " shell?[" + echo + "][" + size + "][" + get + "][" + id + "]");
    // permissions revoked and granted again; monkey
    ui.revokeRuntimePermission(t.getPackageName(), android.Manifest.permission.CAMERA);
    boolean revoked = t.checkSelfPermission(android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_DENIED;
    ui.grantRuntimePermission(t.getPackageName(), android.Manifest.permission.CAMERA);
    boolean granted = t.checkSelfPermission(android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED;
    ui.setRunAsMonkey(true);
    boolean monkey = android.app.ActivityManager.isUserAMonkey();
    ui.setRunAsMonkey(false);
    boolean perms = revoked && granted && monkey && !android.app.ActivityManager.isUserAMonkey();
    b.append(perms ? " perms" : " perms?" + revoked + granted + monkey);
    // the windows, a node tree, an event, a screenshot
    List<android.view.accessibility.AccessibilityWindowInfo> windows = ui.getWindows();
    AccessibilityNodeInfo root = ui.getRootInActiveWindow();
    Bitmap shot = ui.takeScreenshot();
    final TextView[] tv = new TextView[1];
    android.view.accessibility.AccessibilityEvent ev = ui.executeAndWaitForEvent(() -> {
      try {
        main(() -> {
          tv[0] = new TextView(t);
          tv[0].setText("a2w automation");
          ((android.view.ViewGroup) t.getWindow().getDecorView()).addView(tv[0], new android.view.ViewGroup.LayoutParams(1, 1));
          tv[0].sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED);
          return null;
        });
      } catch (Exception e) { throw new RuntimeException(e); }
    }, e -> e.getEventType() == android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED, 3000);
    main(() -> { ((android.view.ViewGroup) t.getWindow().getDecorView()).removeView(tv[0]); return null; });
    boolean timedOut = false;
    try { ui.executeAndWaitForEvent(() -> { }, e -> false, 100); } catch (java.util.concurrent.TimeoutException e) { timedOut = true; }
    boolean tree = windows != null && !windows.isEmpty() && windows.get(0).isActive() && windows.get(0).getRoot() != null
        && root != null && root.getChildCount() > 0 && shot != null && shot.getWidth() > 0 && ev != null && timedOut
        && !t.getSystemService(android.view.accessibility.AccessibilityManager.class).isEnabled();
    b.append(tree ? " tree" : " tree?" + (windows == null ? -1 : windows.size()) + "," + (root != null) + "," + (shot != null) + "," + (ev != null) + timedOut);
    return shellOk && perms && tree;
  }

  static boolean projection(MainActivity t, StringBuilder b) throws Exception {
    boolean ok = true;
    MediaProjectionManager pm = t.getSystemService(MediaProjectionManager.class);
    Intent consent = pm.createScreenCaptureIntent();
    boolean intent = consent.getComponent() != null && "com.android.systemui".equals(consent.getComponent().getPackageName())
        && pm.getMediaProjection(android.app.Activity.RESULT_CANCELED, new Intent()) == null;
    // the user's consent: the dialog, answered through UI automation
    UiAutomation ui = new Instrumentation().getUiAutomation();
    final Object[] result = new Object[2];
    main(() -> { t.startForResult(consent, (code, data) -> { result[0] = code; result[1] = data; }); return null; });
    AccessibilityNodeInfo start = null;
    for (int i = 0; i < 100 && start == null; i++) {
      Thread.sleep(30);
      AccessibilityNodeInfo root = ui.getRootInActiveWindow();
      List<AccessibilityNodeInfo> l = root == null ? null : root.findAccessibilityNodeInfosByText("Start now");
      if (l != null && !l.isEmpty()) start = l.get(0);
    }
    boolean clicked = start != null && start.performAction(AccessibilityNodeInfo.ACTION_CLICK);
    boolean answered = RoutingChecks.waitFor(() -> result[0] != null, 3000) && Integer.valueOf(android.app.Activity.RESULT_OK).equals(result[0]);
    MediaProjection mp = answered ? pm.getMediaProjection((Integer) result[0], (Intent) result[1]) : null;
    String dbg = "";
    if (!clicked) {
      AccessibilityNodeInfo root = ui.getRootInActiveWindow();
      List<android.view.accessibility.AccessibilityWindowInfo> ws = ui.getWindows();
      dbg = "[" + (ws == null ? -1 : ws.size()) + "," + (root == null ? "null" : root.getClassName() + "/" + root.getChildCount()) + "]";
      if (ws != null) for (android.view.accessibility.AccessibilityWindowInfo w : ws) {
        AccessibilityNodeInfo r = w.getRoot();
        dbg += "{" + w.getType() + "," + w.isActive() + "," + w.getTitle() + "," + (r == null ? "null" : r.findAccessibilityNodeInfosByText("Start now").size()
            + "/" + r.findAccessibilityNodeInfosByText("Cancel").size()) + "}";
      }
    }
    b.append(intent && clicked && answered && mp != null ? " consent" : " consent?" + intent + clicked + answered + (mp != null) + dbg);
    ok &= intent && clicked && answered && mp != null;
    if (mp == null) return false;

    // a mirroring display of the projection: the screen in its surface
    HandlerThread ht = new HandlerThread("projection-cb");
    ht.start();
    Handler h = new Handler(ht.getLooper());
    final StringBuilder states = new StringBuilder();
    mp.registerCallback(new MediaProjection.Callback() {
      @Override public void onStop() { synchronized (states) { states.append("projection-stop "); } }
    }, h);
    ImageReader reader = ImageReader.newInstance(120, 200, PixelFormat.RGBA_8888, 2);
    VirtualDisplay vd = mp.createVirtualDisplay("a2w-capture", 120, 200, 160, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, reader.getSurface(),
        new VirtualDisplay.Callback() {
          @Override public void onStopped() { synchronized (states) { states.append("display-stop "); } }
        }, h);
    // a red cover over the activity: the screen, mirrored, is red
    final View[] cover = new View[1];
    main(() -> {
      cover[0] = new View(t);
      cover[0].setBackgroundColor(Color.RED);
      WindowManager.LayoutParams lp = new WindowManager.LayoutParams(WindowManager.LayoutParams.TYPE_APPLICATION,
          WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE, PixelFormat.OPAQUE);
      t.getWindowManager().addView(cover[0], lp);
      return null;
    });
    int px = waitPixel(reader, 0.5f, 0.5f, DisplayChecks::red, 3000);
    main(() -> { t.getWindowManager().removeView(cover[0]); return null; });
    int lit = red(px) ? 1 : 0;
    boolean mirrored = vd != null && (vd.getDisplay().getFlags() & Display.FLAG_PRESENTATION) != 0 && lit > 0;
    b.append(mirrored ? " mirrored" : " mirrored?" + (vd != null) + "," + lit + "," + Integer.toHexString(px));
    ok &= mirrored;

    // stopping: the projection's callbacks, its display stops; a stopped projection makes no display
    mp.stop();
    boolean stopped = RoutingChecks.waitFor(() -> states.toString().contains("projection-stop") && states.toString().contains("display-stop"), 3000)
        && vd.getDisplay().getState() == Display.STATE_OFF;
    boolean stale = false;
    try { mp.createVirtualDisplay("again", 10, 10, 160, 0, null, null, null); } catch (SecurityException e) { stale = true; }
    vd.release();

    // the app op allowed (the shell's appops): no dialog
    String set = shell(ui, "appops set " + t.getPackageName() + " PROJECT_MEDIA allow");
    String got = shell(ui, "appops get " + t.getPackageName() + " PROJECT_MEDIA");
    final Object[] r2 = new Object[2];
    main(() -> { t.startForResult(pm.createScreenCaptureIntent(), (code, data) -> { r2[0] = code; r2[1] = data; }); return null; });
    boolean direct = RoutingChecks.waitFor(() -> r2[0] != null, 3000) && Integer.valueOf(android.app.Activity.RESULT_OK).equals(r2[0]);
    MediaProjection mp2 = direct ? pm.getMediaProjection((Integer) r2[0], (Intent) r2[1]) : null;
    if (mp2 != null) mp2.stop();
    shell(ui, "appops set " + t.getPackageName() + " PROJECT_MEDIA default");
    boolean appop = set.isEmpty() && "PROJECT_MEDIA: allow".equals(got) && direct && mp2 != null;
    b.append(stopped && stale && appop ? " stop" : " stop?" + stopped + stale + appop + "[" + states + "][" + set + "][" + got + "]");
    ok &= stopped && stale && appop;
    reader.close();
    ht.quitSafely();
    return ok;
  }
}
