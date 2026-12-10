package a2w.crypto;

/** AES (FIPS 197): 128, 192 and 256-bit keys, with round tables computed once. */
public final class Aes implements BlockCipher {
  private static final int[] SBOX = new int[256], INV_SBOX = new int[256];
  private static final int[] TE0 = new int[256], TE1 = new int[256], TE2 = new int[256], TE3 = new int[256];
  private static final int[] TD0 = new int[256], TD1 = new int[256], TD2 = new int[256], TD3 = new int[256];
  private static final int[] RCON = {0x01, 0x02, 0x04, 0x08, 0x10, 0x20, 0x40, 0x80, 0x1b, 0x36};
  static {
    // the S-box from the multiplicative inverse in GF(2^8) and the affine transform
    int p = 1, q = 1;
    do {
      p = p ^ ((p << 1) & 0xff) ^ (((p & 0x80) != 0) ? 0x1b : 0);
      q ^= q << 1; q ^= q << 2; q ^= q << 4; q &= 0xff;
      if ((q & 0x80) != 0) q ^= 0x09;
      int x = q ^ rotl8(q, 1) ^ rotl8(q, 2) ^ rotl8(q, 3) ^ rotl8(q, 4);
      SBOX[p] = (x ^ 0x63) & 0xff;
    } while (p != 1);
    SBOX[0] = 0x63;
    for (int i = 0; i < 256; i++) INV_SBOX[SBOX[i]] = i;
    for (int i = 0; i < 256; i++) {
      int s = SBOX[i];
      int t = (mul(s, 2) << 24) | (s << 16) | (s << 8) | mul(s, 3);
      TE0[i] = t; TE1[i] = Integer.rotateRight(t, 8); TE2[i] = Integer.rotateRight(t, 16); TE3[i] = Integer.rotateRight(t, 24);
      int v = INV_SBOX[i];
      int d = (mul(v, 14) << 24) | (mul(v, 9) << 16) | (mul(v, 13) << 8) | mul(v, 11);
      TD0[i] = d; TD1[i] = Integer.rotateRight(d, 8); TD2[i] = Integer.rotateRight(d, 16); TD3[i] = Integer.rotateRight(d, 24);
    }
  }
  private static int rotl8(int x, int s) { return ((x << s) | (x >>> (8 - s))) & 0xff; }
  static int mul(int a, int b) {
    int r = 0;
    while (b != 0) {
      if ((b & 1) != 0) r ^= a;
      a = (a << 1) ^ (((a & 0x80) != 0) ? 0x11b : 0);
      b >>>= 1;
    }
    return r & 0xff;
  }

  private int[] rk;
  private int rounds;
  private boolean encrypt;

  public int blockSize() { return 16; }

  public void init(boolean encrypt, byte[] key) {
    int nk = key.length / 4;
    if (key.length != 16 && key.length != 24 && key.length != 32) throw new IllegalArgumentException("Unsupported key size: " + key.length + " bytes");
    this.encrypt = encrypt;
    rounds = nk + 6;
    int[] w = new int[4 * (rounds + 1)];
    for (int i = 0; i < nk; i++) w[i] = ((key[4 * i] & 0xff) << 24) | ((key[4 * i + 1] & 0xff) << 16) | ((key[4 * i + 2] & 0xff) << 8) | (key[4 * i + 3] & 0xff);
    for (int i = nk; i < w.length; i++) {
      int t = w[i - 1];
      if (i % nk == 0) t = subWord(Integer.rotateLeft(t, 8)) ^ (RCON[i / nk - 1] << 24);
      else if (nk > 6 && i % nk == 4) t = subWord(t);
      w[i] = w[i - nk] ^ t;
    }
    if (encrypt) { rk = w; return; }
    // the equivalent inverse cipher: reversed round keys, InvMixColumns on the inner ones
    int[] d = new int[w.length];
    for (int r = 0; r <= rounds; r++) {
      for (int c = 0; c < 4; c++) {
        int x = w[4 * (rounds - r) + c];
        if (r > 0 && r < rounds) {
          x = TD0[SBOX[x >>> 24]] ^ TD1[SBOX[(x >>> 16) & 0xff]] ^ TD2[SBOX[(x >>> 8) & 0xff]] ^ TD3[SBOX[x & 0xff]];
        }
        d[4 * r + c] = x;
      }
    }
    rk = d;
  }

  private static int subWord(int x) {
    return (SBOX[x >>> 24] << 24) | (SBOX[(x >>> 16) & 0xff] << 16) | (SBOX[(x >>> 8) & 0xff] << 8) | SBOX[x & 0xff];
  }

