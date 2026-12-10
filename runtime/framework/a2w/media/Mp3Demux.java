package a2w.media;

import android.media.MediaFormat;

/**
 * MPEG audio files (layers I-III): one sample per frame, the Xing or Info frame left out (its LAME tag gives the
 * encoder delay and padding), ID3v2 and ID3v1 tags as metadata.
 */
final class Mp3Demux extends Demux {
  final int start;
  Mp3Demux(byte[] d, int id3) { super(d); start = id3; }

  static final int[][] BITRATES = {
      {0, 32, 64, 96, 128, 160, 192, 224, 256, 288, 320, 352, 384, 416, 448},   // MPEG-1 layer I
      {0, 32, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 384},      // MPEG-1 layer II
      {0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320},       // MPEG-1 layer III
      {0, 32, 48, 56, 64, 80, 96, 112, 128, 144, 160, 176, 192, 224, 256},      // MPEG-2/2.5 layer I
      {0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160}};          // MPEG-2/2.5 layers II and III
  static final int[][] RATES = {{11025, 12000, 8000}, null, {22050, 24000, 16000}, {44100, 48000, 32000}};

  /** a frame header's [size, sample rate, channels, samples per frame, bitrate (kbit/s), layer], or null */
  static int[] header(byte[] d, int o) {
    if (o + 4 > d.length) return null;
    int b1 = d[o + 1] & 0xff, b2 = d[o + 2] & 0xff, b3 = d[o + 3] & 0xff;
    if ((d[o] & 0xff) != 0xff || (b1 & 0xe0) != 0xe0) return null;
    int ver = b1 >> 3 & 3, layer = 4 - (b1 >> 1 & 3), bi = b2 >> 4, si = b2 >> 2 & 3, pad = b2 >> 1 & 1;
    if (ver == 1 || layer == 4 || bi == 0 || bi == 15 || si == 3) return null;
    int rate = RATES[ver][si];
    int table = ver == 3 ? layer - 1 : layer == 1 ? 3 : 4;
    int br = BITRATES[table][bi];
    int size, spf;
    if (layer == 1) { size = (12 * br * 1000 / rate + pad) * 4; spf = 384; }
    else if (layer == 2 || ver == 3) { size = 144 * br * 1000 / rate + pad; spf = 1152; }
    else { size = 72 * br * 1000 / rate + pad; spf = 576; }
    return new int[] {size, rate, (b3 >> 6) == 3 ? 1 : 2, spf, br, layer, ver};
  }

  static boolean sniff(byte[] d, int o) {
    for (int p = o; p < Math.min(d.length - 4, o + 8192); p++) {
      int[] h = header(d, p);
      if (h == null) continue;
      int q = p + h[0], ok = 0;
      for (int k = 0; k < 3; k++) {
        int[] g = header(d, q);
        if (g == null || g[1] != h[1] || g[5] != h[5]) break;
        ok++; q += g[0];
        if (q >= d.length) { ok = 3; break; }
      }
      if (ok >= 2 || ok >= 1 && q >= d.length) return true;
    }
    return false;
  }

  @Override protected void parse() {
    readId3(0);
    int p = start;
    int[] first = null;
    while (p + 4 <= d.length) {
      int[] h = header(d, p);
      if (h != null) { int[] g = header(d, p + h[0]); if (g != null || p + h[0] >= d.length) { first = h; break; } }
      p++;
    }
    if (first == null) return;
    String mime = first[5] == 3 ? MediaFormat.MIMETYPE_AUDIO_MPEG : first[5] == 2 ? "audio/mpeg-L2" : "audio/mpeg-L1";
    Track t = new Track(mime);
    t.format.setInteger(MediaFormat.KEY_SAMPLE_RATE, first[1]);
    t.format.setInteger(MediaFormat.KEY_CHANNEL_COUNT, first[2]);
    t.format.setInteger(MediaFormat.KEY_BIT_RATE, first[4] * 1000);
    // the Xing/Info frame (or VBRI): frame count and the LAME tag's delay and padding
    int side = first[6] == 3 ? (first[2] == 1 ? 17 : 32) : (first[2] == 1 ? 9 : 17);
    int x = p + 4 + side;
    long xingFrames = -1;
    boolean skipFirst = false;
    if (x + 8 <= d.length && (startsWith(d, x, "Xing") || startsWith(d, x, "Info"))) {
      skipFirst = true;
      int flags = s32(d, x + 4), q = x + 8;
      if ((flags & 1) != 0) { xingFrames = u32(d, q); q += 4; }
      if ((flags & 2) != 0) q += 4;
      if ((flags & 4) != 0) q += 100;
      if ((flags & 8) != 0) q += 4;
      if (q + 24 <= d.length && (startsWith(d, q, "LAME") || startsWith(d, q, "Lavf") || startsWith(d, q, "Lavc"))) {
        int delay = (d[q + 21] & 0xff) << 4 | (d[q + 22] & 0xff) >> 4, padding = (d[q + 22] & 0x0f) << 8 | d[q + 23] & 0xff;
        if (delay != 0 || padding != 0) { t.format.setInteger(MediaFormat.KEY_ENCODER_DELAY, delay); t.format.setInteger(MediaFormat.KEY_ENCODER_PADDING, padding); }
      }
    } else if (p + 36 + 18 <= d.length && startsWith(d, p + 36, "VBRI")) {
      skipFirst = true;
      xingFrames = u32(d, p + 36 + 14);
    }
    long samples = 0;
    int n = 0;
    while (p + 4 <= d.length) {
      int[] h = header(d, p);
      if (h == null || h[1] != first[1]) {
        if (d.length - p >= 128 && startsWith(d, p, "TAG")) break;
        p++; continue;
      }
      int len = Math.min(h[0], d.length - p);
      if (!(skipFirst && n == 0)) { t.add(p, len, samples * 1000000L / first[1], SYNC); samples += h[3]; }
      n++;
      p += h[0];
    }
    if (xingFrames > 0) t.durationUs = xingFrames * first[3] * 1000000L / first[1];
    else t.durationUs = samples * 1000000L / first[1];
    t.format.setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 8192);
    tracks.add(t);
    containerMime = "audio/mpeg";
    finish();
  }
}
