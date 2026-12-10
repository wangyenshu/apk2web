package a2w.media;

import a2w.Host;
import android.media.MediaFormat;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int8Array;

/**
 * A codec the browser runs (WebCodecs through HW.codec): the platform codec's side of the data (codec-specific data
 * as configuration, Annex B with the parameter sets on key frames, Vorbis packets without their page sample count)
 * and of the outputs (I420/NV12 frames or frames kept for a surface, 16-bit or float PCM, encoders' codec config
 * buffers ahead of their first frames).
 */
final class BrowserEngine extends Engine {
  static final int MAX_QUEUED = 4;
  final boolean video;
  int id;
  // decoder state
  byte[] csd0, csd1, csd2;
  boolean nv12, pcmFloat;
  // encoder state
  int width, height, rate, channels, colorFormat;
  float iFrameInterval = 1;
  long lastKeyUs = Long.MIN_VALUE;
  boolean syncRequested, prependHeaders, configSent;
  int bitrate;
  long lastPts;
  boolean eosSent;

  BrowserEngine(String mime, boolean encoder, boolean video) { super(mime, encoder); this.video = video; }

  boolean avc() { return mime.equals(MediaFormat.MIMETYPE_VIDEO_AVC); }
  boolean hevc() { return mime.equals(MediaFormat.MIMETYPE_VIDEO_HEVC); }

  @Override public void configure(MediaFormat f, boolean toSurface) {
    input = f;
    surface = toSurface;
    if (encoder) configureEncoder(f); else configureDecoder(f);
  }

  // ------------------------------------------------------------------ decoders
  void configureDecoder(MediaFormat f) {
    csd0 = buffer(f, "csd-0"); csd1 = buffer(f, "csd-1"); csd2 = buffer(f, "csd-2");
    if (video) {
      width = integer(f, MediaFormat.KEY_WIDTH, -1); height = integer(f, MediaFormat.KEY_HEIGHT, -1);
      if (width <= 0 || height <= 0) throw new IllegalArgumentException("width and height are required");
      colorFormat = integer(f, MediaFormat.KEY_COLOR_FORMAT, 19);
      nv12 = colorFormat == 21 || colorFormat == 39;
    } else {
      rate = integer(f, MediaFormat.KEY_SAMPLE_RATE, -1); channels = integer(f, MediaFormat.KEY_CHANNEL_COUNT, -1);
      if (rate <= 0 || channels <= 0) throw new IllegalArgumentException("sample rate and channel count are required");
      pcmFloat = integer(f, MediaFormat.KEY_PCM_ENCODING, 2) == android.media.AudioFormat.ENCODING_PCM_FLOAT;
    }
  }

