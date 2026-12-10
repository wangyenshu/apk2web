package a2w.media;

import android.media.MediaFormat;
import java.util.ArrayList;

/**
 * WebM output: the EBML header, the segment's info, tracks (VP8, VP9, AV1, Vorbis, Opus), clusters of simple blocks
 * (a new one at each video key frame, at most 32 s apart) and cues for the key frames.
 */
final class WebmMux extends Mux {
  WebmMux() { super(WEBM); }

  @Override public boolean accepts(String m) {
    return m.equals(MediaFormat.MIMETYPE_VIDEO_VP8) || m.equals(MediaFormat.MIMETYPE_VIDEO_VP9) || m.equals(MediaFormat.MIMETYPE_VIDEO_AV1)
        || m.equals(MediaFormat.MIMETYPE_AUDIO_VORBIS) || m.equals(MediaFormat.MIMETYPE_AUDIO_OPUS);
  }

  static byte[] el(int id, byte[] body) {
    Out o = new Out();
    id(o, id);
    size(o, body.length);
    o.bytes(body);
    return o.toByteArray();
  }
  static void id(Out o, int id) {
    if ((id & 0xff000000) != 0) o.u32(id & 0xffffffffL);
    else if ((id & 0xff0000) != 0) o.u24(id);
    else if ((id & 0xff00) != 0) o.u16(id);
    else o.u8(id);
  }
  static void size(Out o, long n) {
    int len = 1;
    while (len < 8 && n >= (1L << (7 * len)) - 1) len++;
    long v = n | (1L << (7 * len));
    for (int i = len - 1; i >= 0; i--) o.u8((int) (v >> (8 * i)));
  }
  static byte[] uint(int id, long v) {
    int n = 1; while (n < 8 && (v >>> (8 * n)) != 0) n++;
    byte[] b = new byte[n];
    for (int i = 0; i < n; i++) b[n - 1 - i] = (byte) (v >> (8 * i));
    return el(id, b);
  }
  static byte[] flt(int id, double v) { Out o = new Out(); o.u64(Double.doubleToLongBits(v)); return el(id, o.toByteArray()); }
  static byte[] str(int id, String s) { return el(id, s.getBytes(java.nio.charset.StandardCharsets.UTF_8)); }
  static byte[] cat(ArrayList<byte[]> parts) { return Demux.concat(parts.toArray(new byte[0][])); }

  @Override public byte[] finish() {
    ArrayList<byte[]> head = new ArrayList<>();
    head.add(uint(0x4286, 1)); head.add(uint(0x42F7, 1)); head.add(uint(0x42F2, 4)); head.add(uint(0x42F3, 8));
    head.add(str(0x4282, "webm")); head.add(uint(0x4287, 4)); head.add(uint(0x4285, 2));
    byte[] ebml = el(0x1A45DFA3, cat(head));

    long durationMs = 0;
    for (T t : tracks) for (Sample s : t.samples) durationMs = Math.max(durationMs, s.timeUs / 1000);
    ArrayList<byte[]> info = new ArrayList<>();
    info.add(uint(0x2AD7B1, 1000000));
    info.add(str(0x4D80, "Android"));
    info.add(str(0x5741, "Android"));
    info.add(flt(0x4489, durationMs));
    byte[] infoEl = el(0x1549A966, cat(info));

    ArrayList<byte[]> entries = new ArrayList<>();
    for (int i = 0; i < tracks.size(); i++) entries.add(trackEntry(tracks.get(i), i + 1));
    byte[] tracksEl = el(0x1654AE6B, cat(entries));

    // all samples in time order, clustered
    ArrayList<long[]> order = new ArrayList<>();   // time, track, index
    for (int i = 0; i < tracks.size(); i++) for (int k = 0; k < tracks.get(i).samples.size(); k++) order.add(new long[] {tracks.get(i).samples.get(k).timeUs, i, k});
    order.sort((a, b) -> a[0] != b[0] ? Long.compare(a[0], b[0]) : Long.compare(a[1], b[1]));
    boolean hasVideo = false; for (T t : tracks) if (t.video()) hasVideo = true;
    ArrayList<byte[]> clusters = new ArrayList<>();
    ArrayList<long[]> cues = new ArrayList<>();   // time ms, track, cluster offset in the segment body
    long clusterStart = -1;
    ArrayList<byte[]> blocks = null;
    long segmentPos = ebmlSizeless(infoEl, tracksEl);
    long clustersBytes = 0;
    for (long[] e : order) {
      T t = tracks.get((int) e[1]);
      Sample s = t.samples.get((int) e[2]);
      long ms = s.timeUs / 1000;
      boolean videoKey = t.video() && s.key();
      boolean start = blocks == null || ms - clusterStart > 30000 || (hasVideo ? videoKey : ms - clusterStart >= 5000);
      if (start) {
        if (blocks != null) { byte[] c = el(0x1F43B675, cat(blocks)); clusters.add(c); clustersBytes += c.length; }
        blocks = new ArrayList<>();
        clusterStart = ms;
        blocks.add(uint(0xE7, ms));
        if (videoKey || !hasVideo) cues.add(new long[] {ms, e[1] + 1, segmentPos + clustersBytes});
      }
      Out b = new Out();
      size(b, e[1] + 1);
      b.u16((int) (ms - clusterStart));
      b.u8(s.key() || !t.video() ? 0x80 : 0);
      b.bytes(s.data);
      blocks.add(el(0xA3, b.toByteArray()));
    }
    if (blocks != null) clusters.add(el(0x1F43B675, cat(blocks)));
    ArrayList<byte[]> points = new ArrayList<>();
    for (long[] c : cues) {
      ArrayList<byte[]> pos = new ArrayList<>();
      pos.add(uint(0xF7, c[1])); pos.add(uint(0xF1, c[2]));
      ArrayList<byte[]> pt = new ArrayList<>();
      pt.add(uint(0xB3, c[0])); pt.add(el(0xB7, cat(pos)));
      points.add(el(0xBB, cat(pt)));
    }
    ArrayList<byte[]> body = new ArrayList<>();
    body.add(infoEl); body.add(tracksEl); body.addAll(clusters);
    if (!points.isEmpty()) body.add(el(0x1C53BB6B, cat(points)));
    return Demux.concat(ebml, el(0x18538067, cat(body)));
  }
  static long ebmlSizeless(byte[] a, byte[] b) { return a.length + b.length; }

