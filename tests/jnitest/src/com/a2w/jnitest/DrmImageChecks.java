package com.a2w.jnitest;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ImageFormat;
import android.graphics.PixelFormat;
import android.media.Image;
import android.media.ImageReader;
import android.media.ImageWriter;
import android.media.MediaCas;
import android.media.MediaCodec;
import android.media.MediaCrypto;
import android.media.MediaDrm;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.UnsupportedSchemeException;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.util.Base64;
import java.nio.ByteBuffer;
import java.util.UUID;

/** ClearKey MediaDrm and MediaCrypto (a CENC file decoded), no CAS plugins, ImageReader and ImageWriter. */
final class DrmImageChecks {
  private DrmImageChecks() {}

  static final String TITLE = "DRM and images: ClearKey MediaDrm, MediaCrypto decoding CENC, MediaCas, ImageReader, ImageWriter";
  static final UUID CLEARKEY = new UUID(0xe2719d58a985b3c9L, 0x781ab030af78d30eL);
  static final UUID WIDEVINE = new UUID(0xedef8ba979d64aceL, 0xa3c827dcd51d21edL);
  static final byte[] KID = hex("a0a1a2a3a4a5a6a7a8a9aaabacadaeaf"), KEY = hex("00112233445566778899aabbccddeeff");

