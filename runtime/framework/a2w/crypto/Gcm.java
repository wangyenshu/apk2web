package a2w.crypto;

import a2w.jdk.crypto.AEADBadTagException;
import a2w.jdk.crypto.BadPaddingException;
import a2w.jdk.crypto.IllegalBlockSizeException;
import java.io.ByteArrayOutputStream;

/**
 * GCM (NIST SP 800-38D) over a 128-bit block cipher keyed for encryption: GHASH with Shoup's 4-bit tables. Encryption
 * streams; decryption holds the ciphertext until doFinal has checked the tag (AEADBadTagException otherwise).
 */
public final class Gcm implements CipherCore {
  private static final long[] LAST4 = {0x0000, 0x1c20, 0x3840, 0x2460, 0x7080, 0x6ca0, 0x48c0, 0x54e0,
      0xe100, 0xfd20, 0xd940, 0xc560, 0x9180, 0x8da0, 0xa9c0, 0xb5e0};
  private final BlockCipher cipher;
  private final boolean encrypt;
  private final int tagLen;
  private final byte[] iv;
  private final long[] hh = new long[16], hl = new long[16];
  private final byte[] j0 = new byte[16], ctr = new byte[16], ks = new byte[16], ghash = new byte[16], partial = new byte[16];
  private int ksPos, partialLen;
  private long aadLen, textLen;
  private boolean textStarted, done;
  private final ByteArrayOutputStream held = new ByteArrayOutputStream();

  /** tagLen in bytes (12 to 16, or 4 or 8) */
  public Gcm(BlockCipher cipher, boolean encrypt, byte[] iv, int tagLen) {
    if (iv.length == 0) throw new IllegalArgumentException("IV must not be empty");
    this.cipher = cipher;
    this.encrypt = encrypt;
    this.iv = iv.clone();
    this.tagLen = tagLen;
    byte[] h = new byte[16];
    cipher.processBlock(h, 0, h, 0);
    table(h);
    if (iv.length == 12) {
      System.arraycopy(iv, 0, j0, 0, 12);
      j0[15] = 1;
    } else {
      byte[] y = new byte[16];
      for (int o = 0; o < iv.length; o += 16) {
        byte[] b = new byte[16];
        System.arraycopy(iv, o, b, 0, Math.min(16, iv.length - o));
        xor(y, b);
        mult(y);
      }
      byte[] lens = new byte[16];
      putLong(lens, 8, (long) iv.length * 8);
      xor(y, lens);
      mult(y);
      System.arraycopy(y, 0, j0, 0, 16);
    }
    restart();
  }

  private void restart() {
    System.arraycopy(j0, 0, ctr, 0, 16);
    inc32(ctr);
    ksPos = 16;
    java.util.Arrays.fill(ghash, (byte) 0);
    partialLen = 0;
    aadLen = textLen = 0;
    textStarted = false;
    held.reset();
  }

  public int blockSize() { return 16; }
  public int tagLength() { return tagLen; }
  public byte[] iv() { return iv.clone(); }
  public int outputSize(int len, boolean fin) {
    if (encrypt) return fin ? len + tagLen : len;
    if (!fin) return 0;
    return Math.max(0, held.size() + len - tagLen);
  }

  public void updateAAD(byte[] in, int off, int len) {
    if (textStarted) throw new IllegalStateException("AAD must be supplied before encryption/decryption starts");
    check();
    absorb(in, off, len);
    aadLen += len;
  }

  public byte[] update(byte[] in, int off, int len) {
    check();
    if (!encrypt) { held.write(in, off, len); return new byte[0]; }
    return crypt(in, off, len);
  }

  public byte[] doFinal(byte[] in, int off, int len) throws IllegalBlockSizeException, BadPaddingException {
    check();
    try {
      if (encrypt) {
        byte[] body = crypt(in, off, len);
        byte[] tag = tag();
        byte[] out = new byte[body.length + tagLen];
        System.arraycopy(body, 0, out, 0, body.length);
        System.arraycopy(tag, 0, out, body.length, tagLen);
        // the key and IV may not encrypt again (Cipher's init with a new IV is needed)
        done = true;
        return out;
      }
      held.write(in, off, len);
      byte[] all = held.toByteArray();
      if (all.length < tagLen) throw new AEADBadTagException("Input data too short to contain an expected tag length of " + tagLen + "bytes");
      int n = all.length - tagLen;
      finishAad();
      absorb(all, 0, n);
      textLen += n;
      byte[] tag = tag();
      int diff = 0;
      for (int i = 0; i < tagLen; i++) diff |= tag[i] ^ all[n + i];
      if (diff != 0) throw new AEADBadTagException("mac check in GCM failed");
      byte[] out = new byte[n];
      keystream(all, 0, n, out);
      return out;
    } finally {
      if (!encrypt) restart();
    }
  }

