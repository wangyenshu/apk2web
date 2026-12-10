package a2w.media;

import android.media.MediaFormat;
import java.util.ArrayList;
import java.util.Arrays;

/**
 * MPEG-4, 3GPP and HEIF (image sequence) output: the samples in one mdat, then the movie box with a sample table per
 * track; Annex B video written as 4-byte length-prefixed NAL units with the parameter sets in avcC/hvcC; B-frame
 * reordering as composition offsets with an edit list, as MPEG4Writer does.
 */
final class Mp4Mux extends Mux {
  Mp4Mux(int format) { super(format); }

  @Override public boolean accepts(String m) {
    if (format == HEIF) return m.equals("image/vnd.android.heic") || m.equals(MediaFormat.MIMETYPE_VIDEO_HEVC);
    switch (m) {
      case MediaFormat.MIMETYPE_VIDEO_AVC: case MediaFormat.MIMETYPE_VIDEO_HEVC: case MediaFormat.MIMETYPE_VIDEO_MPEG4:
      case MediaFormat.MIMETYPE_VIDEO_H263: case MediaFormat.MIMETYPE_AUDIO_AAC: case MediaFormat.MIMETYPE_AUDIO_AMR_NB:
      case MediaFormat.MIMETYPE_AUDIO_AMR_WB:
        return true;
      case MediaFormat.MIMETYPE_VIDEO_AV1: case MediaFormat.MIMETYPE_VIDEO_DOLBY_VISION: case "application/octet-stream":
      case MediaFormat.MIMETYPE_AUDIO_OPUS: case MediaFormat.MIMETYPE_VIDEO_VP9:
        return format == MPEG_4;
      default: return m.startsWith("application/") && format == MPEG_4;
    }
  }

  static final class W {
    T t; int id; long timescale; byte[][] data; long[] dts; int[] ctts; boolean reorder; long editTicks;
    boolean h264, h265;
    ArrayList<byte[]> sps = new ArrayList<>(), pps = new ArrayList<>(), vps = new ArrayList<>();
    long[] offsets; long durationTicks;
  }

  @Override public byte[] finish() {
    ArrayList<W> ws = new ArrayList<>();
    int id = 1;
    for (T t : tracks) {
      if (t.samples.isEmpty()) continue;
      W w = new W(); w.t = t; w.id = id++;
      w.h264 = t.mime.equals(MediaFormat.MIMETYPE_VIDEO_AVC);
      w.h265 = t.mime.equals(MediaFormat.MIMETYPE_VIDEO_HEVC) || t.mime.equals("image/vnd.android.heic");
      w.timescale = t.video() ? 90000 : Math.max(1, t.integer(MediaFormat.KEY_SAMPLE_RATE, 44100));
      if (t.mime.equals(MediaFormat.MIMETYPE_AUDIO_AMR_NB)) w.timescale = 8000;
      if (t.mime.equals(MediaFormat.MIMETYPE_AUDIO_AMR_WB)) w.timescale = 16000;
      prepare(w);
      ws.add(w);
    }
    Out f = new Out();
    // ftyp
    String major = format == THREE_GPP ? "3gp4" : format == HEIF ? "msf1" : "mp42";
    String[] compat = format == THREE_GPP ? new String[] {"isom", "3gp4"} : format == HEIF ? new String[] {"msf1", "heic", "hevc", "mif1", "iso8"} : new String[] {"isom", "mp42"};
    f.u32(16 + 4 * compat.length); f.ascii("ftyp"); f.ascii(major); f.u32(0);
    for (String c : compat) f.ascii(c);
    // mdat: each track's samples in turn
    long total = 8; for (W w : ws) for (byte[] b : w.data) total += b.length;
    boolean large = total > 0xffffffffL;
    long pos = f.pos();
    if (large) { f.u32(1); f.ascii("mdat"); f.u64(total + 8); pos += 16; }
    else { f.u32(total); f.ascii("mdat"); pos += 8; }
    for (W w : ws) {
      w.offsets = new long[w.data.length];
      for (int i = 0; i < w.data.length; i++) { w.offsets[i] = pos; f.bytes(w.data[i]); pos += w.data[i].length; }
    }
    f.bytes(moov(ws));
    return f.toByteArray();
  }

