package a2w.media;

import android.media.MediaFormat;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A media file's tracks and their samples, read from the whole file at once (the extractors of
 * frameworks/av/media/module/extractors, written again from the formats' specifications): each track's format as the
 * platform's extractor describes it (its keys and codec-specific data) and its samples in file order, with their
 * times, flags and bytes as the extractor hands them on (length-prefixed NAL units as Annex B, ADTS frames without
 * their headers, PCM as 16-bit samples).
 */
public abstract class Demux {
  public static final int SYNC = 1, ENCRYPTED = 2, PARTIAL = 4;

  public final byte[] d;
  public final ArrayList<Track> tracks = new ArrayList<>();
  /** the container's type (MediaExtractor's file format, the retriever's mimetype) */
  public String containerMime;
  /** MediaMetadataRetriever's keys */
  public final HashMap<Integer, String> meta = new HashMap<>();
  public byte[] picture;
  /** protection system id (as text, lower case) -> pssh data */
  public final LinkedHashMap<String, byte[]> pssh = new LinkedHashMap<>();

  protected Demux(byte[] d) { this.d = d; }

  /** One track: its format and sample table. Samples are slices of the file unless the demuxer made them. */
  public static class Track {
    public final MediaFormat format = new MediaFormat();
    public String mime;
    public long durationUs = -1;
    int n;
    long[] off = new long[64];
    int[] size = new int[64];
    long[] time = new long[64];
    int[] flags = new int[64];
    byte[][] own;
    /** length-prefixed NAL units (the prefix's size): handed on with start codes */
    public int nalLength;
    /** Vorbis: each sample is followed by its page's sample count (NuMediaExtractor's convention) */
    public boolean vorbis;
    public int[] validSamples;
    /** CENC: per-sample crypto info (key id, iv, clear/encrypted sizes, mode) */
    public CryptoSample[] crypto;
    public int index;

    public Track(String mime) { this.mime = mime; format.setString(MediaFormat.KEY_MIME, mime); }

    void grow() {
      if (n < off.length) return;
      int c = off.length * 2;
      off = java.util.Arrays.copyOf(off, c); size = java.util.Arrays.copyOf(size, c);
      time = java.util.Arrays.copyOf(time, c); flags = java.util.Arrays.copyOf(flags, c);
      if (own != null) own = java.util.Arrays.copyOf(own, c);
      if (validSamples != null) validSamples = java.util.Arrays.copyOf(validSamples, c);
    }
    public void add(long offset, int len, long timeUs, int f) {
      grow();
      off[n] = offset; size[n] = len; time[n] = timeUs; flags[n] = f; n++;
    }
    public void addOwn(byte[] data, long timeUs, int f) {
      if (own == null) own = new byte[off.length][];
      grow();
      own[n] = data; off[n] = -1; size[n] = data.length; time[n] = timeUs; flags[n] = f; n++;
    }
    public int count() { return n; }
    public long timeUs(int i) { return time[i]; }
    public int flags(int i) { return flags[i]; }
    public void setTime(int i, long t) { time[i] = t; }
    public void setFlags(int i, int f) { flags[i] = f; }
    public int rawSize(int i) { return size[i]; }
    public long rawOffset(int i) { return off[i]; }
    public int maxRawSize() { int m = 0; for (int i = 0; i < n; i++) m = Math.max(m, size[i]); return m; }

    /** the sample's bytes as handed on */
    public byte[] sample(byte[] d, int i) {
      byte[] b;
      if (own != null && own[i] != null) b = own[i];
      else {
        int o = (int) off[i], len = (int) Math.min(size[i], Math.max(0, d.length - o));
        b = new byte[Math.max(0, len)];
        if (len > 0) System.arraycopy(d, o, b, 0, len);
      }
      b = convert(b);
      if (nalLength > 0) b = annexB(b, nalLength);
      if (vorbis) {
        int v = validSamples != null ? validSamples[i] : -1;
        byte[] r = java.util.Arrays.copyOf(b, b.length + 4);
        r[b.length] = (byte) v; r[b.length + 1] = (byte) (v >> 8); r[b.length + 2] = (byte) (v >> 16); r[b.length + 3] = (byte) (v >>> 24);
        b = r;
      }
      return b;
    }
    /** a demuxer's own conversion of the stored bytes (PCM widening, for one) */
    protected byte[] convert(byte[] b) { return b; }
    /** the sample's size as handed on */
    public int sampleSize(byte[] d, int i) {
      if (nalLength == 4 && !vorbis && (own == null || own[i] == null) && getClass() == Track.class) return size[i];
      return sample(d, i).length;
    }
  }