  /** the browser's decoder, once what it needs is known (codec strings come from the parameter sets) */
  boolean openDecoder() {
    if (id > 0) return true;
    String codec; byte[] desc = null;
    StringBuilder cfg = new StringBuilder("{");
    if (video) {
      switch (mime) {
        case MediaFormat.MIMETYPE_VIDEO_AVC: {
          byte[] sps = null;
          for (byte[] n : Mux.nals(csd0 == null ? new byte[0] : csd0)) if (n.length > 3 && (n[0] & 0x1f) == 7) { sps = n; break; }
          if (sps == null) return false;
          codec = String.format("avc1.%02x%02x%02x", sps[1] & 0xff, sps[2] & 0xff, sps[3] & 0xff);
          break;
        }
        case MediaFormat.MIMETYPE_VIDEO_HEVC: {
          byte[] sps = null;
          for (byte[] n : Mux.nals(csd0 == null ? new byte[0] : csd0)) if (n.length > 3 && ((n[0] >> 1) & 0x3f) == 33) { sps = n; break; }
          if (sps == null) return false;
          codec = hevcCodec(sps);
          break;
        }
        case MediaFormat.MIMETYPE_VIDEO_VP8: codec = "vp8"; break;
        case MediaFormat.MIMETYPE_VIDEO_VP9: codec = "vp09.00.10.08"; break;
        default: codec = av1Codec(csd0);
      }
      cfg.append("\"codec\":\"").append(codec).append("\",\"codedWidth\":").append(width).append(",\"codedHeight\":").append(height)
          .append(",\"optimizeForLatency\":true");
      if (surface) cfg.append(",\"a2wSurface\":true");
      if (nv12) cfg.append(",\"a2wNv12\":true");
    } else {
      switch (mime) {
        case MediaFormat.MIMETYPE_AUDIO_AAC: {
          int[] c = csd0 != null && integer(input, "is-adts", 0) == 0 ? Demux.aacConfig(csd0) : null;
          codec = "mp4a.40." + (c != null ? c[0] : 2);
          if (c != null) desc = csd0;
          break;
        }
        case MediaFormat.MIMETYPE_AUDIO_MPEG: codec = "mp3"; break;
        case MediaFormat.MIMETYPE_AUDIO_OPUS: codec = "opus"; if (csd0 != null && Demux.startsWith(csd0, 0, "OpusHead")) desc = csd0; break;
        default: {   // Vorbis: the identification and setup headers with an empty comment header, Xiph-laced
          if (csd0 == null || csd1 == null) return false;
          codec = "vorbis";
          byte[] comment = WebmMux.vorbisComment();
          java.io.ByteArrayOutputStream d = new java.io.ByteArrayOutputStream();
          d.write(2); lace(d, csd0.length); lace(d, comment.length);
          d.write(csd0, 0, csd0.length); d.write(comment, 0, comment.length); d.write(csd1, 0, csd1.length);
          desc = d.toByteArray();
        }
      }
      cfg.append("\"codec\":\"").append(codec).append("\",\"sampleRate\":").append(mime.equals(MediaFormat.MIMETYPE_AUDIO_OPUS) ? 48000 : rate)
          .append(",\"numberOfChannels\":").append(channels);
      if (pcmFloat) cfg.append(",\"a2wFloat\":true");
    }
    cfg.append('}');
    id = CodecHost.create(video ? "vd" : "ad", cfg.toString(), desc == null ? null : Host.js(desc));
    if (id <= 0) { id = 0; throw new IllegalStateException("the browser cannot decode " + codec); }
    return true;
  }
  static void lace(java.io.ByteArrayOutputStream o, int n) { while (n >= 255) { o.write(255); n -= 255; } o.write(n); }

  static String hevcCodec(byte[] sps) {
    byte[] r = Mux.rbsp(sps, 2);
    if (r.length < 13) return "hev1.1.6.L93.B0";
    int space = (r[1] & 0xff) >> 6, tier = (r[1] >> 5) & 1, idc = r[1] & 0x1f;
    long compat = Demux.u32(r, 2);
    long rev = 0; for (int i = 0; i < 32; i++) if ((compat >> i & 1) != 0) rev |= 1L << (31 - i);
    StringBuilder b = new StringBuilder("hev1.");
    if (space > 0) b.append((char) ('A' + space - 1));
    b.append(idc).append('.').append(Long.toHexString(rev).toUpperCase(java.util.Locale.ROOT)).append('.').append(tier == 1 ? 'H' : 'L').append(r[12] & 0xff);
    int last = 6; while (last > 0 && r[6 + last - 1] == 0) last--;
    for (int i = 0; i < Math.max(1, last); i++) b.append('.').append(String.format("%02X", r[6 + i] & 0xff));
    return b.toString();
  }
  static String av1Codec(byte[] av1c) {
    if (av1c == null || av1c.length < 4 || (av1c[0] & 0xff) != 0x81) return "av01.0.04M.08";
    int profile = (av1c[1] & 0xff) >> 5, level = av1c[1] & 0x1f, tier = (av1c[2] >> 7) & 1;
    boolean high = (av1c[2] & 0x40) != 0, twelve = (av1c[2] & 0x20) != 0;
    return String.format("av01.%d.%02d%c.%02d", profile, level, tier == 1 ? 'H' : 'M', twelve ? 12 : high ? 10 : 8);
  }