  /** the samples as they are stored, their decode times and composition offsets */
  void prepare(W w) {
    T t = w.t;
    int n = t.samples.size();
    w.data = new byte[n][];
    long[] pts = new long[n];
    for (int i = 0; i < n; i++) {
      Sample s = t.samples.get(i);
      pts[i] = s.timeUs * w.timescale / 1000000L;
      w.data[i] = w.h264 || w.h265 ? lengthPrefixed(w, s.data) : s.data;
    }
    if (w.h264 || w.h265) {
      byte[] c0 = t.csd(0), c1 = t.csd(1);
      if (c0 != null) for (byte[] nal : nals(c0)) classify(w, nal);
      if (c1 != null) for (byte[] nal : nals(c1)) classify(w, nal);
    }
    long[] sorted = pts.clone();
    Arrays.sort(sorted);
    long delay = 0;
    for (int i = 0; i < n; i++) delay = Math.max(delay, sorted[i] - pts[i]);
    w.dts = new long[n]; w.ctts = new int[n];
    long base = sorted[0];
    for (int i = 0; i < n; i++) {
      w.dts[i] = sorted[i] - base;
      w.ctts[i] = (int) (pts[i] - base - w.dts[i] + delay);
      if (w.ctts[i] != 0) w.reorder = true;
    }
    w.editTicks = delay;
    long last = n > 1 ? w.dts[n - 1] - w.dts[n - 2] : w.timescale / 30;
    if (t.endUs >= 0) {   // the end-of-stream sample's time ends the last sample
      long end = t.endUs * w.timescale / 1000000L - base;
      long lastPts = pts[n - 1] - base;
      if (end > lastPts) last = end - lastPts;
    }
    if (t.mime.equals(MediaFormat.MIMETYPE_AUDIO_AAC) && n == 1) last = 1024;
    w.durationTicks = w.dts[n - 1] + Math.max(0, last);
  }

  /** Annex B to 4-byte lengths; parameter sets taken out to the configuration record */
  byte[] lengthPrefixed(W w, byte[] b) {
    if (!annexB(b)) return b;
    Out o = new Out();
    for (byte[] nal : nals(b)) {
      if (nal.length == 0) continue;
      if (classify(w, nal)) continue;
      o.u32(nal.length); o.bytes(nal);
    }
    return o.toByteArray();
  }
  /** a parameter set kept for the configuration record (true), or a NAL unit to store */
  boolean classify(W w, byte[] nal) {
    if (nal.length == 0) return false;
    if (w.h264) {
      int type = nal[0] & 0x1f;
      if (type == 7) { addOnce(w.sps, nal); return true; }
      if (type == 8) { addOnce(w.pps, nal); return true; }
      return type == 9;   // access unit delimiters are left out
    }
    int type = (nal[0] >> 1) & 0x3f;
    if (type == 32) { addOnce(w.vps, nal); return true; }
    if (type == 33) { addOnce(w.sps, nal); return true; }
    if (type == 34) { addOnce(w.pps, nal); return true; }
    return type == 35;
  }
  static void addOnce(ArrayList<byte[]> l, byte[] b) { for (byte[] x : l) if (Arrays.equals(x, b)) return; l.add(b); }

  // ------------------------------------------------------------------ boxes
  interface Body { void write(Out o); }
  static byte[] box(String type, Body body) {
    Out o = new Out();
    o.u32(0); o.ascii(type);
    body.write(o);
    byte[] r = o.toByteArray();
    int n = r.length;
    r[0] = (byte) (n >> 24); r[1] = (byte) (n >> 16); r[2] = (byte) (n >> 8); r[3] = (byte) n;
    return r;
  }
  static byte[] full(String type, int version, int flags, Body body) { return box(type, o -> { o.u8(version); o.u24(flags); body.write(o); }); }

  byte[] moov(ArrayList<W> ws) {
    long now = System.currentTimeMillis() / 1000 + 2082844800L;
    long movieDur = 0;
    for (W w : ws) movieDur = Math.max(movieDur, (w.durationTicks + 0) * 1000 / w.timescale);
    final long md = movieDur;
    return box("moov", o -> {
      o.bytes(full("mvhd", 0, 0, b -> {
        b.u32(now); b.u32(now); b.u32(1000); b.u32(md);
        b.u32(0x00010000); b.u16(0x0100); b.zeros(10);
        matrix(b, 0);
        b.zeros(24); b.u32(ws.size() + 1);
      }));
      for (W w : ws) o.bytes(trak(w, now, md));
      if (hasLocation) o.bytes(box("udta", u -> u.bytes(box("©xyz", x -> {
        String s = String.format(java.util.Locale.US, "%+08.4f%+09.4f/", latitude, longitude);
        x.u16(s.length()); x.u16(0x15c7); x.ascii(s);
      }))));
    });
  }