  /** a sample's Common Encryption details */
  public static final class CryptoSample {
    public byte[] keyId, iv;
    public int[] clear, encrypted;
    public int mode = 1;   // CRYPTO_MODE_AES_CTR
    public int cryptBlocks, skipBlocks;
  }

  /** the file's demuxer, or null when no demuxer knows it */
  public static Demux open(byte[] d) {
    if (d == null || d.length < 4) return null;
    try {
      int id3 = id3Size(d, 0);
      if (d.length >= 12 && (tag(d, 4) == fourcc("ftyp") || tag(d, 4) == fourcc("moov") || tag(d, 4) == fourcc("mdat") || tag(d, 4) == fourcc("free")
          || tag(d, 4) == fourcc("skip") || tag(d, 4) == fourcc("wide") || tag(d, 4) == fourcc("styp"))) {
        Demux x = new Mp4Demux(d); x.parse(); if (!x.tracks.isEmpty() || x.picture != null) return x;
      }
      if ((d[0] & 0xff) == 0x1a && (d[1] & 0xff) == 0x45 && (d[2] & 0xff) == 0xdf && (d[3] & 0xff) == 0xa3) { Demux x = new MkvDemux(d); x.parse(); return x; }
      if (tag(d, 0) == fourcc("OggS")) { Demux x = new OggDemux(d); x.parse(); return x; }
      if (tag(d, 0) == fourcc("RIFF") && d.length >= 12 && tag(d, 8) == fourcc("WAVE")) { Demux x = new WavDemux(d); x.parse(); return x; }
      if (tag(d, id3) == fourcc("fLaC")) { Demux x = new FlacDemux(d, id3); x.parse(); return x; }
      if (startsWith(d, 0, "#!AMR")) { Demux x = new AmrDemux(d); x.parse(); return x; }
      if (AdtsDemux.sniff(d, id3)) { Demux x = new AdtsDemux(d, id3); x.parse(); return x; }
      if (Mp3Demux.sniff(d, id3)) { Demux x = new Mp3Demux(d, id3); x.parse(); return x; }
    } catch (RuntimeException e) {
      android.util.Log.w("MediaExtractor", "cannot read the file: " + e);
    }
    return null;
  }

  protected abstract void parse();

  /** the track's sample index for a seek to timeUs with MediaExtractor's mode (sync samples only) */
  public static int seekIndex(Track t, long timeUs, int mode) {
    int prev = -1, next = -1;
    for (int i = 0; i < t.n; i++) {
      if ((t.flags[i] & SYNC) == 0) continue;
      if (t.time[i] <= timeUs) { if (prev < 0 || t.time[i] > t.time[prev]) prev = i; }   // the first of equal times
      else if (next < 0 || t.time[i] < t.time[next]) next = i;
    }
    if (mode == 0) return prev >= 0 ? prev : next >= 0 ? next : 0;   // SEEK_TO_PREVIOUS_SYNC
    if (mode == 1) return next >= 0 ? next : prev >= 0 && t.time[prev] == timeUs ? prev : t.n;   // SEEK_TO_NEXT_SYNC
    if (prev < 0) return next >= 0 ? next : 0;
    if (next < 0) return prev;
    return timeUs - t.time[prev] <= t.time[next] - timeUs ? prev : next;
  }