  /** whether an access unit holds a key frame (the platform's codecs look at the bitstream, not the flags) */
  boolean keyFrame(byte[] d) {
    if (!video) return true;
    switch (mime) {
      case MediaFormat.MIMETYPE_VIDEO_AVC:
        for (byte[] n : Mux.nals(d)) if (n.length > 0 && (n[0] & 0x1f) == 5) return true;
        return false;
      case MediaFormat.MIMETYPE_VIDEO_HEVC:
        for (byte[] n : Mux.nals(d)) { int t = n.length > 0 ? (n[0] >> 1) & 0x3f : -1; if (t >= 16 && t <= 21) return true; }
        return false;
      case MediaFormat.MIMETYPE_VIDEO_VP8: return d.length > 0 && (d[0] & 1) == 0;
      case MediaFormat.MIMETYPE_VIDEO_VP9: {
        if (d.length < 1) return false;
        Demux.Bits b = new Demux.Bits(d, 0);
        if (b.read(2) != 2) return false;
        int profile = b.read(1) | b.read(1) << 1;
        if (profile == 3) b.read(1);
        if (b.read(1) == 1) return false;   // show existing frame
        return b.read(1) == 0;              // frame_type KEY_FRAME
      }
      default: {   // AV1: a temporal unit with a sequence header starts a key frame (as encoders put them)
        int p = 0;
        while (p < d.length) {
          int h = d[p] & 0xff, type = (h >> 3) & 15;
          if (type == 1) return true;
          int q = p + 1 + ((h & 4) != 0 ? 1 : 0);
          if ((h & 2) == 0) break;
          long size = 0; int shift = 0;
          while (q < d.length) { int x = d[q++] & 0xff; size |= (long) (x & 0x7f) << shift; shift += 7; if ((x & 0x80) == 0) break; }
          p = (int) (q + size);
        }
        return false;
      }
    }
  }

  // ------------------------------------------------------------------ encoders
  void configureEncoder(MediaFormat f) {
    if (video) {
      width = integer(f, MediaFormat.KEY_WIDTH, -1); height = integer(f, MediaFormat.KEY_HEIGHT, -1);
      if (width <= 0 || height <= 0) throw new IllegalArgumentException("width and height are required");
      colorFormat = integer(f, MediaFormat.KEY_COLOR_FORMAT, -1);
      if (colorFormat < 0) throw new IllegalArgumentException("color-format is required");
      nv12 = colorFormat == 21 || colorFormat == 39;
      if (f.containsKey(MediaFormat.KEY_I_FRAME_INTERVAL)) {
        try { iFrameInterval = f.getFloat(MediaFormat.KEY_I_FRAME_INTERVAL); } catch (ClassCastException e) { iFrameInterval = f.getInteger(MediaFormat.KEY_I_FRAME_INTERVAL); }
      }
      prependHeaders = integer(f, MediaFormat.KEY_PREPEND_HEADER_TO_SYNC_FRAMES, 0) != 0;
    } else {
      rate = integer(f, MediaFormat.KEY_SAMPLE_RATE, -1); channels = integer(f, MediaFormat.KEY_CHANNEL_COUNT, -1);
      if (rate <= 0 || channels <= 0) throw new IllegalArgumentException("sample rate and channel count are required");
      pcmFloat = integer(f, MediaFormat.KEY_PCM_ENCODING, 2) == android.media.AudioFormat.ENCODING_PCM_FLOAT;
    }
    bitrate = integer(f, MediaFormat.KEY_BIT_RATE, video ? Math.max(100000, width * height * 4) : 64000);
    output = new MediaFormat();
    output.setString(MediaFormat.KEY_MIME, mime);
    if (video) {
      output.setInteger(MediaFormat.KEY_WIDTH, width); output.setInteger(MediaFormat.KEY_HEIGHT, height);
    } else {
      output.setInteger(MediaFormat.KEY_SAMPLE_RATE, rate); output.setInteger(MediaFormat.KEY_CHANNEL_COUNT, channels);
    }
    output.setInteger(MediaFormat.KEY_BIT_RATE, bitrate);
    openEncoder();
  }

