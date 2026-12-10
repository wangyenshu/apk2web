package a2w.crypto;

import a2w.jdk.crypto.AEADBadTagException;
import a2w.jdk.crypto.BadPaddingException;
import a2w.jdk.crypto.IllegalBlockSizeException;
import java.io.ByteArrayOutputStream;

/** ChaCha20 (RFC 8439, 96-bit nonce) alone or as ChaCha20-Poly1305 AEAD; Poly1305 on its own for the MAC. */
public final class ChaCha implements CipherCore {
  private final int[] state = new int[16];
  private final byte[] ks = new byte[64];
  private int ksPos = 64;
  private final int counter0;
  private final boolean aead, encrypt;
  private final byte[] nonce;
  private Poly1305 mac;
  private long aadLen, textLen;
  private boolean textStarted, done;
  private final ByteArrayOutputStream held = new ByteArrayOutputStream();

  public ChaCha(byte[] key, byte[] nonce, int counter, boolean aead, boolean encrypt) {
    if (key.length != 32) throw new IllegalArgumentException("ChaCha20 keys are 32 bytes");
    if (nonce.length != 12) throw new IllegalArgumentException("ChaCha20 nonces are 12 bytes");
    this.aead = aead;
    this.encrypt = encrypt;
    this.nonce = nonce.clone();
    state[0] = 0x61707865; state[1] = 0x3320646e; state[2] = 0x79622d32; state[3] = 0x6b206574;
    for (int i = 0; i < 8; i++) state[4 + i] = le(key, 4 * i);
    for (int i = 0; i < 3; i++) state[13 + i] = le(nonce, 4 * i);
    counter0 = counter;
    restart();
  }

  private void restart() {
    state[12] = aead ? 0 : counter0;
    ksPos = 64;
    held.reset();
    aadLen = textLen = 0;
    textStarted = false;
    if (aead) {
      // the one-time Poly1305 key: block 0's first 32 bytes; the text starts at block 1
      block();
      byte[] otk = new byte[32];
      System.arraycopy(ks, 0, otk, 0, 32);
      mac = new Poly1305(otk);
      ksPos = 64;
    }
  }

  public int blockSize() { return 0; }
  public byte[] iv() { return nonce.clone(); }
  public int outputSize(int len, boolean fin) {
    if (!aead || encrypt) return fin && aead ? len + 16 : len;
    return fin ? Math.max(0, held.size() + len - 16) : 0;
  }

  public void updateAAD(byte[] in, int off, int len) {
    if (!aead) throw new IllegalStateException("ChaCha20 without Poly1305 takes no AAD");
    if (textStarted) throw new IllegalStateException("AAD must be supplied before encryption/decryption starts");
    mac.update(in, off, len);
    aadLen += len;
  }

  public byte[] update(byte[] in, int off, int len) {
    if (done) throw new IllegalStateException("Cannot reuse nonce for ChaCha20-Poly1305 encryption");
    if (aead && !encrypt) { held.write(in, off, len); return new byte[0]; }
    return crypt(in, off, len);
  }

  public byte[] doFinal(byte[] in, int off, int len) throws IllegalBlockSizeException, BadPaddingException {
    if (done) throw new IllegalStateException("Cannot reuse nonce for ChaCha20-Poly1305 encryption");
    try {
      if (!aead) return crypt(in, off, len);
      if (encrypt) {
        byte[] body = crypt(in, off, len);
        byte[] tag = tag();
        byte[] out = new byte[body.length + 16];
        System.arraycopy(body, 0, out, 0, body.length);
        System.arraycopy(tag, 0, out, body.length, 16);
        done = true;
        return out;
      }
      held.write(in, off, len);
      byte[] all = held.toByteArray();
      if (all.length < 16) throw new AEADBadTagException("Input too short: no tag");
      int n = all.length - 16;
      startText();
      mac.update(all, 0, n);
      textLen += n;
      byte[] tag = tag();
      int diff = 0;
      for (int i = 0; i < 16; i++) diff |= tag[i] ^ all[n + i];
      if (diff != 0) throw new AEADBadTagException("mac check in ChaCha20-Poly1305 failed");
      byte[] out = new byte[n];
      keystream(all, 0, n, out);
      return out;
    } finally {
      if (!done) restart();
    }
  }

  private void startText() {
    if (textStarted) return;
    textStarted = true;
    pad16(aadLen);
  }

