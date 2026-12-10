package org.bouncycastle.crypto.digests;

/**
 * (not API) SHA-1 with the shape of Bouncy Castle's digest, which AOSP's IPsec module uses (written for the runtime,
 * not Bouncy Castle's code): bytes are taken a word at a time, a full 16-word block is processed as it fills, and
 * finish() pads the message (0x80, zeros, the bit length) before the last block; a subclass may override finish()
 * to pad differently (FIPS 186-2's G function processes the zero-padded block as it is).
 */
public class SHA1Digest {
  private static final int DIGEST_LENGTH = 20;
  protected int H1, H2, H3, H4, H5;
  protected final int[] X = new int[80];
  protected int xOff;
  private final byte[] xBuf = new byte[4];
  private int xBufOff;
  private long byteCount;

  public SHA1Digest() { reset(); }
  public SHA1Digest(SHA1Digest t) {
    H1 = t.H1; H2 = t.H2; H3 = t.H3; H4 = t.H4; H5 = t.H5;
    System.arraycopy(t.X, 0, X, 0, X.length);
    xOff = t.xOff;
    System.arraycopy(t.xBuf, 0, xBuf, 0, 4);
    xBufOff = t.xBufOff;
    byteCount = t.byteCount;
  }

  public String getAlgorithmName() { return "SHA-1"; }
  public int getDigestSize() { return DIGEST_LENGTH; }
  public int getByteLength() { return 64; }

  public void update(byte in) {
    xBuf[xBufOff++] = in;
    if (xBufOff == xBuf.length) {
      processWord(xBuf, 0);
      xBufOff = 0;
    }
    byteCount++;
  }
  public void update(byte[] in, int inOff, int len) {
    for (int i = 0; i < len; i++) update(in[inOff + i]);
  }

  /** pads the message and processes the last block */
  public void finish() {
    long bitLength = byteCount << 3;
    update((byte) 128);
    while (xBufOff != 0) update((byte) 0);
    processLength(bitLength);
    processBlock();
  }

  public int doFinal(byte[] out, int outOff) {
    finish();
    putInt(H1, out, outOff);
    putInt(H2, out, outOff + 4);
    putInt(H3, out, outOff + 8);
    putInt(H4, out, outOff + 12);
    putInt(H5, out, outOff + 16);
    reset();
    return DIGEST_LENGTH;
  }

  public void reset() {
    byteCount = 0;
    xBufOff = 0;
    java.util.Arrays.fill(xBuf, (byte) 0);
    H1 = 0x67452301; H2 = 0xefcdab89; H3 = 0x98badcfe; H4 = 0x10325476; H5 = 0xc3d2e1f0;
    xOff = 0;
    java.util.Arrays.fill(X, 0);
  }

  protected void processWord(byte[] in, int inOff) {
    X[xOff] = (in[inOff] & 0xff) << 24 | (in[inOff + 1] & 0xff) << 16 | (in[inOff + 2] & 0xff) << 8 | (in[inOff + 3] & 0xff);
    if (++xOff == 16) processBlock();
  }
  protected void processLength(long bitLength) {
    if (xOff > 14) processBlock();
    X[14] = (int) (bitLength >>> 32);
    X[15] = (int) bitLength;
  }

  /** the SHA-1 compression of the block in X; X is cleared after */
  protected void processBlock() {
    for (int i = 16; i < 80; i++) {
      int t = X[i - 3] ^ X[i - 8] ^ X[i - 14] ^ X[i - 16];
      X[i] = t << 1 | t >>> 31;
    }
    int a = H1, b = H2, c = H3, d = H4, e = H5;
    for (int i = 0; i < 80; i++) {
      int f, k;
      if (i < 20) { f = (b & c) | (~b & d); k = 0x5a827999; }
      else if (i < 40) { f = b ^ c ^ d; k = 0x6ed9eba1; }
      else if (i < 60) { f = (b & c) | (b & d) | (c & d); k = 0x8f1bbcdc; }
      else { f = b ^ c ^ d; k = 0xca62c1d6; }
      int t = (a << 5 | a >>> 27) + f + e + k + X[i];
      e = d; d = c; c = b << 30 | b >>> 2; b = a; a = t;
    }
    H1 += a; H2 += b; H3 += c; H4 += d; H5 += e;
    xOff = 0;
    java.util.Arrays.fill(X, 0, 16, 0);
  }

  private static void putInt(int v, byte[] out, int off) {
    out[off] = (byte) (v >>> 24); out[off + 1] = (byte) (v >>> 16); out[off + 2] = (byte) (v >>> 8); out[off + 3] = (byte) v;
  }
}