  void openEncoder() {
    StringBuilder cfg = new StringBuilder("{");
    String codec;
    if (video) {
      int mbs = ((width + 15) / 16) * ((height + 15) / 16);
      switch (mime) {
        case MediaFormat.MIMETYPE_VIDEO_AVC: {
          int profile = integer(input, MediaFormat.KEY_PROFILE, 1);
          String p = profile == 8 || profile == 0x80000 ? "6400" : profile == 2 ? "4d00" : "42e0";
          String level = mbs <= 1620 ? "1e" : mbs <= 3600 ? "1f" : mbs <= 8192 ? "28" : mbs <= 22080 ? "32" : "33";
          codec = "avc1." + p + level;
          break;
        }
        case MediaFormat.MIMETYPE_VIDEO_HEVC: codec = "hvc1.1.6.L93.B0"; break;
        case MediaFormat.MIMETYPE_VIDEO_VP8: codec = "vp8"; break;
        case MediaFormat.MIMETYPE_VIDEO_VP9: codec = "vp09.00.10.08"; break;
        default: codec = "av01.0.04M.08";
      }
      float fps = 30;
      try { if (input.containsKey(MediaFormat.KEY_FRAME_RATE)) fps = input.getNumber(MediaFormat.KEY_FRAME_RATE).floatValue(); } catch (RuntimeException e) { }
      int mode = integer(input, MediaFormat.KEY_BITRATE_MODE, 1);
      cfg.append("\"codec\":\"").append(codec).append("\",\"width\":").append(width).append(",\"height\":").append(height)
          .append(",\"bitrate\":").append(bitrate).append(",\"framerate\":").append(fps > 0 ? fps : 30)
          .append(",\"bitrateMode\":\"").append(mode == 2 ? "constant" : mode == 0 ? "quantizer" : "variable").append('"')
          .append(",\"latencyMode\":\"realtime\"");
      if (avc()) cfg.append(",\"avc\":{\"format\":\"annexb\"}");
      if (hevc()) cfg.append(",\"hevc\":{\"format\":\"annexb\"}");
    } else {
      boolean aac = mime.equals(MediaFormat.MIMETYPE_AUDIO_AAC);
      int profile = integer(input, MediaFormat.KEY_AAC_PROFILE, 2);
      codec = aac ? "mp4a.40." + (profile == 5 || profile == 29 ? profile : 2) : "opus";
      cfg.append("\"codec\":\"").append(codec).append("\",\"sampleRate\":").append(rate).append(",\"numberOfChannels\":").append(channels)
          .append(",\"bitrate\":").append(bitrate);
      if (aac) cfg.append(",\"aac\":{\"format\":\"aac\"}"); else cfg.append(",\"opus\":{\"format\":\"opus\"}");
    }
    cfg.append('}');
    id = CodecHost.create(video ? "ve" : "ae", cfg.toString(), null);
    if (id <= 0) { id = 0; throw new IllegalArgumentException("the browser cannot encode " + codec + " at this configuration"); }
  }

  // ------------------------------------------------------------------ data
  /** (only once the page's codec exists: before the first data, the core waits for input to be queued) */
  @Override public boolean waitsOnBrowser() { return id > 0; }
  @Override public boolean canQueue() { return id <= 0 || CodecHost.queued(id) < MAX_QUEUED; }
  @Override public boolean awaitInput(long ms) {
    if (canQueue()) return true;
    if (ms == 0) return false;
    return CodecHost.waitInput(id, ms);
  }

