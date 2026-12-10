package com.a2w.jnitest;

import android.graphics.SurfaceTexture;
import android.media.Image;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.view.Surface;
import java.io.File;
import java.nio.ByteBuffer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** MediaCodecList and MediaCodec: decoding (buffers, images, a surface), encoding (buffers, an input surface), async mode. */
final class MediaCodecChecks {
  private MediaCodecChecks() {}

  static final String TITLE = "media codecs: MediaCodecList, decoders, encoders, surfaces, asynchronous mode";

  static volatile String stage = "";
  static volatile boolean reported;
  static void stage(String s) { stage = s; android.util.Log.i("JNITEST", "media codecs: " + s); }

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    // a watchdog: a codec that never answers fails the check instead of stopping the run
    new Handler(Looper.getMainLooper()).postDelayed(() -> {
      if (!reported) { reported = true; t.check(TITLE, false, b + " stuck at " + stage); }
    }, 90000);
    new Thread(() -> {
      boolean ok;
      try {
        stage("list");
        ok = list(b);
        stage("aac");
        ok &= decodeAudio(t, b);
        stage("vp8");
        ok &= decodeVideo(t, b);
        stage("encode");
        ok &= encodeVideo(t, b);
        stage("flac");
        ok &= flacRoundTrip(b);
        stage("async");
        ok &= asyncDecode(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "media codecs", e);
        b.append(' ').append(e);
        ok = false;
      }
      final boolean pass = ok;
      new Handler(Looper.getMainLooper()).post(() -> { if (!reported) { reported = true; t.check(TITLE, pass, b.toString()); } });
    }, "media-codecs").start();
  }

  static boolean list(StringBuilder b) {
    MediaCodecList all = new MediaCodecList(MediaCodecList.ALL_CODECS), regular = new MediaCodecList(MediaCodecList.REGULAR_CODECS);
    boolean aacDec = false, flacEnc = false, alias = false;
    for (MediaCodecInfo i : all.getCodecInfos()) {
      if (i.getName().equals("c2.android.aac.decoder") && !i.isEncoder() && i.isSoftwareOnly()) aacDec = true;
      if (i.getName().equals("c2.android.flac.encoder") && i.isEncoder()) flacEnc = true;
      if (i.isAlias() && i.getCanonicalName().startsWith("c2.android.")) alias = true;
    }
    MediaFormat avc = MediaFormat.createVideoFormat("video/avc", 64, 48);
    String dec = regular.findDecoderForFormat(avc);
    MediaCodecInfo.CodecCapabilities caps = MediaCodecList.getCodecCount() > 0 && dec != null ? infoFor(regular, dec).getCapabilitiesForType("video/avc") : null;
    boolean ok = aacDec && flacEnc && alias && dec != null && caps != null && caps.getVideoCapabilities().isSizeSupported(64, 48)
        && caps.profileLevels.length > 0 && caps.colorFormats.length > 0 && MediaCodecList.getCodecInfoAt(0) != null
        && regular.findDecoderForFormat(MediaFormat.createVideoFormat("video/x-unknown", 64, 48)) == null;
    b.append(" list=").append(ok);
    if (!ok) b.append(" (").append(aacDec).append(flacEnc).append(alias).append(' ').append(dec).append(')');
    return ok;
  }
  static MediaCodecInfo infoFor(MediaCodecList l, String name) {
    for (MediaCodecInfo i : l.getCodecInfos()) if (i.getName().equals(name)) return i;
    return null;
  }

  /** a track decoded synchronously: [outputs, bytes, format changes, last pts] */
  static final boolean[] imageOk = new boolean[1];
  static boolean imageLooksRight(Image img) {
    if (img.getFormat() != android.graphics.ImageFormat.YUV_420_888 || img.getWidth() != 64 || img.getPlanes().length != 3
        || img.getPlanes()[0].getRowStride() < 64 || img.getPlanes()[1].getBuffer().remaining() <= 0) return false;
    // the test pattern's luma varies across the frame
    ByteBuffer y = img.getPlanes()[0].getBuffer();
    int min = 255, max = 0;
    for (int i = 0; i < 64 * 48; i += 7) { int v = y.get(i) & 0xff; min = Math.min(min, v); max = Math.max(max, v); }
    return max - min > 50;
  }

  static long[] decode(MediaExtractor x, int track, MediaCodec c, Surface surface, Object[] lastFormat, Image[] firstImage) throws Exception {
    MediaFormat f = x.getTrackFormat(track);
    x.selectTrack(track);
    c.configure(f, surface, null, 0);
    c.start();
    MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    boolean inEos = false;
    long outs = 0, bytes = 0, changes = 0, last = -1;
    long deadline = System.currentTimeMillis() + 20000;
    while (System.currentTimeMillis() < deadline) {
      if (!inEos) {
        int i = c.dequeueInputBuffer(10000);
        if (i >= 0) {
          ByteBuffer in = c.getInputBuffer(i);
          int n = x.readSampleData(in, 0);
          if (n < 0) { c.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inEos = true; }
          else { c.queueInputBuffer(i, 0, n, x.getSampleTime(), 0); x.advance(); }
        }
      }
      int o = c.dequeueOutputBuffer(info, 10000);
      if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { changes++; lastFormat[0] = c.getOutputFormat(); continue; }
      if (o < 0) continue;
      if (info.size > 0) {
        outs++; bytes += info.size; last = info.presentationTimeUs;
        if (firstImage != null && firstImage[0] == null && surface == null) {
          Image img = c.getOutputImage(o);   // (closed when the buffer is released: looked at now)
          if (img != null) { firstImage[0] = img; imageOk[0] = imageLooksRight(img); }
        }
      }
      c.releaseOutputBuffer(o, surface != null);
      if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
    }
    stage(stage + " decoded " + outs + " (eos in " + inEos + ")");
    c.stop();
    c.release();
    return new long[] {outs, bytes, changes, last};
  }

  static boolean decodeAudio(MainActivity t, StringBuilder b) throws Exception {
    MediaExtractor x = new MediaExtractor();
    x.setDataSource(t.getAssets().openFd("media/clip.mp4"));
    MediaFormat f = x.getTrackFormat(1);
    MediaCodec c = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
    String name = c.getName();
    Object[] fmt = new Object[1];
    long[] r = decode(x, 1, c, null, fmt, null);
    x.release();
    MediaFormat out = (MediaFormat) fmt[0];
    // about a second of 16 kHz mono 16-bit PCM (the codec's priming and padding aside)
    boolean ok = r[2] >= 1 && out != null && out.getInteger(MediaFormat.KEY_SAMPLE_RATE) == 16000 && out.getInteger(MediaFormat.KEY_CHANNEL_COUNT) == 1
        && r[1] >= 2 * 14000 && r[1] <= 2 * 18000 && "c2.android.aac.decoder".equals(name);
    b.append(" aac=").append(ok);
    if (!ok) b.append(java.util.Arrays.toString(r)).append(out);
    return ok;
  }

  static boolean decodeVideo(MainActivity t, StringBuilder b) throws Exception {
    MediaExtractor x = new MediaExtractor();
    x.setDataSource(MediaFileChecks.copy(t, "clip.webm").getPath());
    MediaCodec c = MediaCodec.createDecoderByType("video/x-vnd.on2.vp8");
    Object[] fmt = new Object[1];
    Image[] img = new Image[1];
    long[] r = decode(x, 0, c, null, fmt, img);
    x.release();
    MediaFormat out = (MediaFormat) fmt[0];
    boolean ok = r[0] == 10 && out != null && out.getInteger(MediaFormat.KEY_WIDTH) == 64 && out.getInteger(MediaFormat.KEY_HEIGHT) == 48
        && r[1] == 10L * (64 * 48 * 3 / 2) && r[3] == 916000;
    boolean image = img[0] != null && imageOk[0];
    b.append(" vp8=").append(ok).append(" image=").append(image);
    if (!ok) b.append(java.util.Arrays.toString(r)).append(out);
    stage("vp8 surface");
    // to a surface: frames reach the SurfaceTexture
    x = new MediaExtractor();
    x.setDataSource(MediaFileChecks.copy(t, "clip.webm").getPath());
    HandlerThread ht = new HandlerThread("frames");
    ht.start();
    SurfaceTexture st = new SurfaceTexture(false);
    final int[] frames = {0};
    st.setOnFrameAvailableListener(s -> frames[0]++, new Handler(ht.getLooper()));
    Surface s = new Surface(st);
    c = MediaCodec.createDecoderByType("video/x-vnd.on2.vp8");
    final int[] rendered = {0};
    c.setOnFrameRenderedListener((codec, pts, nano) -> rendered[0]++, new Handler(ht.getLooper()));
    long[] r2 = decode(x, 0, c, s, fmt, null);
    Thread.sleep(300);
    x.release();
    s.release(); st.release(); ht.quitSafely();
    boolean surf = r2[0] == 10 && frames[0] >= 1 && rendered[0] >= 1;
    b.append(" surface=").append(surf);
    if (!surf) b.append(java.util.Arrays.toString(r2)).append(frames[0]).append('/').append(rendered[0]);
    return ok && image && surf;
  }

  /** YUV frames encoded (VP8, or H.264 when there is an encoder for it), muxed and read back; then an input surface */
  static boolean encodeVideo(MainActivity t, StringBuilder b) throws Exception {
    MediaCodecList l = new MediaCodecList(MediaCodecList.REGULAR_CODECS);
    MediaFormat want = MediaFormat.createVideoFormat("video/avc", 64, 48);
    boolean avc = l.findEncoderForFormat(want) != null;
    String mime = avc ? "video/avc" : "video/x-vnd.on2.vp8";
    MediaFormat f = MediaFormat.createVideoFormat(mime, 64, 48);
    f.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
    f.setInteger(MediaFormat.KEY_BIT_RATE, 200000);
    f.setInteger(MediaFormat.KEY_FRAME_RATE, 10);
    f.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
    MediaCodec c = MediaCodec.createEncoderByType(mime);
    c.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
    c.start();
    File out = new File(t.getCacheDir(), avc ? "enc.mp4" : "enc.webm");
    MediaMuxer m = new MediaMuxer(out.getPath(), avc ? MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4 : MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM);
    int track = -1, frames = 0, keys = 0, configs = 0;
    MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    int fed = 0;
    boolean inEos = false, images = false;
    long deadline = System.currentTimeMillis() + 20000;
    while (System.currentTimeMillis() < deadline) {
      if (!inEos) {
        int i = c.dequeueInputBuffer(10000);
        if (i >= 0) {
          if (fed == 20) { c.queueInputBuffer(i, 0, 0, fed * 100000L, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inEos = true; }
          else {
            Image img = c.getInputImage(i);
            images |= img != null && img.getPlanes().length == 3;
            Image.Plane[] p = img.getPlanes();
            for (int y = 0; y < 48; y++) for (int xx = 0; xx < 64; xx++) p[0].getBuffer().put(y * p[0].getRowStride() + xx * p[0].getPixelStride(), (byte) ((xx * 4 + fed * 8) & 0xff));
            for (int y = 0; y < 24; y++) for (int xx = 0; xx < 32; xx++) {
              p[1].getBuffer().put(y * p[1].getRowStride() + xx * p[1].getPixelStride(), (byte) 128);
              p[2].getBuffer().put(y * p[2].getRowStride() + xx * p[2].getPixelStride(), (byte) 128);
            }
            c.queueInputBuffer(i, 0, 64 * 48 * 3 / 2, fed * 100000L, 0);
            fed++;
          }
        }
      }
      int o = c.dequeueOutputBuffer(info, 10000);
      if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) { track = m.addTrack(c.getOutputFormat()); m.start(); continue; }
      if (o < 0) continue;
      ByteBuffer data = c.getOutputBuffer(o);
      if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) configs++;
      else if (info.size > 0) { m.writeSampleData(track, data, info); frames++; if ((info.flags & MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0) keys++; }
      c.releaseOutputBuffer(o, false);
      if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
    }
    c.stop(); c.release();
    m.stop(); m.release();
    MediaExtractor x = new MediaExtractor();
    x.setDataSource(out.getPath());
    long[] w = MediaFileChecks.walk(x, 0);
    x.release();
    boolean ok = frames == 20 && keys >= 2 && (!avc || configs == 1) && w[0] == 20 && images;
    b.append(" encode=").append(ok).append(avc ? "(avc)" : "(vp8)");
    if (!ok) b.append(" (").append(frames).append(',').append(keys).append(',').append(configs).append(',').append(w[0]).append(images).append(')');

    stage("input surface");
    // an input surface: frames drawn with a canvas
    c = MediaCodec.createEncoderByType("video/x-vnd.on2.vp8");
    MediaFormat sf = MediaFormat.createVideoFormat("video/x-vnd.on2.vp8", 64, 48);
    sf.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface);
    sf.setInteger(MediaFormat.KEY_BIT_RATE, 200000);
    sf.setInteger(MediaFormat.KEY_FRAME_RATE, 10);
    sf.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
    c.configure(sf, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
    Surface in = c.createInputSurface();
    c.start();
    for (int i = 0; i < 5; i++) {
      android.graphics.Canvas cv = in.lockCanvas(null);
      cv.drawColor(0xff000000 | (i * 50 << 16));
      in.unlockCanvasAndPost(cv);
      Thread.sleep(20);
    }
    c.signalEndOfInputStream();
    int got = 0;
    deadline = System.currentTimeMillis() + 10000;
    while (System.currentTimeMillis() < deadline) {
      int o = c.dequeueOutputBuffer(info, 10000);
      if (o < 0) continue;
      if (info.size > 0 && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) got++;
      c.releaseOutputBuffer(o, false);
      if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
    }
    c.stop(); c.release(); in.release();
    boolean surf = got == 5;
    b.append(" inputSurface=").append(surf);
    if (!surf) b.append('(').append(got).append(')');
    return ok && surf;
  }

  /** the Java FLAC encoder's stream decoded by the FLAC decoder: the same samples */
  static boolean flacRoundTrip(StringBuilder b) throws Exception {
    short[] pcm = new short[8000];
    for (int i = 0; i < pcm.length; i++) pcm[i] = (short) (Math.sin(i * 2 * Math.PI * 440 / 8000) * 12000);
    byte[] raw = new byte[pcm.length * 2];
    for (int i = 0; i < pcm.length; i++) { raw[2 * i] = (byte) pcm[i]; raw[2 * i + 1] = (byte) (pcm[i] >> 8); }
    MediaCodec enc = MediaCodec.createEncoderByType("audio/flac");
    MediaFormat f = MediaFormat.createAudioFormat("audio/flac", 8000, 1);
    enc.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
    enc.start();
    java.util.ArrayList<byte[]> frames = new java.util.ArrayList<>();
    byte[] csd = null;
    MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
    int at = 0;
    boolean eos = false;
    while (true) {
      if (!eos) {
        int i = enc.dequeueInputBuffer(0);
        if (i >= 0) {
          int n = Math.min(4000, raw.length - at);
          enc.getInputBuffer(i).put(raw, at, n);
          at += n;
          eos = at >= raw.length;
          enc.queueInputBuffer(i, 0, n, at * 1000000L / 16000, eos ? MediaCodec.BUFFER_FLAG_END_OF_STREAM : 0);
        }
      }
      int o = enc.dequeueOutputBuffer(info, 1000);
      if (o < 0) { if (eos && o == MediaCodec.INFO_TRY_AGAIN_LATER) continue; else continue; }
      byte[] d = new byte[info.size];
      enc.getOutputBuffer(o).get(d);
      if ((info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) csd = d; else if (d.length > 0) frames.add(d);
      enc.releaseOutputBuffer(o, false);
      if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
    }
    enc.stop(); enc.release();
    MediaCodec dec = MediaCodec.createDecoderByType("audio/flac");
    MediaFormat df = MediaFormat.createAudioFormat("audio/flac", 8000, 1);
    df.setByteBuffer("csd-0", ByteBuffer.wrap(csd));
    dec.configure(df, null, null, 0);
    dec.start();
    java.io.ByteArrayOutputStream back = new java.io.ByteArrayOutputStream();
    int k = 0;
    eos = false;
    while (true) {
      if (!eos) {
        int i = dec.dequeueInputBuffer(0);
        if (i >= 0) {
          if (k == frames.size()) { dec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); eos = true; }
          else { dec.getInputBuffer(i).put(frames.get(k)); dec.queueInputBuffer(i, 0, frames.get(k).length, k, 0); k++; }
        }
      }
      int o = dec.dequeueOutputBuffer(info, 1000);
      if (o < 0) continue;
      byte[] d = new byte[info.size];
      dec.getOutputBuffer(o).get(d);
      back.write(d);
      dec.releaseOutputBuffer(o, false);
      if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
    }
    dec.stop(); dec.release();
    boolean ok = csd != null && csd.length >= 42 && java.util.Arrays.equals(back.toByteArray(), raw);
    b.append(" flac=").append(ok);
    if (!ok) b.append(" (").append(csd == null ? -1 : csd.length).append(',').append(back.size()).append(')');
    return ok;
  }

  /** Vorbis decoded with callbacks on a handler thread */
  static boolean asyncDecode(MainActivity t, StringBuilder b) throws Exception {
    MediaExtractor x = new MediaExtractor();
    x.setDataSource(MediaFileChecks.copy(t, "clip.webm").getPath());
    x.selectTrack(1);
    MediaFormat f = x.getTrackFormat(1);
    MediaCodec c = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
    HandlerThread ht = new HandlerThread("codec-callbacks");
    ht.start();
    CountDownLatch done = new CountDownLatch(1);
    final long[] got = {0, 0, 0};
    c.setCallback(new MediaCodec.Callback() {
      @Override public void onInputBufferAvailable(MediaCodec codec, int index) {
        ByteBuffer in = codec.getInputBuffer(index);
        int n = x.readSampleData(in, 0);
        if (n < 0) codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
        else { codec.queueInputBuffer(index, 0, n, x.getSampleTime(), 0); x.advance(); }
      }
      @Override public void onOutputBufferAvailable(MediaCodec codec, int index, MediaCodec.BufferInfo info) {
        got[0] += info.size;
        codec.releaseOutputBuffer(index, false);
        if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) done.countDown();
      }
      @Override public void onError(MediaCodec codec, MediaCodec.CodecException e) { got[2] = 1; done.countDown(); }
      @Override public void onOutputFormatChanged(MediaCodec codec, MediaFormat format) { got[1]++; }
    }, new Handler(ht.getLooper()));
    c.configure(f, null, null, 0);
    c.start();
    boolean finished = done.await(20, TimeUnit.SECONDS);
    c.stop(); c.release();
    ht.quitSafely();
    x.release();
    boolean wrongMode = false;
    try { c.dequeueInputBuffer(0); } catch (IllegalStateException e) { wrongMode = true; }
    boolean ok = finished && got[2] == 0 && got[1] >= 1 && got[0] > 2 * 12000 && wrongMode;
    b.append(" async=").append(ok);
    if (!ok) b.append(java.util.Arrays.toString(got)).append(finished);
    return ok;
  }
}
