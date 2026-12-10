package a2w.media;

import android.media.MediaFormat;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * Matroska and WebM files: the segment's tracks, the clusters' blocks (laced ones split), tags and attached cover
 * art (the Matroska specification, RFC 9559). Vorbis samples carry the -1 page sample count NuMediaExtractor adds.
 */
final class MkvDemux extends Demux {
  MkvDemux(byte[] d) { super(d); }

  static final int EBML = 0x1A45DFA3, DOCTYPE = 0x4282, SEGMENT = 0x18538067, INFO = 0x1549A966, TIMECODE_SCALE = 0x2AD7B1, DURATION = 0x4489,
      TITLE = 0x7BA9, DATE_UTC = 0x4461, TRACKS = 0x1654AE6B, TRACK_ENTRY = 0xAE, TRACK_NUMBER = 0xD7, TRACK_TYPE = 0x83, CODEC_ID = 0x86,
      CODEC_PRIVATE = 0x63A2, DEFAULT_DURATION = 0x23E383, CODEC_DELAY = 0x56AA, SEEK_PREROLL = 0x56BB, LANGUAGE = 0x22B59C, VIDEO = 0xE0,
      PIXEL_WIDTH = 0xB0, PIXEL_HEIGHT = 0xBA, DISPLAY_WIDTH = 0x54B0, DISPLAY_HEIGHT = 0x54BA, AUDIO = 0xE1, SAMPLING_FREQ = 0xB5,
      CHANNELS = 0x9F, BIT_DEPTH = 0x6264, CONTENT_ENCODINGS = 0x6D80, CONTENT_ENCODING = 0x6240, CONTENT_ENCRYPTION = 0x5035,
      CONTENT_ENC_KEY_ID = 0x47E2, CLUSTER = 0x1F43B675, TIMECODE = 0xE7, SIMPLE_BLOCK = 0xA3, BLOCK_GROUP = 0xA0, BLOCK = 0xA1,
      REFERENCE_BLOCK = 0xFB, TAGS = 0x1254C367, TAG = 0x7373, SIMPLE_TAG = 0x67C8, TAG_NAME = 0x45A3, TAG_STRING = 0x4487,
      ATTACHMENTS = 0x1941A469, ATTACHED_FILE = 0x61A7, FILE_NAME = 0x466E, FILE_MIME = 0x4660, FILE_DATA = 0x465C, COLOUR = 0x55B0,
      RANGE = 0x55B9, PRIMARIES = 0x55BB, TRANSFER = 0x55BA, PROJECTION = 0x7670, POSE_ROLL = 0x7675;

  static final class E { int id, body, end; }
  final class MTrack {
    int number, type, width, height, channels, depth, rate;
    String codec, language;
    byte[] priv, keyId;
    long defaultDuration, codecDelay, seekPreRoll;
    double sampleRate;
    int rotation;
    Track track;
  }
  long scale = 1000000;
  double duration = -1;
  boolean webm;
  final HashMap<Integer, MTrack> byNumber = new HashMap<>();
  final ArrayList<MTrack> mtracks = new ArrayList<>();

  /** the element at o (null past end) */
  E element(int o, int end) {
    if (o >= end) return null;
    int[] p = {o};
    long id = vint(p, false);
    if (id < 0) return null;
    long size = vint(p, true);
    E e = new E();
    e.id = (int) id; e.body = p[0];
    e.end = size < 0 || p[0] + size > end ? end : (int) (p[0] + size);
    return e;
  }
  /** a variable-size integer (the marker kept for ids; all ones as unknown size: -1) */
  long vint(int[] p, boolean size) {
    if (p[0] >= d.length) return -1;
    int b = d[p[0]] & 0xff;
    int len = Integer.numberOfLeadingZeros(b) - 23;
    if (len < 1 || len > 8 || p[0] + len > d.length) return -1;
    long v = size ? b & (0xff >> len) : b;
    boolean allOnes = (b & (0xff >> len)) == (0xff >> len);
    for (int i = 1; i < len; i++) { int x = d[p[0] + i] & 0xff; v = v << 8 | x; if (x != 0xff) allOnes = false; }
    p[0] += len;
    return size && allOnes ? -1 : v;
  }
  long uint(E e) { long v = 0; for (int i = e.body; i < e.end && i < e.body + 8; i++) v = v << 8 | (d[i] & 0xff); return v; }
  double flt(E e) { int n = e.end - e.body; return n == 4 ? Float.intBitsToFloat(s32(d, e.body)) : n == 8 ? Double.longBitsToDouble(u64(d, e.body)) : 0; }
  String str(E e) { int z = e.body; while (z < e.end && d[z] != 0) z++; return new String(d, e.body, z - e.body, java.nio.charset.StandardCharsets.UTF_8); }

