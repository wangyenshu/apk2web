package a2w.media;

/** PCM sample conversions (audio_utils' primitives): everything to 16-bit little-endian samples. */
public final class Pcm {
  private Pcm() {}

  /** samples of bits (8 unsigned, 16, 24, 32 signed; or 32-bit float) as 16-bit little-endian ones */
  public static byte[] to16(byte[] src, int bits, boolean bigEndian, boolean isFloat) {
    int bytes = Math.max(1, bits / 8), n = src.length / bytes;
    byte[] out = new byte[n * 2];
    for (int i = 0; i < n; i++) {
      int o = i * bytes, v;
      if (isFloat && bits == 32) {
        int raw = bigEndian ? Demux.s32(src, o) : Demux.le32(src, o);
        float f = Float.intBitsToFloat(raw);
        v = clamp(Math.round(f * 32768f));
      } else if (isFloat && bits == 64) {
        long raw = bigEndian ? Demux.u64(src, o) : Demux.le64(src, o);
        v = clamp((int) Math.round(Double.longBitsToDouble(raw) * 32768.0));
      } else {
        switch (bits) {
          case 8: v = ((src[o] & 0xff) - 128) << 8; break;
          case 16: v = bigEndian ? (short) Demux.u16(src, o) : (short) Demux.le16(src, o); break;
          case 24: {
            int x = bigEndian ? (src[o] << 16 | (src[o + 1] & 0xff) << 8 | src[o + 2] & 0xff) : (src[o + 2] << 16 | (src[o + 1] & 0xff) << 8 | src[o] & 0xff);
            v = clamp((x + 0x80) >> 8);
            break;
          }
          case 32: { int x = bigEndian ? Demux.s32(src, o) : Demux.le32(src, o); v = clamp((int) ((x + 0x8000L) >> 16)); break; }
          default: v = 0;
        }
      }
      out[i * 2] = (byte) v; out[i * 2 + 1] = (byte) (v >> 8);
    }
    return out;
  }
  static int clamp(int v) { return v > 32767 ? 32767 : v < -32768 ? -32768 : v; }

  /** G.711 A-law and mu-law samples as 16-bit little-endian ones */
  public static byte[] g711(byte[] src, boolean aLaw) {
    byte[] out = new byte[src.length * 2];
    for (int i = 0; i < src.length; i++) {
      int v = aLaw ? alaw(src[i] & 0xff) : ulaw(src[i] & 0xff);
      out[i * 2] = (byte) v; out[i * 2 + 1] = (byte) (v >> 8);
    }
    return out;
  }
  static int ulaw(int u) {
    u = ~u & 0xff;
    int t = ((u & 0x0f) << 3) + 0x84;
    t <<= (u & 0x70) >> 4;
    return (u & 0x80) != 0 ? 0x84 - t : t - 0x84;
  }
  static int alaw(int a) {
    a ^= 0x55;
    int t = (a & 0x0f) << 4, seg = (a & 0x70) >> 4;
    if (seg == 0) t += 8; else if (seg == 1) t += 0x108; else { t += 0x108; t <<= seg - 1; }
    return (a & 0x80) != 0 ? t : -t;
  }
  /** 16-bit samples as G.711 */
  public static byte[] toG711(byte[] pcm, int off, int len, boolean aLaw) {
    int n = len / 2;
    byte[] out = new byte[n];
    for (int i = 0; i < n; i++) {
      int v = (short) ((pcm[off + 2 * i] & 0xff) | pcm[off + 2 * i + 1] << 8);
      out[i] = (byte) (aLaw ? linearToAlaw(v) : linearToUlaw(v));
    }
    return out;
  }
  static int linearToUlaw(int pcm) {
    int mask, seg;
    if (pcm < 0) { pcm = 0x84 - pcm; mask = 0x7f; } else { pcm += 0x84; mask = 0xff; }
    if (pcm > 0x7fff) pcm = 0x7fff;
    seg = 0; for (int v = pcm >> 7; v > 1 && seg < 7; v >>= 1) seg++;
    return (seg << 4 | (pcm >> (seg + 3) & 0xf)) ^ mask;
  }
  static int linearToAlaw(int pcm) {
    int mask;
    if (pcm >= 0) mask = 0xd5; else { mask = 0x55; pcm = -pcm - 1; }
    if (pcm > 0x7fff) pcm = 0x7fff;
    int seg = 0; for (int v = pcm >> 8; v > 0 && seg < 7; v >>= 1) seg++;
    int aval = seg << 4;
    aval |= seg < 2 ? (pcm >> 4) & 0xf : (pcm >> (seg + 3)) & 0xf;
    return aval ^ mask;
  }
}