  static void matrix(Out b, int rotation) {
    int one = 0x10000, a = one, bb = 0, c = 0, d = one;
    if (rotation == 90) { a = 0; bb = one; c = -one; d = 0; }
    else if (rotation == 180) { a = -one; d = -one; }
    else if (rotation == 270) { a = 0; bb = -one; c = one; d = 0; }
    b.u32(a & 0xffffffffL); b.u32(bb & 0xffffffffL); b.u32(0); b.u32(c & 0xffffffffL); b.u32(d & 0xffffffffL); b.u32(0); b.u32(0); b.u32(0); b.u32(0x40000000);
  }

  byte[] trak(W w, long now, long movieDur) {
    T t = w.t;
    boolean video = t.video();
    int width = t.integer(MediaFormat.KEY_WIDTH, 0), height = t.integer(MediaFormat.KEY_HEIGHT, 0);
    return box("trak", o -> {
      o.bytes(full("tkhd", 0, 7, b -> {
        b.u32(now); b.u32(now); b.u32(w.id); b.u32(0); b.u32(w.durationTicks * 1000 / w.timescale);
        b.zeros(8); b.u16(0); b.u16(0); b.u16(video ? 0 : 0x0100); b.u16(0);
        matrix(b, video ? orientation : 0);
        b.u32((long) width << 16); b.u32((long) height << 16);
      }));
      if (w.reorder && w.editTicks > 0) {
        o.bytes(box("edts", e -> e.bytes(full("elst", 0, 0, l -> {
          l.u32(1); l.u32(movieDur); l.u32(w.editTicks); l.u16(1); l.u16(0);
        }))));
      }
      o.bytes(box("mdia", m -> {
        m.bytes(full("mdhd", 0, 0, b -> { b.u32(now); b.u32(now); b.u32(w.timescale); b.u32(w.durationTicks); b.u16(0x55c4); b.u16(0); }));
        String handler = format == HEIF ? "pict" : video ? "vide" : t.mime.startsWith("audio/") ? "soun" : "meta";
        m.bytes(full("hdlr", 0, 0, b -> {
          b.u32(0); b.ascii(handler); b.zeros(12);
          b.ascii(video ? "VideoHandle" : handler.equals("soun") ? "SoundHandle" : "MetaHandle"); b.u8(0);
        }));
        m.bytes(box("minf", n -> {
          if (video) n.bytes(full("vmhd", 0, 1, b -> b.zeros(8)));
          else if (handler.equals("soun")) n.bytes(full("smhd", 0, 0, b -> b.zeros(4)));
          else n.bytes(full("nmhd", 0, 0, b -> {}));
          n.bytes(box("dinf", di -> di.bytes(full("dref", 0, 0, b -> { b.u32(1); b.bytes(full("url ", 0, 1, x -> {})); }))));
          n.bytes(stbl(w));
        }));
      }));
    });
  }

  byte[] stbl(W w) {
    T t = w.t;
    int n = w.data.length;
    return box("stbl", o -> {
      o.bytes(full("stsd", 0, 0, b -> { b.u32(1); b.bytes(entry(w)); }));
      // stts: decode time deltas, run-length coded
      ArrayList<long[]> runs = new ArrayList<>();
      for (int i = 0; i < n; i++) {
        long delta = i + 1 < n ? w.dts[i + 1] - w.dts[i] : (n > 1 ? w.dts[n - 1] - w.dts[n - 2] : w.durationTicks);
        if (!runs.isEmpty() && runs.get(runs.size() - 1)[1] == delta) runs.get(runs.size() - 1)[0]++;
        else runs.add(new long[] {1, delta});
      }
      o.bytes(full("stts", 0, 0, b -> { b.u32(runs.size()); for (long[] r : runs) { b.u32(r[0]); b.u32(r[1]); } }));
      if (w.reorder) {
        ArrayList<int[]> cr = new ArrayList<>();
        for (int i = 0; i < n; i++) {
          if (!cr.isEmpty() && cr.get(cr.size() - 1)[1] == w.ctts[i]) cr.get(cr.size() - 1)[0]++;
          else cr.add(new int[] {1, w.ctts[i]});
        }
        o.bytes(full("ctts", 0, 0, b -> { b.u32(cr.size()); for (int[] r : cr) { b.u32(r[0]); b.u32(r[1] & 0xffffffffL); } }));
      }
      boolean allSync = true;
      for (Sample s : t.samples) if (!s.key()) allSync = false;
      if (t.video() && !allSync) {
        int k = 0; for (Sample s : t.samples) if (s.key()) k++;
        final int keys = k;
        o.bytes(full("stss", 0, 0, b -> { b.u32(keys); for (int i = 0; i < n; i++) if (t.samples.get(i).key()) b.u32(i + 1); }));
      }
      o.bytes(full("stsc", 0, 0, b -> { b.u32(1); b.u32(1); b.u32(1); b.u32(1); }));
      o.bytes(full("stsz", 0, 0, b -> { b.u32(0); b.u32(n); for (byte[] x : w.data) b.u32(x.length); }));
      boolean large = w.offsets[n - 1] > 0xffffffffL;
      o.bytes(full(large ? "co64" : "stco", 0, 0, b -> { b.u32(n); for (long off : w.offsets) { if (large) b.u64(off); else b.u32(off); } }));
    });
  }