  @Override protected void parse() {
    int o = 0;
    E head = element(o, d.length);
    if (head == null || head.id != EBML) return;
    for (E c = element(head.body, head.end); c != null; c = element(c.end, head.end)) if (c.id == DOCTYPE) webm = str(c).equals("webm");
    o = head.end;
    E seg = element(o, d.length);
    while (seg != null && seg.id != SEGMENT) seg = element(seg.end, d.length);
    if (seg == null) return;
    for (E c = element(seg.body, seg.end); c != null; c = element(c.end, seg.end)) {
      switch (c.id) {
        case INFO: info(c); break;
        case TRACKS: tracks(c); break;
        case CLUSTER: cluster(c); break;
        case TAGS: tags(c); break;
        case ATTACHMENTS: attachments(c); break;
        default:
      }
    }
    boolean video = false;
    for (MTrack m : mtracks) {
      if (m.track == null) continue;
      if (duration > 0) m.track.durationUs = (long) (duration * scale / 1000);
      if (m.track.mime.startsWith("video/")) video = true;
      tracks.add(m.track);
    }
    containerMime = webm ? "video/webm" : "video/x-matroska";
    finish();
  }

  void info(E e) {
    for (E c = element(e.body, e.end); c != null; c = element(c.end, e.end)) {
      if (c.id == TIMECODE_SCALE) scale = uint(c);
      else if (c.id == DURATION) duration = flt(c);
      else if (c.id == TITLE) put(K_TITLE, str(c));
      else if (c.id == DATE_UTC && c.end - c.body == 8) {
        long ns = u64(d, c.body);
        long ms = 978307200000L + ns / 1000000L;   // nanoseconds since 2001-01-01
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyyMMdd'T'HHmmss.SSS'Z'", java.util.Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
        put(K_DATE, f.format(new java.util.Date(ms)));
      }
    }
    if (scale <= 0) scale = 1000000;
  }

  void tracks(E e) {
    for (E c = element(e.body, e.end); c != null; c = element(c.end, e.end)) {
      if (c.id != TRACK_ENTRY) continue;
      MTrack m = new MTrack();
      for (E f = element(c.body, c.end); f != null; f = element(f.end, c.end)) {
        switch (f.id) {
          case TRACK_NUMBER: m.number = (int) uint(f); break;
          case TRACK_TYPE: m.type = (int) uint(f); break;
          case CODEC_ID: m.codec = str(f); break;
          case CODEC_PRIVATE: m.priv = slice(d, f.body, f.end - f.body); break;
          case DEFAULT_DURATION: m.defaultDuration = uint(f); break;
          case CODEC_DELAY: m.codecDelay = uint(f); break;
          case SEEK_PREROLL: m.seekPreRoll = uint(f); break;
          case LANGUAGE: m.language = str(f); break;
          case VIDEO:
            for (E v = element(f.body, f.end); v != null; v = element(v.end, f.end)) {
              if (v.id == PIXEL_WIDTH) m.width = (int) uint(v);
              else if (v.id == PIXEL_HEIGHT) m.height = (int) uint(v);
              else if (v.id == PROJECTION) {
                for (E p = element(v.body, v.end); p != null; p = element(p.end, v.end)) {
                  if (p.id == POSE_ROLL) { int r = (int) Math.round(flt(p)); m.rotation = ((-r % 360) + 360) % 360; }
                }
              }
            }
            break;
          case AUDIO:
            for (E a = element(f.body, f.end); a != null; a = element(a.end, f.end)) {
              if (a.id == SAMPLING_FREQ) m.sampleRate = flt(a);
              else if (a.id == CHANNELS) m.channels = (int) uint(a);
              else if (a.id == BIT_DEPTH) m.depth = (int) uint(a);
            }
            break;
          case CONTENT_ENCODINGS:
            for (E ce = element(f.body, f.end); ce != null; ce = element(ce.end, f.end))
              for (E x = element(ce.body, ce.end); x != null; x = element(x.end, ce.end))
                if (x.id == CONTENT_ENCRYPTION)
                  for (E k = element(x.body, x.end); k != null; k = element(k.end, x.end)) if (k.id == CONTENT_ENC_KEY_ID) m.keyId = slice(d, k.body, k.end - k.body);
            break;
          default:
        }
      }
      m.track = track(m);
      byNumber.put(m.number, m);
      mtracks.add(m);
    }
  }