  byte[] trackEntry(T t, int number) {
    ArrayList<byte[]> e = new ArrayList<>();
    e.add(uint(0xD7, number));
    e.add(uint(0x73C5, number));
    e.add(uint(0x83, t.video() ? 1 : 2));
    String codec;
    switch (t.mime) {
      case MediaFormat.MIMETYPE_VIDEO_VP8: codec = "V_VP8"; break;
      case MediaFormat.MIMETYPE_VIDEO_VP9: codec = "V_VP9"; break;
      case MediaFormat.MIMETYPE_VIDEO_AV1: codec = "V_AV1"; break;
      case MediaFormat.MIMETYPE_AUDIO_VORBIS: codec = "A_VORBIS"; break;
      default: codec = "A_OPUS";
    }
    e.add(str(0x86, codec));
    if (t.mime.equals(MediaFormat.MIMETYPE_AUDIO_VORBIS)) {
      byte[] id = t.csd(0), setup = t.csd(1);
      if (id != null && setup != null) {
        byte[] comment = vorbisComment();
        Out p = new Out();
        p.u8(2); lace(p, id.length); lace(p, comment.length);
        p.bytes(id); p.bytes(comment); p.bytes(setup);
        e.add(el(0x63A2, p.toByteArray()));
      }
    } else if (t.mime.equals(MediaFormat.MIMETYPE_AUDIO_OPUS)) {
      byte[] head = t.csd(0);
      if (head != null) e.add(el(0x63A2, head));
      byte[] delay = t.csd(1), preroll = t.csd(2);
      e.add(uint(0x56AA, delay != null && delay.length >= 8 ? Demux.le64(delay, 0) : (head != null && head.length >= 12 ? Demux.le16(head, 10) * 1000000000L / 48000 : 6500000L)));
      e.add(uint(0x56BB, preroll != null && preroll.length >= 8 ? Demux.le64(preroll, 0) : 80000000L));
    } else if (t.mime.equals(MediaFormat.MIMETYPE_VIDEO_AV1) && t.csd(0) != null) {
      e.add(el(0x63A2, t.csd(0)));
    }
    if (t.video()) {
      ArrayList<byte[]> v = new ArrayList<>();
      v.add(uint(0xB0, t.integer(MediaFormat.KEY_WIDTH, 0)));
      v.add(uint(0xBA, t.integer(MediaFormat.KEY_HEIGHT, 0)));
      if (orientation != 0) {
        ArrayList<byte[]> proj = new ArrayList<>();
        proj.add(flt(0x7675, -orientation));
        v.add(el(0x7670, cat(proj)));
      }
      e.add(el(0xE0, cat(v)));
    } else {
      ArrayList<byte[]> a = new ArrayList<>();
      a.add(flt(0xB5, t.integer(MediaFormat.KEY_SAMPLE_RATE, 48000)));
      a.add(uint(0x9F, t.integer(MediaFormat.KEY_CHANNEL_COUNT, 2)));
      e.add(el(0xE1, cat(a)));
    }
    return el(0xAE, cat(e));
  }
  static void lace(Out o, int n) { while (n >= 255) { o.u8(255); n -= 255; } o.u8(n); }
  static byte[] vorbisComment() {
    Out o = new Out();
    o.u8(3); o.ascii("vorbis");
    String vendor = "Android";
    o.le32(vendor.length()); o.ascii(vendor); o.le32(0); o.u8(1);
    return o.toByteArray();
  }
}
