package a2w;

import android.content.Context;
import android.content.res.AssetManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.view.InputEvent;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.SurfaceView;
import android.view.View;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * The Java side of the runtime's libandroid (native/libandroid, ARM code in the emulator): the static methods it calls
 * through JNI (named and typed as its JNI_OnLoad looks them up, which puts them in the app's JNI table), for native
 * windows, the native activity, input queues, assets, the configuration, sensors, the main thread's looper, the
 * audio of its OpenSL ES and AAudio, its camera and image readers (the NDK's camera2 and AImageReader), and its media
 * codecs, extractors, muxers and DRM (libmediandk).
 */
public final class NativeBridge {
  private NativeBridge() {}

  static Context app() { return android.app.ActivityThread.currentApplication(); }

  // ---------------------------------------------------------------- windows
  /** a PixelFormat as a native window's format: WINDOW_FORMAT_RGBA_8888 (1), RGBX_8888 (2) or RGB_565 (4); OPAQUE
   *  is RGBX_8888 and the translucent formats RGBA_8888, as the compositor makes them */
  public static int nativeFormat(int pixelFormat) {
    switch (pixelFormat) {
      case PixelFormat.RGBA_8888: return 1;
      case PixelFormat.RGBX_8888: case PixelFormat.OPAQUE: return 2;
      case PixelFormat.RGB_565: return 4;
      default: return 1;
    }
  }
  /** ANativeWindow_getWidth (0), getHeight (1), getFormat (2) of a surface */
  public static int naSurfaceInfo(Object surface, int which, int unused) {
    if (!(surface instanceof Surface)) return -22;
    Surface s = (Surface) surface;
    if (which < 2) return s.a2w$info()[which];
    View v = s.a2w$owner();
    if (v instanceof NativeSurfaceView) return ((NativeSurfaceView) v).nativeFormat();
    if (v instanceof SurfaceView) return nativeFormat(((SurfaceView) v).a2w$format());
    return 1;
  }
  private static final Paint FILTER = new Paint(Paint.FILTER_BITMAP_FLAG);
  private static final HashMap<Surface, Bitmap> BUFFERS = new HashMap<>();
  /** ANativeWindow_unlockAndPost: the buffer native code drew, scaled to the surface */
  public static void naPost(Object surface, byte[] px, int w, int h, int stride, int format) {
    if (!(surface instanceof Surface) || px == null || w <= 0 || h <= 0) return;
    Surface s = (Surface) surface;
    View v = s.a2w$owner();
    if (v instanceof NativeSurfaceView) ((NativeSurfaceView) v).softwarePosted();
    int[] argb = new int[w * h];
    if (format == 4) {
      for (int y = 0; y < h; y++)
        for (int x = 0; x < w; x++) {
          int o = 2 * (y * stride + x);
          int c = (px[o] & 0xff) | (px[o + 1] & 0xff) << 8;
          int r = c >> 11 & 31, g = c >> 5 & 63, b = c & 31;
          argb[y * w + x] = 0xff000000 | (r << 3 | r >> 2) << 16 | (g << 2 | g >> 4) << 8 | (b << 3 | b >> 2);
        }
    } else {
      boolean opaque = format == 2;
      for (int y = 0; y < h; y++)
        for (int x = 0; x < w; x++) {
          int o = 4 * (y * stride + x);
          int a = opaque ? 0xff : px[o + 3] & 0xff;
          argb[y * w + x] = a << 24 | (px[o] & 0xff) << 16 | (px[o + 1] & 0xff) << 8 | (px[o + 2] & 0xff);
        }
    }
    Bitmap b = BUFFERS.get(s);
    if (b == null || b.getWidth() != w || b.getHeight() != h) { b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); BUFFERS.put(s, b); }
    b.setPixels(argb, 0, w, 0, 0, w, h);
    Canvas c;
    try { c = s.lockCanvas(null); } catch (RuntimeException e) { return; }
    if (c == null) return;
    try {
      c.drawColor(0, android.graphics.PorterDuff.Mode.CLEAR);
      c.drawBitmap(b, null, new Rect(0, 0, c.getWidth(), c.getHeight()), FILTER);
    } finally {
      s.unlockCanvasAndPost(c);
    }
  }
  /** ANativeWindow_setBuffersGeometry: a native activity's GL buffers take that size */
  public static void naGeometry(Object surface, int w, int h, int format) {
    View v = surface instanceof Surface ? ((Surface) surface).a2w$owner() : null;
    if (v instanceof NativeSurfaceView) ((NativeSurfaceView) v).setBuffers(w, h);
  }

  // ---------------------------------------------------------------- the activity
  /** ANativeActivity_finish (0), setWindowFlags (1), setWindowFormat (2), showSoftInput (3), hideSoftInput (4) */
  public static void naActivity(Object activity, int cmd, int a, int b) {
    if (activity instanceof android.app.NativeActivity) android.app.NativeActivity.a2w$work((android.app.NativeActivity) activity, cmd, a, b);
  }

  // ---------------------------------------------------------------- input
  public static void naInputFinished(int queue, int seq, boolean handled) { android.view.InputQueue.a2w$finished(queue, seq, handled); }
  public static int naQueuePtr(Object queue, int a, int b) { return queue instanceof android.view.InputQueue ? (int) ((android.view.InputQueue) queue).getNativePtr() : 0; }
  public static int[] naEventData(Object event, int a, int b) { return event instanceof InputEvent ? pack((InputEvent) event) : null; }
  public static Object naEventToJava(int[] data, int a, int b) { return unpack(data); }

  private static void add(ArrayList<Integer> l, long v) { l.add((int) v); l.add((int) (v >>> 32)); }
  /** an event as libandroid reads it (android.c parse_event): type, device, source, action, flags, meta, down and
   *  event time (ns, two words each), then a key's code, scan code and repeat count, or a motion's buttons, edges,
   *  action button, classification, precisions and raw offsets (float bits), pointers P, history H, P x (id, tool)
   *  and H + 1 samples of time (two words) and, for each pointer, its axes as (count, count x (axis, value bits)) */
  public static int[] pack(InputEvent e) {
    ArrayList<Integer> d = new ArrayList<>();
    if (e instanceof KeyEvent) {
      KeyEvent k = (KeyEvent) e;
      d.add(1); d.add(k.getDeviceId()); d.add(k.getSource()); d.add(k.getAction()); d.add(k.getFlags()); d.add(k.getMetaState());
      add(d, k.getDownTime() * 1000000L); add(d, k.getEventTime() * 1000000L);
      d.add(k.getKeyCode()); d.add(k.getScanCode()); d.add(k.getRepeatCount());
    } else {
      MotionEvent m = (MotionEvent) e;
      int np = Math.min(16, m.getPointerCount()), nh = m.getHistorySize();
      d.add(2); d.add(m.getDeviceId()); d.add(m.getSource()); d.add(m.getAction()); d.add(m.getFlags()); d.add(m.getMetaState());
      add(d, m.getDownTime() * 1000000L); add(d, m.getEventTime() * 1000000L);
      d.add(m.getButtonState()); d.add(m.getEdgeFlags()); d.add(m.getActionButton()); d.add(m.getClassification());
      d.add(Float.floatToRawIntBits(m.getXPrecision())); d.add(Float.floatToRawIntBits(m.getYPrecision()));
      d.add(Float.floatToRawIntBits(m.getRawX() - m.getX())); d.add(Float.floatToRawIntBits(m.getRawY() - m.getY()));
      d.add(np); d.add(nh);
      for (int p = 0; p < np; p++) { d.add(m.getPointerId(p)); d.add(m.getToolType(p)); }
      for (int s = 0; s <= nh; s++) {
        add(d, (s < nh ? m.getHistoricalEventTime(s) : m.getEventTime()) * 1000000L);
        for (int p = 0; p < np; p++) {
          int at = d.size();
          d.add(0);
          int n = 0;
          for (int axis = 0; axis < 54; axis++) {
            float v = s < nh ? m.getHistoricalAxisValue(axis, p, s) : m.getAxisValue(axis, p);
            if (v == 0) continue;
            d.add(axis); d.add(Float.floatToRawIntBits(v));
            n++;
          }
          d.set(at, n);
        }
      }
    }
    int[] r = new int[d.size()];
    for (int i = 0; i < r.length; i++) r[i] = d.get(i);
    return r;
  }
  private static long i64(int[] d, int i) { return (d[i] & 0xffffffffL) | (long) d[i + 1] << 32; }
  /** AInputEvent_toJava: the event pack made */
  public static InputEvent unpack(int[] d) {
    if (d == null || d.length < 13) return null;
    long down = i64(d, 6) / 1000000L, time = i64(d, 8) / 1000000L;
    if (d[0] == 1) return new KeyEvent(down, time, d[3], d[10], d[12], d[5], d[1], d[11], d[4], d[2]);
    if (d[0] != 2 || d.length < 20) return null;
    int np = d[18], nh = d[19], k = 20;
    MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[np];
    for (int p = 0; p < np; p++) {
      props[p] = new MotionEvent.PointerProperties();
      props[p].id = d[k++];
      props[p].toolType = d[k++];
    }
    MotionEvent m = null;
    for (int s = 0; s <= nh; s++) {
      long t = i64(d, k) / 1000000L;
      k += 2;
      MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[np];
      for (int p = 0; p < np; p++) {
        coords[p] = new MotionEvent.PointerCoords();
        int n = d[k++];
        for (int a = 0; a < n; a++, k += 2) coords[p].setAxisValue(d[k], Float.intBitsToFloat(d[k + 1]));
      }
      if (m == null) {
        m = MotionEvent.obtain(down, nh == 0 ? time : t, d[3], np, props, coords, d[5], d[10], Float.intBitsToFloat(d[14]),
            Float.intBitsToFloat(d[15]), d[1], d[11], d[2], d[4]);
      } else m.addBatch(s == nh ? time : t, coords, d[5]);
    }
    if (m != null) m.a2wSetRawOffset(Float.intBitsToFloat(d[16]), Float.intBitsToFloat(d[17]));
    return m;
  }

  // ---------------------------------------------------------------- assets
  private static AssetManager assets(Object am) { return am instanceof AssetManager ? (AssetManager) am : app().getAssets(); }
  private static String strip(String n) {
    while (n.startsWith("/")) n = n.substring(1);
    while (n.endsWith("/")) n = n.substring(0, n.length() - 1);
    return n;
  }
  /** AAssetManager_open: the asset's bytes, or null */
  public static byte[] naAsset(Object am, String name, int what) {
    if (name == null) return null;
    try (java.io.InputStream in = assets(am).open(strip(name))) {
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[65536];
      for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
      return out.toByteArray();
    } catch (java.io.IOException e) {
      return null;
    }
  }
  /** AAsset_openFileDescriptor: an asset stored uncompressed, {offset, length} in the APK file; else null */
  public static int[] naAssetInfo(Object am, String name, int what) {
    String e = "assets/" + strip(name);
    if (Host.apkMethod(e) != 0) return null;
    int off = Host.apkOffset(e);
    return off < 0 ? null : new int[] {off, Host.apkSize(e)};
  }
  /** AAssetManager_openDir: the files (not the folders) in an asset folder */
  public static String[] naAssetDir(Object am, String dir, int what) {
    String p = strip(dir == null ? "" : dir);
    String prefix = "assets/" + (p.isEmpty() ? "" : p + "/");
    String all = Host.apkList(prefix);
    List<String> files = new ArrayList<>();
    if (!all.isEmpty()) for (String n : all.split("\n")) if (Host.apkMethod(prefix + n) >= 0) files.add(n);
    return files.toArray(new String[0]);
  }
  /** the APK file, as the page's file system has it */
  public static String naApkPath(int a, int b, int c) { return app().getApplicationInfo().sourceDir; }

  // ---------------------------------------------------------------- configuration
  /** AConfiguration_fromAssetManager: mcc, mnc, language (2), country (2), orientation, touchscreen, density, keyboard,
   *  navigation, keys hidden, navigation hidden, SDK, screen size, long, round, UI mode type and night, width,
   *  height and smallest width (dp), layout direction, grammatical gender */
  public static int[] naConfig(Object am, int a, int b) {
    Configuration c = app().getResources().getConfiguration();
    java.util.Locale l = c.getLocales().isEmpty() ? java.util.Locale.getDefault() : c.getLocales().get(0);
    String lang = l.getLanguage(), country = l.getCountry();
    int sl = c.screenLayout;
    return new int[] {c.mcc, c.mnc, lang.length() >= 2 ? lang.charAt(0) : 0, lang.length() >= 2 ? lang.charAt(1) : 0,
        country.length() >= 2 ? country.charAt(0) : 0, country.length() >= 2 ? country.charAt(1) : 0,
        c.orientation, c.touchscreen, c.densityDpi, c.keyboard, c.navigation, c.keyboardHidden, c.navigationHidden,
        android.os.Build.VERSION.SDK_INT, sl & Configuration.SCREENLAYOUT_SIZE_MASK, (sl & Configuration.SCREENLAYOUT_LONG_MASK) >> 4,
        (sl & Configuration.SCREENLAYOUT_ROUND_MASK) >> 8, c.uiMode & Configuration.UI_MODE_TYPE_MASK,
        (c.uiMode & Configuration.UI_MODE_NIGHT_MASK) >> 4, c.screenWidthDp, c.screenHeightDp, c.smallestScreenWidthDp,
        (sl & Configuration.SCREENLAYOUT_LAYOUTDIR_MASK) >> 6, c.getGrammaticalGender()};
  }

  // ---------------------------------------------------------------- sensors
  static List<Sensor> sensors() {
    SensorManager sm = (SensorManager) app().getSystemService(Context.SENSOR_SERVICE);
    return sm == null ? new ArrayList<>() : sm.getSensorList(Sensor.TYPE_ALL);
  }
  /** per sensor: type, min delay, FIFO max and reserved events, reporting mode, wake-up */
  public static int[] naSensors(int a, int b, int c) {
    List<Sensor> l = sensors();
    int[] r = new int[6 * l.size()];
    for (int i = 0; i < l.size(); i++) {
      Sensor s = l.get(i);
      r[6 * i] = s.getType(); r[6 * i + 1] = s.getMinDelay(); r[6 * i + 2] = s.getFifoMaxEventCount();
      r[6 * i + 3] = s.getFifoReservedEventCount(); r[6 * i + 4] = s.getReportingMode(); r[6 * i + 5] = s.isWakeUpSensor() ? 1 : 0;
    }
    return r;
  }
  /** per sensor: name, vendor, string type */
  public static String[] naSensorNames(int a, int b, int c) {
    List<Sensor> l = sensors();
    String[] r = new String[3 * l.size()];
    for (int i = 0; i < l.size(); i++) { Sensor s = l.get(i); r[3 * i] = s.getName(); r[3 * i + 1] = s.getVendor(); r[3 * i + 2] = s.getStringType(); }
    return r;
  }
  /** per sensor: resolution, maximum range, power */
  public static float[] naSensorFloats(int a, int b, int c) {
    List<Sensor> l = sensors();
    float[] r = new float[3 * l.size()];
    for (int i = 0; i < l.size(); i++) { Sensor s = l.get(i); r[3 * i] = s.getResolution(); r[3 * i + 1] = s.getMaximumRange(); r[3 * i + 2] = s.getPower(); }
    return r;
  }
  private static final HashMap<String, SensorEventListener> LISTENERS = new HashMap<>();
  /** ASensorEventQueue_enableSensor/registerSensor/setEventRate (on) and disableSensor: a sensor's events go to the
   *  queue, which its looper watches */
  public static boolean naSensorEnable(int queue, int type, int rateUs, boolean on) {
    SensorManager sm = (SensorManager) app().getSystemService(Context.SENSOR_SERVICE);
    if (sm == null) return false;
    String key = queue + ":" + type;
    SensorEventListener old = LISTENERS.remove(key);
    if (old != null) sm.unregisterListener(old);
    if (!on) return true;
    Sensor s = sm.getDefaultSensor(type);
    if (s == null) return false;
    SensorEventListener l = new SensorEventListener() {
      @Override public void onSensorChanged(SensorEvent e) {
        int n = Math.min(16, e.values.length);
        int[] d = new int[5 + n];
        d[0] = type; d[1] = (int) e.timestamp; d[2] = (int) (e.timestamp >>> 32); d[3] = e.accuracy; d[4] = n;
        for (int i = 0; i < n; i++) d[5 + i] = Float.floatToRawIntBits(e.values[i]);
        if (LISTENERS.get(key) == this) Jni.sym("a2w_sensor_push", null, queue, d);
      }
      @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
    };
    LISTENERS.put(key, l);
    return sm.registerListener(l, s, Math.max(0, rateUs));
  }

  // ---------------------------------------------------------------- the main thread's looper
  private static boolean polling;
  /** the main thread's ALooper has fds or frame callbacks: they run on the main thread, a frame at a time */
  public static void naMainLooper(int a, int b, int c) {
    if (polling) return;
    polling = true;
    ViewRoot.mainHandler().post(new Runnable() {
      @Override public void run() {
        int active;
        try { active = Jni.sym("a2w_main_dispatch", null); } catch (RuntimeException e) { Host.uncaught(e); active = 0; }
        if (active != 0) ViewRoot.mainHandler().postDelayed(this, 16);
        else polling = false;
      }
    });
  }

  // ---------------------------------------------------------------- audio (OpenSL ES, AAudio)
  // libandroid converts the app's PCM to and from 16 bits: an AudioTrack plays it, an AudioRecord records it; players
  // of files and URIs are MediaPlayers; decoding to PCM is MediaExtractor and MediaCodec on a thread of its own
  /** an AudioTrack for 16-bit PCM (1 or 2 channels) of at least frames frames of buffer, or null */
  public static Object naAudioOut(int rate, int channels, int frames, int usage, int contentType) {
    try {
      int mask = channels == 1 ? android.media.AudioFormat.CHANNEL_OUT_MONO : android.media.AudioFormat.CHANNEL_OUT_STEREO;
      int min = android.media.AudioTrack.getMinBufferSize(rate, mask, android.media.AudioFormat.ENCODING_PCM_16BIT);
      android.media.AudioTrack t = new android.media.AudioTrack.Builder()
          .setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(usage > 0 ? usage : android.media.AudioAttributes.USAGE_MEDIA)
              .setContentType(contentType > 0 ? contentType : android.media.AudioAttributes.CONTENT_TYPE_MUSIC).build())
          .setAudioFormat(new android.media.AudioFormat.Builder().setSampleRate(rate).setChannelMask(mask)
              .setEncoding(android.media.AudioFormat.ENCODING_PCM_16BIT).build())
          .setBufferSizeInBytes(Math.max(min, frames * channels * 2)).setTransferMode(android.media.AudioTrack.MODE_STREAM).build();
      if (t.getState() == android.media.AudioTrack.STATE_INITIALIZED) return t;
      t.release();
    } catch (RuntimeException e) { /* unsupported rate or format */ }
    return null;
  }
  /** writes 16-bit PCM: bytes written (a blocking write paces the native thread to the playback) */
  public static int naAudioWrite(Object track, byte[] pcm, int len, int blocking) {
    return ((android.media.AudioTrack) track).write(pcm, 0, len, blocking != 0 ? android.media.AudioTrack.WRITE_BLOCKING : android.media.AudioTrack.WRITE_NON_BLOCKING);
  }
  /** an AudioRecord of 16-bit PCM (1 or 2 channels) from source (0: the microphone), or null (no permission, no
   *  microphone) */
  public static Object naAudioIn(int rate, int channels, int frames, int source, int unused) {
    try {
      int mask = channels == 1 ? android.media.AudioFormat.CHANNEL_IN_MONO : android.media.AudioFormat.CHANNEL_IN_STEREO;
      int min = android.media.AudioRecord.getMinBufferSize(rate, mask, android.media.AudioFormat.ENCODING_PCM_16BIT);
      android.media.AudioRecord r = new android.media.AudioRecord(source > 0 ? source : android.media.MediaRecorder.AudioSource.MIC, rate, mask,
          android.media.AudioFormat.ENCODING_PCM_16BIT, Math.max(min, frames * channels * 2));
      if (r.getState() == android.media.AudioRecord.STATE_INITIALIZED) return r;
      r.release();
    } catch (RuntimeException e) { /* no permission or no such source */ }
    return null;
  }
  /** what has been recorded, up to len bytes (it doesn't wait: native code waits between reads) */
  public static int naAudioRead(Object rec, byte[] pcm, int len, int unused) {
    return ((android.media.AudioRecord) rec).read(pcm, 0, len, android.media.AudioRecord.READ_NON_BLOCKING);
  }
  /** an OpenSL ES player of a file's bytes or a URI: a MediaPlayer, prepared asynchronously */
  public static Object naAudioPlayer(String uri, byte[] data, int decode) {
    try {
      if (decode != 0) { NaDecoder d = new NaDecoder(uri, data); d.start(); return d; }
      return new NaPlayer(uri, data);
    } catch (java.io.IOException | RuntimeException e) { return null; }
  }
  /** decoded 16-bit PCM, up to max bytes; an empty array at the end, null while there is none yet */
  public static byte[] naAudioDecoded(Object decoder, int max) { return ((NaDecoder) decoder).take(max); }
  /** an operation on a track, a recording, a player or a decoder (or, for null, the device's output) */
  public static int naAudioOp(Object o, int op, float a, float b) {
    try {
      if (o == null) return op == 50 ? a2w.Audio.sampleRate() : op == 51 ? a2w.Audio.framesPerBuffer() : -1;
      if (o instanceof android.media.AudioTrack) {
        android.media.AudioTrack t = (android.media.AudioTrack) o;
        switch (op) {
          case 1: t.play(); return 0;
          case 2: t.pause(); return 0;
          case 3: t.pause(); t.flush(); return 0;   // at once, what is queued dropped
          case 4: t.flush(); return 0;
          case 5: t.setStereoVolume(a, b); return 0;
          case 6: return t.getPlaybackHeadPosition();
          case 7: t.release(); return 0;
          case 8: return t.getUnderrunCount();
          case 9: return t.getBufferSizeInFrames();
          case 10: return t.setBufferSizeInFrames((int) a);
          case 11: return t.getBufferCapacityInFrames();
          case 12: t.stop(); return 0;   // after what is queued
          default: return -1;
        }
      }
      if (o instanceof android.media.AudioRecord) {
        android.media.AudioRecord r = (android.media.AudioRecord) o;
        switch (op) {
          case 21: r.startRecording(); return r.getRecordingState() == android.media.AudioRecord.RECORDSTATE_RECORDING ? 0 : -1;
          case 22: r.stop(); return 0;
          case 23: r.release(); return 0;
          default: return -1;
        }
      }
      if (o instanceof NaPlayer) return ((NaPlayer) o).op(op, a, b);
      if (o instanceof NaDecoder) return ((NaDecoder) o).op(op);
    } catch (RuntimeException e) { /* a state the call isn't valid in */ }
    return -1;
  }

  /** bytes as a MediaDataSource */
  static final class Bytes extends android.media.MediaDataSource {
    final byte[] d;
    Bytes(byte[] d) { this.d = d; }
    @Override public int readAt(long pos, byte[] b, int off, int n) {
      if (pos >= d.length) return -1;
      int k = (int) Math.min(n, d.length - pos);
      System.arraycopy(d, (int) pos, b, off, k);
      return k;
    }
    @Override public long getSize() { return d.length; }
    @Override public void close() {}
  }

  /** an OpenSL ES player of a file or URI: its MediaPlayer and where it is (0 preparing, 1 prepared, 2 failed,
   *  3 at the end) */
  static final class NaPlayer implements android.media.MediaPlayer.OnPreparedListener, android.media.MediaPlayer.OnCompletionListener,
      android.media.MediaPlayer.OnErrorListener {
    final android.media.MediaPlayer mp = new android.media.MediaPlayer();
    volatile int state;
    NaPlayer(String uri, byte[] data) throws java.io.IOException {
      mp.setOnPreparedListener(this);
      mp.setOnCompletionListener(this);
      mp.setOnErrorListener(this);
      if (data != null) mp.setDataSource(new Bytes(data)); else mp.setDataSource(uri);
      mp.prepareAsync();
    }
    @Override public void onPrepared(android.media.MediaPlayer m) { state = 1; }
    @Override public void onCompletion(android.media.MediaPlayer m) { if (!m.isLooping()) state = 3; }
    @Override public boolean onError(android.media.MediaPlayer m, int what, int extra) { state = 2; return true; }
    int op(int op, float a, float b) {
      switch (op) {
        case 31: if (state == 3) { state = 1; mp.seekTo(0); } mp.start(); return 0;
        case 32: if (mp.isPlaying()) mp.pause(); return 0;
        case 33: if (mp.isPlaying()) mp.pause(); if (state == 1 || state == 3) { mp.seekTo(0); state = 1; } return 0;   // stopped: rewound
        case 34: mp.seekTo((int) a); if (state == 3) state = 1; return 0;
        case 35: return state == 1 || state == 3 ? mp.getCurrentPosition() : 0;
        case 36: return state == 1 || state == 3 ? mp.getDuration() : -1;
        case 37: mp.setLooping(a != 0); return 0;
        case 38: mp.setVolume(a, b); return 0;
        case 39: return state;
        case 40: mp.release(); return 0;
        case 41: return mp.isPlaying() ? 1 : 0;
        default: return -1;
      }
    }
  }

  /** decoding a file or URI to 16-bit PCM for OpenSL ES (a player whose sink is a buffer queue): MediaExtractor and
   *  MediaCodec on a thread of their own, keeping at most about a second ahead of what native code took */
  static final class NaDecoder extends Thread {
    final String uri;
    final byte[] data;
    final java.util.ArrayDeque<byte[]> out = new java.util.ArrayDeque<>();
    int queued;
    volatile int state, rate, channels, durationMs = -1;   // state: 0 decoding, 1 done, 2 failed
    volatile boolean stop;
    NaDecoder(String uri, byte[] data) { super("OpenSL decoder"); this.uri = uri; this.data = data; setDaemon(true); }
    @Override public void run() {
      android.media.MediaExtractor ex = new android.media.MediaExtractor();
      android.media.MediaCodec c = null;
      try {
        if (data != null) ex.setDataSource(new Bytes(data)); else ex.setDataSource(uri);
        android.media.MediaFormat f = null;
        for (int i = 0; i < ex.getTrackCount() && f == null; i++) {
          android.media.MediaFormat g = ex.getTrackFormat(i);
          String m = g.getString(android.media.MediaFormat.KEY_MIME);
          if (m != null && m.startsWith("audio/")) { ex.selectTrack(i); f = g; }
        }
        if (f == null) { state = 2; return; }
        rate = f.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE);
        channels = f.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT);
        if (f.containsKey(android.media.MediaFormat.KEY_DURATION)) durationMs = (int) (f.getLong(android.media.MediaFormat.KEY_DURATION) / 1000);
        c = android.media.MediaCodec.createDecoderByType(f.getString(android.media.MediaFormat.KEY_MIME));
        c.configure(f, null, null, 0);
        c.start();
        android.media.MediaCodec.BufferInfo info = new android.media.MediaCodec.BufferInfo();
        boolean inDone = false, isFloat = false;
        while (!stop) {
          if (!inDone) {
            int i = c.dequeueInputBuffer(10000);
            if (i >= 0) {
              int n = ex.readSampleData(c.getInputBuffer(i), 0);
              if (n < 0) { c.queueInputBuffer(i, 0, 0, 0, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true; }
              else { c.queueInputBuffer(i, 0, n, ex.getSampleTime(), 0); ex.advance(); }
            }
          }
          int o = c.dequeueOutputBuffer(info, 10000);
          if (o == android.media.MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            android.media.MediaFormat g = c.getOutputFormat();
            if (g.containsKey(android.media.MediaFormat.KEY_SAMPLE_RATE)) rate = g.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE);
            if (g.containsKey(android.media.MediaFormat.KEY_CHANNEL_COUNT)) channels = g.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT);
            isFloat = g.containsKey(android.media.MediaFormat.KEY_PCM_ENCODING)
                && g.getInteger(android.media.MediaFormat.KEY_PCM_ENCODING) == android.media.AudioFormat.ENCODING_PCM_FLOAT;
          } else if (o >= 0) {
            java.nio.ByteBuffer b = c.getOutputBuffer(o);
            byte[] pcm = new byte[isFloat ? info.size / 2 : info.size];
            if (b != null && info.size > 0) {
              java.nio.ByteBuffer s = b.duplicate().order(java.nio.ByteOrder.LITTLE_ENDIAN);
              s.position(info.offset);
              if (isFloat) {
                for (int k = 0; k < pcm.length / 2; k++) {
                  int v = Math.round(Math.max(-1f, Math.min(1f, s.getFloat())) * 32767f);
                  pcm[2 * k] = (byte) v; pcm[2 * k + 1] = (byte) (v >> 8);
                }
              } else s.get(pcm);
            }
            c.releaseOutputBuffer(o, false);
            if (pcm.length > 0) synchronized (out) { out.add(pcm); queued += pcm.length; }
            if ((info.flags & android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
          }
          while (!stop && queued > Math.max(1, rate) * Math.max(1, channels) * 2) Thread.sleep(20);
        }
        state = 1;
      } catch (Exception e) {
        state = 2;
      } finally {
        if (c != null) { try { c.stop(); } catch (RuntimeException e) { /* not started */ } c.release(); }
        ex.release();
      }
    }
    byte[] take(int max) {
      synchronized (out) {
        byte[] b = out.peekFirst();
        if (b == null) return state != 0 ? new byte[0] : null;
        if (b.length <= max) { out.removeFirst(); queued -= b.length; return b; }
        byte[] head = java.util.Arrays.copyOf(b, max);
        out.removeFirst();
        out.addFirst(java.util.Arrays.copyOfRange(b, max, b.length));
        queued -= max;
        return head;
      }
    }
    int op(int op) {
      switch (op) {
        case 60: return state;
        case 61: return rate;
        case 62: return channels;
        case 63: return durationMs;
        case 64: stop = true; return 0;
        default: return -1;
      }
    }
  }

  // ---------------------------------------------------------------- image readers (AImageReader) and cameras (camera2 NDK)
  // Events reach libandroid through its exported a2w_image_available, a2w_camera_event and a2w_camera_capture, called
  // on a thread of their own, NdkCallbacks (where the app's callbacks then run, as on a device's camera and image
  // reader threads)
  private static volatile android.os.Handler sNativeHandler;
  /** (from Java, where a thread may wait: System.loadLibrary) the thread of libandroid's callbacks, when the page has
   *  libandroid: starting it waits for its looper, which code called from native code cannot do */
  public static void prepare() {
    if (sNativeHandler != null || !Jni.androidLoaded()) return;
    synchronized (NativeBridge.class) {
      if (sNativeHandler != null) return;
      android.os.HandlerThread t = new android.os.HandlerThread("NdkCallbacks");
      t.start();
      sNativeHandler = new android.os.Handler(t.getLooper());
    }
  }
  static android.os.Handler nativeHandler() {
    android.os.Handler h = sNativeHandler;
    if (h != null) return h;
    // (no library loaded from Java yet: the main thread's looper)
    return new android.os.Handler(android.os.Looper.getMainLooper());
  }
  static void nativeEvent(String fn, Object... args) {
    try { Jni.sym(fn, null, args); } catch (RuntimeException e) { Host.uncaught(e); }
  }
  /** an ImageReader whose new images call a2w_image_available(handle), or null */
  public static Object naImageReader(int width, int height, int format, int maxImages, int handle) {
    try {
      android.media.ImageReader r = android.media.ImageReader.newInstance(width, height, format, maxImages);
      r.setOnImageAvailableListener(rd -> nativeEvent("a2w_image_available", handle), nativeHandler());
      return r;
    } catch (RuntimeException e) { return null; }
  }
  /** a reader's surface (op 1), its next image (2) or its latest (3): null when there is none (op 9 of naImageOp says
   *  whether all its images were out) */
  public static Object naImageObj(Object o, int op) {
    android.media.ImageReader r = (android.media.ImageReader) o;
    if (op == 1) return r.getSurface();
    try {
      READER_FULL.remove(r);
      return op == 2 ? r.acquireNextImage() : r.acquireLatestImage();
    } catch (IllegalStateException e) { READER_FULL.put(r, Boolean.TRUE); return null; }
  }
  private static final java.util.WeakHashMap<Object, Boolean> READER_FULL = new java.util.WeakHashMap<>();
  /** an image's (or reader's) numbers: 10 width, 11 height, 12 format, 13 planes, 14-17 the crop rectangle, 20 + i a
   *  plane's row stride, 30 + i its pixel stride, 40 close; 9 a reader's last acquire found all its images out,
   *  41 close a reader */
  public static int naImageOp(Object o, int op, int a) {
    try {
      if (o instanceof android.media.ImageReader) {
        android.media.ImageReader r = (android.media.ImageReader) o;
        if (op == 9) return READER_FULL.containsKey(r) ? 1 : 0;
        if (op == 41) { r.close(); return 0; }
        return -1;
      }
      android.media.Image im = (android.media.Image) o;
      switch (op) {
        case 10: return im.getWidth();
        case 11: return im.getHeight();
        case 12: return im.getFormat();
        case 13: return im.getPlanes().length;
        case 14: return im.getCropRect().left;
        case 15: return im.getCropRect().top;
        case 16: return im.getCropRect().right;
        case 17: return im.getCropRect().bottom;
        case 40: im.close(); return 0;
        default:
          if (op >= 20 && op < 30) return im.getPlanes()[op - 20].getRowStride();
          if (op >= 30 && op < 40) return im.getPlanes()[op - 30].getPixelStride();
          return -1;
      }
    } catch (RuntimeException e) { return -1; }
  }
  public static long naImageTime(Object image) { return ((android.media.Image) image).getTimestamp(); }
  /** a plane's bytes */
  public static byte[] naImagePlane(Object image, int plane) {
    java.nio.ByteBuffer b = ((android.media.Image) image).getPlanes()[plane].getBuffer().duplicate();
    b.position(0);
    byte[] d = new byte[b.remaining()];
    b.get(d);
    return d;
  }

  static android.hardware.camera2.CameraManager cameras() { return (android.hardware.camera2.CameraManager) app().getSystemService(Context.CAMERA_SERVICE); }
  public static String[] naCameraIds() {
    try { return cameras().getCameraIdList(); } catch (Exception e) { return new String[0]; }
  }
  /** a camera's characteristics (result null) or a capture result's metadata, for the NDK's ACameraMetadata: the
   *  names, and per name {type, count, values as ints (floats' bits, longs and doubles as two words, rationals as
   *  numerator and denominator)}; the stream configuration map as the scaler's configuration and duration tables */
  public static Object[] naCameraMeta(String id, Object result) {
    android.hardware.camera2.impl.CameraMetadataNative m;
    try {
      m = result instanceof android.hardware.camera2.CaptureResult ? ((android.hardware.camera2.CaptureResult) result).getNativeCopy()
          : cameras().getCameraCharacteristics(id).getNativeCopy();
    } catch (Exception e) { return null; }
    ArrayList<String> names = new ArrayList<>();
    ArrayList<int[]> vals = new ArrayList<>();
    for (String n : m.a2w$names()) {
      Object v = m.a2w$get(n);
      if (v instanceof android.hardware.camera2.params.StreamConfigurationMap) { streamTables((android.hardware.camera2.params.StreamConfigurationMap) v, names, vals); continue; }
      int[] e = MetaCodec.encode(v);
      if (e != null) { names.add(n); vals.add(e); }
    }
    return new Object[] {names.toArray(new String[0]), vals.toArray(new int[0][])};
  }
  /** a camera's template settings (CameraDevice.createCaptureRequest's), as naCameraMeta gives metadata; null for a
   *  template the camera does not support (or no such camera) */
  public static Object[] naCameraTemplate(String id, int template) {
    android.hardware.camera2.impl.A2wCameras.Info c = android.hardware.camera2.impl.A2wCameras.camera(id);
    if (c == null) return null;
    android.hardware.camera2.impl.CameraMetadataNative m;
    try { m = android.hardware.camera2.impl.A2wCameras.template(c, template); } catch (RuntimeException e) { return null; }
    ArrayList<String> names = new ArrayList<>();
    ArrayList<int[]> vals = new ArrayList<>();
    for (String n : m.a2w$names()) {
      int[] e = MetaCodec.encode(m.a2w$get(n));
      if (e != null) { names.add(n); vals.add(e); }
    }
    return new Object[] {names.toArray(new String[0]), vals.toArray(new int[0][])};
  }
  static void streamTables(android.hardware.camera2.params.StreamConfigurationMap map, ArrayList<String> names, ArrayList<int[]> vals) {
    ArrayList<Integer> conf = new ArrayList<>();
    ArrayList<Long> dur = new ArrayList<>(), stall = new ArrayList<>();
    for (int f : map.getOutputFormats()) {
      android.util.Size[] sizes = map.getOutputSizes(f);
      if (sizes == null) continue;
      for (android.util.Size s : sizes) {
        conf.add(f); conf.add(s.getWidth()); conf.add(s.getHeight()); conf.add(0);   // (an output)
        dur.add((long) f); dur.add((long) s.getWidth()); dur.add((long) s.getHeight()); dur.add(map.getOutputMinFrameDuration(f, s));
        stall.add((long) f); stall.add((long) s.getWidth()); stall.add((long) s.getHeight()); stall.add(map.getOutputStallDuration(f, s));
      }
    }
    int[] c = new int[conf.size()];
    for (int i = 0; i < c.length; i++) c[i] = conf.get(i);
    long[] d = new long[dur.size()], st = new long[stall.size()];
    for (int i = 0; i < d.length; i++) { d[i] = dur.get(i); st[i] = stall.get(i); }
    names.add("android.scaler.availableStreamConfigurations"); vals.add(MetaCodec.encode(c));
    names.add("android.scaler.availableMinFrameDurations"); vals.add(MetaCodec.encode(d));
    names.add("android.scaler.availableStallDurations"); vals.add(MetaCodec.encode(st));
  }
  /** metadata values as the NDK's types (0 byte, 1 int32, 2 float, 3 int64, 4 double, 5 rational) and back */
  static final class MetaCodec {
    static int[] pack(int type, int count, int[] w) { int[] r = new int[2 + w.length]; r[0] = type; r[1] = count; System.arraycopy(w, 0, r, 2, w.length); return r; }
    static int[] longs(long[] v, int type) { int[] w = new int[2 * v.length]; for (int i = 0; i < v.length; i++) { w[2 * i] = (int) v[i]; w[2 * i + 1] = (int) (v[i] >>> 32); } return pack(type, v.length, w); }
    static int[] floats(float[] v) { int[] w = new int[v.length]; for (int i = 0; i < v.length; i++) w[i] = Float.floatToRawIntBits(v[i]); return pack(2, v.length, w); }
    static int[] encode(Object v) {
      if (v instanceof Integer) return pack(1, 1, new int[] {(Integer) v});
      if (v instanceof int[]) return pack(1, ((int[]) v).length, (int[]) v);
      if (v instanceof Byte) return pack(0, 1, new int[] {(Byte) v & 0xFF});
      if (v instanceof Boolean) return pack(0, 1, new int[] {(Boolean) v ? 1 : 0});
      if (v instanceof byte[]) { byte[] b = (byte[]) v; int[] w = new int[b.length]; for (int i = 0; i < b.length; i++) w[i] = b[i] & 0xFF; return pack(0, b.length, w); }
      if (v instanceof boolean[]) { boolean[] b = (boolean[]) v; int[] w = new int[b.length]; for (int i = 0; i < b.length; i++) w[i] = b[i] ? 1 : 0; return pack(0, b.length, w); }
      if (v instanceof Float) return floats(new float[] {(Float) v});
      if (v instanceof float[]) return floats((float[]) v);
      if (v instanceof Long) return longs(new long[] {(Long) v}, 3);
      if (v instanceof long[]) return longs((long[]) v, 3);
      if (v instanceof Double) return longs(new long[] {Double.doubleToRawLongBits((Double) v)}, 4);
      if (v instanceof double[]) { double[] d = (double[]) v; long[] l = new long[d.length]; for (int i = 0; i < d.length; i++) l[i] = Double.doubleToRawLongBits(d[i]); return longs(l, 4); }
      if (v instanceof String) { byte[] b = ((String) v).getBytes(java.nio.charset.StandardCharsets.UTF_8); int[] w = new int[b.length + 1]; for (int i = 0; i < b.length; i++) w[i] = b[i] & 0xFF; return pack(0, w.length, w); }
      if (v instanceof android.util.Rational) { android.util.Rational r = (android.util.Rational) v; return pack(5, 1, new int[] {r.getNumerator(), r.getDenominator()}); }
      if (v instanceof android.util.Rational[]) {
        android.util.Rational[] a = (android.util.Rational[]) v; int[] w = new int[2 * a.length];
        for (int i = 0; i < a.length; i++) { w[2 * i] = a[i].getNumerator(); w[2 * i + 1] = a[i].getDenominator(); }
        return pack(5, a.length, w);
      }
      if (v instanceof android.util.Size) { android.util.Size s = (android.util.Size) v; return pack(1, 2, new int[] {s.getWidth(), s.getHeight()}); }
      if (v instanceof android.util.Size[]) {
        android.util.Size[] a = (android.util.Size[]) v; int[] w = new int[2 * a.length];
        for (int i = 0; i < a.length; i++) { w[2 * i] = a[i].getWidth(); w[2 * i + 1] = a[i].getHeight(); }
        return pack(1, w.length, w);
      }
      if (v instanceof android.util.SizeF) { android.util.SizeF s = (android.util.SizeF) v; return floats(new float[] {s.getWidth(), s.getHeight()}); }
      if (v instanceof Rect) { Rect r = (Rect) v; return pack(1, 4, new int[] {r.left, r.top, r.width(), r.height()}); }
      if (v instanceof android.util.Range) return encode(new android.util.Range<?>[] {(android.util.Range<?>) v});
      if (v instanceof android.util.Range[]) {
        android.util.Range<?>[] a = (android.util.Range<?>[]) v;
        if (a.length == 0) return pack(1, 0, new int[0]);
        Object lo = a[0].getLower();
        if (lo instanceof Integer) { int[] w = new int[2 * a.length]; for (int i = 0; i < a.length; i++) { w[2 * i] = (Integer) a[i].getLower(); w[2 * i + 1] = (Integer) a[i].getUpper(); } return pack(1, w.length, w); }
        if (lo instanceof Long) { long[] l = new long[2 * a.length]; for (int i = 0; i < a.length; i++) { l[2 * i] = (Long) a[i].getLower(); l[2 * i + 1] = (Long) a[i].getUpper(); } return longs(l, 3); }
        if (lo instanceof Float) { float[] f = new float[2 * a.length]; for (int i = 0; i < a.length; i++) { f[2 * i] = (Float) a[i].getLower(); f[2 * i + 1] = (Float) a[i].getUpper(); } return floats(f); }
        return null;
      }
      if (v instanceof android.hardware.camera2.params.ColorSpaceTransform) {
        android.util.Rational[] r = new android.util.Rational[9];
        ((android.hardware.camera2.params.ColorSpaceTransform) v).copyElements(r, 0);
        return encode(r);
      }
      if (v instanceof android.hardware.camera2.params.RggbChannelVector) {
        android.hardware.camera2.params.RggbChannelVector g = (android.hardware.camera2.params.RggbChannelVector) v;
        return floats(new float[] {g.getRed(), g.getGreenEven(), g.getGreenOdd(), g.getBlue()});
      }
      if (v instanceof android.hardware.camera2.params.MeteringRectangle[]) {
        android.hardware.camera2.params.MeteringRectangle[] a = (android.hardware.camera2.params.MeteringRectangle[]) v; int[] w = new int[5 * a.length];
        for (int i = 0; i < a.length; i++) { w[5 * i] = a[i].getX(); w[5 * i + 1] = a[i].getY(); w[5 * i + 2] = a[i].getX() + a[i].getWidth(); w[5 * i + 3] = a[i].getY() + a[i].getHeight(); w[5 * i + 4] = a[i].getMeteringWeight(); }
        return pack(1, w.length, w);
      }
      return null;
    }
    /** a native request setting as the Java value its key has */
    static Object decode(String name, int type, int count, int[] w) {
      switch (type) {
        case 0: case 1:
          if (count == 1) {
            if (name.endsWith("Lock") || name.endsWith(".lock") || name.endsWith("enableZsl") || name.endsWith("Enabled")) return w[0] != 0;
            if (name.equals("android.jpeg.quality") || name.equals("android.jpeg.thumbnailQuality")) return (byte) w[0];
            return w[0];
          }
          if (name.equals("android.control.aeTargetFpsRange") && count == 2) return new android.util.Range<>(w[0], w[1]);
          if (name.equals("android.scaler.cropRegion") && count == 4) return new Rect(w[0], w[1], w[0] + w[2], w[1] + w[3]);
          if (name.equals("android.jpeg.thumbnailSize") && count == 2) return new android.util.Size(w[0], w[1]);
          if (name.endsWith("Regions") && count % 5 == 0) {
            android.hardware.camera2.params.MeteringRectangle[] a = new android.hardware.camera2.params.MeteringRectangle[count / 5];
            for (int i = 0; i < a.length; i++) a[i] = new android.hardware.camera2.params.MeteringRectangle(w[5 * i], w[5 * i + 1], w[5 * i + 2] - w[5 * i], w[5 * i + 3] - w[5 * i + 1], w[5 * i + 4]);
            return a;
          }
          if (type == 0) { byte[] b = new byte[count]; for (int i = 0; i < count; i++) b[i] = (byte) w[i]; return b; }
          return java.util.Arrays.copyOf(w, count);
        case 2: {
          float[] f = new float[count];
          for (int i = 0; i < count; i++) f[i] = Float.intBitsToFloat(w[i]);
          if (name.equals("android.colorCorrection.gains") && count == 4) return new android.hardware.camera2.params.RggbChannelVector(f[0], f[1], f[2], f[3]);
          return count == 1 ? (Object) f[0] : f;
        }
        case 3: case 4: {
          long[] l = new long[count];
          for (int i = 0; i < count; i++) l[i] = (w[2 * i] & 0xFFFFFFFFL) | (long) w[2 * i + 1] << 32;
          if (type == 4) { double[] d = new double[count]; for (int i = 0; i < count; i++) d[i] = Double.longBitsToDouble(l[i]); return count == 1 ? (Object) d[0] : d; }
          return count == 1 ? (Object) l[0] : l;
        }
        case 5: {
          android.util.Rational[] r = new android.util.Rational[count];
          for (int i = 0; i < count; i++) r[i] = new android.util.Rational(w[2 * i], w[2 * i + 1]);
          if (name.equals("android.colorCorrection.transform") && count == 9) return new android.hardware.camera2.params.ColorSpaceTransform(r);
          return count == 1 ? (Object) r[0] : r;
        }
        default: return null;
      }
    }
  }

  /** a camera opening for native code: its events (2 disconnected, 3 error) go to a2w_camera_event */
  public static Object naCameraOpen(String id, int handle) {
    try { return new NaCamera(id, handle); } catch (Exception e) { return null; }
  }
  /** a capture session of the camera with these output surfaces (configured once the camera is open): its events
   *  (11 ready, 12 active, 13 closed) go to a2w_camera_event */
  public static Object naCameraSession(Object camera, Object[] surfaces, int handle) {
    NaCamera c = (NaCamera) camera;
    ArrayList<Surface> outs = new ArrayList<>();
    for (Object s : surfaces) outs.add((Surface) s);
    NaSession s = new NaSession(c, outs, handle);
    c.session(s);
    return s;
  }
  /** a capture (repeating: the repeating request) of the session: its template, targets and settings (names, and per
   *  name an int[] {type, count, words}: native code makes arrays of objects and strings only); its events go to
   *  a2w_camera_capture(sub, ...) */
  public static int naCameraCapture(Object session, int template, Object[] targets, String[] names, Object[] values, int repeating, int sub) {
    NaSession s = (NaSession) session;
    s.submit(() -> {
      try {
        android.hardware.camera2.CaptureRequest.Builder b = s.camera.dev.createCaptureRequest(template);
        for (Object t : targets) b.addTarget((Surface) t);
        for (int i = 0; i < names.length; i++) {
          int[] v = (int[]) values[i];
          Object o = MetaCodec.decode(names[i], v[0], v[1], java.util.Arrays.copyOfRange(v, 2, v.length));
          if (o != null) b.a2w$set(names[i], o);
        }
        CaptureListener l = new CaptureListener(sub);
        if (repeating != 0) s.session.setRepeatingRequest(b.build(), l, nativeHandler());
        else s.session.capture(b.build(), l, nativeHandler());
      } catch (Exception e) {
        nativeEvent("a2w_camera_capture", sub, 22, 0, 0, 0, 0, null);   // failed,
        nativeEvent("a2w_camera_capture", sub, 24, 0, 0, 0, 0, null);   // and its sequence over
      }
    });
    return 0;
  }
  /** 1 stop repeating, 2 abort captures, 3 close a session, 4 close a camera */
  public static int naCameraOp(Object o, int op) {
    try {
      if (o instanceof NaSession) {
        NaSession s = (NaSession) o;
        if (op == 3) { s.close(); return 0; }
        s.submit(() -> {
          try { if (op == 1) s.session.stopRepeating(); else if (op == 2) s.session.abortCaptures(); } catch (Exception e) { /* closed */ }
        });
        return 0;
      }
      if (o instanceof NaCamera && op == 4) { ((NaCamera) o).close(); return 0; }
    } catch (RuntimeException e) { /* closed */ }
    return -1;
  }
  static final class NaCamera extends android.hardware.camera2.CameraDevice.StateCallback {
    final int handle;
    volatile android.hardware.camera2.CameraDevice dev;
    boolean closed;
    NaSession pending;
    NaCamera(String id, int handle) throws android.hardware.camera2.CameraAccessException {
      this.handle = handle;
      cameras().openCamera(id, this, nativeHandler());
    }
    synchronized void session(NaSession s) {
      if (dev != null) s.configure(dev);
      else pending = s;
    }
    synchronized void close() {
      closed = true;
      if (dev != null) dev.close();
    }
    @Override public void onOpened(android.hardware.camera2.CameraDevice d) {
      NaSession p;
      synchronized (this) {
        if (closed) { d.close(); return; }
        dev = d; p = pending; pending = null;
      }
      if (p != null) p.configure(d);
    }
    // (none once native code has closed it: its ACameraDevice is gone)
    @Override public void onDisconnected(android.hardware.camera2.CameraDevice d) { if (!isClosed()) nativeEvent("a2w_camera_event", handle, 2, 0); }
    @Override public void onError(android.hardware.camera2.CameraDevice d, int error) { if (!isClosed()) nativeEvent("a2w_camera_event", handle, 3, error); }
    synchronized boolean isClosed() { return closed; }
  }
  static final class NaSession extends android.hardware.camera2.CameraCaptureSession.StateCallback {
    final NaCamera camera;
    final List<Surface> outs;
    final int handle;
    volatile android.hardware.camera2.CameraCaptureSession session;
    final ArrayList<Runnable> queued = new ArrayList<>();
    boolean closed;
    NaSession(NaCamera camera, List<Surface> outs, int handle) { this.camera = camera; this.outs = outs; this.handle = handle; }
    void configure(android.hardware.camera2.CameraDevice d) {
      try { d.createCaptureSession(outs, this, nativeHandler()); } catch (Exception e) { nativeEvent("a2w_camera_event", handle, 13, 0); }
    }
    void submit(Runnable r) {
      synchronized (this) { if (session == null) { if (!closed) queued.add(r); return; } }
      r.run();
    }
    void close() {
      android.hardware.camera2.CameraCaptureSession s;
      synchronized (this) { closed = true; queued.clear(); s = session; }
      if (s != null) s.close();
      else nativeEvent("a2w_camera_event", handle, 13, 0);
    }
    @Override public void onConfigured(android.hardware.camera2.CameraCaptureSession s) {
      ArrayList<Runnable> q;
      synchronized (this) {
        if (closed) { s.close(); return; }
        session = s; q = new ArrayList<>(queued); queued.clear();
      }
      for (Runnable r : q) r.run();   // (onReady follows)
    }
    @Override public void onConfigureFailed(android.hardware.camera2.CameraCaptureSession s) { nativeEvent("a2w_camera_event", handle, 13, 1); }
    @Override public void onReady(android.hardware.camera2.CameraCaptureSession s) { if (session != null) nativeEvent("a2w_camera_event", handle, 11, 0); }
    @Override public void onActive(android.hardware.camera2.CameraCaptureSession s) { nativeEvent("a2w_camera_event", handle, 12, 0); }
    @Override public void onClosed(android.hardware.camera2.CameraCaptureSession s) { nativeEvent("a2w_camera_event", handle, 13, 0); }
  }
  /** a submission's capture events: 20 started (frame, timestamp), 21 completed (frame, timestamp, the result), 22
   *  failed (reason), 23 sequence completed (frame), 24 sequence aborted */
  static final class CaptureListener extends android.hardware.camera2.CameraCaptureSession.CaptureCallback {
    final int sub;
    CaptureListener(int sub) { this.sub = sub; }
    @Override public void onCaptureStarted(android.hardware.camera2.CameraCaptureSession s, android.hardware.camera2.CaptureRequest r, long ts, long frame) {
      nativeEvent("a2w_camera_capture", sub, 20, (int) frame, (int) (frame >>> 32), (int) ts, (int) (ts >>> 32), null);
    }
    @Override public void onCaptureCompleted(android.hardware.camera2.CameraCaptureSession s, android.hardware.camera2.CaptureRequest r, android.hardware.camera2.TotalCaptureResult res) {
      long frame = res.getFrameNumber();
      Long ts = res.get(android.hardware.camera2.CaptureResult.SENSOR_TIMESTAMP);
      long t = ts != null ? ts : 0;
      nativeEvent("a2w_camera_capture", sub, 21, (int) frame, (int) (frame >>> 32), (int) t, (int) (t >>> 32), res);
    }
    @Override public void onCaptureFailed(android.hardware.camera2.CameraCaptureSession s, android.hardware.camera2.CaptureRequest r, android.hardware.camera2.CaptureFailure f) {
      long frame = f.getFrameNumber();
      nativeEvent("a2w_camera_capture", sub, 22, (int) frame, (int) (frame >>> 32), f.getReason(), f.wasImageCaptured() ? 1 : 0, null);
    }
    @Override public void onCaptureSequenceCompleted(android.hardware.camera2.CameraCaptureSession s, int seq, long frame) {
      nativeEvent("a2w_camera_capture", sub, 23, (int) frame, (int) (frame >>> 32), 0, 0, null);
    }
    @Override public void onCaptureSequenceAborted(android.hardware.camera2.CameraCaptureSession s, int seq) {
      nativeEvent("a2w_camera_capture", sub, 24, 0, 0, 0, 0, null);
    }
  }

  // ---------------------------------------------------------------- libmediandk: formats, codecs, extractors, muxers, DRM
  // (media.c). Work that may wait on the page (finding and starting a codec, opening a source, writing a file) runs
  // on a thread of its own as a Later, which native code polls: code called from native code cannot wait. The
  // codecs' asynchronous callbacks and DRM's events reach a2w_codec_event and a2w_drm_event on NdkCallbacks.
  static final class Later implements Runnable {
    final java.util.concurrent.Callable<Object> work;
    volatile int state;   // 0 running, 1 done, -1 failed
    volatile Object result;
    Later(java.util.concurrent.Callable<Object> work) { this.work = work; }
    @Override public void run() {
      try { result = work.call(); state = 1; } catch (Throwable t) { result = t; state = -1; }
    }
  }
  private static final ArrayList<Runnable> sMediaWork = new ArrayList<>();
  private static Thread sMediaThread;
  static Later later(java.util.concurrent.Callable<Object> work) {
    Later l = new Later(work);
    synchronized (sMediaWork) {
      if (sMediaThread == null) {
        sMediaThread = new Thread(() -> {
          while (true) {
            Runnable r;
            synchronized (sMediaWork) {
              while (sMediaWork.isEmpty()) {
                try { sMediaWork.wait(); } catch (InterruptedException e) { return; }
              }
              r = sMediaWork.remove(0);
            }
            r.run();
          }
        }, "NdkMedia");
        sMediaThread.setDaemon(true);
        sMediaThread.start();
      }
      sMediaWork.add(l);
      sMediaWork.notifyAll();
    }
    return l;
  }
  /** a Later's state: 0 running, 1 done, else a media_status_t for its failure */
  public static int naLaterState(Object l) {
    Later w = (Later) l;
    return w.state == 0 ? 0 : w.state > 0 ? 1 : mediaStatus((Throwable) w.result);
  }
  public static Object naLaterResult(Object l) { Later w = (Later) l; return w.state > 0 ? w.result : null; }
  /** an exception as libmediandk's status (NdkMediaError.h) */
  static int mediaStatus(Throwable t) {
    if (t instanceof android.media.NotProvisionedException) return -20001;   // AMEDIA_DRM_NOT_PROVISIONED
    if (t instanceof android.media.ResourceBusyException) return -20002;     // AMEDIA_DRM_RESOURCE_BUSY
    if (t instanceof android.media.DeniedByServerException) return -20003;   // AMEDIA_DRM_DEVICE_REVOKED
    if (t instanceof android.media.MediaDrm.SessionException || t instanceof android.media.MediaDrmResetException) return -20005;   // AMEDIA_DRM_SESSION_NOT_OPENED
    if (t instanceof android.media.MediaCodec.CryptoException) {
      int e = ((android.media.MediaCodec.CryptoException) t).getErrorCode();
      return e == android.media.MediaCodec.CryptoException.ERROR_NO_KEY ? -20008 : e == android.media.MediaCodec.CryptoException.ERROR_KEY_EXPIRED ? -20009 : -10000;
    }
    if (t instanceof android.media.UnsupportedSchemeException || t instanceof android.media.MediaCryptoException || t instanceof UnsupportedOperationException) return -10002;   // AMEDIA_ERROR_UNSUPPORTED
    if (t instanceof IllegalStateException) return -10005;   // AMEDIA_ERROR_INVALID_OPERATION
    if (t instanceof IllegalArgumentException || t instanceof NullPointerException || t instanceof ClassCastException) return -10004;   // AMEDIA_ERROR_INVALID_PARAMETER
    if (t instanceof java.io.IOException) return -10007;   // AMEDIA_ERROR_IO
    return -10000;   // AMEDIA_ERROR_UNKNOWN (a codec's own errors among them)
  }

  // ---- formats: entries {name, type (1 int32, 2 int64, 3 size, 4 float, 5 double, 6 string, 7 buffer, 8 rect),
  // number (floats' and doubles' bits), object (a string, a buffer's bytes, a rect's int[4])}
  public static Object naFormat(String[] names, int[] types, long[] nums, Object[] objs) {
    android.media.MediaFormat f = new android.media.MediaFormat();
    for (int i = 0; i < names.length; i++) {
      String n = names[i];
      switch (types[i]) {
        case 1: f.setInteger(n, (int) nums[i]); break;
        case 2: case 3: f.setLong(n, nums[i]); break;
        case 4: f.setFloat(n, Float.intBitsToFloat((int) nums[i])); break;
        case 5: f.setFloat(n, (float) Double.longBitsToDouble(nums[i])); break;   // (Java's formats have no doubles)
        case 6: f.setString(n, (String) objs[i]); break;
        case 7: f.setByteBuffer(n, java.nio.ByteBuffer.wrap((byte[]) objs[i])); break;
        case 8: {
          int[] r = (int[]) objs[i];
          f.setInteger(n + "-left", r[0]); f.setInteger(n + "-top", r[1]); f.setInteger(n + "-right", r[2]); f.setInteger(n + "-bottom", r[3]);
          break;
        }
        default: break;
      }
    }
    return f;
  }
  static Object formatValue(android.media.MediaFormat f, String k) {
    switch (f.getValueTypeForKey(k)) {
      case android.media.MediaFormat.TYPE_INTEGER: return f.getInteger(k);
      case android.media.MediaFormat.TYPE_LONG: return f.getLong(k);
      case android.media.MediaFormat.TYPE_FLOAT: return f.getFloat(k);
      case android.media.MediaFormat.TYPE_STRING: return f.getString(k);
      case android.media.MediaFormat.TYPE_BYTE_BUFFER: return f.getByteBuffer(k);
      default: return null;
    }
  }
  /** a Java format's entries, as naFormat takes them; its crop as a rect too ("crop", as the NDK's formats have it) */
  public static Object[] naFormatOf(Object o) {
    android.media.MediaFormat f = (android.media.MediaFormat) o;
    ArrayList<String> names = new ArrayList<>();
    ArrayList<Integer> types = new ArrayList<>();
    ArrayList<Long> nums = new ArrayList<>();
    ArrayList<Object> objs = new ArrayList<>();
    for (String n : f.getKeys()) {
      Object v;
      try { v = formatValue(f, n); } catch (RuntimeException e) { continue; }
      int t; long x = 0; Object ob = null;
      if (v instanceof Integer) { t = 1; x = (Integer) v; }
      else if (v instanceof Long) { t = 2; x = (Long) v; }
      else if (v instanceof Float) { t = 4; x = Float.floatToRawIntBits((Float) v); }
      else if (v instanceof String) { t = 6; ob = v; }
      else if (v instanceof java.nio.ByteBuffer) {
        java.nio.ByteBuffer b = ((java.nio.ByteBuffer) v).duplicate();
        byte[] d = new byte[b.remaining()];
        b.get(d);
        t = 7; ob = d;
      } else continue;
      names.add(n); types.add(t); nums.add(x); objs.add(ob);
    }
    if (f.containsKey("crop-left") && f.containsKey("crop-top") && f.containsKey("crop-right") && f.containsKey("crop-bottom") && !f.containsKey("crop")) {
      names.add("crop"); types.add(8); nums.add(0L);
      objs.add(new int[] {f.getInteger("crop-left"), f.getInteger("crop-top"), f.getInteger("crop-right"), f.getInteger("crop-bottom")});
    }
    int n = names.size();
    int[] ty = new int[n];
    long[] nu = new long[n];
    for (int i = 0; i < n; i++) { ty[i] = types.get(i); nu[i] = nums.get(i); }
    return new Object[] {names.toArray(new String[0]), ty, nu, objs.toArray()};
  }

  // ---- codecs
  /** a codec by name (how 0), a decoder (1) or an encoder (2) for a type: a Later of the MediaCodec */
  public static Object naCodecNew(String name, int how) {
    return later(() -> how == 0 ? android.media.MediaCodec.createByCodecName(name)
        : how == 1 ? android.media.MediaCodec.createDecoderByType(name) : android.media.MediaCodec.createEncoderByType(name));
  }
  /** configure (a Later of its status) */
  public static Object naCodecConfigure(Object codec, Object format, Object surface, Object crypto, int flags) {
    return later(() -> {
      ((android.media.MediaCodec) codec).configure((android.media.MediaFormat) format, (Surface) surface, (android.media.MediaCrypto) crypto, flags);
      return 0;
    });
  }
  /** 1 start, 2 stop, 3 flush, 4 release, 5 the end of an input surface's stream: a Later */
  public static Object naCodecLater(Object codec, int op) {
    android.media.MediaCodec c = (android.media.MediaCodec) codec;
    return later(() -> {
      switch (op) {
        case 1: c.start(); break;
        case 2: c.stop(); break;
        case 3: c.flush(); break;
        case 4: c.release(); break;
        case 5: c.signalEndOfInputStream(); break;
        default: break;
      }
      return 0;
    });
  }
  /** 10 dequeue an input buffer now (its index, or INFO_TRY_AGAIN_LATER), 11 an input buffer's capacity, 12 release
   *  an output buffer (b: render), 13 release one to render at b ns, 20 asynchronous callbacks to a2w_codec_event(b),
   *  21 none, 22 frame-rendered events to a2w_codec_event(b); else a media_status_t */
  public static int naCodecOp(Object codec, int op, int a, long b) {
    android.media.MediaCodec c = (android.media.MediaCodec) codec;
    try {
      switch (op) {
        case 10: return c.dequeueInputBuffer(0);
        case 11: { java.nio.ByteBuffer bb = c.getInputBuffer(a); return bb == null ? -1 : bb.capacity(); }
        case 12: c.releaseOutputBuffer(a, b != 0); return 0;
        case 13: c.releaseOutputBuffer(a, b); return 0;
        case 20: {
          int h = (int) b;
          c.setCallback(new android.media.MediaCodec.Callback() {
            @Override public void onInputBufferAvailable(android.media.MediaCodec mc, int index) { nativeEvent("a2w_codec_event", h, 1, index, 0, 0, 0, 0, 0, null); }
            @Override public void onOutputBufferAvailable(android.media.MediaCodec mc, int index, android.media.MediaCodec.BufferInfo i) {
              nativeEvent("a2w_codec_event", h, 2, index, i.offset, i.size, i.flags, (int) i.presentationTimeUs, (int) (i.presentationTimeUs >>> 32), null);
            }
            @Override public void onError(android.media.MediaCodec mc, android.media.MediaCodec.CodecException e) {
              nativeEvent("a2w_codec_event", h, 4, e.isRecoverable() ? 2 : e.isTransient() ? 1 : 0, e.getErrorCode(), 0, 0, 0, 0, String.valueOf(e.getMessage()));
            }
            @Override public void onOutputFormatChanged(android.media.MediaCodec mc, android.media.MediaFormat f) { nativeEvent("a2w_codec_event", h, 3, 0, 0, 0, 0, 0, 0, f); }
          }, nativeHandler());
          return 0;
        }
        case 21: c.setCallback(null); return 0;
        case 22: {
          int h = (int) b;
          c.setOnFrameRenderedListener((mc, pts, ns) -> nativeEvent("a2w_codec_event", h, 5, 0, 0, 0, (int) ns, (int) pts, (int) (pts >>> 32), (int) (ns >>> 32)), nativeHandler());
          return 0;
        }
        default: return -10004;
      }
    } catch (Throwable t) { return mediaStatus(t); }
  }
  /** queue an input buffer: data put at offset */
  public static int naCodecQueue(Object codec, int index, byte[] data, int offset, long pts, int flags) {
    android.media.MediaCodec c = (android.media.MediaCodec) codec;
    try {
      java.nio.ByteBuffer b = c.getInputBuffer(index);
      if (b == null) return -10005;
      if (data.length > 0) { b.clear(); b.position(offset); b.put(data); }
      c.queueInputBuffer(index, offset, data.length, pts, flags);
      return 0;
    } catch (Throwable t) { return mediaStatus(t); }
  }
  /** queue an encrypted input buffer: its crypto info as fields */
  public static int naCodecQueueSecure(Object codec, int index, byte[] data, int offset, int[] clear, int[] enc, byte[] key, byte[] iv, int mode,
                                       int patEncrypt, int patSkip, long pts, int flags) {
    android.media.MediaCodec c = (android.media.MediaCodec) codec;
    try {
      java.nio.ByteBuffer b = c.getInputBuffer(index);
      if (b == null) return -10005;
      b.clear(); b.position(offset); b.put(data);
      android.media.MediaCodec.CryptoInfo ci = new android.media.MediaCodec.CryptoInfo();
      ci.set(clear.length, clear, enc, key, iv, mode);
      ci.setPattern(new android.media.MediaCodec.CryptoInfo.Pattern(patEncrypt, patSkip));
      c.queueSecureInputBuffer(index, offset, ci, pts, flags);
      return 0;
    } catch (Throwable t) { return mediaStatus(t); }
  }
  /** dequeue an output buffer now: {index or INFO_*, offset, size, flags, pts}; {status} for an error */
  public static long[] naCodecDequeueOut(Object codec) {
    android.media.MediaCodec.BufferInfo i = new android.media.MediaCodec.BufferInfo();
    try {
      int r = ((android.media.MediaCodec) codec).dequeueOutputBuffer(i, 0);
      return new long[] {r, i.offset, i.size, i.flags, i.presentationTimeUs};
    } catch (Throwable t) { return new long[] {mediaStatus(t), 0, 0, 0, 0}; }
  }
  /** an output buffer's bytes (to its limit), or null (a codec with an output surface has none) */
  public static byte[] naCodecOutput(Object codec, int index) {
    try {
      java.nio.ByteBuffer b = ((android.media.MediaCodec) codec).getOutputBuffer(index);
      if (b == null) return null;
      b = b.duplicate();
      int lim = b.limit();
      b.position(0);
      byte[] d = new byte[lim];
      b.get(d);
      return d;
    } catch (Throwable t) { return null; }
  }
  /** 1 the output format, 2 the input format, 3 output buffer a's format, 4 the name, 5 an input surface, 6 set the
   *  output surface (a), 7 set a persistent input surface (a), 8 parameters (a format), 9 a persistent input surface
   *  (codec null): the object, or an Integer status */
  public static Object naCodecObj(Object codec, int op, Object a) {
    android.media.MediaCodec c = (android.media.MediaCodec) codec;
    try {
      switch (op) {
        case 1: return c.getOutputFormat();
        case 2: return c.getInputFormat();
        case 3: return c.getOutputFormat((Integer) a);
        case 4: return c.getName();
        case 5: return c.createInputSurface();
        case 6: c.setOutputSurface((Surface) a); return 0;
        case 7: c.setInputSurface((Surface) a); return 0;
        case 8: {
          android.media.MediaFormat f = (android.media.MediaFormat) a;
          android.os.Bundle p = new android.os.Bundle();
          for (String k : f.getKeys()) {
            Object v = formatValue(f, k);
            if (v instanceof Integer) p.putInt(k, (Integer) v);
            else if (v instanceof Long) p.putLong(k, (Long) v);
            else if (v instanceof Float) p.putFloat(k, (Float) v);
            else if (v instanceof String) p.putString(k, (String) v);
            else if (v instanceof java.nio.ByteBuffer) { java.nio.ByteBuffer b = ((java.nio.ByteBuffer) v).duplicate(); byte[] d = new byte[b.remaining()]; b.get(d); p.putByteArray(k, d); }
          }
          c.setParameters(p);
          return 0;
        }
        case 9: return android.media.MediaCodec.createPersistentInputSurface();
        default: return -10004;
      }
    } catch (Throwable t) { return mediaStatus(t); }
  }

  // ---- extractors
  public static Object naExtractorNew() { return new android.media.MediaExtractor(); }
  /** its source: a URI or path (with headers as key, value, ...), or bytes: a Later of its status */
  public static Object naExtractorSource(Object ex, String uri, String[] headers, byte[] data) {
    android.media.MediaExtractor x = (android.media.MediaExtractor) ex;
    return later(() -> {
      if (data != null) x.setDataSource(new Bytes(data));
      else {
        java.util.HashMap<String, String> h = new java.util.HashMap<>();
        for (int i = 0; headers != null && i + 1 < headers.length; i += 2) h.put(headers[i], headers[i + 1]);
        x.setDataSource(uri, h);
      }
      return 0;
    });
  }
  /** 1 tracks, 2 select a, 3 unselect a, 4 advance, 5 seek to a (mode b... as 50 + mode), 6 the sample's flags, 7
   *  its track, 8 its time, 9 its size, 10 the cached duration, 11 release; 50-52 seek with that mode */
  public static long naExtractorOp(Object ex, int op, long a) {
    android.media.MediaExtractor x = (android.media.MediaExtractor) ex;
    try {
      switch (op) {
        case 1: return x.getTrackCount();
        case 2: x.selectTrack((int) a); return 0;
        case 3: x.unselectTrack((int) a); return 0;
        case 4: return x.advance() ? 1 : 0;
        case 6: return x.getSampleFlags();
        case 7: return x.getSampleTrackIndex();
        case 8: return x.getSampleTime();
        case 9: return x.getSampleSize();
        case 10: return x.getCachedDuration();
        case 11: x.release(); return 0;
        case 50: case 51: case 52: x.seekTo(a, op - 50); return 0;
        default: return -10004;
      }
    } catch (Throwable t) { return mediaStatus(t); }
  }
  /** 1 track a's format, 2 the sample's bytes, 3 PSSH {uuids (16 bytes each), data}, 4 the sample's crypto info
   *  {{subsamples, mode, pattern encrypt, pattern skip}, clear, encrypted, key, iv}, 5 the container's MIME type */
  public static Object naExtractorObj(Object ex, int op, int a) {
    android.media.MediaExtractor x = (android.media.MediaExtractor) ex;
    try {
      switch (op) {
        case 1: return x.getTrackFormat(a);
        case 2: {
          long size = x.getSampleSize();
          if (size < 0) return null;
          java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate((int) Math.max(size, 1));
          int n = x.readSampleData(b, 0);
          return n < 0 ? null : java.util.Arrays.copyOf(b.array(), n);
        }
        case 3: {
          java.util.Map<a2w.jdk.util.UUID, byte[]> m = x.getPsshInfo();
          if (m == null) return null;
          byte[][] ids = new byte[m.size()][], data = new byte[m.size()][];
          int i = 0;
          for (java.util.Map.Entry<a2w.jdk.util.UUID, byte[]> e : m.entrySet()) {
            byte[] u = new byte[16];
            long hi = e.getKey().getMostSignificantBits(), lo = e.getKey().getLeastSignificantBits();
            for (int k = 0; k < 8; k++) { u[k] = (byte) (hi >>> (56 - 8 * k)); u[8 + k] = (byte) (lo >>> (56 - 8 * k)); }
            ids[i] = u; data[i++] = e.getValue();
          }
          return new Object[] {ids, data};
        }
        case 4: {
          android.media.MediaCodec.CryptoInfo ci = new android.media.MediaCodec.CryptoInfo();
          if (!x.getSampleCryptoInfo(ci)) return null;
          android.media.MediaCodec.CryptoInfo.Pattern p = ci.getPattern();
          return new Object[] {new int[] {ci.numSubSamples, ci.mode, p == null ? 0 : p.getEncryptBlocks(), p == null ? 0 : p.getSkipBlocks()},
              ci.numBytesOfClearData, ci.numBytesOfEncryptedData, ci.key, ci.iv};
        }
        case 5: {
          a2w.media.Demux d = x.a2w$demux();
          return d == null ? null : d.containerMime;
        }
        default: return null;
      }
    } catch (Throwable t) { return null; }
  }

  // ---- muxers: into a file of the app's cache, whose bytes go to the app's fd when it stops
  static final class NaMuxer {
    final java.io.File file;
    final android.media.MediaMuxer muxer;
    NaMuxer(int format) throws java.io.IOException {
      String ext = format == 1 ? ".webm" : format == 2 ? ".3gp" : format == 3 ? ".heif" : format == 4 ? ".ogg" : ".mp4";
      file = java.io.File.createTempFile("ndkmux", ext, app().getCacheDir());
      muxer = new android.media.MediaMuxer(file.getPath(), format);
    }
  }
  /** a Later of the muxer (NaMuxer) */
  public static Object naMuxerNew(int format) { return later(() -> new NaMuxer(format)); }
  /** 1 start, 2 the orientation hint (a), 3 the location (x, y), 4 release (without stopping) */
  public static int naMuxerOp(Object m, int op, int a, float x, float y) {
    NaMuxer n = (NaMuxer) m;
    try {
      switch (op) {
        case 1: n.muxer.start(); return 0;
        case 2: n.muxer.setOrientationHint(a); return 0;
        case 3: n.muxer.setLocation(x, y); return 0;
        case 4: n.muxer.release(); n.file.delete(); return 0;
        default: return -10004;
      }
    } catch (Throwable t) { return mediaStatus(t); }
  }
  public static int naMuxerAdd(Object m, Object format) {
    try { return ((NaMuxer) m).muxer.addTrack((android.media.MediaFormat) format); } catch (Throwable t) { return mediaStatus(t); }
  }
  public static int naMuxerWrite(Object m, int track, byte[] data, int flags, long pts) {
    try {
      android.media.MediaCodec.BufferInfo i = new android.media.MediaCodec.BufferInfo();
      i.set(0, data.length, pts, flags);
      ((NaMuxer) m).muxer.writeSampleData(track, java.nio.ByteBuffer.wrap(data), i);
      return 0;
    } catch (Throwable t) { return mediaStatus(t); }
  }
  /** stop: a Later of the file's bytes */
  public static Object naMuxerStop(Object m) {
    NaMuxer n = (NaMuxer) m;
    return later(() -> {
      try {
        n.muxer.stop();
        n.muxer.release();
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        try (java.io.FileInputStream in = new java.io.FileInputStream(n.file)) {
          byte[] buf = new byte[65536];
          for (int k; (k = in.read(buf)) > 0;) o.write(buf, 0, k);
        }
        return o.toByteArray();
      } finally { n.file.delete(); }
    });
  }

  // ---- crypto and DRM
  static a2w.jdk.util.UUID uuid(byte[] u) {
    long hi = 0, lo = 0;
    for (int k = 0; k < 8; k++) { hi = hi << 8 | (u[k] & 0xff); lo = lo << 8 | (u[8 + k] & 0xff); }
    return new a2w.jdk.util.UUID(hi, lo);
  }
  /** 1 whether a scheme is supported (Boolean), 2 a MediaCrypto for a scheme's session (or an Integer status) */
  public static Object naCrypto(byte[] u, byte[] init, int op) {
    try {
      if (op == 1) return android.media.MediaCrypto.isCryptoSchemeSupported(uuid(u));
      return new android.media.MediaCrypto(uuid(u), init);
    } catch (Throwable t) { return mediaStatus(t); }
  }
  /** whether a DRM scheme is supported (for a MIME type, if one is given) */
  public static int naDrmSupported(byte[] u, String mime) {
    try { return (mime == null ? android.media.MediaDrm.isCryptoSchemeSupported(uuid(u)) : android.media.MediaDrm.isCryptoSchemeSupported(uuid(u), mime)) ? 1 : 0; }
    catch (Throwable t) { return 0; }
  }
  /** a MediaDrm for a scheme whose events go to a2w_drm_event(handle), or null */
  public static Object naDrmNew(byte[] u, int handle) {
    try {
      android.media.MediaDrm d = new android.media.MediaDrm(uuid(u));
      android.os.Handler h = nativeHandler();
      d.setOnEventListener((md, session, event, extra, data) -> nativeEvent("a2w_drm_event", handle, 1, session, event, extra, data, 0, 0, null, 0), h);
      d.setOnExpirationUpdateListener((md, session, t) -> nativeEvent("a2w_drm_event", handle, 2, session, 0, 0, null, (int) t, (int) (t >>> 32), null, 0), h);
      d.setOnKeyStatusChangeListener((md, session, keys, hasNew) -> {
        byte[][] ids = new byte[keys.size()][];
        int[] st = new int[keys.size()];
        for (int i = 0; i < ids.length; i++) { ids[i] = keys.get(i).getKeyId(); st[i] = keys.get(i).getStatusCode(); }
        nativeEvent("a2w_drm_event", handle, 3, session, 0, 0, null, 0, 0, new Object[] {ids, st}, hasNew ? 1 : 0);
      }, h);
      return d;
    } catch (Throwable t) { return null; }
  }
  /** a DRM operation (media.c's DRM_* numbers): {Integer status, the result} */
  public static Object[] naDrm(Object drm, int op, byte[] a, byte[] b, String s, int i, Object x) {
    android.media.MediaDrm d = (android.media.MediaDrm) drm;
    try {
      Object r = null;
      switch (op) {
        case 1: r = d.openSession(); break;
        case 2: d.closeSession(a); break;
        case 3: {
          java.util.HashMap<String, String> opt = new java.util.HashMap<>();
          Object[] kv = (Object[]) x;
          for (int k = 0; kv != null && k + 1 < kv.length; k += 2) opt.put((String) kv[k], (String) kv[k + 1]);
          android.media.MediaDrm.KeyRequest q = d.getKeyRequest(a, b, s, i, opt);
          r = new Object[] {q.getData(), q.getDefaultUrl(), q.getRequestType()};
          break;
        }
        case 4: r = d.provideKeyResponse(a, b); break;
        case 5: d.restoreKeys(a, b); break;
        case 6: d.removeKeys(a); break;
        case 7: {
          java.util.HashMap<String, String> m = d.queryKeyStatus(a);
          String[] kv = new String[2 * m.size()];
          int k = 0;
          for (java.util.Map.Entry<String, String> e : m.entrySet()) { kv[k++] = e.getKey(); kv[k++] = e.getValue(); }
          r = kv;
          break;
        }
        case 8: { android.media.MediaDrm.ProvisionRequest p = d.getProvisionRequest(); r = new Object[] {p.getData(), p.getDefaultUrl()}; break; }
        case 9: d.provideProvisionResponse(a); break;
        case 10: r = d.getSecureStops().toArray(new byte[0][]); break;
        case 11: d.releaseSecureStops(a); break;
        case 12: r = d.getPropertyString(s); break;
        case 13: r = d.getPropertyByteArray(s); break;
        case 14: d.setPropertyString(s, (String) x); break;
        case 15: d.setPropertyByteArray(s, a); break;
        case 16: case 17: case 18: case 19: {
          // (x: {key id, iv or message, input or signature}; s: the algorithm)
          Object[] v = (Object[]) x;
          byte[] v0 = (byte[]) v[0], v1 = (byte[]) v[1], v2 = (byte[]) v[2];
          android.media.MediaDrm.CryptoSession cs = d.getCryptoSession(a, op <= 17 ? s : "AES/CBC/NoPadding", op >= 18 ? s : "HmacSHA256");
          r = op == 16 ? cs.encrypt(v0, v2, v1) : op == 17 ? cs.decrypt(v0, v2, v1) : op == 18 ? cs.sign(v0, v1) : (Object) (cs.verify(v0, v1, v2) ? 1 : 0);
          break;
        }
        case 21: d.close(); break;
        default: return new Object[] {-10004, null};
      }
      return new Object[] {0, r};
    } catch (Throwable t) { return new Object[] {mediaStatus(t), null}; }
  }
}