  // ------------------------------------------------------------------ bytes
  public static int u8(byte[] d, int o) { return d[o] & 0xff; }
  public static int u16(byte[] d, int o) { return (d[o] & 0xff) << 8 | d[o + 1] & 0xff; }
  public static int u24(byte[] d, int o) { return (d[o] & 0xff) << 16 | (d[o + 1] & 0xff) << 8 | d[o + 2] & 0xff; }
  public static int s32(byte[] d, int o) { return (d[o] & 0xff) << 24 | (d[o + 1] & 0xff) << 16 | (d[o + 2] & 0xff) << 8 | d[o + 3] & 0xff; }
  public static long u32(byte[] d, int o) { return s32(d, o) & 0xffffffffL; }
  public static long u64(byte[] d, int o) { return u32(d, o) << 32 | u32(d, o + 4); }
  public static int le16(byte[] d, int o) { return d[o] & 0xff | (d[o + 1] & 0xff) << 8; }
  public static int le32(byte[] d, int o) { return d[o] & 0xff | (d[o + 1] & 0xff) << 8 | (d[o + 2] & 0xff) << 16 | (d[o + 3] & 0xff) << 24; }
  public static long le64(byte[] d, int o) { return (le32(d, o) & 0xffffffffL) | (long) le32(d, o + 4) << 32; }
  public static int tag(byte[] d, int o) { return o + 4 <= d.length ? s32(d, o) : 0; }
  public static int fourcc(String s) { return s.charAt(0) << 24 | s.charAt(1) << 16 | s.charAt(2) << 8 | s.charAt(3); }
  public static String fourccString(int t) { return new String(new char[] {(char) (t >>> 24 & 0xff), (char) (t >> 16 & 0xff), (char) (t >> 8 & 0xff), (char) (t & 0xff)}); }
  public static boolean startsWith(byte[] d, int o, String s) {
    if (o + s.length() > d.length) return false;
    for (int i = 0; i < s.length(); i++) if ((d[o + i] & 0xff) != s.charAt(i)) return false;
    return true;
  }
  public static byte[] slice(byte[] d, int o, int n) {
    n = Math.max(0, Math.min(n, d.length - o));
    byte[] r = new byte[n];
    System.arraycopy(d, o, r, 0, n);
    return r;
  }
  public static byte[] concat(byte[]... parts) {
    int n = 0; for (byte[] p : parts) n += p.length;
    byte[] r = new byte[n]; int o = 0;
    for (byte[] p : parts) { System.arraycopy(p, 0, r, o, p.length); o += p.length; }
    return r;
  }
  public static ByteBuffer buf(byte[] b) { return ByteBuffer.wrap(b); }
  public static byte[] le64Bytes(long v) {
    byte[] r = new byte[8];
    for (int i = 0; i < 8; i++) r[i] = (byte) (v >> (8 * i));
    return r;
  }
  static final byte[] START = {0, 0, 0, 1};

  /** length-prefixed NAL units with start codes in front instead */
  public static byte[] annexB(byte[] b, int len) {
    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(b.length + 16);
    int o = 0;
    while (o + len <= b.length) {
      int n = 0;
      for (int i = 0; i < len; i++) n = n << 8 | b[o + i] & 0xff;
      o += len;
      if (n < 0 || o + n > b.length) { n = b.length - o; }
      out.write(START, 0, 4);
      out.write(b, o, n);
      o += n;
    }
    return out.toByteArray();
  }

  /** an avcC record's parameter sets: csd-0 (SPS) and csd-1 (PPS) with start codes, and the NAL length size */
  public static int avcC(byte[] d, int o, int end, MediaFormat f) {
    if (end - o < 7) return 4;
    int nal = (d[o + 4] & 3) + 1;
    int p = o + 5;
    java.io.ByteArrayOutputStream sps = new java.io.ByteArrayOutputStream(), pps = new java.io.ByteArrayOutputStream();
    int ns = d[p++] & 0x1f;
    for (int i = 0; i < ns && p + 2 <= end; i++) { int n = u16(d, p); p += 2; sps.write(START, 0, 4); sps.write(d, p, Math.min(n, end - p)); p += n; }
    int np = p < end ? d[p++] & 0xff : 0;
    for (int i = 0; i < np && p + 2 <= end; i++) { int n = u16(d, p); p += 2; pps.write(START, 0, 4); pps.write(d, p, Math.min(n, end - p)); p += n; }
    f.setByteBuffer("csd-0", buf(sps.toByteArray()));
    f.setByteBuffer("csd-1", buf(pps.toByteArray()));
    if (end - o >= 4) {
      int profile = d[o + 1] & 0xff, level = d[o + 3] & 0xff;
      int[] pl = Codecs.avcProfileLevel(profile, d[o + 2] & 0xff, level);
      if (pl != null) { f.setInteger(MediaFormat.KEY_PROFILE, pl[0]); f.setInteger(MediaFormat.KEY_LEVEL, pl[1]); }
    }
    return nal;
  }