  private void check() {
    if (done) throw new IllegalStateException("Cannot reuse iv for GCM encryption");
  }

  private void finishAad() {
    if (textStarted) return;
    textStarted = true;
    if (partialLen > 0) { flushPartial(); }
  }

  private byte[] crypt(byte[] in, int off, int len) {
    finishAad();
    byte[] out = new byte[len];
    keystream(in, off, len, out);
    absorb(out, 0, len);
    textLen += len;
    return out;
  }

  private void keystream(byte[] in, int off, int len, byte[] out) {
    for (int i = 0; i < len; i++) {
      if (ksPos == 16) {
        cipher.processBlock(ctr, 0, ks, 0);
        inc32(ctr);
        ksPos = 0;
      }
      out[i] = (byte) (in[off + i] ^ ks[ksPos++]);
    }
  }

  /** GHASH input, whole blocks as they fill */
  private void absorb(byte[] in, int off, int len) {
    while (len > 0) {
      int n = Math.min(len, 16 - partialLen);
      System.arraycopy(in, off, partial, partialLen, n);
      partialLen += n; off += n; len -= n;
      if (partialLen == 16) flushPartial();
    }
  }

  private void flushPartial() {
    for (int i = partialLen; i < 16; i++) partial[i] = 0;
    xor(ghash, partial);
    mult(ghash);
    partialLen = 0;
  }

  private byte[] tag() {
    if (partialLen > 0) flushPartial();
    byte[] lens = new byte[16];
    putLong(lens, 0, aadLen * 8);
    putLong(lens, 8, textLen * 8);
    xor(ghash, lens);
    mult(ghash);
    byte[] t = new byte[16];
    cipher.processBlock(j0, 0, t, 0);
    xor(t, ghash);
    return t;
  }

  private static void inc32(byte[] c) {
    for (int i = 15; i >= 12; i--) if (++c[i] != 0) break;
  }

  private static void xor(byte[] a, byte[] b) { for (int i = 0; i < 16; i++) a[i] ^= b[i]; }

  private static void putLong(byte[] b, int o, long v) { for (int i = 7; i >= 0; i--) { b[o + i] = (byte) v; v >>>= 8; } }
  private static long getLong(byte[] b, int o) { long v = 0; for (int i = 0; i < 8; i++) v = (v << 8) | (b[o + i] & 0xff); return v; }

  private void table(byte[] h) {
    long vh = getLong(h, 0), vl = getLong(h, 8);
    hl[8] = vl; hh[8] = vh;
    for (int i = 4; i > 0; i >>= 1) {
      long t = (vl & 1) * 0xe1000000L;
      vl = (vh << 63) | (vl >>> 1);
      vh = (vh >>> 1) ^ (t << 32);
      hl[i] = vl; hh[i] = vh;
    }
    for (int i = 2; i <= 8; i *= 2) {
      vh = hh[i]; vl = hl[i];
      for (int j = 1; j < i; j++) { hh[i + j] = vh ^ hh[j]; hl[i + j] = vl ^ hl[j]; }
    }
  }

  /** x = x * H in GF(2^128) */
  private void mult(byte[] x) {
    int lo = x[15] & 0xf;
    long zh = hh[lo], zl = hl[lo];
    for (int i = 15; i >= 0; i--) {
      lo = x[i] & 0xf;
      int hi = (x[i] >> 4) & 0xf;
      int rem;
      if (i != 15) {
        rem = (int) (zl & 0xf);
        zl = (zh << 60) | (zl >>> 4);
        zh = zh >>> 4;
        zh ^= LAST4[rem] << 48;
        zh ^= hh[lo]; zl ^= hl[lo];
      }
      rem = (int) (zl & 0xf);
      zl = (zh << 60) | (zl >>> 4);
      zh = zh >>> 4;
      zh ^= LAST4[rem] << 48;
      zh ^= hh[hi]; zl ^= hl[hi];
    }
    putLong(x, 0, zh);
    putLong(x, 8, zl);
  }
}