  byte[] entry(W w) {
    T t = w.t;
    String m = t.mime;
    if (t.video()) {
      String type = w.h264 ? "avc1" : w.h265 ? "hvc1" : m.equals(MediaFormat.MIMETYPE_VIDEO_AV1) ? "av01" : m.equals(MediaFormat.MIMETYPE_VIDEO_VP9) ? "vp09"
          : m.equals(MediaFormat.MIMETYPE_VIDEO_H263) ? "s263" : "mp4v";
      int width = t.integer(MediaFormat.KEY_WIDTH, 0), height = t.integer(MediaFormat.KEY_HEIGHT, 0);
      return box(type, o -> {
        o.zeros(6); o.u16(1); o.zeros(16); o.u16(width); o.u16(height);
        o.u32(0x00480000); o.u32(0x00480000); o.u32(0); o.u16(1);
        o.zeros(32); o.u16(0x18); o.u16(0xffff);
        if (w.h264) o.bytes(box("avcC", c -> avcC(w, c)));
        else if (w.h265) o.bytes(box("hvcC", c -> hvcC(w, c)));
        else if (type.equals("av01")) o.bytes(box("av1C", c -> av1C(t, c)));
        else if (type.equals("vp09")) o.bytes(full("vpcC", 1, 0, c -> {
          c.u8(t.integer(MediaFormat.KEY_PROFILE, 1) >> 1 > 0 ? Integer.numberOfTrailingZeros(t.integer(MediaFormat.KEY_PROFILE, 1)) : 0);
          c.u8(10); c.u8(8 << 4 | 1 << 1); c.u8(1); c.u8(1); c.u8(1); c.u16(0);
        }));
        else if (type.equals("s263")) o.bytes(box("d263", c -> { c.ascii("    "); c.u8(0); c.u8(10); c.u8(0); }));
        else o.bytes(esds(t, 0x20, 4, t.csd(0)));
      });
    }
    if (m.equals(MediaFormat.MIMETYPE_AUDIO_AMR_NB) || m.equals(MediaFormat.MIMETYPE_AUDIO_AMR_WB)) {
      boolean wb = m.equals(MediaFormat.MIMETYPE_AUDIO_AMR_WB);
      return box(wb ? "sawb" : "samr", o -> {
        audioEntry(o, 1, wb ? 16000 : 8000);
        o.bytes(box("damr", c -> { c.ascii("    "); c.u8(0); c.u16(0x83ff); c.u8(0); c.u8(1); }));
      });
    }
    int channels = t.integer(MediaFormat.KEY_CHANNEL_COUNT, 2), rate = t.integer(MediaFormat.KEY_SAMPLE_RATE, 44100);
    if (m.equals(MediaFormat.MIMETYPE_AUDIO_OPUS)) {
      byte[] head = t.csd(0);
      return box("Opus", o -> {
        audioEntry(o, channels, 48000);
        o.bytes(box("dOps", c -> {
          c.u8(0); c.u8(channels);
          c.u16(head != null && head.length >= 12 ? Demux.le16(head, 10) : 312);
          c.u32(head != null && head.length >= 16 ? Demux.le32(head, 12) & 0xffffffffL : rate);
          c.u16(head != null && head.length >= 18 ? Demux.le16(head, 16) : 0);
          c.u8(head != null && head.length >= 19 ? head[18] : 0);
          if (head != null && head.length > 19 && head[18] != 0) c.write(head, 19, head.length - 19);
        }));
      });
    }
    byte[] dsi = t.csd(0);
    if (dsi == null) dsi = Demux.aacConfigBytes(2, rate, channels);
    byte[] cfg = dsi;
    return box("mp4a", o -> { audioEntry(o, channels, rate); o.bytes(esds(t, 0x40, 5, cfg)); });
  }