  /** an hvcC record's parameter sets as csd-0 (with start codes), and the NAL length size */
  public static int hvcC(byte[] d, int o, int end, MediaFormat f) {
    if (end - o < 23) return 4;
    int nal = (d[o + 21] & 3) + 1;
    int arrays = d[o + 22] & 0xff, p = o + 23;
    java.io.ByteArrayOutputStream csd = new java.io.ByteArrayOutputStream();
    for (int a = 0; a < arrays && p + 3 <= end; a++) {
      int cnt = u16(d, p + 1); p += 3;
      for (int i = 0; i < cnt && p + 2 <= end; i++) { int n = u16(d, p); p += 2; csd.write(START, 0, 4); csd.write(d, p, Math.min(n, end - p)); p += n; }
    }
    f.setByteBuffer("csd-0", buf(csd.toByteArray()));
    int profile = d[o + 1] & 0x1f, level = d[o + 12] & 0xff;
    int[] pl = Codecs.hevcProfileLevel(profile, (d[o + 1] & 0x20) != 0, level);
    if (pl != null) { f.setInteger(MediaFormat.KEY_PROFILE, pl[0]); f.setInteger(MediaFormat.KEY_LEVEL, pl[1]); }
    return nal;
  }

  /** an AAC AudioSpecificConfig: [object type, sample rate, channels], or null */
  public static int[] aacConfig(byte[] c) {
    if (c == null || c.length < 2) return null;
    Bits b = new Bits(c, 0);
    int ot = b.read(5);
    if (ot == 31) ot = 32 + b.read(6);
    int fi = b.read(4);
    int rate = fi == 15 ? b.read(24) : fi < RATES.length ? RATES[fi] : 0;
    int ch = b.read(4);
    if (ot == 5 || ot == 29) {   // SBR/PS: the extension's rate
      int efi = b.read(4);
      int erate = efi == 15 ? b.read(24) : efi < RATES.length ? RATES[efi] : rate;
      rate = erate;
      ot = b.read(5);
    }
    return new int[] {ot, rate, ch == 7 ? 8 : ch};
  }
  public static final int[] RATES = {96000, 88200, 64000, 48000, 44100, 32000, 24000, 22050, 16000, 12000, 11025, 8000, 7350};
  public static byte[] aacConfigBytes(int objectType, int rate, int channels) {
    int fi = 15;
    for (int i = 0; i < RATES.length; i++) if (RATES[i] == rate) fi = i;
    if (fi == 15) return new byte[] {(byte) (objectType << 3 | 0x07), (byte) 0x80, (byte) (rate >> 17), (byte) (rate >> 9), (byte) (rate >> 1), (byte) ((rate & 1) << 7 | channels << 3)};
    return new byte[] {(byte) (objectType << 3 | fi >> 1), (byte) ((fi & 1) << 7 | channels << 3)};
  }
  public static void aacFormat(MediaFormat f, byte[] csd) {
    f.setByteBuffer("csd-0", buf(csd));
    int[] c = aacConfig(csd);
    if (c != null) {
      if (c[1] > 0) f.setInteger(MediaFormat.KEY_SAMPLE_RATE, c[1]);
      if (c[2] > 0) f.setInteger(MediaFormat.KEY_CHANNEL_COUNT, c[2]);
      f.setInteger(MediaFormat.KEY_AAC_PROFILE, c[0]);
    }
  }

