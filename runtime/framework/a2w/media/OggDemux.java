package a2w.media;

import android.media.MediaFormat;
import java.util.ArrayList;

/**
 * Ogg files (RFC 3533) with a Vorbis or Opus stream (the first one, as the platform's extractor reads): packets put
 * together across pages, their times from the pages' granule positions and the packets' own durations, the comment
 * header as metadata (ANDROID_LOOP included).
 */
final class OggDemux extends Demux {
  OggDemux(byte[] d) { super(d); }

  static final class Packet { int off, len; byte[] own; int page; boolean firstInPage; }
  static final class Page { long granule; int lastPacket = -1; boolean eos; }

  @Override protected void parse() {
    int serial = 0; boolean have = false;
    ArrayList<Packet> packets = new ArrayList<>();
    ArrayList<Page> pages = new ArrayList<>();
    java.io.ByteArrayOutputStream partial = null;
    int partialStart = -1;
    int p = 0;
    while (p + 27 <= d.length) {
      if (!startsWith(d, p, "OggS")) { p++; continue; }
      int type = d[p + 5] & 0xff;
      long granule = le64(d, p + 6);
      int sn = le32(d, p + 14), segs = d[p + 26] & 0xff;
      int body = p + 27 + segs;
      if (body > d.length) break;
      int size = 0; for (int i = 0; i < segs; i++) size += d[p + 27 + i] & 0xff;
      if (!have) { serial = sn; have = true; }
      if (sn != serial) { p = body + size; continue; }
      Page pg = new Page(); pg.granule = granule; pg.eos = (type & 4) != 0;
      int pageIndex = pages.size();
      pages.add(pg);
      if ((type & 1) == 0) { partial = null; partialStart = -1; }
      int q = body, start = body, run = 0;
      boolean first = true;
      for (int i = 0; i < segs; i++) {
        int l = d[p + 27 + i] & 0xff;
        run += l; q += l;
        if (l == 255) continue;
        Packet k = new Packet();
        k.page = pageIndex;
        if (partial != null) { partial.write(d, start, Math.min(run, d.length - start)); k.own = partial.toByteArray(); k.len = k.own.length; k.off = partialStart; partial = null; }
        else { k.off = start; k.len = Math.min(run, d.length - start); }
        k.firstInPage = first; first = false;
        packets.add(k);
        pg.lastPacket = packets.size() - 1;
        start = q; run = 0;
      }
      if (run > 0) {   // continues on the next page
        if (partial == null) { partial = new java.io.ByteArrayOutputStream(); partialStart = start; }
        partial.write(d, start, Math.min(run, d.length - start));
      }
      p = body + size;
    }
    if (packets.isEmpty()) return;
    byte[] head = bytes(packets.get(0));
    if (startsWith(head, 0, "\u0001vorbis")) vorbis(packets, pages);
    else if (startsWith(head, 0, "OpusHead")) opus(packets, pages);
    containerMime = "application/ogg";
    finish();
  }

  byte[] bytes(Packet k) { return k.own != null ? k.own : slice(d, k.off, k.len); }
  void add(Track t, Packet k, long timeUs) {
    if (k.own != null) t.addOwn(k.own, timeUs, SYNC); else t.add(k.off, k.len, timeUs, SYNC);
  }

  void vorbis(ArrayList<Packet> packets, ArrayList<Page> pages) {
    if (packets.size() < 3) return;
    byte[] id = bytes(packets.get(0)), comment = bytes(packets.get(1)), setup = bytes(packets.get(2));
    int[] info = vorbisId(id);
    if (info == null) return;
    if (startsWith(comment, 0, "\u0003vorbis")) readVorbisComments(comment, 7);
    boolean[] modes = vorbisModes(setup, info[1]);
    Track t = new Track(MediaFormat.MIMETYPE_AUDIO_VORBIS);
    t.vorbis = true;
    t.format.setByteBuffer("csd-0", buf(id));
    t.format.setByteBuffer("csd-1", buf(setup));
    t.format.setInteger(MediaFormat.KEY_SAMPLE_RATE, info[0]);
    t.format.setInteger(MediaFormat.KEY_CHANNEL_COUNT, info[1]);
    if (info[2] > 0) t.format.setInteger(MediaFormat.KEY_BIT_RATE, info[2]);
    int n = packets.size() - 3;
    long[] dur = new long[n];
    int prev = 0;
    for (int i = 0; i < n; i++) {
      Packet k = packets.get(i + 3);
      byte[] src = k.own != null ? k.own : d;
      int off = k.own != null ? 0 : k.off;
      int bs = vorbisBlock(src, off, k.len, modes, info[3], info[4]);
      dur[i] = prev == 0 || bs == 0 ? 0 : (prev + bs) / 4;
      if (bs != 0) prev = bs;
    }
    timed(t, packets, pages, 3, dur, info[0], 0);
    tracks.add(t);
  }