  private void pad16(long n) {
    int r = (int) (n % 16);
    if (r != 0) mac.update(new byte[16 - r], 0, 16 - r);
  }

  private byte[] crypt(byte[] in, int off, int len) {
    byte[] out = new byte[len];
    keystream(in, off, len, out);
    if (aead) {
      startText();
      mac.update(out, 0, len);
      textLen += len;
    }
    return out;
  }

  private byte[] tag() {
    startText();
    pad16(textLen);
    byte[] lens = new byte[16];
    putLe64(lens, 0, aadLen);
    putLe64(lens, 8, textLen);
    mac.update(lens, 0, 16);
    return mac.doFinal();
  }

  private void keystream(byte[] in, int off, int len, byte[] out) {
    for (int i = 0; i < len; i++) {
      if (ksPos == 64) { block(); ksPos = 0; }
      out[i] = (byte) (in[off + i] ^ ks[ksPos++]);
    }
  }

  private void block() {
    int[] x = state.clone();
    for (int i = 0; i < 10; i++) {
      qr(x, 0, 4, 8, 12); qr(x, 1, 5, 9, 13); qr(x, 2, 6, 10, 14); qr(x, 3, 7, 11, 15);
      qr(x, 0, 5, 10, 15); qr(x, 1, 6, 11, 12); qr(x, 2, 7, 8, 13); qr(x, 3, 4, 9, 14);
    }
    for (int i = 0; i < 16; i++) {
      int v = x[i] + state[i];
      ks[4 * i] = (byte) v; ks[4 * i + 1] = (byte) (v >>> 8); ks[4 * i + 2] = (byte) (v >>> 16); ks[4 * i + 3] = (byte) (v >>> 24);
    }
    state[12]++;
  }

  private static void qr(int[] x, int a, int b, int c, int d) {
    x[a] += x[b]; x[d] = Integer.rotateLeft(x[d] ^ x[a], 16);
    x[c] += x[d]; x[b] = Integer.rotateLeft(x[b] ^ x[c], 12);
    x[a] += x[b]; x[d] = Integer.rotateLeft(x[d] ^ x[a], 8);
    x[c] += x[d]; x[b] = Integer.rotateLeft(x[b] ^ x[c], 7);
  }

  static int le(byte[] b, int o) { return (b[o] & 0xff) | ((b[o + 1] & 0xff) << 8) | ((b[o + 2] & 0xff) << 16) | ((b[o + 3] & 0xff) << 24); }
  static void putLe64(byte[] b, int o, long v) { for (int i = 0; i < 8; i++) { b[o + i] = (byte) v; v >>>= 8; } }

  /** Poly1305 (RFC 8439) with 26-bit limbs */
  public static final class Poly1305 {
    private final int r0, r1, r2, r3, r4, s1, s2, s3, s4;
    private final int[] pad = new int[4];
    private int h0, h1, h2, h3, h4;
    private final byte[] buf = new byte[16];
    private int bufLen;

    public Poly1305(byte[] key) {
      int t0 = le(key, 0), t1 = le(key, 4), t2 = le(key, 8), t3 = le(key, 12);
      r0 = t0 & 0x3ffffff;
      r1 = ((t0 >>> 26) | (t1 << 6)) & 0x3ffff03;
      r2 = ((t1 >>> 20) | (t2 << 12)) & 0x3ffc0ff;
      r3 = ((t2 >>> 14) | (t3 << 18)) & 0x3f03fff;
      r4 = (t3 >>> 8) & 0x00fffff;
      s1 = r1 * 5; s2 = r2 * 5; s3 = r3 * 5; s4 = r4 * 5;
      for (int i = 0; i < 4; i++) pad[i] = le(key, 16 + 4 * i);
    }

    public void update(byte[] in, int off, int len) {
      while (len > 0) {
        int n = Math.min(len, 16 - bufLen);
        System.arraycopy(in, off, buf, bufLen, n);
        bufLen += n; off += n; len -= n;
        if (bufLen == 16) { block(buf, 1 << 24); bufLen = 0; }
      }
    }

