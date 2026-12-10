package a2w.crypto;

/** DES (FIPS 46-3) and DESede, the triple-DES of three or two independent keys (EDE). */
public final class Des implements BlockCipher {
  private final boolean triple;
  private long[][] keys;
  private boolean[] decrypt;

  public Des(boolean triple) { this.triple = triple; }

  public int blockSize() { return 8; }

  public void init(boolean encrypt, byte[] key) {
    if (!triple) {
      if (key.length != 8) throw new IllegalArgumentException("Wrong key size: " + key.length + " bytes (DES keys are 8 bytes)");
      keys = new long[][] {keySchedule(key, 0)};
      decrypt = new boolean[] {!encrypt};
      return;
    }
    if (key.length != 24 && key.length != 16) throw new IllegalArgumentException("Wrong key size: " + key.length + " bytes (DESede keys are 16 or 24 bytes)");
    long[] k1 = keySchedule(key, 0), k2 = keySchedule(key, 8), k3 = key.length == 24 ? keySchedule(key, 16) : k1;
    // EDE: encrypt with k1, decrypt with k2, encrypt with k3; decryption reverses it
    keys = encrypt ? new long[][] {k1, k2, k3} : new long[][] {k3, k2, k1};
    decrypt = encrypt ? new boolean[] {false, true, false} : new boolean[] {true, false, true};
  }

  public void processBlock(byte[] in, int inOff, byte[] out, int outOff) {
    long b = load(in, inOff);
    for (int i = 0; i < keys.length; i++) b = crypt(b, keys[i], decrypt[i]);
    store(out, outOff, b);
  }

  /** whether the 8 bytes from off are a weak or semi-weak DES key (DESKeySpec.isWeak) */
  public static boolean isWeak(byte[] key, int off) {
    for (long w : WEAK) if (load(key, off) == w) return true;
    return false;
  }
  private static final long[] WEAK = {0x0101010101010101L, 0xFEFEFEFEFEFEFEFEL, 0xE0E0E0E0F1F1F1F1L, 0x1F1F1F1F0E0E0E0EL,
      0x011F011F010E010EL, 0x1F011F010E010E01L, 0x01E001E001F101F1L, 0xE001E001F101F101L, 0x01FE01FE01FE01FEL, 0xFE01FE01FE01FE01L,
      0x1FE01FE00EF10EF1L, 0xE01FE01FF10EF10EL, 0x1FFE1FFE0EFE0EFEL, 0xFE1FFE1FFE0EFE0EL, 0xE0FEE0FEF1FEF1FEL, 0xFEE0FEE0FEF1FEF1L};
  /** the key with each byte's low bit set for odd parity */
  public static void setParity(byte[] key) {
    for (int i = 0; i < key.length; i++) {
      int b = key[i] & 0xfe;
      key[i] = (byte) (b | ((Integer.bitCount(b) & 1) == 0 ? 1 : 0));
    }
  }
  public static boolean isParityAdjusted(byte[] key, int off) {
    for (int i = 0; i < 8; i++) if ((Integer.bitCount(key[off + i] & 0xff) & 1) == 0) return false;
    return true;
  }

  static long load(byte[] b, int o) { long v = 0; for (int i = 0; i < 8; i++) v = (v << 8) | (b[o + i] & 0xff); return v; }
  static void store(byte[] b, int o, long v) { for (int i = 7; i >= 0; i--) { b[o + i] = (byte) v; v >>>= 8; } }