  Track track(MTrack m) {
    if (m.codec == null) return null;
    String c = m.codec;
    Track t;
    switch (c) {
      case "V_VP8": t = new Track(MediaFormat.MIMETYPE_VIDEO_VP8); break;
      case "V_VP9": t = new Track(MediaFormat.MIMETYPE_VIDEO_VP9); if (m.priv != null) t.format.setByteBuffer("csd-0", buf(m.priv)); break;
      case "V_AV1": t = new Track(MediaFormat.MIMETYPE_VIDEO_AV1); if (m.priv != null) t.format.setByteBuffer("csd-0", buf(m.priv)); break;
      case "V_MPEG4/ISO/AVC": t = new Track(MediaFormat.MIMETYPE_VIDEO_AVC); if (m.priv != null) t.nalLength = avcC(m.priv, 0, m.priv.length, t.format); else t.nalLength = 4; break;
      case "V_MPEGH/ISO/HEVC": t = new Track(MediaFormat.MIMETYPE_VIDEO_HEVC); if (m.priv != null) t.nalLength = hvcC(m.priv, 0, m.priv.length, t.format); else t.nalLength = 4; break;
      case "V_MPEG4/ISO/ASP": case "V_MPEG4/ISO/SP": case "V_MPEG4/ISO/AP":
        t = new Track(MediaFormat.MIMETYPE_VIDEO_MPEG4); if (m.priv != null) t.format.setByteBuffer("csd-0", buf(m.priv)); break;
      case "V_MPEG2": t = new Track(MediaFormat.MIMETYPE_VIDEO_MPEG2); break;
      case "A_VORBIS": {
        t = new Track(MediaFormat.MIMETYPE_AUDIO_VORBIS);
        t.vorbis = true;
        byte[][] h = xiphHeaders(m.priv);
        if (h != null) {
          t.format.setByteBuffer("csd-0", buf(h[0]));
          t.format.setByteBuffer("csd-1", buf(h[2]));
          int[] id = vorbisId(h[0]);
          if (id != null && id[2] > 0) t.format.setInteger(MediaFormat.KEY_BIT_RATE, id[2]);
        }
        break;
      }
      case "A_OPUS": {
        t = new Track(MediaFormat.MIMETYPE_AUDIO_OPUS);
        if (m.priv != null) opusFormat(t.format, m.priv, m.seekPreRoll > 0 ? m.seekPreRoll : 80000000L);
        if (m.codecDelay > 0) t.format.setByteBuffer("csd-1", buf(le64Bytes(m.codecDelay)));
        break;
      }
      case "A_MPEG/L3": t = new Track(MediaFormat.MIMETYPE_AUDIO_MPEG); break;
      case "A_MPEG/L2": t = new Track("audio/mpeg-L2"); break;
      case "A_FLAC": t = new Track(MediaFormat.MIMETYPE_AUDIO_FLAC); if (m.priv != null) t.format.setByteBuffer("csd-0", buf(m.priv)); break;
      case "A_AC3": t = new Track(MediaFormat.MIMETYPE_AUDIO_AC3); break;
      case "A_EAC3": t = new Track(MediaFormat.MIMETYPE_AUDIO_EAC3); break;
      case "A_PCM/INT/LIT": case "A_PCM/INT/BIG": case "A_PCM/FLOAT/IEEE": {
        final int bits = m.depth > 0 ? m.depth : 16;
        final boolean be = c.endsWith("BIG"), fl = c.endsWith("IEEE");
        t = bits == 16 && !be && !fl ? new Track(MediaFormat.MIMETYPE_AUDIO_RAW) : new Track(MediaFormat.MIMETYPE_AUDIO_RAW) {
          @Override protected byte[] convert(byte[] b) { return Pcm.to16(b, bits, be, fl); }
        };
        t.format.setInteger(MediaFormat.KEY_PCM_ENCODING, android.media.AudioFormat.ENCODING_PCM_16BIT);
        break;
      }
      default:
        if (c.startsWith("A_AAC")) {
          t = new Track(MediaFormat.MIMETYPE_AUDIO_AAC);
          byte[] csd = m.priv;
          if (csd == null || csd.length < 2) {
            int ot = c.contains("SBR") ? 5 : c.contains("LTP") ? 4 : c.contains("SSR") ? 3 : c.contains("MAIN") ? 1 : 2;
            csd = aacConfigBytes(ot, (int) m.sampleRate, m.channels);
          }
          aacFormat(t.format, csd);
        } else if (c.equals("S_TEXT/UTF8")) { t = new Track("application/x-subrip"); }
        else if (c.equals("S_TEXT/WEBVTT")) { t = new Track("text/vtt"); }
        else return null;
    }
    if (m.type == 1) {
      t.format.setInteger(MediaFormat.KEY_WIDTH, m.width);
      t.format.setInteger(MediaFormat.KEY_HEIGHT, m.height);
      if (m.rotation != 0) t.format.setInteger(MediaFormat.KEY_ROTATION, m.rotation);
    } else if (m.type == 2) {
      if (!t.format.containsKey(MediaFormat.KEY_SAMPLE_RATE) && m.sampleRate > 0) t.format.setInteger(MediaFormat.KEY_SAMPLE_RATE, (int) m.sampleRate);
      if (!t.format.containsKey(MediaFormat.KEY_CHANNEL_COUNT) && m.channels > 0) t.format.setInteger(MediaFormat.KEY_CHANNEL_COUNT, m.channels);
      if (m.depth > 0 && t.mime.equals(MediaFormat.MIMETYPE_AUDIO_RAW)) t.format.setInteger("bits-per-sample", 16);
    }
    if (m.language != null && !m.language.isEmpty()) t.format.setString(MediaFormat.KEY_LANGUAGE, m.language);
    else t.format.setString(MediaFormat.KEY_LANGUAGE, "eng");
    t.format.setInteger(MediaFormat.KEY_TRACK_ID, m.number);
    if (m.keyId != null) {
      t.format.setByteBuffer("crypto-key", buf(m.keyId));
      t.format.setInteger("crypto-mode", 1);
    }
    return t;
  }

