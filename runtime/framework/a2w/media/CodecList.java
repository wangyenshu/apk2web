package a2w.media;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/**
 * The codecs MediaCodecList lists: the platform's software codecs (media_codecs_sw.xml's names, aliases and limits),
 * kept where something here can run them: PCM, G.711 and FLAC in Java, the others through the browser's WebCodecs
 * when it decodes or encodes them (asked once, as the list is first read).
 */
public final class CodecList {
  private CodecList() {}

  public static final int FLAG_IS_ENCODER = 1, FLAG_IS_SOFTWARE_ONLY = 4;
  /** CodecCapabilities' YUV420Flexible, YUV420Planar, YUV420PackedPlanar, YUV420SemiPlanar, YUV420PackedSemiPlanar, Surface */
  static final int[] VIDEO_COLORS = {0x7F420888, 19, 21, 20, 39, 0x7F000789};

  public static final class Entry {
    public final String name, canonical, mime, engine;
    public final boolean encoder;
    public final String[] types;
    public final int attributes;
    public final HashMap<String, Object> details = new HashMap<>();
    public int[][] profileLevels = new int[0][];
    public int[] colorFormats = new int[0];
    /** WebCodecs' codec string to ask about, or null for a codec here in Java */
    public final String probe;
    Entry(String name, String canonical, String mime, boolean encoder, String engine, String probe) {
      this.name = name; this.canonical = canonical; this.mime = mime; this.encoder = encoder; this.engine = engine; this.probe = probe;
      types = new String[] {mime};
      attributes = (encoder ? FLAG_IS_ENCODER : 0) | FLAG_IS_SOFTWARE_ONLY;
    }
    Entry limit(String key, String value) { details.put(key, value); return this; }
    Entry feature(String key) { details.put("feature-" + key, 0); return this; }
    Entry levels(int... pl) {
      profileLevels = new int[pl.length / 2][];
      for (int i = 0; i < profileLevels.length; i++) profileLevels[i] = new int[] {pl[2 * i], pl[2 * i + 1]};
      return this;
    }
    Entry alias(String alias) {
      Entry a = new Entry(alias, canonical, mime, encoder, engine, probe);
      a.details.putAll(details); a.profileLevels = profileLevels; a.colorFormats = colorFormats;
      aliases.add(a);
      return this;
    }
    final ArrayList<Entry> aliases = new ArrayList<>();
    boolean video() { return mime.startsWith("video/"); }
  }

  private static ArrayList<Entry> sAll;

  static Entry audio(String name, String mime, boolean enc, String engine, String probe, String rates, int channels, String bitrate) {
    Entry e = new Entry(name, name, mime, enc, engine, probe);
    e.limit("max-channel-count", String.valueOf(channels)).limit("sample-rate-ranges", rates).limit("bitrate-range", bitrate);
    return e;
  }
  static Entry video(String name, String mime, boolean enc, String probe, String size, String align, String block, String blocks, String bps, String bitrate) {
    Entry e = new Entry(name, name, mime, enc, enc ? "video-encoder" : "video-decoder", probe);
    e.limit("size-range", size).limit("alignment", align).limit("bitrate-range", bitrate);
    if (block != null) e.limit("block-size", block);
    if (blocks != null) e.limit("block-count-range", blocks);
    if (bps != null) e.limit("blocks-per-second-range", bps);
    e.colorFormats = VIDEO_COLORS.clone();
    return e;
  }