  static final int[] IP = {58, 50, 42, 34, 26, 18, 10, 2, 60, 52, 44, 36, 28, 20, 12, 4, 62, 54, 46, 38, 30, 22, 14, 6, 64, 56, 48, 40, 32, 24, 16, 8,
      57, 49, 41, 33, 25, 17, 9, 1, 59, 51, 43, 35, 27, 19, 11, 3, 61, 53, 45, 37, 29, 21, 13, 5, 63, 55, 47, 39, 31, 23, 15, 7};
  static final int[] FP = {40, 8, 48, 16, 56, 24, 64, 32, 39, 7, 47, 15, 55, 23, 63, 31, 38, 6, 46, 14, 54, 22, 62, 30, 37, 5, 45, 13, 53, 21, 61, 29,
      36, 4, 44, 12, 52, 20, 60, 28, 35, 3, 43, 11, 51, 19, 59, 27, 34, 2, 42, 10, 50, 18, 58, 26, 33, 1, 41, 9, 49, 17, 57, 25};
  static final int[] E = {32, 1, 2, 3, 4, 5, 4, 5, 6, 7, 8, 9, 8, 9, 10, 11, 12, 13, 12, 13, 14, 15, 16, 17, 16, 17, 18, 19, 20, 21, 20, 21,
      22, 23, 24, 25, 24, 25, 26, 27, 28, 29, 28, 29, 30, 31, 32, 1};
  static final int[] P = {16, 7, 20, 21, 29, 12, 28, 17, 1, 15, 23, 26, 5, 18, 31, 10, 2, 8, 24, 14, 32, 27, 3, 9, 19, 13, 30, 6, 22, 11, 4, 25};
  static final int[] PC1 = {57, 49, 41, 33, 25, 17, 9, 1, 58, 50, 42, 34, 26, 18, 10, 2, 59, 51, 43, 35, 27, 19, 11, 3, 60, 52, 44, 36,
      63, 55, 47, 39, 31, 23, 15, 7, 62, 54, 46, 38, 30, 22, 14, 6, 61, 53, 45, 37, 29, 21, 13, 5, 28, 20, 12, 4};
  static final int[] PC2 = {14, 17, 11, 24, 1, 5, 3, 28, 15, 6, 21, 10, 23, 19, 12, 4, 26, 8, 16, 7, 27, 20, 13, 2,
      41, 52, 31, 37, 47, 55, 30, 40, 51, 45, 33, 48, 44, 49, 39, 56, 34, 53, 46, 42, 50, 36, 29, 32};
  static final int[] SHIFTS = {1, 1, 2, 2, 2, 2, 2, 2, 1, 2, 2, 2, 2, 2, 2, 1};
  static final int[][] S = {
      {14, 4, 13, 1, 2, 15, 11, 8, 3, 10, 6, 12, 5, 9, 0, 7, 0, 15, 7, 4, 14, 2, 13, 1, 10, 6, 12, 11, 9, 5, 3, 8,
       4, 1, 14, 8, 13, 6, 2, 11, 15, 12, 9, 7, 3, 10, 5, 0, 15, 12, 8, 2, 4, 9, 1, 7, 5, 11, 3, 14, 10, 0, 6, 13},
      {15, 1, 8, 14, 6, 11, 3, 4, 9, 7, 2, 13, 12, 0, 5, 10, 3, 13, 4, 7, 15, 2, 8, 14, 12, 0, 1, 10, 6, 9, 11, 5,
       0, 14, 7, 11, 10, 4, 13, 1, 5, 8, 12, 6, 9, 3, 2, 15, 13, 8, 10, 1, 3, 15, 4, 2, 11, 6, 7, 12, 0, 5, 14, 9},
      {10, 0, 9, 14, 6, 3, 15, 5, 1, 13, 12, 7, 11, 4, 2, 8, 13, 7, 0, 9, 3, 4, 6, 10, 2, 8, 5, 14, 12, 11, 15, 1,
       13, 6, 4, 9, 8, 15, 3, 0, 11, 1, 2, 12, 5, 10, 14, 7, 1, 10, 13, 0, 6, 9, 8, 7, 4, 15, 14, 3, 11, 5, 2, 12},
      {7, 13, 14, 3, 0, 6, 9, 10, 1, 2, 8, 5, 11, 12, 4, 15, 13, 8, 11, 5, 6, 15, 0, 3, 4, 7, 2, 12, 1, 10, 14, 9,
       10, 6, 9, 0, 12, 11, 7, 13, 15, 1, 3, 14, 5, 2, 8, 4, 3, 15, 0, 6, 10, 1, 13, 8, 9, 4, 5, 11, 12, 7, 2, 14},
      {2, 12, 4, 1, 7, 10, 11, 6, 8, 5, 3, 15, 13, 0, 14, 9, 14, 11, 2, 12, 4, 7, 13, 1, 5, 0, 15, 10, 3, 9, 8, 6,
       4, 2, 1, 11, 10, 13, 7, 8, 15, 9, 12, 5, 6, 3, 0, 14, 11, 8, 12, 7, 1, 14, 2, 13, 6, 15, 0, 9, 10, 4, 5, 3},
      {12, 1, 10, 15, 9, 2, 6, 8, 0, 13, 3, 4, 14, 7, 5, 11, 10, 15, 4, 2, 7, 12, 9, 5, 6, 1, 13, 14, 0, 11, 3, 8,
       9, 14, 15, 5, 2, 8, 12, 3, 7, 0, 4, 10, 1, 13, 11, 6, 4, 3, 2, 12, 9, 5, 15, 10, 11, 14, 1, 7, 6, 0, 8, 13},
      {4, 11, 2, 14, 15, 0, 8, 13, 3, 12, 9, 7, 5, 10, 6, 1, 13, 0, 11, 7, 4, 9, 1, 10, 14, 3, 5, 12, 2, 15, 8, 6,
       1, 4, 11, 13, 12, 3, 7, 14, 10, 15, 6, 8, 0, 5, 9, 2, 6, 11, 13, 8, 1, 4, 10, 7, 9, 5, 0, 15, 14, 2, 3, 12},
      {13, 2, 8, 4, 6, 15, 11, 1, 10, 9, 3, 14, 5, 0, 12, 7, 1, 15, 13, 8, 10, 3, 7, 4, 12, 5, 6, 11, 0, 14, 9, 2,
       7, 11, 4, 1, 9, 12, 14, 2, 0, 6, 10, 13, 15, 3, 5, 8, 2, 1, 14, 7, 4, 10, 8, 13, 15, 12, 9, 0, 3, 5, 6, 11}};

