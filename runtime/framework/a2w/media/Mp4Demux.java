package a2w.media;

import android.media.MediaFormat;
import java.util.ArrayList;
import java.util.HashMap;

/**
 * ISO base media files (MP4, M4A, 3GP, MOV; fragmented ones too): the movie's tracks from their sample tables
 * (ISO/IEC 14496-12), their codecs' configuration boxes, the edit list's start shift, Common Encryption's per-sample
 * details (ISO/IEC 23001-7), and the iTunes, 3GPP and QuickTime metadata.
 */
final class Mp4Demux extends Demux {
  Mp4Demux(byte[] d) { super(d); }

  static final class T {
    Track track;
    int id, width, height, rotation, channels, sampleRate, bits;
    long timescale = 1000, mdhdDuration;
    String handler, language;
    boolean pcm, pcmBigEndian;
    int[] sttsCount, sttsDelta, cttsCount, cttsOffset, stss, stscFirst, stscCount;
    int fixedSize, sampleCount;
    int[] sizes;
    long[] chunks;
    long emptyEdit, mediaTime;
    // Common Encryption
    boolean encrypted;
    byte[] kid, constantIv;
    int ivSize, cryptBlocks, skipBlocks, scheme;
    long[] auxOffsets; int[] auxSizes; int auxDefaultSize;
    byte[] sencData; int sencFlags;
    // fragments
    int trexDuration, trexSize, trexFlags;
    long nextDecode = -1;
    long fragDecodeEnd;
  }

  long movieTimescale = 1000, movieDuration, creation;
  final ArrayList<T> traks = new ArrayList<>();
  final HashMap<Integer, T> byId = new HashMap<>();
  boolean fragmented;
  float captureFps = -1;
  final ArrayList<String> keys = new ArrayList<>();

