package a2w.media;

/**
 * A FLAC encoder (RFC 9639) for 16-bit PCM: fixed-blocksize frames whose subframes are constant, verbatim or the best
 * fixed predictor (orders 0-4) with Rice-coded residuals in up to 16 partitions; channels coded independently.
 */
public final class FlacEncoder {
  public final int sampleRate, channels, blockSize;
  private int frameNumber;

  public FlacEncoder(int sampleRate, int channels, int level) {
    this.sampleRate = sampleRate; this.channels = channels;
    blockSize = level <= 2 ? 1152 : 4096;
  }

  /** "fLaC" and the STREAMINFO block (sizes and total unknown, no MD5) */
  public byte[] header() {
    Bits b = new Bits();
    b.bytes(new byte[] {'f', 'L', 'a', 'C'});
    b.put(1, 1); b.put(0, 7); b.put(34, 24);
    b.put(blockSize, 16); b.put(blockSize, 16); b.put(0, 24); b.put(0, 24);
    b.put(sampleRate, 20); b.put(channels - 1, 3); b.put(15, 5);
    b.put(0, 4); b.put(0, 32);   // total samples (36 bits): unknown
    for (int i = 0; i < 16; i++) b.put(0, 8);
    return b.toBytes();
  }

  /** a frame of n samples per channel from interleaved 16-bit little-endian PCM */
  public byte[] frame(byte[] pcm, int off, int n) {
    int[][] ch = new int[channels][n];
    for (int i = 0; i < n; i++) for (int c = 0; c < channels; c++) {
      int p = off + (i * channels + c) * 2;
      ch[c][i] = (short) ((pcm[p] & 0xff) | pcm[p + 1] << 8);
    }
    Bits b = new Bits();
    b.put(0xfff8 >> 2, 14); b.put(0, 1); b.put(0, 1);   // sync, reserved, fixed blocking
    int bsCode = n == 1152 ? 3 : n == 4096 ? 12 : n == 4608 ? 5 : 7;
    b.put(bsCode, 4); b.put(0, 4);                      // block size, the stream's sample rate
    b.put(channels - 1, 4); b.put(4, 3); b.put(0, 1);   // independent channels, 16 bits
    utf8(b, frameNumber++);
    if (bsCode == 7) b.put(n - 1, 16);
    b.put(crc8(b.toBytes()), 8);
    for (int c = 0; c < channels; c++) subframe(b, ch[c], n);
    b.align();
    byte[] f = b.toBytes();
    int crc = FlacDemux.crc16(f, 0, f.length);
    byte[] r = java.util.Arrays.copyOf(f, f.length + 2);
    r[f.length] = (byte) (crc >> 8); r[f.length + 1] = (byte) crc;
    return r;
  }

  static void utf8(Bits b, long v) {
    if (v < 0x80) { b.put((int) v, 8); return; }
    int n = v < 0x800 ? 2 : v < 0x10000 ? 3 : v < 0x200000 ? 4 : v < 0x4000000 ? 5 : 6;
    b.put((0xff00 >> n) & 0xff | (int) (v >> (6 * (n - 1))), 8);
    for (int i = n - 2; i >= 0; i--) b.put(0x80 | (int) ((v >> (6 * i)) & 0x3f), 8);
  }