    private void block(byte[] m, int hibit) {
      long t0 = le(m, 0) & 0xffffffffL, t1 = le(m, 4) & 0xffffffffL, t2 = le(m, 8) & 0xffffffffL, t3 = le(m, 12) & 0xffffffffL;
      h0 += (int) (t0 & 0x3ffffff);
      h1 += (int) ((((t1 << 32) | t0) >>> 26) & 0x3ffffff);
      h2 += (int) ((((t2 << 32) | t1) >>> 20) & 0x3ffffff);
      h3 += (int) ((((t3 << 32) | t2) >>> 14) & 0x3ffffff);
      h4 += (int) (t3 >>> 8) | hibit;
      long d0 = (long) h0 * r0 + (long) h1 * s4 + (long) h2 * s3 + (long) h3 * s2 + (long) h4 * s1;
      long d1 = (long) h0 * r1 + (long) h1 * r0 + (long) h2 * s4 + (long) h3 * s3 + (long) h4 * s2;
      long d2 = (long) h0 * r2 + (long) h1 * r1 + (long) h2 * r0 + (long) h3 * s4 + (long) h4 * s3;
      long d3 = (long) h0 * r3 + (long) h1 * r2 + (long) h2 * r1 + (long) h3 * r0 + (long) h4 * s4;
      long d4 = (long) h0 * r4 + (long) h1 * r3 + (long) h2 * r2 + (long) h3 * r1 + (long) h4 * r0;
      long c = d0 >>> 26; h0 = (int) d0 & 0x3ffffff;
      d1 += c; c = d1 >>> 26; h1 = (int) d1 & 0x3ffffff;
      d2 += c; c = d2 >>> 26; h2 = (int) d2 & 0x3ffffff;
      d3 += c; c = d3 >>> 26; h3 = (int) d3 & 0x3ffffff;
      d4 += c; c = d4 >>> 26; h4 = (int) d4 & 0x3ffffff;
      h0 += (int) c * 5; c = h0 >>> 26; h0 &= 0x3ffffff;
      h1 += (int) c;
    }

    public byte[] doFinal() {
      if (bufLen > 0) {
        buf[bufLen] = 1;
        for (int i = bufLen + 1; i < 16; i++) buf[i] = 0;
        block(buf, 0);
        bufLen = 0;
      }
      int c = h1 >>> 26; h1 &= 0x3ffffff;
      h2 += c; c = h2 >>> 26; h2 &= 0x3ffffff;
      h3 += c; c = h3 >>> 26; h3 &= 0x3ffffff;
      h4 += c; c = h4 >>> 26; h4 &= 0x3ffffff;
      h0 += c * 5; c = h0 >>> 26; h0 &= 0x3ffffff;
      h1 += c;
      // h - p, selected when h >= p
      int g0 = h0 + 5; c = g0 >>> 26; g0 &= 0x3ffffff;
      int g1 = h1 + c; c = g1 >>> 26; g1 &= 0x3ffffff;
      int g2 = h2 + c; c = g2 >>> 26; g2 &= 0x3ffffff;
      int g3 = h3 + c; c = g3 >>> 26; g3 &= 0x3ffffff;
      int g4 = h4 + c - (1 << 26);
      int mask = (g4 >>> 31) - 1;   // all ones when g4 >= 0 (h >= p)
      g0 &= mask; g1 &= mask; g2 &= mask; g3 &= mask; g4 &= mask;
      mask = ~mask;
      h0 = (h0 & mask) | g0; h1 = (h1 & mask) | g1; h2 = (h2 & mask) | g2; h3 = (h3 & mask) | g3; h4 = (h4 & mask) | g4;
      long f0 = ((h0) | ((long) h1 << 26)) & 0xffffffffL;
      long f1 = ((h1 >>> 6) | ((long) h2 << 20)) & 0xffffffffL;
      long f2 = ((h2 >>> 12) | ((long) h3 << 14)) & 0xffffffffL;
      long f3 = ((h3 >>> 18) | ((long) h4 << 8)) & 0xffffffffL;
      f0 += pad[0] & 0xffffffffL;
      f1 += (pad[1] & 0xffffffffL) + (f0 >>> 32);
      f2 += (pad[2] & 0xffffffffL) + (f1 >>> 32);
      f3 += (pad[3] & 0xffffffffL) + (f2 >>> 32);
      byte[] out = new byte[16];
      long[] f = {f0, f1, f2, f3};
      for (int i = 0; i < 4; i++) for (int j = 0; j < 4; j++) out[4 * i + j] = (byte) (f[i] >>> (8 * j));
      return out;
    }
  }
}