  /** Xiph-laced codec private data: the three Vorbis headers */
  byte[][] xiphHeaders(byte[] p) {
    if (p == null || p.length < 3 || p[0] != 2) return null;
    int o = 1;
    int[] len = new int[2];
    for (int i = 0; i < 2; i++) { int n = 0; while (o < p.length && (p[o] & 0xff) == 255) { n += 255; o++; } if (o >= p.length) return null; n += p[o++] & 0xff; len[i] = n; }
    if (o + len[0] + len[1] > p.length) return null;
    byte[] a = slice(p, o, len[0]), b = slice(p, o + len[0], len[1]), c = slice(p, o + len[0] + len[1], p.length - o - len[0] - len[1]);
    return new byte[][] {a, b, c};
  }

  void cluster(E e) {
    long tc = 0;
    int o = e.body, end = e.end;
    for (E c = element(o, end); c != null; c = element(c.end, end)) {
      if (c.id == CLUSTER) {   // an unknown-size cluster runs into the next (a recorder's live WebM)
        tc = 0; end = c.end;
        c.end = c.body;
        continue;
      }
      if (c.id == TIMECODE) tc = uint(c);
      else if (c.id == SIMPLE_BLOCK) block(c.body, c.end, tc, true, false);
      else if (c.id == BLOCK_GROUP) {
        int bb = -1, be = -1; boolean ref = false;
        for (E g = element(c.body, c.end); g != null; g = element(g.end, c.end)) {
          if (g.id == BLOCK) { bb = g.body; be = g.end; }
          else if (g.id == REFERENCE_BLOCK) ref = true;
        }
        if (bb >= 0) block(bb, be, tc, false, !ref);
      } else if (c.id == TAGS) tags(c);
    }
  }