  @Override public void queue(byte[] d, long pts, int flags) {
    boolean eos = (flags & FLAG_EOS) != 0;
    if ((flags & FLAG_CONFIG) != 0) {
      if (!encoder) config(d);
      if (eos) eosInput(pts);
      return;
    }
    if (encoder) {
      if (d.length > 0) encode(d, pts);
    } else if (d.length > 0) {
      if (video && (avc() || hevc()) && csd0 == null) inBandParameterSets(d);
      if (!openDecoder()) { if (eos) eosInput(pts); return; }
      byte[] data = d;
      boolean key = keyFrame(d);
      if (key && (avc() || hevc()) && csd0 != null) data = Demux.concat(csd0, csd1 == null ? new byte[0] : csd1, d);
      if (mime.equals(MediaFormat.MIMETYPE_AUDIO_VORBIS) && data.length > 4) data = java.util.Arrays.copyOf(data, data.length - 4);
      CodecHost.decode(id, Host.js(data), pts, key, 0);
      lastPts = pts;
    }
    if (eos) eosInput(pts);
  }

  void eosInput(long pts) {
    if (id > 0) CodecHost.eos(id);
    else emitEos(pts);
    eosSent = true;
  }

  /** codec-specific data queued as buffers: the parameter sets, the codec's header packets */
  void config(byte[] d) {
    if (video && (avc() || hevc())) { inBandParameterSets(d); return; }
    if (!video) {
      if (mime.equals(MediaFormat.MIMETYPE_AUDIO_VORBIS)) { if (csd0 == null) csd0 = d; else if (d.length > 0 && d[0] == 5) csd1 = d; else if (csd1 == null && d.length > 0 && d[0] != 3) csd1 = d; }
      else if (csd0 == null) csd0 = d;
      if (id > 0 && !mime.equals(MediaFormat.MIMETYPE_AUDIO_MPEG)) { CodecHost.close(id); id = 0; }
    } else if (csd0 == null) csd0 = d;
  }
  /** SPS/PPS (and VPS) found in the data: the codec's configuration */
  void inBandParameterSets(byte[] d) {
    java.io.ByteArrayOutputStream sets = new java.io.ByteArrayOutputStream(), pps = new java.io.ByteArrayOutputStream();
    for (byte[] n : Mux.nals(d)) {
      if (n.length == 0) continue;
      int t = avc() ? n[0] & 0x1f : (n[0] >> 1) & 0x3f;
      boolean ps = avc() ? t == 7 : t == 32 || t == 33;
      boolean pp = avc() ? t == 8 : t == 34;
      if (ps) { sets.write(Demux.START, 0, 4); sets.write(n, 0, n.length); }
      if (pp) { pps.write(Demux.START, 0, 4); pps.write(n, 0, n.length); }
    }
    if (sets.size() > 0) csd0 = sets.toByteArray();
    if (pps.size() > 0) csd1 = pps.toByteArray();
  }

  void encode(byte[] d, long pts) {
    if (video) {
      int need = width * height + 2 * ((width + 1) / 2) * ((height + 1) / 2);
      if (d.length < need) d = java.util.Arrays.copyOf(d, need);
      else if (d.length > need) d = java.util.Arrays.copyOf(d, need);
      CodecHost.encodeVideo(id, Host.js(d), width, height, nv12, pts, 0, wantKey(pts));
    } else {
      CodecHost.encodeAudio(id, Host.js(d), rate, channels, pcmFloat, pts);
    }
    lastPts = pts;
  }
  boolean wantKey(long pts) {
    boolean key = lastKeyUs == Long.MIN_VALUE || syncRequested || iFrameInterval == 0
        || iFrameInterval > 0 && pts - lastKeyUs >= (long) (iFrameInterval * 1000000L);
    if (key) { lastKeyUs = pts; syncRequested = false; }
    return key;
  }
  @Override public void queueCanvas(JSObject canvas, long pts) {
    if (id > 0) CodecHost.encodeCanvas(id, canvas, pts, wantKey(pts));
  }
  @Override public void requestSync() { syncRequested = true; }
  @Override public void setBitrate(int b) { bitrate = b; }

  // ------------------------------------------------------------------ outputs
  @Override protected void pull() {
    if (id <= 0) return;
    while (CodecHost.available(id) > 0) {
      JSObject o = CodecHost.take(id);
      if (o == null) break;
      convert(o);
    }
  }

