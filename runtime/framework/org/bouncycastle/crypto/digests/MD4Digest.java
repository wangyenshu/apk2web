package org.bouncycastle.crypto.digests;

/**
 * (not API) MD4 (RFC 1320) with the shape of Bouncy Castle's digest, which AOSP's IPsec module uses for MS-CHAPv2
 * password hashes (written for the runtime, not Bouncy Castle's code).
 */
public class MD4Digest {
  private static final int DIGEST_LENGTH = 16;
  private int H1, H2, H3, H4;
  private final int[] X = new int[16];
  private int xOff;
  private final byte[] xBuf = new byte[4];
  private int xBufOff;
  private long byteCount;

  public MD4Digest() { reset(); }

  public String getAlgorithmName() { return "MD4"; }
  public int getDigestSize() { return DIGEST_LENGTH; }
  public int getByteLength() { return 64; }

  public void update(byte in) {
    xBuf[xBufOff++] = in;
    if (xBufOff == 4) {
      X[xOff] = (xBuf[0] & 0xff) | (xBuf[1] & 0xff) << 8 | (xBuf[2] & 0xff) << 16 | (xBuf[3] & 0xff) << 24;
      if (++xOff == 16) processBlock();
      xBufOff = 0;
    }
    byteCount++;
  }
  public void update(byte[] in, int inOff, int len) {
    for (int i = 0; i < len; i++) update(in[inOff + i]);
  }

  public int doFinal(byte[] out, int outOff) {
    long bitLength = byteCount << 3;
    update((byte) 128);
    while (xBufOff != 0) update((byte) 0);
    if (xOff > 14) processBlock();
    X[14] = (int) bitLength;
    X[15] = (int) (bitLength >>> 32);
    processBlock();
    int[] h = {H1, H2, H3, H4};
    for (int i = 0; i < 4; i++) {
      out[outOff + 4 * i] = (byte) h[i]; out[outOff + 4 * i + 1] = (byte) (h[i] >>> 8);
      out[outOff + 4 * i + 2] = (byte) (h[i] >>> 16); out[outOff + 4 * i + 3] = (byte) (h[i] >>> 24);
    }
    reset();
    return DIGEST_LENGTH;
  }

  public void reset() {
    H1 = 0x67452301; H2 = 0xefcdab89; H3 = 0x98badcfe; H4 = 0x10325476;
    xOff = 0; xBufOff = 0; byteCount = 0;
    java.util.Arrays.fill(X, 0);
  }

  private static int rot(int x, int n) { return x << n | x >>> (32 - n); }
  private void processBlock() {
    int a = H1, b = H2, c = H3, d = H4;
    int[] s1 = {3, 7, 11, 19};
    for (int i = 0; i < 16; i++) {
      int f = (b & c) | (~b & d);
      int t = rot(a + f + X[i], s1[i % 4]);
      a = d; d = c; c = b; b = t;
    }
    int[] s2 = {3, 5, 9, 13}, o2 = {0, 4, 8, 12, 1, 5, 9, 13, 2, 6, 10, 14, 3, 7, 11, 15};
    for (int i = 0; i < 16; i++) {
      int g = (b & c) | (b & d) | (c & d);
      int t = rot(a + g + X[o2[i]] + 0x5a827999, s2[i % 4]);
      a = d; d = c; c = b; b = t;
    }
    int[] s3 = {3, 9, 11, 15}, o3 = {0, 8, 4, 12, 2, 10, 6, 14, 1, 9, 5, 13, 3, 11, 7, 15};
    for (int i = 0; i < 16; i++) {
      int h = b ^ c ^ d;
      int t = rot(a + h + X[o3[i]] + 0x6ed9eba1, s3[i % 4]);
      a = d; d = c; c = b; b = t;
    }
    H1 += a; H2 += b; H3 += c; H4 += d;
    xOff = 0;
    java.util.Arrays.fill(X, 0);
  }
}