  void opus(ArrayList<Packet> packets, ArrayList<Page> pages) {
    byte[] head = bytes(packets.get(0));
    if (head.length < 19) return;
    Track t = new Track(MediaFormat.MIMETYPE_AUDIO_OPUS);
    opusFormat(t.format, head, 80000000L);
    int pre = le16(head, 10);
    int first = 1;
    if (packets.size() > 1) {
      byte[] tags = bytes(packets.get(1));
      if (startsWith(tags, 0, "OpusTags")) { readVorbisComments(tags, 8); first = 2; }
    }
    int n = packets.size() - first;
    long[] dur = new long[Math.max(0, n)];
    for (int i = 0; i < n; i++) {
      Packet k = packets.get(i + first);
      byte[] src = k.own != null ? k.own : d;
      dur[i] = opusSamples(src, k.own != null ? 0 : k.off, k.len);
    }
    timed(t, packets, pages, first, dur, 48000, pre);
    tracks.add(t);
  }

  /** packet times from the first page that ends a packet with a granule position, counted back by durations */
  void timed(Track t, ArrayList<Packet> packets, ArrayList<Page> pages, int first, long[] dur, int rate, int preSkip) {
    int n = dur.length;
    long[] after = new long[n];
    long acc = 0;
    for (int i = 0; i < n; i++) { acc += dur[i]; after[i] = acc; }
    long offset = 0;
    // the first page that ends a packet tells where the stream starts (the last page's may be short: end trimming)
    for (Page pg : pages) {
      if (pg.granule >= 0 && pg.lastPacket >= first && !pg.eos) { offset = pg.granule - after[pg.lastPacket - first]; break; }
    }
    if (offset < 0 && preSkip == 0) offset = 0;
    t.validSamples = new int[Math.max(64, n)];
    long lastGranule = 0;
    long prevGranule = 0;
    int lastPage = -1;
    for (int i = 0; i < n; i++) {
      Packet k = packets.get(i + first);
      long startPos = (i == 0 ? 0 : after[i - 1]) + offset - preSkip;
      long timeUs = Math.max(0, startPos) * 1000000L / rate;
      add(t, k, timeUs);
      int idx = t.count() - 1;
      if (t.validSamples.length <= idx) t.validSamples = java.util.Arrays.copyOf(t.validSamples, idx * 2 + 2);
      t.validSamples[idx] = -1;
      if (k.page != lastPage) {
        Page pg = pages.get(k.page);
        if (k.firstInPage && pg.granule >= 0) {
          long prevG = prevGranule;
          for (int q = k.page - 1; q >= 0; q--) if (pages.get(q).granule >= 0 && pages.get(q).lastPacket >= first) { prevG = pages.get(q).granule; break; }
          t.validSamples[idx] = (int) Math.max(0, pg.granule - prevG);
        }
        lastPage = k.page;
      }
    }
    for (Page pg : pages) if (pg.granule > 0) lastGranule = Math.max(lastGranule, pg.granule);
    t.durationUs = Math.max(0, lastGranule - preSkip) * 1000000L / rate;
    if (!t.vorbis) t.validSamples = null;
    if (t.vorbis && t.validSamples.length < t.off.length) t.validSamples = java.util.Arrays.copyOf(t.validSamples, t.off.length);
  }
}