  void block(int o, int end, long clusterTc, boolean simple, boolean groupKey) {
    int[] p = {o};
    long num = vint(p, true);
    MTrack m = byNumber.get((int) num);
    if (m == null || m.track == null || p[0] + 3 > end) return;
    int rel = (short) u16(d, p[0]);
    int flags = d[p[0] + 2] & 0xff;
    p[0] += 3;
    boolean key = simple ? (flags & 0x80) != 0 : groupKey;
    if (m.type == 2) key = true;
    long timeUs = (clusterTc + rel) * scale / 1000;
    int lacing = (flags >> 1) & 3;
    Track t = m.track;
    int f = key ? SYNC : 0;
    if (m.keyId != null && end > p[0] && (d[p[0]] & 1) != 0) f |= ENCRYPTED;
    if (lacing == 0) { t.add(p[0], end - p[0], timeUs, f); return; }
    int frames = (d[p[0]++] & 0xff) + 1;
    int[] sizes = new int[frames];
    int total = 0;
    if (lacing == 1) {
      for (int i = 0; i < frames - 1; i++) { int n = 0, b; do { b = d[p[0]++] & 0xff; n += b; } while (b == 255 && p[0] < end); sizes[i] = n; total += n; }
    } else if (lacing == 3) {
      int[] q = {p[0]};
      long first = vint(q, true); sizes[0] = (int) first; total = sizes[0];
      for (int i = 1; i < frames - 1; i++) {
        int start = q[0];
        long raw = vint(q, true);
        int len = q[0] - start;
        long bias = (1L << (7 * len - 1)) - 1;
        sizes[i] = (int) (sizes[i - 1] + raw - bias);
        total += sizes[i];
      }
      p[0] = q[0];
    } else {
      int each = (end - p[0]) / frames;
      for (int i = 0; i < frames - 1; i++) sizes[i] = each;
      total = each * (frames - 1);
    }
    sizes[frames - 1] = end - p[0] - total;
    long step = m.defaultDuration > 0 ? m.defaultDuration / 1000 : 0;
    int at = p[0];
    for (int i = 0; i < frames; i++) {
      if (sizes[i] < 0 || at + sizes[i] > end) break;
      t.add(at, sizes[i], timeUs + i * step, f);
      at += sizes[i];
    }
  }

  void tags(E e) {
    for (E tag = element(e.body, e.end); tag != null; tag = element(tag.end, e.end)) {
      if (tag.id != TAG) continue;
      for (E st = element(tag.body, tag.end); st != null; st = element(st.end, tag.end)) {
        if (st.id != SIMPLE_TAG) continue;
        String name = null, value = null;
        for (E x = element(st.body, st.end); x != null; x = element(x.end, st.end)) {
          if (x.id == TAG_NAME) name = str(x); else if (x.id == TAG_STRING) value = str(x);
        }
        if (name == null || value == null) continue;
        switch (name.toUpperCase(java.util.Locale.ROOT)) {
          case "TITLE": put(K_TITLE, value); break;
          case "ARTIST": put(K_ARTIST, value); break;
          case "ALBUM": put(K_ALBUM, value); break;
          case "ALBUM_ARTIST": case "ALBUMARTIST": put(K_ALBUMARTIST, value); break;
          case "COMPOSER": put(K_COMPOSER, value); break;
          case "GENRE": put(K_GENRE, value); break;
          case "DATE_RELEASED": case "DATE_RECORDED": put(K_YEAR, value.length() >= 4 ? value.substring(0, 4) : value); break;
          case "PART_NUMBER": case "TRACKNUMBER": put(K_TRACK, value); break;
          case "WRITTEN_BY": case "LYRICIST": put(K_WRITER, value); break;
          default:
        }
      }
    }
  }

  void attachments(E e) {
    for (E f = element(e.body, e.end); f != null; f = element(f.end, e.end)) {
      if (f.id != ATTACHED_FILE) continue;
      String mime = null, name = null; byte[] data = null;
      for (E x = element(f.body, f.end); x != null; x = element(x.end, f.end)) {
        if (x.id == FILE_MIME) mime = str(x); else if (x.id == FILE_NAME) name = str(x); else if (x.id == FILE_DATA) data = slice(d, x.body, x.end - x.body);
      }
      if (data != null && picture == null && mime != null && mime.startsWith("image/") && (name == null || name.toLowerCase(java.util.Locale.ROOT).startsWith("cover"))) picture = data;
    }
  }
}
