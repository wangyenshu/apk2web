package com.a2w.jnitest;

import android.graphics.Bitmap;
import android.location.Location;
import android.location.altitude.AltitudeConverter;
import android.media.FaceDetector;
import android.util.Log;

/** AltitudeConverter with AOSP's geoid map; FaceDetector's checks (and the faces the browser's detector finds). */
final class AltitudeFaceChecks {
  static final String TITLE = "AltitudeConverter, FaceDetector and JDK leftovers: geoid heights, MSL altitudes, face detection checks, PrintWriter.clearError, mapped files";

  static final class ErrWriter extends java.io.PrintWriter {
    ErrWriter() { super(new java.io.StringWriter()); }
    void fail() { setError(); }
    void clear() { clearError(); }
  }

  static void run(MainActivity t) { new Thread(() -> checks(t)).start(); }

  static String read(java.io.File f) throws java.io.IOException {
    java.io.FileInputStream in = new java.io.FileInputStream(f);
    try {
      byte[] buf = new byte[(int) f.length()];
      int n = 0;
      while (n < buf.length) { int r = in.read(buf, n, buf.length - n); if (r < 0) break; n += r; }
      return new String(buf, 0, n, "UTF-8");
    } finally {
      in.close();
    }
  }

  /** FileChannel.map: read-only, read-write (forced and written back at close), private and growing mappings */
  static boolean mapped(MainActivity t, StringBuilder b) throws Exception {
    java.io.File f = new java.io.File(t.getCacheDir(), "mapped.bin");
    java.io.FileOutputStream out = new java.io.FileOutputStream(f);
    out.write("abcdef".getBytes("UTF-8"));
    out.close();
    java.io.RandomAccessFile raf = new java.io.RandomAccessFile(f, "rw");
    java.nio.channels.FileChannel ch = raf.getChannel();
    java.nio.MappedByteBuffer ro = ch.map(java.nio.channels.FileChannel.MapMode.READ_ONLY, 1, 3);
    java.nio.MappedByteBuffer rw = ch.map(java.nio.channels.FileChannel.MapMode.READ_WRITE, 0, 6);
    rw.put(0, (byte) 'X');
    rw.force();
    String forced = read(f);
    java.nio.MappedByteBuffer priv = ch.map(java.nio.channels.FileChannel.MapMode.PRIVATE, 0, 6);
    priv.put(2, (byte) 'Q');
    rw.put(1, (byte) 'Y');
    java.nio.MappedByteBuffer grow = ch.map(java.nio.channels.FileChannel.MapMode.READ_WRITE, 6, 2);
    grow.put((byte) '!').put((byte) '?');
    long grown = f.length();
    ch.close();
    String closed = read(f);
    boolean roOk = ro.isReadOnly() && ro.get(0) == 'b' && ro.remaining() == 3 && ro.isLoaded() && ro.load() == ro;
    boolean refused = false;
    java.io.RandomAccessFile r2 = new java.io.RandomAccessFile(f, "r");
    try { r2.getChannel().map(java.nio.channels.FileChannel.MapMode.READ_WRITE, 0, 1); } catch (java.nio.channels.NonWritableChannelException e) { refused = true; }
    r2.close();
    boolean ok = roOk && "Xbcdef".equals(forced) && grown == 8 && "XYcdef!?".equals(closed) && refused && priv.get(2) == 'Q';
    b.append(ok ? " mapped" : " mapped?" + roOk + "|" + forced + "|" + grown + "|" + closed + "|" + refused);
    return ok;
  }

  static void checks(MainActivity t) {
    StringBuilder b = new StringBuilder();
    try {
      AltitudeConverter ac = new AltitudeConverter();
      Location loc = new Location("gps");
      loc.setLatitude(37.4220);   // Mountain View: the geoid is about 32 m below the ellipsoid
      loc.setLongitude(-122.0841);
      loc.setAltitude(100);
      loc.setVerticalAccuracyMeters(3);
      boolean before = ac.tryAddMslAltitudeToLocation(loc);
      ac.addMslAltitudeToLocation(t, loc);
      double msl = loc.getMslAltitudeMeters();
      Location loc2 = new Location("gps");
      loc2.setLatitude(37.43);
      loc2.setLongitude(-122.09);
      loc2.setAltitude(0);
      boolean cached = ac.tryAddMslAltitudeToLocation(loc2);
      boolean bad = false;
      try { ac.addMslAltitudeToLocation(t, new Location("x")); } catch (IllegalArgumentException e) { bad = true; }
      boolean altitude = !before && loc.hasMslAltitude() && msl > 128 && msl < 136 && loc.hasMslAltitudeAccuracy()
          && cached && loc2.getMslAltitudeMeters() > 28 && loc2.getMslAltitudeMeters() < 36 && bad;
      b.append(altitude ? " altitude" : " altitude?" + before + "|" + msl + "|" + cached + "|" + loc2.getMslAltitudeMeters() + "|" + bad);

      FaceDetector fd = new FaceDetector(64, 48, 2);
      FaceDetector.Face[] faces = new FaceDetector.Face[2];
      Bitmap blank = Bitmap.createBitmap(64, 48, Bitmap.Config.RGB_565);
      blank.eraseColor(0xff808080);
      int found = fd.findFaces(blank, faces);
      boolean wrongConfig = false, wrongSize = false;
      try { fd.findFaces(Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888), faces); } catch (IllegalArgumentException e) { wrongConfig = true; }
      try { fd.findFaces(Bitmap.createBitmap(32, 48, Bitmap.Config.RGB_565), faces); } catch (IllegalArgumentException e) { wrongSize = true; }
      boolean face = found == 0 && faces[0] == null && wrongConfig && wrongSize;
      b.append(face ? " faces" : " faces?" + found + wrongConfig + wrongSize);

      boolean install = false;
      try { t.getPackageManager().getClass().getMethod("installPackage", android.net.Uri.class).invoke(t.getPackageManager(), android.net.Uri.parse("file:///x.apk")); }
      catch (java.lang.reflect.InvocationTargetException e) { install = e.getCause() instanceof SecurityException; }
      catch (NoSuchMethodException e) { install = true; }   // (reflection tables may not name a removed method)
      b.append(install ? " install" : " install?");
      ErrWriter w = new ErrWriter();
      w.fail();
      boolean failed = w.checkError();
      w.clear();
      @SuppressWarnings("deprecation") Object dec = new java.net.URLDecoder();
      Exception cause = new Exception("x");
      java.nio.charset.CoderMalfunctionError cme = new java.nio.charset.CoderMalfunctionError(cause);
      boolean jdk = failed && !w.checkError() && dec != null && cme.getCause() == cause;
      b.append(jdk ? " jdk" : " jdk?" + failed + w.checkError() + (dec != null) + cme.getCause());
      boolean mapped = mapped(t, b);
      t.check(TITLE, altitude && face && install && jdk && mapped, b.toString());
    } catch (Throwable e) {
      Log.e("JNITEST", "altitude", e);
      t.check(TITLE, false, b + " " + e);
    }
  }
}