  static void audioEntry(Out o, int channels, int rate) {
    o.zeros(6); o.u16(1); o.zeros(8); o.u16(channels); o.u16(16); o.u16(0); o.u16(0); o.u32(((long) rate << 16) & 0xffffffffL);
  }

  byte[] esds(T t, int objectType, int streamType, byte[] dsi) {
    int bitrate = t.integer(MediaFormat.KEY_BIT_RATE, 0);
    int max = 0; for (Sample s : t.samples) max = Math.max(max, s.data.length);
    final int maxSize = max;
    return full("esds", 0, 0, o -> {
      int dsiLen = dsi == null ? 0 : dsi.length;
      int dcd = 13 + (dsiLen > 0 ? 1 + lenSize(dsiLen) + dsiLen : 0);
      int es = 3 + 1 + lenSize(dcd) + dcd + 3;
      o.u8(3); descLen(o, es); o.u16(0); o.u8(0);
      o.u8(4); descLen(o, dcd); o.u8(objectType); o.u8(streamType << 2 | 1); o.u24(maxSize); o.u32(bitrate); o.u32(bitrate);
      if (dsiLen > 0) { o.u8(5); descLen(o, dsiLen); o.bytes(dsi); }
      o.u8(6); o.u8(1); o.u8(2);
    });
  }

  static int lenSize(int n) { return n < 0x80 ? 1 : n < 0x4000 ? 2 : n < 0x200000 ? 3 : 4; }
  static void descLen(Out o, int n) {
    for (int i = lenSize(n) - 1; i > 0; i--) o.u8(0x80 | (n >> (7 * i)) & 0x7f);
    o.u8(n & 0x7f);
  }

  void avcC(W w, Out c) {
    byte[] sps = w.sps.isEmpty() ? new byte[] {0x67, 0x42, (byte) 0xc0, 0x1e} : w.sps.get(0);
    c.u8(1); c.u8(sps.length > 1 ? sps[1] : 0x42); c.u8(sps.length > 2 ? sps[2] : 0); c.u8(sps.length > 3 ? sps[3] : 0x1e);
    c.u8(0xff); c.u8(0xe0 | w.sps.size());
    for (byte[] s : w.sps) { c.u16(s.length); c.bytes(s); }
    c.u8(w.pps.size());
    for (byte[] p : w.pps) { c.u16(p.length); c.bytes(p); }
  }

  void hvcC(W w, Out c) {
    byte[] ptl = new byte[12];
    if (!w.sps.isEmpty()) {
      byte[] r = rbsp(w.sps.get(0), 2);
      if (r.length >= 13) System.arraycopy(r, 1, ptl, 0, 12);
    }
    c.u8(1);
    c.bytes(ptl);   // profile space, tier, profile idc; compatibility flags; constraint flags; level idc
    c.u16(0xf000); c.u8(0xfc); c.u8(0xfd); c.u8(0xf8); c.u8(0xf8); c.u16(0); c.u8(0x0f);
    int arrays = (w.vps.isEmpty() ? 0 : 1) + (w.sps.isEmpty() ? 0 : 1) + (w.pps.isEmpty() ? 0 : 1);
    c.u8(arrays);
    nalArray(c, 32, w.vps); nalArray(c, 33, w.sps); nalArray(c, 34, w.pps);
  }
  static void nalArray(Out c, int type, ArrayList<byte[]> l) {
    if (l.isEmpty()) return;
    c.u8(0x80 | type); c.u16(l.size());
    for (byte[] b : l) { c.u16(b.length); c.bytes(b); }
  }

  void av1C(T t, Out c) {
    byte[] csd = t.csd(0);
    if (csd != null && csd.length >= 4 && (csd[0] & 0xff) == 0x81) { c.bytes(csd); return; }
    // the sequence header OBU as the configuration OBUs, its profile from the header's first bits
    int profile = 0;
    if (csd != null && csd.length > 2) {
      int hdr = (csd[0] & 0x04) != 0 ? 1 : 0;   // extension flag
      int p = 1 + hdr;
      if ((csd[0] & 0x02) != 0) { while (p < csd.length && (csd[p] & 0x80) != 0) p++; p++; }
      if (p < csd.length) profile = (csd[p] & 0xff) >> 5;
    }
    c.u8(0x81); c.u8(profile << 5 | 8); c.u8(0x0c); c.u8(0);
    if (csd != null) c.bytes(csd);
  }
}