  /** permute: table entries are 1-based bit positions counted from the MSB of an inBits-wide value */
  static long permute(long v, int[] table, int inBits) {
    long r = 0;
    for (int t : table) r = (r << 1) | ((v >>> (inBits - t)) & 1);
    return r;
  }
  static long[] keySchedule(byte[] key, int off) {
    long k = permute(load(key, off), PC1, 64);
    int c = (int) (k >>> 28) & 0xfffffff, d = (int) k & 0xfffffff;
    long[] sk = new long[16];
    for (int i = 0; i < 16; i++) {
      for (int s = 0; s < SHIFTS[i]; s++) { c = ((c << 1) | (c >>> 27)) & 0xfffffff; d = ((d << 1) | (d >>> 27)) & 0xfffffff; }
      sk[i] = permute(((long) c << 28) | d, PC2, 56);
    }
    return sk;
  }
  static int f(int r, long k) {
    long x = permute(r & 0xffffffffL, E, 32) ^ k;
    int o = 0;
    for (int i = 0; i < 8; i++) {
      int six = (int) (x >>> (42 - 6 * i)) & 0x3f;
      int row = ((six & 0x20) >>> 4) | (six & 1), col = (six >>> 1) & 0xf;
      o = (o << 4) | S[i][row * 16 + col];
    }
    return (int) permute(o & 0xffffffffL, P, 32);
  }
  static long crypt(long block, long[] subkeys, boolean decrypt) {
    long v = permute(block, IP, 64);
    int l = (int) (v >>> 32), r = (int) v;
    for (int i = 0; i < 16; i++) {
      int t = r;
      r = l ^ f(r, subkeys[decrypt ? 15 - i : i]);
      l = t;
    }
    return permute(((r & 0xffffffffL) << 32) | (l & 0xffffffffL), FP, 64);
  }
}