  public void processBlock(byte[] in, int o, byte[] out, int q) {
    int[] k = rk;
    int s0 = load(in, o) ^ k[0], s1 = load(in, o + 4) ^ k[1], s2 = load(in, o + 8) ^ k[2], s3 = load(in, o + 12) ^ k[3];
    int t0, t1, t2, t3, i = 4;
    if (encrypt) {
      for (int r = 1; r < rounds; r++, i += 4) {
        t0 = TE0[s0 >>> 24] ^ TE1[(s1 >>> 16) & 0xff] ^ TE2[(s2 >>> 8) & 0xff] ^ TE3[s3 & 0xff] ^ k[i];
        t1 = TE0[s1 >>> 24] ^ TE1[(s2 >>> 16) & 0xff] ^ TE2[(s3 >>> 8) & 0xff] ^ TE3[s0 & 0xff] ^ k[i + 1];
        t2 = TE0[s2 >>> 24] ^ TE1[(s3 >>> 16) & 0xff] ^ TE2[(s0 >>> 8) & 0xff] ^ TE3[s1 & 0xff] ^ k[i + 2];
        t3 = TE0[s3 >>> 24] ^ TE1[(s0 >>> 16) & 0xff] ^ TE2[(s1 >>> 8) & 0xff] ^ TE3[s2 & 0xff] ^ k[i + 3];
        s0 = t0; s1 = t1; s2 = t2; s3 = t3;
      }
      t0 = (SBOX[s0 >>> 24] << 24 | SBOX[(s1 >>> 16) & 0xff] << 16 | SBOX[(s2 >>> 8) & 0xff] << 8 | SBOX[s3 & 0xff]) ^ k[i];
      t1 = (SBOX[s1 >>> 24] << 24 | SBOX[(s2 >>> 16) & 0xff] << 16 | SBOX[(s3 >>> 8) & 0xff] << 8 | SBOX[s0 & 0xff]) ^ k[i + 1];
      t2 = (SBOX[s2 >>> 24] << 24 | SBOX[(s3 >>> 16) & 0xff] << 16 | SBOX[(s0 >>> 8) & 0xff] << 8 | SBOX[s1 & 0xff]) ^ k[i + 2];
      t3 = (SBOX[s3 >>> 24] << 24 | SBOX[(s0 >>> 16) & 0xff] << 16 | SBOX[(s1 >>> 8) & 0xff] << 8 | SBOX[s2 & 0xff]) ^ k[i + 3];
    } else {
      for (int r = 1; r < rounds; r++, i += 4) {
        t0 = TD0[s0 >>> 24] ^ TD1[(s3 >>> 16) & 0xff] ^ TD2[(s2 >>> 8) & 0xff] ^ TD3[s1 & 0xff] ^ k[i];
        t1 = TD0[s1 >>> 24] ^ TD1[(s0 >>> 16) & 0xff] ^ TD2[(s3 >>> 8) & 0xff] ^ TD3[s2 & 0xff] ^ k[i + 1];
        t2 = TD0[s2 >>> 24] ^ TD1[(s1 >>> 16) & 0xff] ^ TD2[(s0 >>> 8) & 0xff] ^ TD3[s3 & 0xff] ^ k[i + 2];
        t3 = TD0[s3 >>> 24] ^ TD1[(s2 >>> 16) & 0xff] ^ TD2[(s1 >>> 8) & 0xff] ^ TD3[s0 & 0xff] ^ k[i + 3];
        s0 = t0; s1 = t1; s2 = t2; s3 = t3;
      }
      t0 = (INV_SBOX[s0 >>> 24] << 24 | INV_SBOX[(s3 >>> 16) & 0xff] << 16 | INV_SBOX[(s2 >>> 8) & 0xff] << 8 | INV_SBOX[s1 & 0xff]) ^ k[i];
      t1 = (INV_SBOX[s1 >>> 24] << 24 | INV_SBOX[(s0 >>> 16) & 0xff] << 16 | INV_SBOX[(s3 >>> 8) & 0xff] << 8 | INV_SBOX[s2 & 0xff]) ^ k[i + 1];
      t2 = (INV_SBOX[s2 >>> 24] << 24 | INV_SBOX[(s1 >>> 16) & 0xff] << 16 | INV_SBOX[(s0 >>> 8) & 0xff] << 8 | INV_SBOX[s3 & 0xff]) ^ k[i + 2];
      t3 = (INV_SBOX[s3 >>> 24] << 24 | INV_SBOX[(s2 >>> 16) & 0xff] << 16 | INV_SBOX[(s1 >>> 8) & 0xff] << 8 | INV_SBOX[s0 & 0xff]) ^ k[i + 3];
    }
    store(out, q, t0); store(out, q + 4, t1); store(out, q + 8, t2); store(out, q + 12, t3);
  }

  static int load(byte[] b, int o) { return ((b[o] & 0xff) << 24) | ((b[o + 1] & 0xff) << 16) | ((b[o + 2] & 0xff) << 8) | (b[o + 3] & 0xff); }
  static void store(byte[] b, int o, int v) { b[o] = (byte) (v >>> 24); b[o + 1] = (byte) (v >>> 16); b[o + 2] = (byte) (v >>> 8); b[o + 3] = (byte) v; }
}
