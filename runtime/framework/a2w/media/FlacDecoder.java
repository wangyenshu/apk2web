package a2w.media;

/**
 * A FLAC frame decoder (RFC 9639): constant, verbatim, fixed and LPC subframes with Rice-coded residuals and the
 * stereo decorrelations, to interleaved 16-bit little-endian PCM.
 */
public final class FlacDecoder {
  public int sampleRate, channels, bitsPerSample, minBlock, maxBlock;
  public long totalSamples;

  /** a decoder for the stream whose STREAMINFO block (its 34 bytes) is at o */
  public FlacDecoder(byte[] info, int o) {
    minBlock = Demux.u16(info, o); maxBlock = Demux.u16(info, o + 2);
    sampleRate = (info[o + 10] & 0xff) << 12 | (info[o + 11] & 0xff) << 4 | (info[o + 12] & 0xff) >> 4;
    channels = ((info[o + 12] & 0xff) >> 1 & 7) + 1;
    bitsPerSample = ((info[o + 12] & 1) << 4 | (info[o + 13] & 0xff) >> 4) + 1;
    totalSamples = (long) (info[o + 13] & 15) << 32 | Demux.u32(info, o + 14);
  }

  /** the STREAMINFO block of a "fLaC" + metadata blocks codec-specific data (its offset, or -1) */
  public static int streamInfo(byte[] csd) {
    int o = Demux.startsWith(csd, 0, "fLaC") ? 4 : 0;
    while (o + 4 <= csd.length) {
      int type = csd[o] & 0x7f, len = Demux.u24(csd, o + 1);
      if (type == 0 && len >= 34 && o + 4 + 34 <= csd.length) return o + 4;
      if ((csd[o] & 0x80) != 0) break;
      o += 4 + len;
    }
    return csd.length == 34 ? 0 : -1;
  }

  static final int[] RATES = {0, 88200, 176400, 192000, 8000, 16000, 22050, 24000, 32000, 44100, 48000, 96000};
  static final int[] SIZES = {0, 8, 12, 0, 16, 20, 24, 32};

  /** a frame header at o: [header length, block size, sample rate, channel assignment, bits, coded number high, low], or null */
  public int[] header(byte[] d, int o, int end) {
    if (o + 6 > end || (d[o] & 0xff) != 0xff || (d[o + 1] & 0xfe) != 0xf8) return null;
    int b2 = d[o + 2] & 0xff, b3 = d[o + 3] & 0xff;
    int bsCode = b2 >> 4, srCode = b2 & 15, chCode = b3 >> 4, ssCode = (b3 >> 1) & 7;
    if (bsCode == 0 || srCode == 15 || chCode > 10 || ssCode == 3 || (b3 & 1) != 0) return null;
    int p = o + 4;
    // the coded frame or sample number (UTF-8 style)
    int first = d[p] & 0xff;
    int extra = first < 0x80 ? 0 : first < 0xc0 ? -1 : first < 0xe0 ? 1 : first < 0xf0 ? 2 : first < 0xf8 ? 3 : first < 0xfc ? 4 : first < 0xfe ? 5 : first == 0xfe ? 6 : -1;
    if (extra < 0) return null;
    long num = extra == 0 ? first : first & (0x3f >> extra);
    p++;
    for (int i = 0; i < extra; i++) { if (p >= end || (d[p] & 0xc0) != 0x80) return null; num = num << 6 | d[p++] & 0x3f; }
    int bs;
    if (bsCode == 1) bs = 192;
    else if (bsCode <= 5) bs = 576 << (bsCode - 2);
    else if (bsCode == 6) { if (p >= end) return null; bs = (d[p++] & 0xff) + 1; }
    else if (bsCode == 7) { if (p + 2 > end) return null; bs = Demux.u16(d, p) + 1; p += 2; }
    else bs = 256 << (bsCode - 8);
    int sr;
    if (srCode == 0) sr = sampleRate;
    else if (srCode < 12) sr = RATES[srCode];
    else if (srCode == 12) { if (p >= end) return null; sr = (d[p++] & 0xff) * 1000; }
    else if (srCode == 13) { if (p + 2 > end) return null; sr = Demux.u16(d, p); p += 2; }
    else { if (p + 2 > end) return null; sr = Demux.u16(d, p) * 10; p += 2; }
    if (p >= end) return null;
    int crc = 0;
    for (int i = o; i < p; i++) crc = CRC8[(crc ^ d[i]) & 0xff];
    if (crc != (d[p] & 0xff)) return null;
    int bits = ssCode == 0 ? bitsPerSample : SIZES[ssCode];
    return new int[] {p + 1 - o, bs, sr, chCode, bits, (int) (num >>> 32), (int) num};
  }

  static final int[] CRC8 = new int[256];
  static {
    for (int i = 0; i < 256; i++) { int c = i; for (int k = 0; k < 8; k++) c = (c & 0x80) != 0 ? (c << 1) ^ 0x07 : c << 1; CRC8[i] = c & 0xff; }
  }