  /** an Opus track's format from its OpusHead (csd-0, csd-1 codec delay, csd-2 seek pre-roll in ns) */
  public static void opusFormat(MediaFormat f, byte[] head, long seekPreRollNs) {
    f.setByteBuffer("csd-0", buf(head));
    int ch = head.length > 9 ? head[9] & 0xff : 2, pre = head.length > 11 ? le16(head, 10) : 0;
    f.setInteger(MediaFormat.KEY_SAMPLE_RATE, 48000);
    f.setInteger(MediaFormat.KEY_CHANNEL_COUNT, ch);
    f.setByteBuffer("csd-1", buf(le64Bytes(pre * 1000000000L / 48000)));
    f.setByteBuffer("csd-2", buf(le64Bytes(seekPreRollNs)));
  }
  /** an OpusHead from an MP4 dOps box's payload (big-endian fields) */
  public static byte[] opusHead(byte[] d, int o, int end) {
    int ch = d[o + 1] & 0xff, pre = u16(d, o + 2);
    long rate = u32(d, o + 4);
    int gain = u16(d, o + 8), family = d[o + 10] & 0xff;
    java.io.ByteArrayOutputStream h = new java.io.ByteArrayOutputStream();
    h.write('O'); h.write('p'); h.write('u'); h.write('s'); h.write('H'); h.write('e'); h.write('a'); h.write('d');
    h.write(1); h.write(ch); h.write(pre); h.write(pre >> 8);
    h.write((int) rate); h.write((int) (rate >> 8)); h.write((int) (rate >> 16)); h.write((int) (rate >> 24));
    h.write(gain); h.write(gain >> 8); h.write(family);
    if (family != 0) h.write(d, o + 11, Math.max(0, end - o - 11));
    return h.toByteArray();
  }
  /** an Opus packet's duration in 48 kHz samples (RFC 6716, section 3.1) */
  public static int opusSamples(byte[] p, int o, int n) {
    if (n < 1) return 0;
    int toc = p[o] & 0xff, cfg = toc >> 3, frame;
    if (cfg < 12) frame = new int[] {480, 960, 1920, 2880}[cfg & 3];
    else if (cfg < 16) frame = (cfg & 1) == 0 ? 480 : 960;
    else frame = new int[] {120, 240, 480, 960}[cfg & 3];
    int c = toc & 3, frames = c == 0 ? 1 : c == 3 ? (n > 1 ? p[o + 1] & 0x3f : 0) : 2;
    return frames * frame;
  }

  /** a Vorbis identification header's [sample rate, channels, nominal bitrate, blocksize0, blocksize1] */
  public static int[] vorbisId(byte[] h) {
    if (h.length < 30 || h[0] != 1 || !startsWith(h, 1, "vorbis")) return null;
    int bs = h[28] & 0xff;
    return new int[] {le32(h, 12), h[11] & 0xff, le32(h, 20), 1 << (bs & 15), 1 << (bs >> 4)};
  }
  /** a Vorbis setup header's modes' block flags (read from its end, where the modes are) */
  public static boolean[] vorbisModes(byte[] h, int channels) {
    // the modes are the last field: count (6 bits + 1), each 1 + 16 + 16 + 8 bits, then the framing bit. Read back
    // from the framing bit while the modes look like modes (window and transform types 0, a mapping below 64); the
    // mode count is the largest number of them that the six bits before them agree with (as FFmpeg's parser does)
    int last = h.length * 8 - 1;
    while (last >= 0 && ((h[last >> 3] >> (last & 7)) & 1) == 0) last--;
    if (last < 0) return null;
    int best = 0;
    for (int c = 1; c <= 64; c++) {
      int p = last - c * 41;
      if (p < 56 + 6) break;
      if (readLsb(h, p + 1, 16) != 0 || readLsb(h, p + 17, 16) != 0 || readLsb(h, p + 33, 8) > 63) break;
      if (readLsb(h, p - 6, 6) + 1 == c) best = c;
    }
    if (best == 0) return null;
    boolean[] flags = new boolean[best];
    for (int m = 0; m < best; m++) flags[m] = readLsb(h, last - (best - m) * 41, 1) != 0;
    return flags;
  }
  static int readLsb(byte[] h, int bit, int n) {
    int v = 0;
    for (int i = 0; i < n; i++) { int b = bit + i; v |= ((h[b >> 3] >> (b & 7)) & 1) << i; }
    return v;
  }
  /** a Vorbis audio packet's block size (0 when it is not one) */
  public static int vorbisBlock(byte[] p, int o, int n, boolean[] modes, int bs0, int bs1) {
    if (n < 1 || (p[o] & 1) != 0 || modes == null) return 0;
    int bitsNeeded = 32 - Integer.numberOfLeadingZeros(modes.length - 1);
    int mode = ((p[o] & 0xff) >> 1) & ((1 << bitsNeeded) - 1);
    if (bitsNeeded > 7 && n > 1) mode = ((p[o] & 0xff) >> 1 | (p[o + 1] & 0xff) << 7) & ((1 << bitsNeeded) - 1);
    if (mode >= modes.length) return 0;
    return modes[mode] ? bs1 : bs0;
  }