  void subframe(Bits b, int[] s, int n) {
    boolean constant = true;
    for (int i = 1; i < n; i++) if (s[i] != s[0]) { constant = false; break; }
    if (constant) { b.put(0, 1); b.put(0, 6); b.put(0, 1); b.put(s[0] & 0xffff, 16); return; }
    int bestOrder = -1; long bestBits = (long) n * 16 + 8;
    int[][] res = new int[5][];
    int[][] bestParts = null;
    for (int order = 0; order <= 4 && order < n; order++) {
      int[] r = residual(s, n, order);
      res[order] = r;
      int[][] parts = new int[1][];
      long bits = order * 16L + riceBits(r, n, order, parts);
      if (bits < bestBits) { bestBits = bits; bestOrder = order; bestParts = parts; }
    }
    if (bestOrder < 0) {   // verbatim
      b.put(0, 1); b.put(1, 6); b.put(0, 1);
      for (int i = 0; i < n; i++) b.put(s[i] & 0xffff, 16);
      return;
    }
    b.put(0, 1); b.put(8 + bestOrder, 6); b.put(0, 1);
    for (int i = 0; i < bestOrder; i++) b.put(s[i] & 0xffff, 16);
    int porder = bestParts[0][0];
    b.put(0, 2); b.put(porder, 4);
    int parts = 1 << porder, per = n >> porder, i = bestOrder;
    for (int p = 0; p < parts; p++) {
      int k = bestParts[0][1 + p];
      b.put(k, 4);
      int cnt = per - (p == 0 ? bestOrder : 0);
      for (int j = 0; j < cnt; j++, i++) {
        int v = res[bestOrder][i];
        int u = v >= 0 ? v << 1 : ((-v) << 1) - 1;
        int q = u >>> k;
        b.zeros(q); b.put(1, 1);
        if (k > 0) b.put(u & ((1 << k) - 1), k);
      }
    }
  }

  static int[] residual(int[] s, int n, int order) {
    int[] r = new int[n];
    for (int i = order; i < n; i++) {
      switch (order) {
        case 0: r[i] = s[i]; break;
        case 1: r[i] = s[i] - s[i - 1]; break;
        case 2: r[i] = s[i] - 2 * s[i - 1] + s[i - 2]; break;
        case 3: r[i] = s[i] - 3 * s[i - 1] + 3 * s[i - 2] - s[i - 3]; break;
        default: r[i] = s[i] - 4 * s[i - 1] + 6 * s[i - 2] - 4 * s[i - 3] + s[i - 4];
      }
    }
    return r;
  }

  /** the residual's size with the best partition order and Rice parameters (written into out[0]) */
  static long riceBits(int[] r, int n, int order, int[][] out) {
    long best = Long.MAX_VALUE;
    for (int po = 0; po <= 4; po++) {
      if ((n & ((1 << po) - 1)) != 0 || (n >> po) <= order) break;
      int parts = 1 << po, per = n >> po;
      int[] ks = new int[1 + parts];
      ks[0] = po;
      long total = 6;
      int i = order;
      for (int p = 0; p < parts; p++) {
        int cnt = per - (p == 0 ? order : 0);
        long sum = 0;
        for (int j = 0; j < cnt; j++) { int v = r[i + j]; sum += v >= 0 ? (long) v << 1 : ((long) -v << 1) - 1; }
        long pb = Long.MAX_VALUE; int pk = 0;
        for (int k = 0; k <= 14; k++) {
          long bits = 4 + (long) cnt * (k + 1);
          if (k == 0) bits += sum; else { long q = 0; for (int j = 0; j < cnt; j++) { int v = r[i + j]; long u = v >= 0 ? (long) v << 1 : ((long) -v << 1) - 1; q += u >> k; } bits += q; }
          if (bits < pb) { pb = bits; pk = k; }
          if (k > 0 && (sum >> k) == 0) break;
        }
        ks[1 + p] = pk;
        total += pb;
        i += cnt;
      }
      if (total < best) { best = total; out[0] = ks; }
    }
    return best;
  }

  static int crc8(byte[] d) {
    int c = 0;
    for (byte x : d) c = FlacDecoder.CRC8[(c ^ x) & 0xff];
    return c;
  }

  static final class Bits {
    final java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
    int cur, n;
    void put(int v, int bits) {
      for (int i = bits - 1; i >= 0; i--) {
        cur = cur << 1 | ((v >>> i) & 1);
        if (++n == 8) { out.write(cur); cur = 0; n = 0; }
      }
    }
    void zeros(int count) { for (int i = 0; i < count; i++) put(0, 1); }
    void bytes(byte[] b) { for (byte x : b) put(x & 0xff, 8); }
    void align() { while (n != 0) put(0, 1); }
    byte[] toBytes() {
      if (n == 0) return out.toByteArray();
      byte[] a = out.toByteArray();
      byte[] r = java.util.Arrays.copyOf(a, a.length + 1);
      r[a.length] = (byte) (cur << (8 - n));
      return r;
    }
  }
}