  static byte[] hex(String s) { byte[] b = new byte[s.length() / 2]; for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16); return b; }
  static String b64(byte[] b) { return Base64.encodeToString(b, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING); }

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    new Thread(() -> {
      boolean ok;
      try {
        ok = drm(t, b) & images(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "drm and images", e);
        b.append(' ').append(e);
        ok = false;
      }
      final boolean pass = ok;
      new Handler(Looper.getMainLooper()).post(() -> t.check(TITLE, pass, b.toString()));
    }, "drm-images").start();
  }

  /** a version 1 PSSH box naming the key id, as ClearKey takes it */
  static byte[] pssh(byte[] kid) {
    ByteBuffer p = ByteBuffer.allocate(52);
    p.putInt(52).put("pssh".getBytes()).putInt(0x01000000);
    p.putLong(0x1077efecc0b24d02L).putLong(0xace33c1e52e2fb4bL);
    p.putInt(1).put(kid).putInt(0);
    return p.array();
  }

  static boolean drm(MainActivity t, StringBuilder b) throws Exception {
    boolean schemes = MediaDrm.isCryptoSchemeSupported(CLEARKEY) && !MediaDrm.isCryptoSchemeSupported(WIDEVINE)
        && MediaDrm.isCryptoSchemeSupported(CLEARKEY, "video/mp4") && MediaCrypto.isCryptoSchemeSupported(CLEARKEY)
        && MediaDrm.getSupportedCryptoSchemes().contains(CLEARKEY);
    try { new MediaDrm(WIDEVINE); schemes = false; } catch (UnsupportedSchemeException e) { }
    MediaDrm drm = new MediaDrm(CLEARKEY);
    HandlerThread ht = new HandlerThread("drm-events");
    ht.start();
    final int[] usable = {0};
    drm.setOnKeyStatusChangeListener((md, sid, keys, newUsable) -> {
      for (MediaDrm.KeyStatus k : keys) if (k.getStatusCode() == MediaDrm.KeyStatus.STATUS_USABLE && java.util.Arrays.equals(k.getKeyId(), KID)) usable[0]++;
    }, new Handler(ht.getLooper()));
    byte[] session = drm.openSession();
    MediaDrm.KeyRequest req = drm.getKeyRequest(session, pssh(KID), "cenc", MediaDrm.KEY_TYPE_STREAMING, null);
    org.json.JSONObject json = new org.json.JSONObject(new String(req.getData(), "UTF-8"));
    boolean request = json.getJSONArray("kids").getString(0).equals(b64(KID)) && "temporary".equals(json.getString("type"))
        && req.getRequestType() == MediaDrm.KeyRequest.REQUEST_TYPE_INITIAL && "".equals(req.getDefaultUrl());
    String response = "{\"keys\":[{\"kty\":\"oct\",\"kid\":\"" + b64(KID) + "\",\"k\":\"" + b64(KEY) + "\"}],\"type\":\"temporary\"}";
    byte[] keySetId = drm.provideKeyResponse(session, response.getBytes("UTF-8"));
    boolean props = "Google".equals(drm.getPropertyString(MediaDrm.PROPERTY_VENDOR)) && "ClearKey CDM".equals(drm.getPropertyString(MediaDrm.PROPERTY_DESCRIPTION))
        && drm.getOpenSessionCount() == 1 && drm.getMaxSessionCount() == 10 && drm.getSecurityLevel(session) == MediaDrm.SECURITY_LEVEL_SW_SECURE_CRYPTO
        && drm.queryKeyStatus(session).containsKey("PlayLicense") && keySetId.length == 0;
    boolean badInit = false;
    try { drm.getKeyRequest(session, new byte[] {1, 2, 3}, "cenc", MediaDrm.KEY_TYPE_STREAMING, null); } catch (IllegalArgumentException e) { badInit = true; }

    // the encrypted file decoded with the session's key
    MediaExtractor x = new MediaExtractor();
    x.setDataSource(t.getAssets().openFd("media/tone-cenc.mp4"));
    MediaFormat f = x.getTrackFormat(0);
    x.selectTrack(0);
    MediaCrypto crypto = new MediaCrypto(CLEARKEY, session);
    MediaCodec c = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
    c.configure(f, null, crypto, 0);
    c.start();
    MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    MediaCodec.CryptoInfo ci = new MediaCodec.CryptoInfo();
    long bytes = 0;
    boolean inEos = false, encrypted = false;
    long deadline = System.currentTimeMillis() + 15000;
    while (System.currentTimeMillis() < deadline) {
      if (!inEos) {
        int i = c.dequeueInputBuffer(10000);
        if (i >= 0) {
          int n = x.readSampleData(c.getInputBuffer(i), 0);
          if (n < 0) { c.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inEos = true; }
          else if ((x.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_ENCRYPTED) != 0 && x.getSampleCryptoInfo(ci)) {
            encrypted = true;
            c.queueSecureInputBuffer(i, 0, ci, x.getSampleTime(), 0);
            x.advance();
          } else { c.queueInputBuffer(i, 0, n, x.getSampleTime(), 0); x.advance(); }
        }
      }
      int o = c.dequeueOutputBuffer(info, 10000);
      if (o < 0) continue;
      bytes += info.size;
      c.releaseOutputBuffer(o, false);
      if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
    }
    c.stop(); c.release(); crypto.release(); x.release();
    boolean decoded = encrypted && bytes >= 2 * 7000;

    // an offline license, kept in the app's files
    byte[] s2 = drm.openSession();
    drm.getKeyRequest(s2, KID, "webm", MediaDrm.KEY_TYPE_OFFLINE, null);
    byte[] ks = drm.provideKeyResponse(s2, response.replace("temporary", "persistent-license").getBytes("UTF-8"));
    boolean offline = ks.length > 0 && drm.getOfflineLicenseState(ks) == MediaDrm.OFFLINE_LICENSE_STATE_USABLE;
    boolean listed = false;
    for (byte[] id : drm.getOfflineLicenseKeySetIds()) if (java.util.Arrays.equals(id, ks)) listed = true;
    drm.closeSession(s2);
    byte[] s3 = drm.openSession();
    drm.restoreKeys(s3, ks);
    drm.removeOfflineLicense(ks);
    offline &= listed && drm.getOfflineLicenseKeySetIds().size() == 0;
    drm.closeSession(s3);
    drm.closeSession(session);
    boolean closed = false;
    try { drm.closeSession(session); } catch (MediaDrm.MediaDrmStateException e) { closed = true; }
    Thread.sleep(200);
    drm.close();
    ht.quitSafely();
    boolean cas = MediaCas.enumeratePlugins().length == 0 && !MediaCas.isSystemIdSupported(0x4ad4);
    try { new MediaCas(0x4ad4); cas = false; } catch (android.media.MediaCasException.UnsupportedCasException e) { }
    boolean ok = schemes && request && props && badInit && decoded && offline && closed && usable[0] >= 1 && cas;
    b.append(" drm=").append(ok);
    if (!ok) b.append(" (").append(schemes).append(request).append(props).append(badInit).append(decoded).append(bytes).append(offline).append(closed).append(usable[0]).append(cas).append(')');
    return ok;
  }

  static boolean images(MainActivity t, StringBuilder b) throws Exception {
    HandlerThread ht = new HandlerThread("readers");
    ht.start();
    Handler h = new Handler(ht.getLooper());
    // canvas frames to an RGBA reader
    ImageReader rgba = ImageReader.newInstance(32, 16, PixelFormat.RGBA_8888, 2);
    final int[] available = {0};
    rgba.setOnImageAvailableListener(r -> available[0]++, h);
    Canvas c = rgba.getSurface().lockCanvas(null);
    c.drawColor(Color.rgb(200, 10, 20));
    rgba.getSurface().unlockCanvasAndPost(c);
    Thread.sleep(100);
    Image img = rgba.acquireLatestImage();
    boolean canvas = img != null && img.getFormat() == PixelFormat.RGBA_8888 && img.getWidth() == 32 && img.getPlanes()[0].getPixelStride() == 4
        && (img.getPlanes()[0].getBuffer().get(0) & 0xff) == 200 && (img.getPlanes()[0].getBuffer().get(1) & 0xff) == 10 && available[0] == 1
        && img.getHardwareBuffer() != null && rgba.acquireNextImage() == null;
    if (img != null) img.close();
    boolean max = false;
    for (int i = 0; i < 3; i++) { Canvas cv = rgba.getSurface().lockCanvas(null); cv.drawColor(Color.BLUE); rgba.getSurface().unlockCanvasAndPost(cv); }
    Image a1 = rgba.acquireNextImage(), a2 = rgba.acquireNextImage();
    for (int i = 0; i < 1; i++) { Canvas cv = rgba.getSurface().lockCanvas(null); cv.drawColor(Color.BLUE); rgba.getSurface().unlockCanvasAndPost(cv); }
    try { rgba.acquireNextImage(); } catch (IllegalStateException e) { max = true; }
    if (a1 != null) a1.close();
    if (a2 != null) a2.close();
    rgba.close();

    // a decoder's frames to a YUV reader
    ImageReader yuv = ImageReader.newInstance(64, 48, ImageFormat.YUV_420_888, 3);
    final int[] frames = {0};
    final boolean[] planes = {false};
    yuv.setOnImageAvailableListener(r -> {
      Image im = r.acquireNextImage();
      if (im == null) return;
      frames[0]++;
      Image.Plane[] p = im.getPlanes();
      planes[0] = p.length == 3 && p[0].getRowStride() == 64 && p[1].getBuffer().remaining() >= 32 * 24 - 1;
      im.close();
    }, h);
    MediaExtractor x = new MediaExtractor();
    x.setDataSource(MediaFileChecks.copy(t, "clip.webm").getPath());
    MediaCodec d = MediaCodec.createDecoderByType("video/x-vnd.on2.vp8");
    long[] r = MediaCodecChecks.decode(x, 0, d, yuv.getSurface(), new Object[1], null);
    Thread.sleep(300);
    x.release();
    boolean decoder = r[0] == 10 && frames[0] >= 5 && planes[0];
    yuv.close();

    // an ImageWriter's YUV image to a YUV reader, as it was written (a gray frame)
    ImageReader target = ImageReader.newInstance(16, 16, ImageFormat.YUV_420_888, 2);
    ImageWriter w = ImageWriter.newInstance(target.getSurface(), 2);
    final int[] released = {0};
    w.setOnImageReleasedListener(wr -> released[0]++, h);
    Image in = w.dequeueInputImage();
    boolean writerFormat = in.getFormat() == ImageFormat.YUV_420_888 && w.getWidth() == 16 && w.getFormat() == ImageFormat.YUV_420_888;
    Image.Plane[] p = in.getPlanes();
    for (int i = 0; i < 16 * 16; i++) p[0].getBuffer().put(i, (byte) 128);
    for (int i = 0; i < 8 * 8; i++) { p[1].getBuffer().put(i, (byte) 128); p[2].getBuffer().put(i, (byte) 128); }
    in.setTimestamp(1234);
    w.queueInputImage(in);
    Thread.sleep(100);
    Image out = target.acquireNextImage();
    boolean writer = writerFormat && out != null && out.getTimestamp() == 1234 && Math.abs((out.getPlanes()[0].getBuffer().get(5) & 0xff) - 128) <= 2 && released[0] == 1;
    if (out != null) out.close();
    w.close(); target.close();
    ht.quitSafely();
    boolean ok = canvas && max && decoder && writer;
    b.append(" images=").append(ok);
    if (!ok) b.append(" (").append(canvas).append(max).append(decoder).append(java.util.Arrays.toString(r)).append(frames[0]).append(planes[0]).append(writer).append(')');
    return ok;
  }
}