  /** the size of an ID3v2 tag at o (0 when there is none) */
  public static int id3Size(byte[] d, int o) {
    int total = 0;
    while (o + 10 <= d.length && startsWith(d, o, "ID3")) {
      int n = (d[o + 6] & 0x7f) << 21 | (d[o + 7] & 0x7f) << 14 | (d[o + 8] & 0x7f) << 7 | d[o + 9] & 0x7f;
      int f = 10 + n + ((d[o + 5] & 0x10) != 0 ? 10 : 0);
      total += f; o += f;
    }
    return total;
  }

  // ------------------------------------------------------------------ metadata
  public static final int K_TRACK = 0, K_ALBUM = 1, K_ARTIST = 2, K_AUTHOR = 3, K_COMPOSER = 4, K_DATE = 5, K_GENRE = 6, K_TITLE = 7,
      K_YEAR = 8, K_WRITER = 11, K_ALBUMARTIST = 13, K_DISC = 14, K_COMPILATION = 15, K_LOCATION = 23, K_CAPTURE_FPS = 25;
  public void put(int key, String value) {
    if (value == null) return;
    value = value.trim();
    if (value.isEmpty() || meta.containsKey(key)) return;
    meta.put(key, value);
  }

  /** an ID3v2 tag's text frames and picture (and an ID3v1 tag at the end of the file) */
  public void readId3(int o) {
    while (o + 10 <= d.length && startsWith(d, o, "ID3")) {
      int ver = d[o + 3] & 0xff, flags = d[o + 5] & 0xff;
      int n = (d[o + 6] & 0x7f) << 21 | (d[o + 7] & 0x7f) << 14 | (d[o + 8] & 0x7f) << 7 | d[o + 9] & 0x7f;
      int end = Math.min(d.length, o + 10 + n);
      byte[] tag = slice(d, o + 10, end - o - 10);
      if ((flags & 0x80) != 0 && ver < 4) tag = unsync(tag);
      int p = 0;
      if ((flags & 0x40) != 0 && tag.length >= 4) p = ver == 3 ? 4 + s32(tag, 0) : syncsafe(tag, 0);
      int idLen = ver == 2 ? 3 : 4, hdr = ver == 2 ? 6 : 10;
      while (p + hdr <= tag.length) {
        String id = new String(tag, p, idLen, java.nio.charset.StandardCharsets.ISO_8859_1);
        if (id.charAt(0) == 0) break;
        int size = ver == 2 ? u24(tag, p + 3) : ver == 4 ? syncsafe(tag, p + 4) : s32(tag, p + 4);
        int ff = ver == 2 ? 0 : u16(tag, p + 8);
        int b = p + hdr, e = Math.min(tag.length, b + size);
        if (size < 0 || b > e) break;
        byte[] body = slice(tag, b, e - b);
        if (ver == 4 && (ff & 0x02) != 0) body = unsync(body);
        if (ver == 4 && (ff & 0x01) != 0 && body.length >= 4) body = slice(body, 4, body.length - 4);
        id3Frame(id, body);
        p = e;
      }
      o = end + ((flags & 0x10) != 0 ? 10 : 0);
    }
    if (d.length >= 128 && startsWith(d, d.length - 128, "TAG")) {
      int t = d.length - 128;
      put(K_TITLE, latin(d, t + 3, 30)); put(K_ARTIST, latin(d, t + 33, 30)); put(K_ALBUM, latin(d, t + 63, 30));
      put(K_YEAR, latin(d, t + 93, 4));
      if (d[t + 125] == 0 && d[t + 126] != 0) put(K_TRACK, String.valueOf(d[t + 126] & 0xff));
      int g = d[t + 127] & 0xff;
      if (g != 255) put(K_GENRE, String.valueOf(g));   // MediaMetadataRetriever names numeric genres
    }
  }
  static int syncsafe(byte[] d, int o) { return (d[o] & 0x7f) << 21 | (d[o + 1] & 0x7f) << 14 | (d[o + 2] & 0x7f) << 7 | d[o + 3] & 0x7f; }
  static byte[] unsync(byte[] b) {
    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream(b.length);
    for (int i = 0; i < b.length; i++) {
      out.write(b[i]);
      if ((b[i] & 0xff) == 0xff && i + 1 < b.length && b[i + 1] == 0) i++;
    }
    return out.toByteArray();
  }
  static String latin(byte[] d, int o, int n) {
    int e = o; while (e < o + n && d[e] != 0) e++;
    return new String(d, o, e - o, java.nio.charset.StandardCharsets.ISO_8859_1).trim();
  }
  void id3Frame(String id, byte[] b) {
    if (id.equals("APIC") || id.equals("PIC")) {
      if (picture != null || b.length < 4) return;
      int enc = b[0] & 0xff, p = 1;
      if (id.equals("PIC")) p += 3; else { while (p < b.length && b[p] != 0) p++; p++; }
      p++;   // picture type
      p = skipText(b, p, enc);
      if (p < b.length) picture = slice(b, p, b.length - p);
      return;
    }
    String key = id;
    int k;
    switch (key) {
      case "TIT2": case "TT2": k = K_TITLE; break;
      case "TPE1": case "TP1": k = K_ARTIST; break;
      case "TALB": case "TAL": k = K_ALBUM; break;
      case "TPE2": case "TP2": k = K_ALBUMARTIST; break;
      case "TCOM": case "TCM": k = K_COMPOSER; break;
      case "TEXT": case "TXT": k = K_WRITER; break;
      case "TCON": case "TCO": k = K_GENRE; break;
      case "TRCK": case "TRK": k = K_TRACK; break;
      case "TPOS": case "TPA": k = K_DISC; break;
      case "TYER": case "TYE": case "TDRC": k = K_YEAR; break;
      case "TCMP": case "TCP": k = K_COMPILATION; break;
      case "TPE3": case "TP3": k = K_AUTHOR; break;
      default: return;
    }
    if (b.length < 1) return;
    String s = text(b, 1, b.length - 1, b[0] & 0xff);
    int nul = s.indexOf('\0');
    if (nul >= 0) s = s.substring(0, nul);
    if (k == K_YEAR && s.length() > 4) { put(K_DATE, s); s = s.substring(0, 4); }
    put(k, s);
  }
  static int skipText(byte[] b, int p, int enc) {
    if (enc == 1 || enc == 2) { while (p + 1 < b.length && (b[p] != 0 || b[p + 1] != 0)) p += 2; return p + 2; }
    while (p < b.length && b[p] != 0) p++;
    return p + 1;
  }
  static String text(byte[] b, int o, int n, int enc) {
    if (n <= 0) return "";
    switch (enc) {
      case 1: return new String(b, o, n, java.nio.charset.StandardCharsets.UTF_16);
      case 2: return new String(b, o, n, java.nio.charset.StandardCharsets.UTF_16BE);
      case 3: return new String(b, o, n, java.nio.charset.StandardCharsets.UTF_8);
      default: return new String(b, o, n, java.nio.charset.StandardCharsets.ISO_8859_1);
    }
  }
  /** a Vorbis comment block (from the vendor string's length on) */
  public void readVorbisComments(byte[] b, int o) {
    if (o + 4 > b.length) return;
    int vl = le32(b, o); o += 4 + Math.max(0, vl);
    if (o + 4 > b.length) return;
    int n = le32(b, o); o += 4;
    for (int i = 0; i < n && o + 4 <= b.length; i++) {
      int l = le32(b, o); o += 4;
      if (l < 0 || o + l > b.length) break;
      String s = new String(b, o, l, java.nio.charset.StandardCharsets.UTF_8);
      o += l;
      int eq = s.indexOf('=');
      if (eq <= 0) continue;
      String k = s.substring(0, eq).toUpperCase(java.util.Locale.ROOT), v = s.substring(eq + 1);
      switch (k) {
        case "TITLE": put(K_TITLE, v); break;
        case "ARTIST": put(K_ARTIST, v); break;
        case "ALBUM": put(K_ALBUM, v); break;
        case "ALBUMARTIST": case "ALBUM ARTIST": put(K_ALBUMARTIST, v); break;
        case "COMPOSER": put(K_COMPOSER, v); break;
        case "LYRICIST": case "WRITER": put(K_WRITER, v); break;
        case "GENRE": put(K_GENRE, v); break;
        case "TRACKNUMBER": put(K_TRACK, v); break;
        case "DISCNUMBER": put(K_DISC, v); break;
        case "DATE": put(K_DATE, v); if (v.length() >= 4) put(K_YEAR, v.substring(0, 4)); break;
        case "YEAR": put(K_YEAR, v); break;
        case "COMPILATION": put(K_COMPILATION, v); break;
        case "AUTHOR": put(K_AUTHOR, v); break;
        case "ANDROID_LOOP": loop = "true".equalsIgnoreCase(v); break;
        case "METADATA_BLOCK_PICTURE":
          if (picture == null) {
            try { flacPicture(android.util.Base64.decode(v, android.util.Base64.DEFAULT), 0); } catch (IllegalArgumentException e) {}
          }
          break;
        default:
      }
    }
  }
  /** a ringtone's ANDROID_LOOP comment */
  public boolean loop;
  /** a FLAC PICTURE block's image */
  public void flacPicture(byte[] b, int o) {
    if (picture != null || o + 8 > b.length) return;
    int p = o + 4;
    int ml = s32(b, p); p += 4 + ml;
    if (p + 4 > b.length) return;
    int dl = s32(b, p); p += 4 + dl + 16;
    if (p + 4 > b.length) return;
    int n = s32(b, p); p += 4;
    if (n > 0 && p + n <= b.length) picture = slice(b, p, n);
  }