  /** the codecs, in media_codecs_sw.xml's order (decoders, then encoders) */
  static ArrayList<Entry> candidates() {
    ArrayList<Entry> l = new ArrayList<>();
    l.add(audio("c2.android.mp3.decoder", "audio/mpeg", false, "audio-decoder", "mp3", "8000,11025,12000,16000,22050,24000,32000,44100,48000", 2, "8000-320000").alias("OMX.google.mp3.decoder"));
    l.add(audio("c2.android.aac.decoder", "audio/mp4a-latm", false, "audio-decoder", "mp4a.40.2", "7350,8000,11025,12000,16000,22050,24000,32000,44100,48000", 8, "8000-960000")
        .levels(2, 0, 5, 0, 29, 0, 23, 0, 39, 0, 42, 0).alias("OMX.google.aac.decoder"));
    l.add(audio("c2.android.g711.alaw.decoder", "audio/g711-alaw", false, "g711", null, "8000-48000", 6, "64000").alias("OMX.google.g711.alaw.decoder"));
    l.add(audio("c2.android.g711.mlaw.decoder", "audio/g711-mlaw", false, "g711", null, "8000-48000", 6, "64000").alias("OMX.google.g711.mlaw.decoder"));
    l.add(audio("c2.android.vorbis.decoder", "audio/vorbis", false, "audio-decoder", "vorbis", "8000-96000", 8, "32000-500000").alias("OMX.google.vorbis.decoder"));
    l.add(audio("c2.android.opus.decoder", "audio/opus", false, "audio-decoder", "opus", "8000,12000,16000,24000,48000", 8, "6000-510000").alias("OMX.google.opus.decoder"));
    l.add(audio("c2.android.raw.decoder", "audio/raw", false, "raw", null, "8000-192000", 12, "1-10000000").alias("OMX.google.raw.decoder"));
    l.add(audio("c2.android.flac.decoder", "audio/flac", false, "flac", null, "1-655350", 8, "1-21000000").alias("OMX.google.flac.decoder"));
    l.add(video("c2.android.avc.decoder", "video/avc", false, "avc1.42E01E", "2x2-4080x4080", "2x2", "16x16", "1-32768", "1-1966080", "1-48000000")
        .feature("adaptive-playback").feature("dynamic-color-aspects")
        .levels(0x10000, 0x10000, 1, 0x10000, 2, 0x10000, 0x80000, 0x10000, 8, 0x10000).alias("OMX.google.h264.decoder"));
    l.add(video("c2.android.hevc.decoder", "video/hevc", false, "hev1.1.6.L93.B0", "2x2-4096x4096", "2x2", "8x8", "1-196608", "1-2000000", "1-10000000")
        .feature("adaptive-playback").feature("dynamic-color-aspects").levels(1, 0x10000, 4, 0x10000).alias("OMX.google.hevc.decoder"));
    l.add(video("c2.android.vp8.decoder", "video/x-vnd.on2.vp8", false, "vp8", "2x2-2048x2048", "1x1", "16x16", "1-16384", "1-1000000", "1-40000000")
        .feature("adaptive-playback").feature("dynamic-color-aspects").levels(1, 1).alias("OMX.google.vp8.decoder"));
    l.add(video("c2.android.vp9.decoder", "video/x-vnd.on2.vp9", false, "vp09.00.10.08", "2x2-2048x2048", "1x1", "16x16", "1-16384", "1-500000", "1-40000000")
        .feature("adaptive-playback").feature("dynamic-color-aspects").levels(1, 0x100, 4, 0x100).alias("OMX.google.vp9.decoder"));
    l.add(video("c2.android.av1.decoder", "video/av01", false, "av01.0.04M.08", "2x2-2048x2048", "1x1", "16x16", "1-8192", "1-245760", "1-40000000")
        .feature("adaptive-playback").feature("dynamic-color-aspects").feature("low-latency").levels(1, 0x1000, 2, 0x1000));
    // encoders
    Entry aac = audio("c2.android.aac.encoder", "audio/mp4a-latm", true, "audio-encoder", "mp4a.40.2", "8000,11025,12000,16000,22050,24000,32000,44100,48000", 6, "8000-960000");
    l.add(aac.levels(2, 0, 5, 0, 29, 0, 23, 0, 39, 0).alias("OMX.google.aac.encoder"));
    l.add(audio("c2.android.flac.encoder", "audio/flac", true, "flac-encoder", null, "1-655350", 2, "1-21000000")
        .limit("complexity-range", "0-8").limit("complexity-default", "5").limit("feature-bitrate-modes", "CQ").alias("OMX.google.flac.encoder"));
    l.add(audio("c2.android.opus.encoder", "audio/opus", true, "audio-encoder", "opus", "8000,12000,16000,24000,48000", 2, "500-512000")
        .limit("complexity-range", "0-10").limit("complexity-default", "5").limit("feature-bitrate-modes", "CBR,VBR"));
    l.add(video("c2.android.avc.encoder", "video/avc", true, "avc1.42001f", "16x16-2048x2048", "2x2", "16x16", "1-8192", "1-245760", "1-12000000")
        .feature("intra-refresh").feature("qp-bounds").limit("feature-bitrate-modes", "VBR,CBR")
        .levels(1, 0x1000, 0x10000, 0x1000, 2, 0x1000).alias("OMX.google.h264.encoder"));
    l.add(video("c2.android.vp8.encoder", "video/x-vnd.on2.vp8", true, "vp8", "2x2-2048x2048", "1x1", "16x16", "1-16384", null, "1-40000000")
        .limit("feature-bitrate-modes", "VBR,CBR").feature("qp-bounds").levels(1, 1).alias("OMX.google.vp8.encoder"));
    l.add(video("c2.android.hevc.encoder", "video/hevc", true, "hvc1.1.6.L93.B0", "2x2-512x512", "2x2", "8x8", "1-4096", "1-259200", "1-10000000")
        .limit("frame-rate-range", "1-300").limit("complexity-range", "0-10").limit("complexity-default", "0").limit("quality-range", "0-100").limit("quality-default", "80")
        .limit("feature-bitrate-modes", "VBR,CBR,CQ").feature("qp-bounds").levels(1, 0x400));
    l.add(video("c2.android.vp9.encoder", "video/x-vnd.on2.vp9", true, "vp09.00.10.08", "2x2-2048x2048", "1x1", "16x16", "1-3600", null, "1-40000000")
        .limit("feature-bitrate-modes", "VBR,CBR").feature("qp-bounds").levels(1, 0x80).alias("OMX.google.vp9.encoder"));
    l.add(video("c2.android.av1.encoder", "video/av01", true, "av01.0.04M.08", "2x2-1920x1920", "1x1", "16x16", "1-8100", null, "1-20000000")
        .limit("quality-range", "0-100").limit("quality-default", "80").limit("complexity-range", "0-5").limit("complexity-default", "0")
        .limit("feature-bitrate-modes", "VBR,CBR,CQ").feature("qp-bounds").levels(1, 0x100));
    return l;
  }

