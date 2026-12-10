package com.a2w.jnitest;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapRegionDecoder;
import android.graphics.Color;
import android.graphics.ImageFormat;
import android.graphics.Rect;
import android.graphics.YuvImage;
import android.net.MacAddress;
import android.net.ProxyInfo;
import android.os.DropBoxManager;
import android.os.MemoryFile;
import android.os.SharedMemory;
import android.util.EventLog;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;

/** MacAddress, ProxyInfo, EventLog, TimeUtils, SharedMemory, MemoryFile, DropBoxManager, YuvImage, BitmapRegionDecoder */
final class SmallApiChecks {
  private SmallApiChecks() {}

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok;
    try {
      MacAddress m = MacAddress.fromString("02:1A:2b:3c:4d:5e");
      boolean mac = m.toString().equals("02:1a:2b:3c:4d:5e") && m.isLocallyAssigned() && m.getAddressType() == MacAddress.TYPE_UNICAST
          && MacAddress.BROADCAST_ADDRESS.getAddressType() == MacAddress.TYPE_BROADCAST && m.toOuiString().equals("02:1a:2b")
          && m.getLinkLocalIpv6FromEui48Mac().getHostAddress().startsWith("fe80::1a:2bff:fe3c:4d5e")
          && m.matches(MacAddress.fromString("02:1a:2b:00:00:00"), MacAddress.fromString("ff:ff:ff:00:00:00"))
          && Arrays.equals(m.toByteArray(), new byte[] {2, 0x1a, 0x2b, 0x3c, 0x4d, 0x5e});
      String bad;
      try {
        MacAddress.fromString("01:02:03");
        bad = "parsed";
      } catch (IllegalArgumentException e) {
        bad = "rejected";
      }
      ProxyInfo p = ProxyInfo.buildDirectProxy("proxy.example.com", 8080, Arrays.asList("*.local", "Intranet"));
      boolean net = mac && "rejected".equals(bad) && p.getHost().equals("proxy.example.com") && p.getPort() == 8080 && p.isValid()
          && Arrays.equals(p.getExclusionList(), new String[] {"*.local", "intranet"}) && p.equals(new ProxyInfo(p))
          && !ProxyInfo.buildDirectProxy("", 0).isValid() && ProxyInfo.buildPacProxy(android.net.Uri.parse("http://x/p.pac")).isValid();
      b.append("net=").append(net).append(net ? "" : "(" + m + "," + m.getLinkLocalIpv6FromEui48Mac() + "," + p + ")");

      EventLog.writeEvent(424242, 7);
      EventLog.writeEvent(424242, "text", 3L, 1.5f);
      ArrayList<EventLog.Event> events = new ArrayList<>();
      EventLog.readEvents(new int[] {424242}, events);
      Object[] list = events.size() == 2 ? (Object[]) events.get(1).getData() : null;
      boolean util = events.size() == 2 && Integer.valueOf(7).equals(events.get(0).getData()) && list != null && "text".equals(list[0])
          && Long.valueOf(3).equals(list[1]) && events.get(0).getProcessId() == android.os.Process.myPid()
          && android.util.TimeUtils.isTimeBetween(java.time.LocalTime.of(23, 30), java.time.LocalTime.of(22, 0), java.time.LocalTime.of(6, 0))
          && !android.util.TimeUtils.isTimeBetween(java.time.LocalTime.of(12, 0), java.time.LocalTime.of(22, 0), java.time.LocalTime.of(6, 0))
          && android.util.TimeUtils.getTimeZoneIdsForCountryCode("jp").contains("Asia/Tokyo")
          && android.util.TimeUtils.getTimeZone(9 * 3600 * 1000, false, System.currentTimeMillis(), "jp").getID().equals("Asia/Tokyo");
      android.util.CloseGuard guard = new android.util.CloseGuard();
      guard.open("close");
      guard.close();
      guard.warnIfOpen();
      b.append(" util=").append(util).append(util ? "" : "(" + events.size() + ")");

      SharedMemory shm = SharedMemory.create("checks", 64);
      ByteBuffer rw = shm.mapReadWrite();
      ByteBuffer ro = shm.mapReadOnly();
      rw.putInt(0, 0x12345678);
      boolean prot = shm.setProtect(android.system.OsConstants.PROT_READ) && !shm.setProtect(android.system.OsConstants.PROT_READ | android.system.OsConstants.PROT_WRITE);
      String denied;
      try {
        shm.mapReadWrite();
        denied = "mapped";
      } catch (android.system.ErrnoException e) {
        denied = "EPERM";
      }
      SharedMemory.unmap(rw);
      MemoryFile mf = new MemoryFile("checks", 32);
      mf.writeBytes("hello".getBytes("UTF-8"), 0, 4, 5);
      byte[] back = new byte[5];
      mf.readBytes(back, 4, 0, 5);
      int first = mf.getInputStream().read();
      boolean memory = ro.getInt(0) == 0x12345678 && ro.isReadOnly() && shm.getSize() == 64 && prot && "EPERM".equals(denied)
          && "hello".equals(new String(back, "UTF-8")) && first == 0 && mf.length() == 32;
      mf.close();
      shm.close();
      DropBoxManager db = (DropBoxManager) t.getSystemService(android.content.Context.DROPBOX_SERVICE);
      db.addText("checks", "entry");
      String read;
      try {
        read = db.getNextEntry("checks", 0) == null ? "none" : "read";
      } catch (SecurityException e) {
        read = "denied";
      }
      // (Android throws for apps targeting API 28 or later, and answers null to older ones)
      String expected = t.getApplicationInfo().targetSdkVersion >= 28 ? "denied" : "none";
      DropBoxManager.Entry entry = new DropBoxManager.Entry("tag", 5L, "some text");
      memory = memory && db.isTagEnabled("checks") && expected.equals(read) && "some text".equals(entry.getText(100)) && entry.getTimeMillis() == 5;
      entry.close();
      b.append(" memory=").append(memory).append(memory ? "" : "(" + prot + "," + denied + "," + read + ")");

      // NV21 of a uniform color (Y=150, U=44, V=21 is a green), compressed and decoded back
      int w = 16, h = 8;
      byte[] nv21 = new byte[w * h * 3 / 2];
      Arrays.fill(nv21, 0, w * h, (byte) 150);
      for (int i = w * h; i < nv21.length; i += 2) { nv21[i] = 21; nv21[i + 1] = 44; }
      YuvImage yuv = new YuvImage(nv21, ImageFormat.NV21, w, h, null);
      ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
      boolean compressed = yuv.compressToJpeg(new Rect(0, 0, w, h), 90, jpeg);
      Bitmap decoded = BitmapFactory.decodeByteArray(jpeg.toByteArray(), 0, jpeg.size());
      int c = decoded == null ? 0 : decoded.getPixel(8, 4);
      boolean yuvOk = compressed && decoded.getWidth() == w && Color.green(c) > 200 && Color.red(c) < 80 && Color.blue(c) < 80
          && Arrays.equals(yuv.getStrides(), new int[] {w, w});

      Bitmap src = Bitmap.createBitmap(40, 20, Bitmap.Config.ARGB_8888);
      src.eraseColor(Color.RED);
      for (int x = 20; x < 40; x++) for (int y = 0; y < 20; y++) src.setPixel(x, y, Color.BLUE);
      ByteArrayOutputStream png = new ByteArrayOutputStream();
      src.compress(Bitmap.CompressFormat.PNG, 100, png);
      BitmapRegionDecoder rd = BitmapRegionDecoder.newInstance(png.toByteArray(), 0, png.size(), false);
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inSampleSize = 2;
      Bitmap region = rd.decodeRegion(new Rect(16, 0, 40, 20), o);
      boolean regionOk = rd.getWidth() == 40 && rd.getHeight() == 20 && region.getWidth() == 12 && region.getHeight() == 10
          && Color.red(region.getPixel(0, 5)) > 200 && Color.blue(region.getPixel(10, 5)) > 200;
      rd.recycle();
      boolean graphics = yuvOk && regionOk && rd.isRecycled();
      b.append(" graphics=").append(graphics).append(graphics ? "" : "(" + Integer.toHexString(c) + "," + regionOk + ")");
      ok = net && util && memory && graphics;
    } catch (Exception e) {
      android.util.Log.e("JNITEST", "small APIs", e);
      ok = false;
      b.append(' ').append(e);
    }
    t.check("small APIs: MacAddress, ProxyInfo, EventLog, TimeUtils, SharedMemory, MemoryFile, DropBox, YuvImage, BitmapRegionDecoder", ok, b.toString());
  }
}