  /** big-endian bits */
  public static final class Bits {
    final byte[] d; int pos;
    public Bits(byte[] d, int byteOffset) { this.d = d; this.pos = byteOffset * 8; }
    public int read(int n) {
      int v = 0;
      for (int i = 0; i < n; i++) {
        int b = pos >> 3;
        int bit = b < d.length ? (d[b] >> (7 - (pos & 7))) & 1 : 0;
        v = v << 1 | bit; pos++;
      }
      return v;
    }
    public long readLong(int n) { long v = 0; for (int i = 0; i < n; i++) v = v << 1 | read(1); return v; }
    public void skip(int n) { pos += n; }
    public int ue() { int z = 0; while (read(1) == 0 && z < 32) z++; return z == 0 ? 0 : (1 << z) - 1 + read(z); }
    public int se() { int k = ue(); return (k & 1) != 0 ? (k + 1) / 2 : -(k / 2); }
    public int bytePos() { return (pos + 7) >> 3; }
    public void align() { pos = (pos + 7) & ~7; }
    public int bitPos() { return pos; }
    public void seekBit(int p) { pos = p; }
  }

  /** the media's duration: its longest track's */
  public long durationUs() {
    long m = -1;
    for (Track t : tracks) m = Math.max(m, t.durationUs);
    return m;
  }