  @Override public boolean awaitOutput(long ms) {
    pull();
    if (!outs.isEmpty()) return true;
    if (id <= 0 || ms == 0) return false;
    CodecHost.waitOutput(id, ms);
    pull();
    return !outs.isEmpty();
  }

  void convert(JSObject o) {
    String t = CodecHost.type(o);
    long pts = (long) CodecHost.ts(o);
    switch (t) {
      case "error": { Out e = new Out(); e.error = CodecHost.message(o); outs.add(e); return; }
      case "eos": emitEos(lastPts); return;
      case "frame": {
        int w = CodecHost.width(o), h = CodecHost.height(o);
        videoFormat(w, h);
        Out f = new Out(); f.frame = o; f.ptsUs = pts; f.width = w; f.height = h; f.data = new byte[0];
        outs.add(f);
        return;
      }
      default:
    }
    byte[] data = CodecHost.bytes(CodecHost.data(o));
    if (!encoder) {
      if (video) videoFormat(CodecHost.width(o), CodecHost.height(o));
      else audioFormat(CodecHost.rate(o), CodecHost.channels(o));
      emit(data, pts, 0);
      return;
    }
    // an encoder's chunk: its configuration first (the parameter sets, the decoder description)
    boolean key = CodecHost.key(o) != 0;
    if (video && (avc() || hevc())) {
      java.io.ByteArrayOutputStream sets = new java.io.ByteArrayOutputStream(), rest = new java.io.ByteArrayOutputStream();
      byte[] sps = null, pps = null, vps = null;
      for (byte[] n : Mux.nals(data)) {
        if (n.length == 0) continue;
        int type = avc() ? n[0] & 0x1f : (n[0] >> 1) & 0x3f;
        boolean param = avc() ? type == 7 || type == 8 : type >= 32 && type <= 34;
        boolean aud = avc() ? type == 9 : type == 35;
        if (param) {
          if (avc()) { if (type == 7) sps = n; else pps = n; } else { if (type == 32) vps = n; else if (type == 33) sps = n; else pps = n; }
          sets.write(Demux.START, 0, 4); sets.write(n, 0, n.length);
          if (!prependHeaders) continue;
        }
        if (aud) continue;
        rest.write(Demux.START, 0, 4); rest.write(n, 0, n.length);
      }
      if (!configSent && sets.size() > 0) {
        MediaFormat f = new MediaFormat(output);
        if (avc()) {
          if (sps != null) f.setByteBuffer("csd-0", java.nio.ByteBuffer.wrap(Demux.concat(Demux.START, sps)));
          if (pps != null) f.setByteBuffer("csd-1", java.nio.ByteBuffer.wrap(Demux.concat(Demux.START, pps)));
        } else f.setByteBuffer("csd-0", java.nio.ByteBuffer.wrap(sets.toByteArray()));
        output = f;
        emitFormat(f);
        emit(sets.toByteArray(), pts, FLAG_CONFIG);
        configSent = true;
      }
      data = rest.toByteArray();
    } else if (!configSent) {
      byte[] desc = CodecHost.bytes(CodecHost.desc(o));
      MediaFormat f = new MediaFormat(output);
      if (mime.equals(MediaFormat.MIMETYPE_AUDIO_OPUS) && (desc == null || !Demux.startsWith(desc, 0, "OpusHead"))) desc = opusHead();
      if (desc != null) {
        f.setByteBuffer("csd-0", java.nio.ByteBuffer.wrap(desc));
        if (mime.equals(MediaFormat.MIMETYPE_AUDIO_OPUS)) {
          f.setByteBuffer("csd-1", java.nio.ByteBuffer.wrap(Demux.le64Bytes(Demux.le16(desc, 10) * 1000000000L / 48000)));
          f.setByteBuffer("csd-2", java.nio.ByteBuffer.wrap(Demux.le64Bytes(80000000L)));
        }
      }
      output = f;
      emitFormat(f);
      if (desc != null) emit(desc, 0, FLAG_CONFIG);
      configSent = true;
    }
    emit(data, pts, key ? FLAG_KEY : 0);
  }