  /** the codecs this page can run, aliases after their codecs */
  static synchronized ArrayList<Entry> all() {
    if (sAll != null) return sAll;
    ArrayList<Entry> cands = candidates();
    StringBuilder q = new StringBuilder();
    for (Entry e : cands) if (e.probe != null) q.append(e.encoder ? 'E' : 'D').append(e.video() ? 'V' : 'A').append(e.probe).append(';');
    String supported = q.length() == 0 ? "" : CodecHost.probe(q.toString());
    ArrayList<Entry> r = new ArrayList<>();
    for (Entry e : cands) {
      if (e.probe != null && !supported.contains((e.encoder ? "E" : "D") + (e.video() ? "V" : "A") + e.probe + ";")) continue;
      r.add(e);
      r.addAll(e.aliases);
    }
    sAll = r;
    return r;
  }

  public static int count() { return all().size(); }
  public static Entry get(int i) {
    ArrayList<Entry> a = all();
    if (i < 0 || i >= a.size()) throw new IllegalArgumentException();
    return a.get(i);
  }
  public static int find(String name) {
    ArrayList<Entry> a = all();
    for (int i = 0; i < a.size(); i++) if (a.get(i).name.equals(name)) return i;
    throw new IllegalArgumentException("Unknown codec: " + name);
  }
  public static Entry byName(String name) {
    for (Entry e : all()) if (e.name.equals(name)) return e;
    return null;
  }
  /** the first codec for the type (as MediaCodec.createDecoderByType finds one) */
  public static Entry forType(String mime, boolean encoder) {
    for (Entry e : all()) if (e.encoder == encoder && e.mime.equalsIgnoreCase(mime) && e.name.equals(e.canonical)) return e;
    return null;
  }
  public static Map<String, Object> globalSettings() {
    HashMap<String, Object> m = new HashMap<>();
    m.put("max-concurrent-instances", "32");
    m.put("supports-multiple-secure-codecs", "false");
    m.put("supports-secure-with-non-secure-codec", "true");
    return m;
  }
}