  /** the track formats' common keys: duration, max input size, track id */
  protected void finish() {
    for (int i = 0; i < tracks.size(); i++) {
      Track t = tracks.get(i);
      t.index = i;
      if (t.durationUs < 0 && t.n > 0) {
        long last = 0; for (int s = 0; s < t.n; s++) last = Math.max(last, t.time[s]);
        long step = t.n > 1 ? (last - t.time[0]) / Math.max(1, t.n - 1) : 0;
        t.durationUs = last + step;
      }
      if (t.durationUs >= 0 && !t.format.containsKey(MediaFormat.KEY_DURATION)) t.format.setLong(MediaFormat.KEY_DURATION, t.durationUs);
      if (!t.format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
        int m = 0;
        for (int s = 0; s < t.n; s++) m = Math.max(m, t.size[s]);
        if (m > 0) t.format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, m + (t.vorbis ? 4 : 0) + (t.nalLength > 0 && t.nalLength < 4 ? 20 : 0));
      }
    }
  }

  /** the source as a map for MediaExtractor.getPsshInfo */
  /** whether the file is a fragmented MP4 (movie fragments) */
  public boolean a2w$fragmented() { return this instanceof Mp4Demux && ((Mp4Demux) this).fragmented; }

  public Map<a2w.jdk.util.UUID, byte[]> psshMap() {
    if (pssh.isEmpty()) return null;
    LinkedHashMap<a2w.jdk.util.UUID, byte[]> m = new LinkedHashMap<>();
    for (Map.Entry<String, byte[]> e : pssh.entrySet()) m.put(a2w.jdk.util.UUID.fromString(e.getKey()), e.getValue());
    return m;
  }
  public static String uuid(byte[] d, int o) {
    StringBuilder b = new StringBuilder();
    for (int i = 0; i < 16; i++) {
      if (i == 4 || i == 6 || i == 8 || i == 10) b.append('-');
      b.append(Character.forDigit((d[o + i] >> 4) & 15, 16)).append(Character.forDigit(d[o + i] & 15, 16));
    }
    return b.toString();
  }
}
