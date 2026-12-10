package a2w.media;

import android.media.MediaFormat;

/** ADTS AAC streams: the frames without their headers, the first header as the AudioSpecificConfig (csd-0). */
final class AdtsDemux extends Demux {
  final int start;
  AdtsDemux(byte[] d, int id3) { super(d); start = id3; }

  /** a header's [frame size, header size, object type, sample rate index, channels, raw data blocks], or null */
  static int[] header(byte[] d, int o) {
    if (o + 7 > d.length || (d[o] & 0xff) != 0xff || (d[o + 1] & 0xf6) != 0xf0) return null;
    boolean crc = (d[o + 1] & 1) == 0;
    int profile = (d[o + 2] & 0xff) >> 6, sfi = (d[o + 2] >> 2) & 15;
    int ch = (d[o + 2] & 1) << 2 | (d[o + 3] & 0xff) >> 6;
    int len = (d[o + 3] & 3) << 11 | (d[o + 4] & 0xff) << 3 | (d[o + 5] & 0xff) >> 5;
    int blocks = (d[o + 6] & 3) + 1;
    int hdr = crc ? 9 : 7;
    if (sfi >= RATES.length || len < hdr) return null;
    return new int[] {len, hdr, profile + 1, sfi, ch, blocks};
  }

  static boolean sniff(byte[] d, int o) {
    int[] h = header(d, o);
    if (h == null) return false;
    int[] g = header(d, o + h[0]);
    return g != null || o + h[0] >= d.length;
  }

  @Override protected void parse() {
    readId3(0);
    int[] first = header(d, start);
    if (first == null) return;
    Track t = new Track(MediaFormat.MIMETYPE_AUDIO_AAC);
    int rate = RATES[first[3]];
    aacFormat(t.format, aacConfigBytes(first[2], rate, first[4]));
    t.format.setInteger("is-adts", 0);
    int p = start;
    long frames = 0;
    while (p + 7 <= d.length) {
      int[] h = header(d, p);
      if (h == null) { p++; continue; }
      int len = Math.min(h[0], d.length - p);
      t.add(p + h[1], len - h[1], frames * 1024 * 1000000L / rate, SYNC);
      frames += h[5];
      p += h[0];
    }
    t.durationUs = frames * 1024 * 1000000L / rate;
    tracks.add(t);
    containerMime = "audio/aac-adts";
    finish();
    t.format.removeKey("is-adts");
  }
}