  /** the frame at o..end as interleaved 16-bit PCM */
  public byte[] decode(byte[] d, int o, int end) {
    int[] h = header(d, o, end);
    if (h == null) return new byte[0];
    int bs = h[1], assign = h[3], bits = h[4];
    int nch = assign < 8 ? assign + 1 : 2;
    BitReader r = new BitReader(d, o + h[0], end);
    int[][] ch = new int[nch][bs];
    for (int c = 0; c < nch; c++) {
      int sb = bits;
      if ((assign == 8 && c == 1) || (assign == 9 && c == 0) || (assign == 10 && c == 1)) sb++;
      subframe(r, ch[c], bs, sb);
    }
    if (assign == 8) for (int i = 0; i < bs; i++) ch[1][i] = ch[0][i] - ch[1][i];
    else if (assign == 9) for (int i = 0; i < bs; i++) ch[0][i] += ch[1][i];
    else if (assign == 10) for (int i = 0; i < bs; i++) {
      int mid = ch[0][i] << 1 | ch[1][i] & 1, side = ch[1][i];
      ch[0][i] = (mid + side) >> 1; ch[1][i] = (mid - side) >> 1;
    }
    byte[] out = new byte[bs * nch * 2];
    int shift = bits - 16;
    for (int i = 0, p = 0; i < bs; i++) for (int c = 0; c < nch; c++) {
      int v = ch[c][i];
      v = shift > 0 ? v >> shift : v << -shift;
      out[p++] = (byte) v; out[p++] = (byte) (v >> 8);
    }
    return out;
  }

  void subframe(BitReader r, int[] s, int bs, int bits) {
    r.read(1);
    int type = r.read(6);
    int wasted = 0;
    if (r.read(1) == 1) { wasted = 1; while (r.read(1) == 0 && !r.eof()) wasted++; }
    bits -= wasted;
    if (type == 0) { int v = r.signed(bits); java.util.Arrays.fill(s, v); }
    else if (type == 1) { for (int i = 0; i < bs; i++) s[i] = r.signed(bits); }
    else if (type >= 8 && type <= 12) {
      int order = type - 8;
      for (int i = 0; i < order && i < bs; i++) s[i] = r.signed(bits);
      residual(r, s, bs, order);
      for (int i = order; i < bs; i++) {
        switch (order) {
          case 1: s[i] += s[i - 1]; break;
          case 2: s[i] += 2 * s[i - 1] - s[i - 2]; break;
          case 3: s[i] += 3 * s[i - 1] - 3 * s[i - 2] + s[i - 3]; break;
          case 4: s[i] += 4 * s[i - 1] - 6 * s[i - 2] + 4 * s[i - 3] - s[i - 4]; break;
          default:
        }
      }
    } else if (type >= 32) {
      int order = type - 31;
      for (int i = 0; i < order && i < bs; i++) s[i] = r.signed(bits);
      int precision = r.read(4) + 1;
      int shift = r.signed(5);
      int[] coef = new int[order];
      for (int j = 0; j < order; j++) coef[j] = r.signed(precision);
      residual(r, s, bs, order);
      for (int i = order; i < bs; i++) {
        long sum = 0;
        for (int j = 0; j < order; j++) sum += (long) coef[j] * s[i - 1 - j];
        s[i] += (int) (shift >= 0 ? sum >> shift : sum << -shift);
      }
    }
    if (wasted > 0) for (int i = 0; i < bs; i++) s[i] <<= wasted;
  }

  void residual(BitReader r, int[] s, int bs, int order) {
    int method = r.read(2);
    int pbits = method == 0 ? 4 : 5, escape = method == 0 ? 15 : 31;
    int porder = r.read(4);
    int parts = 1 << porder;
    int i = order;
    for (int p = 0; p < parts; p++) {
      int n = (bs >> porder) - (p == 0 ? order : 0);
      int k = r.read(pbits);
      if (k == escape) {
        int raw = r.read(5);
        for (int j = 0; j < n && i < bs; j++) s[i++] = raw == 0 ? 0 : r.signed(raw);
      } else {
        for (int j = 0; j < n && i < bs; j++) {
          int q = 0;
          while (r.read(1) == 0) { q++; if (r.eof()) return; }
          int v = q << k | (k > 0 ? r.read(k) : 0);
          s[i++] = (v >>> 1) ^ -(v & 1);
        }
      }
    }
  }

  static final class BitReader {
    final byte[] d; final int end; long pos;
    BitReader(byte[] d, int o, int end) { this.d = d; this.end = end; pos = (long) o * 8; }
    boolean eof() { return (pos >> 3) >= end; }
    int read(int n) {
      int v = 0;
      while (n > 0) {
        int b = (int) (pos >> 3);
        int cur = b < end ? d[b] & 0xff : 0;
        int avail = 8 - (int) (pos & 7);
        int take = Math.min(avail, n);
        v = v << take | (cur >> (avail - take)) & ((1 << take) - 1);
        pos += take; n -= take;
      }
      return v;
    }
    int signed(int n) {
      if (n <= 0) return 0;
      if (n > 31) { long v = 0; for (int i = 0; i < n; i++) v = v << 1 | read(1); return (int) v; }
      int v = read(n);
      return v << (32 - n) >> (32 - n);
    }
  }
}