  @Override protected void parse() {
    int o = 0;
    while (o + 8 <= d.length) {
      long size = u32(d, o); int type = s32(d, o + 4); int hdr = 8;
      if (size == 1) { size = u64(d, o + 8); hdr = 16; }
      else if (size == 0) size = d.length - o;
      if (size < hdr) break;
      int end = (int) Math.min(d.length, o + size);
      if (type == fourcc("moov")) moov(o + hdr, end);
      else if (type == fourcc("moof")) moof(o, o + hdr, end);
      o = end;
    }
    boolean video = false, audio = false;
    for (T t : traks) {
      if (t.track == null) continue;
      if (!fragmented || t.track.count() == 0) table(t);
      Track tr = t.track;
      long dur = t.mdhdDuration > 0 && t.timescale > 0 ? t.mdhdDuration * 1000000L / t.timescale : -1;
      if (fragmented && tr.count() > 0) dur = Math.max(dur, t.fragDecodeEnd * 1000000L / t.timescale);
      if (dur <= 0 && movieDuration > 0) dur = movieDuration * 1000000L / movieTimescale;
      tr.durationUs = dur;
      if (tr.mime.startsWith("video/")) {
        video = true;
        if (tr.count() > 0 && dur > 0) tr.format.setInteger(MediaFormat.KEY_FRAME_RATE, (int) ((tr.count() * 1000000L + dur / 2) / dur));
        tr.format.setInteger("frame-count", tr.count());
        int max = tr.maxRawSize();
        tr.format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, max > 0 ? max + 20 : Math.max(t.width, 16) * Math.max(t.height, 16) * 3 / 2);
      } else if (tr.mime.startsWith("audio/")) audio = true;
      tracks.add(tr);
    }
    containerMime = video ? "video/mp4" : audio ? "audio/mp4" : "video/mp4";
    if (creation > 0) {
      long ms = (creation - 2082844800L) * 1000L;
      java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("yyyyMMdd'T'HHmmss.SSS'Z'", java.util.Locale.US);
      f.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
      put(K_DATE, f.format(new java.util.Date(ms)));
    }
    if (captureFps > 0) put(K_CAPTURE_FPS, String.valueOf(captureFps));
    finish();
  }

  interface Each { void box(int type, int body, int end, int start); }
  void each(int o, int end, Each f) {
    while (o + 8 <= end) {
      long size = u32(d, o); int type = s32(d, o + 4); int hdr = 8;
      if (size == 1) { if (o + 16 > end) break; size = u64(d, o + 8); hdr = 16; }
      else if (size == 0) size = end - o;
      if (size < hdr || o + size > end) { if (size < hdr) break; size = end - o; }
      f.box(type, o + hdr, (int) (o + size), o);
      o += (int) size;
    }
  }

  void moov(int o, int end) {
    each(o, end, (type, b, e, s) -> {
      if (type == fourcc("mvhd")) {
        int v = d[b] & 0xff;
        if (v == 1) { creation = u64(d, b + 4); movieTimescale = u32(d, b + 20); movieDuration = u64(d, b + 24); }
        else { creation = u32(d, b + 4); movieTimescale = u32(d, b + 12); movieDuration = u32(d, b + 16); }
        if (movieTimescale <= 0) movieTimescale = 1000;
      } else if (type == fourcc("trak")) trak(b, e);
      else if (type == fourcc("mvex")) {
        fragmented = true;
        each(b, e, (t2, b2, e2, s2) -> {
          if (t2 == fourcc("trex")) {
            T t = byId.get(s32(d, b2 + 4));
            if (t != null) { t.trexDuration = s32(d, b2 + 12); t.trexSize = s32(d, b2 + 16); t.trexFlags = s32(d, b2 + 20); }
            else pendingTrex.add(new int[] {s32(d, b2 + 4), s32(d, b2 + 12), s32(d, b2 + 16), s32(d, b2 + 20)});
          }
        });
      } else if (type == fourcc("udta")) udta(b, e);
      else if (type == fourcc("meta")) meta(b, e);
      else if (type == fourcc("pssh")) pssh(b, e);
    });
    for (int[] x : pendingTrex) { T t = byId.get(x[0]); if (t != null) { t.trexDuration = x[1]; t.trexSize = x[2]; t.trexFlags = x[3]; } }
    pendingTrex.clear();
  }
  final ArrayList<int[]> pendingTrex = new ArrayList<>();

  void pssh(int b, int e) {
    if (b + 24 > e) return;
    int v = d[b] & 0xff;
    String sys = uuid(d, b + 4);
    int p = b + 20;
    if (v > 0) { int k = s32(d, p); p += 4 + 16 * Math.max(0, k); }
    if (p + 4 > e) return;
    int n = s32(d, p);
    byte[] data = slice(d, p + 4, Math.min(n, e - p - 4));
    pssh.put(sys, data);
  }

  void trak(int o, int end) {
    T t = new T();
    each(o, end, (type, b, e, s) -> {
      if (type == fourcc("tkhd")) {
        int v = d[b] & 0xff;
        int p = b + 4 + (v == 1 ? 16 : 8);
        t.id = s32(d, p);
        int m = b + 4 + (v == 1 ? 32 : 20) + 8 + 8;   // the matrix
        int a00 = s32(d, m), a01 = s32(d, m + 4), a10 = s32(d, m + 12), a11 = s32(d, m + 16);
        int one = 0x10000;
        if (a00 == 0 && a01 == one && a10 == -one && a11 == 0) t.rotation = 90;
        else if (a00 == 0 && a01 == -one && a10 == one && a11 == 0) t.rotation = 270;
        else if (a00 == -one && a01 == 0 && a10 == 0 && a11 == -one) t.rotation = 180;
      } else if (type == fourcc("mdia")) mdia(t, b, e);
      else if (type == fourcc("edts")) {
        each(b, e, (t2, b2, e2, s2) -> {
          if (t2 != fourcc("elst")) return;
          int v = d[b2] & 0xff, n = s32(d, b2 + 4), p = b2 + 8;
          for (int i = 0; i < n && i < 2; i++) {
            long dur = v == 1 ? u64(d, p) : u32(d, p);
            long mt = v == 1 ? u64(d, p + 8) : s32(d, p + 4);
            p += v == 1 ? 20 : 12;
            if (mt == -1) { t.emptyEdit = dur; continue; }
            t.mediaTime = Math.max(0, mt);
            break;
          }
        });
      }
    });
    if (t.track != null) {
      t.track.format.setInteger(MediaFormat.KEY_TRACK_ID, t.id);
      if (t.rotation != 0) t.track.format.setInteger(MediaFormat.KEY_ROTATION, t.rotation);
      byId.put(t.id, t);
    }
    traks.add(t);
  }

  void mdia(T t, int o, int end) {
    each(o, end, (type, b, e, s) -> {
      if (type == fourcc("mdhd")) {
        int v = d[b] & 0xff;
        if (v == 1) { t.timescale = u32(d, b + 20); t.mdhdDuration = u64(d, b + 24); }
        else { t.timescale = u32(d, b + 12); t.mdhdDuration = u32(d, b + 16); }
        if (t.timescale <= 0) t.timescale = 1000;
        int lp = b + (v == 1 ? 32 : 20);
        int lang = u16(d, lp);
        if (lang != 0 && lang != 0x7fff) {
          t.language = new String(new char[] {(char) ((lang >> 10 & 31) + 0x60), (char) ((lang >> 5 & 31) + 0x60), (char) ((lang & 31) + 0x60)});
        }
      } else if (type == fourcc("hdlr")) t.handler = fourccString(s32(d, b + 8));
      else if (type == fourcc("minf")) {
        each(b, e, (t2, b2, e2, s2) -> { if (t2 == fourcc("stbl")) stbl(t, b2, e2); });
      }
    });
  }

  void stbl(T t, int o, int end) {
    each(o, end, (type, b, e, s) -> {
      if (type == fourcc("stsd")) stsd(t, b + 8, e);
      else if (type == fourcc("stts")) {
        int n = s32(d, b + 4); t.sttsCount = new int[n]; t.sttsDelta = new int[n];
        for (int i = 0; i < n && b + 8 + i * 8 + 8 <= e; i++) { t.sttsCount[i] = s32(d, b + 8 + i * 8); t.sttsDelta[i] = s32(d, b + 12 + i * 8); }
      } else if (type == fourcc("ctts")) {
        int n = s32(d, b + 4); t.cttsCount = new int[n]; t.cttsOffset = new int[n];
        for (int i = 0; i < n && b + 8 + i * 8 + 8 <= e; i++) { t.cttsCount[i] = s32(d, b + 8 + i * 8); t.cttsOffset[i] = s32(d, b + 12 + i * 8); }
      } else if (type == fourcc("stss")) {
        int n = s32(d, b + 4); t.stss = new int[n];
        for (int i = 0; i < n && b + 8 + i * 4 + 4 <= e; i++) t.stss[i] = s32(d, b + 8 + i * 4);
      } else if (type == fourcc("stsc")) {
        int n = s32(d, b + 4); t.stscFirst = new int[n]; t.stscCount = new int[n];
        for (int i = 0; i < n && b + 8 + i * 12 + 12 <= e; i++) { t.stscFirst[i] = s32(d, b + 8 + i * 12); t.stscCount[i] = s32(d, b + 12 + i * 12); }
      } else if (type == fourcc("stsz")) {
        t.fixedSize = s32(d, b + 4); t.sampleCount = s32(d, b + 8);
        if (t.fixedSize == 0) {
          t.sizes = new int[t.sampleCount];
          for (int i = 0; i < t.sampleCount && b + 12 + i * 4 + 4 <= e; i++) t.sizes[i] = s32(d, b + 12 + i * 4);
        }
      } else if (type == fourcc("stz2")) {
        int field = d[b + 7] & 0xff; t.sampleCount = s32(d, b + 8); t.sizes = new int[t.sampleCount];
        for (int i = 0; i < t.sampleCount; i++) {
          if (field == 4) { int v = d[b + 12 + i / 2] & 0xff; t.sizes[i] = (i & 1) == 0 ? v >> 4 : v & 15; }
          else if (field == 8) t.sizes[i] = d[b + 12 + i] & 0xff;
          else t.sizes[i] = u16(d, b + 12 + i * 2);
        }
      } else if (type == fourcc("stco")) {
        int n = s32(d, b + 4); t.chunks = new long[n];
        for (int i = 0; i < n && b + 8 + i * 4 + 4 <= e; i++) t.chunks[i] = u32(d, b + 8 + i * 4);
      } else if (type == fourcc("co64")) {
        int n = s32(d, b + 4); t.chunks = new long[n];
        for (int i = 0; i < n && b + 8 + i * 8 + 8 <= e; i++) t.chunks[i] = u64(d, b + 8 + i * 8);
      } else if (type == fourcc("senc")) { t.sencData = slice(d, b, e - b); }
      else if (type == fourcc("saiz")) saiz(t, b, e);
      else if (type == fourcc("saio")) saio(t, b, e, 0);
    });
  }

  void saiz(T t, int b, int e) {
    int flags = u24(d, b + 1), p = b + 4;
    if ((flags & 1) != 0) p += 8;
    t.auxDefaultSize = d[p] & 0xff;
    int n = s32(d, p + 1); p += 5;
    if (t.auxDefaultSize == 0) { t.auxSizes = new int[n]; for (int i = 0; i < n && p + i < e; i++) t.auxSizes[i] = d[p + i] & 0xff; }
    else t.auxSizes = new int[0];
    auxCount = n;
  }
  int auxCount;
  void saio(T t, int b, int e, long base) {
    int v = d[b] & 0xff, flags = u24(d, b + 1), p = b + 4;
    if ((flags & 1) != 0) p += 8;
    int n = s32(d, p); p += 4;
    t.auxOffsets = new long[n];
    for (int i = 0; i < n; i++) { t.auxOffsets[i] = base + (v == 0 ? u32(d, p) : u64(d, p)); p += v == 0 ? 4 : 8; }
  }

  void stsd(T t, int o, int end) {
    if (t.track != null) return;
    each(o, end, (type, b, e, s) -> { if (t.track == null) entry(t, type, b, e); });
  }

  static String visualMime(int type) {
    switch (fourccString(type)) {
      case "avc1": case "avc3": return MediaFormat.MIMETYPE_VIDEO_AVC;
      case "hvc1": case "hev1": return MediaFormat.MIMETYPE_VIDEO_HEVC;
      case "dvh1": case "dvhe": case "dvav": case "dva1": return MediaFormat.MIMETYPE_VIDEO_DOLBY_VISION;
      case "av01": return MediaFormat.MIMETYPE_VIDEO_AV1;
      case "vp08": return MediaFormat.MIMETYPE_VIDEO_VP8;
      case "vp09": return MediaFormat.MIMETYPE_VIDEO_VP9;
      case "mp4v": return MediaFormat.MIMETYPE_VIDEO_MPEG4;
      case "s263": case "h263": return MediaFormat.MIMETYPE_VIDEO_H263;
      case "apv1": return "video/apv";
      default: return null;
    }
  }
  static String audioMime(int type) {
    switch (fourccString(type)) {
      case "mp4a": return MediaFormat.MIMETYPE_AUDIO_AAC;
      case "Opus": return MediaFormat.MIMETYPE_AUDIO_OPUS;
      case "fLaC": return MediaFormat.MIMETYPE_AUDIO_FLAC;
      case "samr": return MediaFormat.MIMETYPE_AUDIO_AMR_NB;
      case "sawb": return MediaFormat.MIMETYPE_AUDIO_AMR_WB;
      case "ac-3": return MediaFormat.MIMETYPE_AUDIO_AC3;
      case "ec-3": return MediaFormat.MIMETYPE_AUDIO_EAC3;
      case "ac-4": return MediaFormat.MIMETYPE_AUDIO_AC4;
      case ".mp3": return MediaFormat.MIMETYPE_AUDIO_MPEG;
      case "alac": return "audio/alac";
      case "sowt": case "twos": case "ipcm": case "lpcm": case "raw ": return MediaFormat.MIMETYPE_AUDIO_RAW;
      case "ulaw": return MediaFormat.MIMETYPE_AUDIO_G711_MLAW;
      case "alaw": return MediaFormat.MIMETYPE_AUDIO_G711_ALAW;
      case "mha1": return MediaFormat.MIMETYPE_AUDIO_MPEGH_MHA1;
      case "mhm1": return MediaFormat.MIMETYPE_AUDIO_MPEGH_MHM1;
      case "dtsc": return MediaFormat.MIMETYPE_AUDIO_DTS;
      default: return null;
    }
  }

  void entry(T t, int type, int b, int e) {
    int orig = type;
    if (type == fourcc("encv") || type == fourcc("enca")) {
      // the original format and the encryption scheme from the protection scheme info
      int[] frma = {0};
      each(b + (type == fourcc("encv") ? 78 : 28), e, (t2, b2, e2, s2) -> { if (t2 == fourcc("sinf")) sinf(t, b2, e2, frma); });
      if (frma[0] != 0) orig = frma[0];
      t.encrypted = true;
    }
    String vm = visualMime(orig), am = audioMime(orig);
    if ("vide".equals(t.handler) && vm == null || "soun".equals(t.handler) && am == null) {
      if (vm == null && am == null) { unsupported(t, orig); return; }
    }
    if (vm != null && !"soun".equals(t.handler)) {
      Track tr = t.track = new Track(vm);
      t.width = u16(d, b + 24); t.height = u16(d, b + 26);
      tr.format.setInteger(MediaFormat.KEY_WIDTH, t.width);
      tr.format.setInteger(MediaFormat.KEY_HEIGHT, t.height);
      int[] mime = {0};
      each(b + 78, e, (t2, b2, e2, s2) -> {
        String n = fourccString(t2);
        switch (n) {
          case "avcC": tr.nalLength = avcC(d, b2, e2, tr.format); break;
          case "hvcC": tr.nalLength = hvcC(d, b2, e2, tr.format); break;
          case "av1C": tr.format.setByteBuffer("csd-0", buf(slice(d, b2, e2 - b2))); av1Profile(tr.format, b2, e2); break;
          case "vpcC": {
            tr.format.setByteBuffer("csd-0", buf(slice(d, b2, e2 - b2)));
            if (e2 - b2 >= 6) {
              int[] pl = Codecs.vp9ProfileLevel(d[b2 + 4] & 0xff, d[b2 + 5] & 0xff);
              if (tr.mime.equals(MediaFormat.MIMETYPE_VIDEO_VP9)) { tr.format.setInteger(MediaFormat.KEY_PROFILE, pl[0]); if (pl[1] != 0) tr.format.setInteger(MediaFormat.KEY_LEVEL, pl[1]); }
            }
            break;
          }
          case "esds": esds(t, b2 + 4, e2, true); break;
          case "d263": break;
          case "colr": colr(tr.format, b2, e2); break;
          case "pasp": {
            int h = s32(d, b2), v = s32(d, b2 + 4);
            if (h > 0 && v > 0 && h != v) { tr.format.setInteger("sar-width", h); tr.format.setInteger("sar-height", v); }
            break;
          }
          default:
        }
      });
      if (t.encrypted) cryptoFormat(t);
      if (t.language != null) tr.format.setString(MediaFormat.KEY_LANGUAGE, t.language);
      return;
    }
    if (am != null) {
      Track tr = t.track = new Track(am);
      int version = u16(d, b + 8);
      t.channels = u16(d, b + 16); t.bits = u16(d, b + 18);
      t.sampleRate = (int) (u32(d, b + 24) >>> 16);
      int children = b + 28;
      if (version == 1) children += 16;
      else if (version == 2) {
        children += 36;
        t.sampleRate = (int) Double.longBitsToDouble(u64(d, b + 32));
        t.channels = s32(d, b + 40);
        t.bits = s32(d, b + 48);
      }
      String n0 = fourccString(orig);
      if (am.equals(MediaFormat.MIMETYPE_AUDIO_AMR_NB)) { t.sampleRate = 8000; t.channels = 1; }
      if (am.equals(MediaFormat.MIMETYPE_AUDIO_AMR_WB)) { t.sampleRate = 16000; t.channels = 1; }
      if (am.equals(MediaFormat.MIMETYPE_AUDIO_RAW)) {
        t.pcm = true;
        t.pcmBigEndian = n0.equals("twos");
        if (t.bits == 0) t.bits = 16;
      }
      if (t.sampleRate > 0) tr.format.setInteger(MediaFormat.KEY_SAMPLE_RATE, t.sampleRate);
      if (t.channels > 0) tr.format.setInteger(MediaFormat.KEY_CHANNEL_COUNT, t.channels);
      each(children, e, (t2, b2, e2, s2) -> audioChild(t, t2, b2, e2));
      if (t.pcm) {
        tr.format.setInteger(MediaFormat.KEY_PCM_ENCODING, android.media.AudioFormat.ENCODING_PCM_16BIT);
        if (t.bits != 16 || t.pcmBigEndian) {
          final int bits = t.bits; final boolean be = t.pcmBigEndian;
          Track pcm = new Track(MediaFormat.MIMETYPE_AUDIO_RAW) {
            @Override protected byte[] convert(byte[] src) { return Pcm.to16(src, bits, be, false); }
          };
          for (String k : tr.format.getKeys()) copyKey(tr.format, pcm.format, k);
          t.track = pcm;
        }
      }
      if (t.encrypted) cryptoFormat(t);
      if (t.language != null) t.track.format.setString(MediaFormat.KEY_LANGUAGE, t.language);
      return;
    }
    unsupported(t, orig);
  }
  static void copyKey(MediaFormat from, MediaFormat to, String k) {
    Object v = from.getNumber(k, null);
    if (v instanceof Integer) to.setInteger(k, (Integer) v);
    else if (v instanceof Long) to.setLong(k, (Long) v);
    else if (v instanceof Float) to.setFloat(k, (Float) v);
    else if (from.getString(k, null) != null) to.setString(k, from.getString(k));
    else if (from.getByteBuffer(k, null) != null) to.setByteBuffer(k, from.getByteBuffer(k));
  }

  void unsupported(T t, int type) {
    String n = fourccString(type);
    if (n.equals("tx3g")) { t.track = new Track("text/3gpp-tt"); if (t.language != null) t.track.format.setString(MediaFormat.KEY_LANGUAGE, t.language); }
    else if (n.equals("wvtt")) { t.track = new Track("text/vtt"); if (t.language != null) t.track.format.setString(MediaFormat.KEY_LANGUAGE, t.language); }
    else if (n.equals("c608")) t.track = new Track("text/cea-608");
  }

  void audioChild(T t, int type, int b, int e) {
    Track tr = t.track;
    switch (fourccString(type)) {
      case "esds": esds(t, b + 4, e, false); break;
      case "wave": each(b, e, (t2, b2, e2, s2) -> { if (t2 == fourcc("esds")) esds(t, b2 + 4, e2, false); }); break;
      case "dOps": opusFormat(tr.format, opusHead(d, b, e), 80000000L); break;
      case "dfLa": {
        // fLaC + the metadata blocks (the first marked as the last when it is the only one)
        byte[] blocks = slice(d, b + 4, e - b - 4);
        tr.format.setByteBuffer("csd-0", buf(concat(new byte[] {'f', 'L', 'a', 'C'}, blocks)));
        if (blocks.length >= 4 + 18) {
          int sr = (blocks[14] & 0xff) << 12 | (blocks[15] & 0xff) << 4 | (blocks[16] & 0xff) >> 4;
          int ch = ((blocks[16] & 0xff) >> 1 & 7) + 1, bps = ((blocks[16] & 1) << 4 | (blocks[17] & 0xff) >> 4) + 1;
          tr.format.setInteger(MediaFormat.KEY_SAMPLE_RATE, sr);
          tr.format.setInteger(MediaFormat.KEY_CHANNEL_COUNT, ch);
          tr.format.setInteger("bits-per-sample", bps);
        }
        break;
      }
      case "alac": tr.format.setByteBuffer("csd-0", buf(slice(d, b + 4, e - b - 4))); break;
      case "pcmC": t.pcmBigEndian = (d[b + 4] & 1) == 0; t.bits = d[b + 5] & 0xff; break;
      case "dac3": case "dec3": case "dac4": break;
      case "btrt": tr.format.setInteger(MediaFormat.KEY_BIT_RATE, s32(d, b + 8)); break;
      default:
    }
  }

  void colr(MediaFormat f, int b, int e) {
    if (e - b < 11 || tag(d, b) != fourcc("nclx")) return;
    int prim = u16(d, b + 4), trans = u16(d, b + 6), matrix = u16(d, b + 8);
    boolean full = (d[b + 10] & 0x80) != 0;
    f.setInteger(MediaFormat.KEY_COLOR_RANGE, full ? MediaFormat.COLOR_RANGE_FULL : MediaFormat.COLOR_RANGE_LIMITED);
    int std = prim == 1 ? MediaFormat.COLOR_STANDARD_BT709 : prim == 9 ? MediaFormat.COLOR_STANDARD_BT2020
        : prim == 5 ? MediaFormat.COLOR_STANDARD_BT601_PAL : prim == 6 ? MediaFormat.COLOR_STANDARD_BT601_NTSC : 0;
    if (std != 0) f.setInteger(MediaFormat.KEY_COLOR_STANDARD, std);
    int tr = trans == 16 ? MediaFormat.COLOR_TRANSFER_ST2084 : trans == 18 ? MediaFormat.COLOR_TRANSFER_HLG
        : trans == 8 ? MediaFormat.COLOR_TRANSFER_LINEAR : trans == 1 || trans == 6 || trans == 14 || trans == 15 ? MediaFormat.COLOR_TRANSFER_SDR_VIDEO : 0;
    if (tr != 0) f.setInteger(MediaFormat.KEY_COLOR_TRANSFER, tr);
  }

  void av1Profile(MediaFormat f, int b, int e) {
    if (e - b < 4) return;
    int seqProfile = (d[b + 1] & 0xff) >> 5, level = d[b + 1] & 0x1f;
    boolean high = (d[b + 2] & 0x40) != 0;
    int[] pl = Codecs.av1ProfileLevel(seqProfile, level, high);
    if (pl != null) { f.setInteger(MediaFormat.KEY_PROFILE, pl[0]); if (pl[1] != 0) f.setInteger(MediaFormat.KEY_LEVEL, pl[1]); }
  }

  /** an ES descriptor: the object type and the decoder-specific info */
  void esds(T t, int o, int end, boolean video) {
    Track tr = t.track;
    int[] p = {o};
    int tagEs = d[p[0]++] & 0xff;
    if (tagEs != 3) return;
    descLen(p);
    p[0] += 2;
    int flags = d[p[0]++] & 0xff;
    if ((flags & 0x80) != 0) p[0] += 2;
    if ((flags & 0x40) != 0) p[0] += 1 + (d[p[0]] & 0xff);
    if ((flags & 0x20) != 0) p[0] += 2;
    if (p[0] >= end || (d[p[0]++] & 0xff) != 4) return;
    descLen(p);
    int ot = d[p[0]] & 0xff;
    long avgBitrate = u32(d, p[0] + 9);
    p[0] += 13;
    byte[] dsi = null;
    if (p[0] < end && (d[p[0]] & 0xff) == 5) {
      p[0]++;
      int n = descLen(p);
      dsi = slice(d, p[0], Math.min(n, end - p[0]));
    }
    if (!video) {
      if (ot == 0x69 || ot == 0x6b) { setMime(t, MediaFormat.MIMETYPE_AUDIO_MPEG); return; }
      if (ot == 0xa5) { setMime(t, MediaFormat.MIMETYPE_AUDIO_AC3); return; }
      if (ot == 0xa6) { setMime(t, MediaFormat.MIMETYPE_AUDIO_EAC3); return; }
      if (ot == 0xad) { setMime(t, MediaFormat.MIMETYPE_AUDIO_OPUS); return; }
      if (dsi != null && dsi.length >= 2) aacFormat(tr.format, dsi);
      if (avgBitrate > 0) tr.format.setInteger(MediaFormat.KEY_BIT_RATE, (int) avgBitrate);
    } else if (dsi != null) {
      tr.format.setByteBuffer("csd-0", buf(dsi));
    }
  }
  void setMime(T t, String mime) { t.track.mime = mime; t.track.format.setString(MediaFormat.KEY_MIME, mime); }
  int descLen(int[] p) {
    int n = 0;
    for (int i = 0; i < 4; i++) { int b = d[p[0]++] & 0xff; n = n << 7 | b & 0x7f; if ((b & 0x80) == 0) break; }
    return n;
  }

  void sinf(T t, int o, int end, int[] frma) {
    each(o, end, (type, b, e, s) -> {
      if (type == fourcc("frma")) frma[0] = s32(d, b);
      else if (type == fourcc("schm")) t.scheme = s32(d, b + 4);
      else if (type == fourcc("schi")) {
        each(b, e, (t2, b2, e2, s2) -> {
          if (t2 != fourcc("tenc")) return;
          int v = d[b2] & 0xff;
          if (v > 0) { t.cryptBlocks = (d[b2 + 5] & 0xff) >> 4; t.skipBlocks = d[b2 + 5] & 15; }
          t.ivSize = d[b2 + 7] & 0xff;
          t.kid = slice(d, b2 + 8, 16);
          if (d[b2 + 6] != 0 && t.ivSize == 0 && b2 + 25 <= e2) {
            int n = d[b2 + 24] & 0xff;
            t.constantIv = slice(d, b2 + 25, n);
          }
        });
      }
    });
  }
  void cryptoFormat(T t) {
    MediaFormat f = t.track.format;
    boolean cbc = t.scheme == fourcc("cbcs") || t.scheme == fourcc("cbc1");
    f.setInteger("crypto-mode", cbc ? 2 : 1);
    if (t.kid != null) f.setByteBuffer("crypto-key", buf(t.kid));
    f.setInteger("crypto-default-iv-size", t.ivSize);
    if (t.constantIv != null) f.setByteBuffer("crypto-iv", buf(t.constantIv));
    if (cbc) { f.setInteger("crypto-encrypted-byte-block", t.cryptBlocks); f.setInteger("crypto-skip-byte-block", t.skipBlocks); }
  }

  /** the sample table: offsets from chunks, times from stts and ctts shifted by the edit list */
  void table(T t) {
    Track tr = t.track;
    int n = t.sampleCount;
    if (n == 0 || t.chunks == null || t.stscFirst == null) return;
    // decode times
    long[] dts = new long[n];
    long acc = 0; int s = 0;
    if (t.sttsCount != null) for (int i = 0; i < t.sttsCount.length && s < n; i++) for (int k = 0; k < t.sttsCount[i] && s < n; k++) { dts[s++] = acc; acc += t.sttsDelta[i]; }
    while (s < n) dts[s++] = acc;
    int[] ct = new int[n];
    if (t.cttsCount != null) { s = 0; for (int i = 0; i < t.cttsCount.length && s < n; i++) for (int k = 0; k < t.cttsCount[i] && s < n; k++) ct[s++] = t.cttsOffset[i]; }
    boolean[] sync = null;
    if (t.stss != null) { sync = new boolean[n]; for (int x : t.stss) if (x >= 1 && x <= n) sync[x - 1] = true; }
    long shift = t.emptyEdit * t.timescale / movieTimescale - t.mediaTime;
    // samples per chunk
    CryptoSample[] crypto = t.encrypted ? new CryptoSample[n] : null;
    s = 0;
    int nc = t.chunks.length;
    for (int c = 0; c < nc && s < n; c++) {
      int per = 0;
      for (int i = t.stscFirst.length - 1; i >= 0; i--) if (t.stscFirst[i] <= c + 1) { per = t.stscCount[i]; break; }
      long off = t.chunks[c];
      if (t.pcm && t.fixedSize > 0 && t.fixedSize <= 64) {
        // a PCM chunk is one sample
        int k = Math.min(per, n - s);
        long time = (dts[s] + ct[s] + shift) * 1000000L / t.timescale;
        tr.add(off, k * t.fixedSize, time, SYNC);
        s += k;
        continue;
      }
      for (int k = 0; k < per && s < n; k++, s++) {
        int size = t.fixedSize > 0 ? t.fixedSize : t.sizes != null && s < t.sizes.length ? t.sizes[s] : 0;
        long time = (dts[s] + ct[s] + shift) * 1000000L / t.timescale;
        int f = sync == null || sync[s] ? SYNC : 0;
        if (t.encrypted) f |= ENCRYPTED;
        tr.add(off, size, time, f);
        off += size;
      }
    }
    if (t.encrypted) {
      tr.crypto = new CryptoSample[tr.count()];
      if (t.sencData != null) senc(t, tr, 0, t.sencData, 0);
      else if (t.auxOffsets != null) aux(t, tr, 0, tr.count());
    }
  }

  /** a senc box's per-sample IVs and subsamples, for the track's samples from first */
  void senc(T t, Track tr, int first, byte[] b, int o) {
    int flags = u24(b, o + 1), n = s32(b, o + 4), p = o + 8;
    for (int i = 0; i < n && first + i < tr.count(); i++) {
      CryptoSample c = new CryptoSample();
      c.keyId = t.kid; c.mode = t.scheme == fourcc("cbcs") || t.scheme == fourcc("cbc1") ? 2 : 1;
      c.cryptBlocks = t.cryptBlocks; c.skipBlocks = t.skipBlocks;
      c.iv = new byte[16];
      if (t.ivSize > 0) { System.arraycopy(b, p, c.iv, 0, Math.min(t.ivSize, b.length - p)); p += t.ivSize; }
      else if (t.constantIv != null) System.arraycopy(t.constantIv, 0, c.iv, 0, Math.min(16, t.constantIv.length));
      if ((flags & 2) != 0 && p + 2 <= b.length) {
        int sub = u16(b, p); p += 2;
        c.clear = new int[sub]; c.encrypted = new int[sub];
        for (int k = 0; k < sub && p + 6 <= b.length; k++) { c.clear[k] = u16(b, p); c.encrypted[k] = s32(b, p + 2); p += 6; }
      } else {
        c.clear = new int[] {0}; c.encrypted = new int[] {tr.rawSize(first + i)};
      }
      tr.crypto[first + i] = c;
    }
  }
  /** the sample auxiliary information (saiz/saio) read as a senc box */
  void aux(T t, Track tr, int first, int count) {
    if (t.auxOffsets == null || t.auxOffsets.length == 0) return;
    long p = t.auxOffsets[0];
    for (int i = 0; i < count; i++) {
      int size = t.auxDefaultSize > 0 ? t.auxDefaultSize : t.auxSizes != null && i < t.auxSizes.length ? t.auxSizes[i] : 0;
      if (size <= 0 || p + size > d.length) break;
      byte[] one = new byte[8 + size];
      one[3] = (byte) (size > t.ivSize ? 2 : 0);
      one[7] = 1;
      System.arraycopy(d, (int) p, one, 8, size);
      senc(t, tr, first + i, one, 0);
      p += size;
    }
  }

  // ------------------------------------------------------------------ fragments
  void moof(int start, int o, int end) {
    each(o, end, (type, b, e, s) -> { if (type == fourcc("traf")) traf(start, b, e); });
  }
  void traf(int moofStart, int o, int end) {
    int[] tf = new int[8];   // id, flags, desc, duration, size, sampleFlags
    long[] base = {moofStart, -1};
    T[] cur = new T[1];
    int[] firstSample = {-1};
    byte[][] senc = {null};
    int[] auxState = {0};
    each(o, end, (type, b, e, s) -> {
      if (type == fourcc("tfhd")) {
        int flags = u24(d, b + 1), p = b + 8;
        T t = byId.get(s32(d, b + 4));
        cur[0] = t;
        if (t == null) return;
        if (t.track != null && firstSample[0] < 0) firstSample[0] = t.track.count();
        tf[3] = t.trexDuration; tf[4] = t.trexSize; tf[5] = t.trexFlags;
        if ((flags & 1) != 0) { base[0] = u64(d, p); p += 8; }
        else if ((flags & 0x20000) != 0) base[0] = moofStart;
        if ((flags & 2) != 0) p += 4;
        if ((flags & 8) != 0) { tf[3] = s32(d, p); p += 4; }
        if ((flags & 0x10) != 0) { tf[4] = s32(d, p); p += 4; }
        if ((flags & 0x20) != 0) { tf[5] = s32(d, p); }
      } else if (type == fourcc("tfdt")) {
        if (cur[0] != null) cur[0].nextDecode = (d[b] & 0xff) == 1 ? u64(d, b + 4) : u32(d, b + 4);
      } else if (type == fourcc("trun")) {
        T t = cur[0];
        if (t == null || t.track == null) return;
        int flags = u24(d, b + 1), n = s32(d, b + 4), p = b + 8;
        long dataOff = base[0];
        if ((flags & 1) != 0) { dataOff = base[0] + s32(d, p); p += 4; }
        else if (base[1] >= 0) dataOff = base[1];
        int first = -1;
        if ((flags & 4) != 0) { first = s32(d, p); p += 4; }
        long shift = t.emptyEdit * t.timescale / movieTimescale - t.mediaTime;
        if (t.nextDecode < 0) t.nextDecode = 0;
        for (int i = 0; i < n; i++) {
          int dur = tf[3], size = tf[4], sf = i == 0 && first >= 0 ? first : tf[5], cto = 0;
          if ((flags & 0x100) != 0) { dur = s32(d, p); p += 4; }
          if ((flags & 0x200) != 0) { size = s32(d, p); p += 4; }
          if ((flags & 0x400) != 0) { sf = s32(d, p); p += 4; }
          if ((flags & 0x800) != 0) { cto = s32(d, p); p += 4; }
          long time = (t.nextDecode + cto + shift) * 1000000L / t.timescale;
          boolean sync = (sf & 0x10000) == 0 && ((sf >> 24) & 3) != 1;
          int f = (sync ? SYNC : 0) | (t.encrypted ? ENCRYPTED : 0);
          t.track.add(dataOff, size, time, f);
          dataOff += size;
          t.nextDecode += dur;
        }
        t.fragDecodeEnd = Math.max(t.fragDecodeEnd, t.nextDecode);
        base[1] = dataOff;
      } else if (type == fourcc("senc")) senc[0] = slice(d, b, e - b);
      else if (type == fourcc("saiz") && cur[0] != null) { saiz(cur[0], b, e); auxState[0] = 1; }
      else if (type == fourcc("saio") && cur[0] != null) saio(cur[0], b, e, moofStart - 0);
    });
    T t = cur[0];
    if (t != null && t.track != null && t.encrypted && firstSample[0] >= 0) {
      Track tr = t.track;
      CryptoSample[] old = tr.crypto;
      tr.crypto = new CryptoSample[tr.count()];
      if (old != null) System.arraycopy(old, 0, tr.crypto, 0, Math.min(old.length, tr.crypto.length));
      if (senc[0] != null) senc(t, tr, firstSample[0], senc[0], 0);
      else if (auxState[0] == 1 && t.auxOffsets != null) aux(t, tr, firstSample[0], tr.count() - firstSample[0]);
    }
  }

  // ------------------------------------------------------------------ metadata
  void udta(int o, int end) {
    each(o, end, (type, b, e, s) -> {
      String n = fourccString(type);
      if (type == fourcc("meta")) meta(b, e);
      else if (n.equals("©xyz")) {
        int len = u16(d, b);
        put(K_LOCATION, new String(d, b + 4, Math.min(len, e - b - 4), java.nio.charset.StandardCharsets.UTF_8));
      } else if (n.equals("titl") || n.equals("perf") || n.equals("auth") || n.equals("gnre") || n.equals("albm") || n.equals("yrrc")) {
        if (n.equals("yrrc")) { put(K_YEAR, String.valueOf(u16(d, b + 4))); return; }
        int p = b + 6;
        String v = p < e ? utf8or16(d, p, e - p) : null;
        switch (n) {
          case "titl": put(K_TITLE, v); break;
          case "perf": put(K_ARTIST, v); break;
          case "auth": put(K_AUTHOR, v); break;
          case "gnre": put(K_GENRE, v); break;
          case "albm": put(K_ALBUM, v); break;
          default:
        }
      }
    });
  }
  static String utf8or16(byte[] d, int o, int n) {
    if (n >= 2 && (d[o] & 0xff) == 0xfe && (d[o + 1] & 0xff) == 0xff) return new String(d, o, n, java.nio.charset.StandardCharsets.UTF_16).replace("\0", "");
    int e = o; while (e < o + n && d[e] != 0) e++;
    return new String(d, o, e - o, java.nio.charset.StandardCharsets.UTF_8);
  }

  void meta(int o, int end) {
    // a full box in ISO files; a plain container in QuickTime ones
    int start = o;
    if (o + 8 <= end && tag(d, o + 4) != fourcc("hdlr")) start = o + 4;
    each(start, end, (type, b, e, s) -> {
      if (type == fourcc("keys")) {
        int n = s32(d, b + 4), p = b + 8;
        keys.clear();
        for (int i = 0; i < n && p + 8 <= e; i++) { int sz = s32(d, p); keys.add(new String(d, p + 8, Math.max(0, sz - 8), java.nio.charset.StandardCharsets.UTF_8)); p += sz; }
      } else if (type == fourcc("ilst")) ilst(b, e);
    });
  }

  void ilst(int o, int end) {
    each(o, end, (type, b, e, s) -> {
      int[] dataBox = {-1, -1, -1};
      each(b, e, (t2, b2, e2, s2) -> { if (t2 == fourcc("data") && dataBox[0] < 0) { dataBox[0] = b2; dataBox[1] = e2; dataBox[2] = s32(d, b2) & 0xffffff; } });
      if (dataBox[0] < 0) return;
      int p = dataBox[0] + 8, q = dataBox[1], kind = dataBox[2];
      if (type > 0 && type <= keys.size()) {
        String key = keys.get(type - 1);
        if (key.equals("com.android.capture.fps") && q - p >= 4) captureFps = kind == 23 ? Float.intBitsToFloat(s32(d, p)) : (float) Double.longBitsToDouble(u64(d, p));
        return;
      }
      String n = fourccString(type);
      String text = kind == 1 ? new String(d, p, q - p, java.nio.charset.StandardCharsets.UTF_8) : null;
      switch (n) {
        case "©nam": put(K_TITLE, text); break;
        case "©ART": put(K_ARTIST, text); break;
        case "aART": put(K_ALBUMARTIST, text); break;
        case "©alb": put(K_ALBUM, text); break;
        case "©wrt": put(K_COMPOSER, text); break;
        case "©aut": put(K_AUTHOR, text); break;
        case "©day": if (text != null) { put(K_YEAR, text.length() > 4 ? text.substring(0, 4) : text); if (text.length() > 4) put(K_DATE, text); } break;
        case "©gen": put(K_GENRE, text); break;
        case "gnre": if (q - p >= 2 && u16(d, p) > 0) put(K_GENRE, String.valueOf(u16(d, p) - 1)); break;   // named by the retriever
        case "trkn": case "disk":
          if (q - p >= 6) {
            int num = u16(d, p + 2), tot = u16(d, p + 4);
            put(n.equals("trkn") ? K_TRACK : K_DISC, tot > 0 ? num + "/" + tot : String.valueOf(num));
          }
          break;
        case "cpil": if (q - p >= 1) put(K_COMPILATION, String.valueOf(d[p] & 0xff)); break;
        case "covr": if (picture == null && q > p) picture = slice(d, p, q - p); break;
        case "©xyz": put(K_LOCATION, text); break;
        default:
      }
    });
  }
}