  /** an OpusHead for the encoder's stream (libopus' 6.5 ms look-ahead as the pre-skip) */
  byte[] opusHead() {
    byte[] h = new byte[19];
    System.arraycopy("OpusHead".getBytes(java.nio.charset.StandardCharsets.US_ASCII), 0, h, 0, 8);
    h[8] = 1; h[9] = (byte) channels; h[10] = (byte) 0x38; h[11] = 1;   // 312
    h[12] = (byte) rate; h[13] = (byte) (rate >> 8); h[14] = (byte) (rate >> 16); h[15] = (byte) (rate >> 24);
    return h;
  }

  void videoFormat(int w, int h) {
    if (output != null && output.getInteger(MediaFormat.KEY_WIDTH, -1) == w && output.getInteger(MediaFormat.KEY_HEIGHT, -1) == h) return;
    MediaFormat f = new MediaFormat();
    f.setString(MediaFormat.KEY_MIME, MediaFormat.MIMETYPE_VIDEO_RAW);
    f.setInteger(MediaFormat.KEY_WIDTH, w); f.setInteger(MediaFormat.KEY_HEIGHT, h);
    f.setInteger("crop-left", 0); f.setInteger("crop-top", 0); f.setInteger("crop-right", w - 1); f.setInteger("crop-bottom", h - 1);
    if (surface) f.setInteger(MediaFormat.KEY_COLOR_FORMAT, 0x7F000789);
    else {
      f.setInteger(MediaFormat.KEY_COLOR_FORMAT, colorFormat == 0x7F420888 ? 0x7F420888 : nv12 ? 21 : 19);
      f.setInteger(MediaFormat.KEY_STRIDE, w); f.setInteger(MediaFormat.KEY_SLICE_HEIGHT, h);
      f.setByteBuffer("image-data", java.nio.ByteBuffer.wrap(imageData(w, h, nv12)));
    }
    output = f;
    emitFormat(f);
  }
  void audioFormat(int r, int c) {
    if (output != null && output.getInteger(MediaFormat.KEY_SAMPLE_RATE, -1) == r && output.getInteger(MediaFormat.KEY_CHANNEL_COUNT, -1) == c) return;
    output = pcmFormat(r, c, pcmFloat ? android.media.AudioFormat.ENCODING_PCM_FLOAT : android.media.AudioFormat.ENCODING_PCM_16BIT);
    emitFormat(output);
  }

  /** MediaImage2 for an I420 (or NV12) frame of w x h: type, planes, size, depths, then each plane's layout */
  static byte[] imageData(int w, int h, boolean nv12) {
    java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(104).order(java.nio.ByteOrder.nativeOrder());
    int cw = (w + 1) / 2, ch = (h + 1) / 2;
    b.putInt(1).putInt(3).putInt(w).putInt(h).putInt(8).putInt(8);
    b.putInt(0).putInt(1).putInt(w).putInt(1).putInt(1);
    if (nv12) {
      b.putInt(w * h).putInt(2).putInt(2 * cw).putInt(2).putInt(2);
      b.putInt(w * h + 1).putInt(2).putInt(2 * cw).putInt(2).putInt(2);
    } else {
      b.putInt(w * h).putInt(1).putInt(cw).putInt(2).putInt(2);
      b.putInt(w * h + cw * ch).putInt(1).putInt(cw).putInt(2).putInt(2);
    }
    return b.array();
  }

  @Override public JSObject frameCanvas(Out o) { JSObject c = CodecHost.frameCanvas(o.frame); o.frame = null; return c; }
  @Override public void dropFrame(Out o) { if (o.frame != null) { CodecHost.dropFrame(o.frame); o.frame = null; } }

  @Override public void flush() {
    for (Out o : outs) dropFrame(o);
    outs.clear();
    if (id > 0) CodecHost.reset(id);
    lastKeyUs = Long.MIN_VALUE;
    eosSent = false;
  }
  @Override public void release() {
    for (Out o : outs) dropFrame(o);
    outs.clear();
    if (id > 0) CodecHost.close(id);
    id = 0;
  }
}
