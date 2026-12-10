package a2w.crypto;

import a2w.jdk.MessageDigest;

/** HMAC (RFC 2104) over the digests, AES-CMAC (NIST SP 800-38B), Poly1305, and PBKDF2 (RFC 8018) over HMAC. */
public final class Macs {
  private Macs() {}

  public interface Core {
    int length();
    void update(byte[] in, int off, int len);
    byte[] doFinal();   // and reset
    void reset();
  }

  /** a digest by its standard name (MD5, SHA-1, SHA-224, SHA-256, SHA-384, SHA-512) */
  public static MessageDigest digest(String name) {
    return MessageDigest.newDigest(name);
  }

  public static int blockSize(String digest) {
    String u = digest.toUpperCase().replace("-", "");
    return u.equals("SHA384") || u.equals("SHA512") ? 128 : 64;
  }

  public static final class Hmac implements Core {
    private final MessageDigest inner, outer;
    private final byte[] ipad, opad;
    private final int len;

    public Hmac(String digest, byte[] key) {
      inner = digest(digest);
      outer = digest(digest);
      int bs = blockSize(digest);
      if (key.length > bs) key = digest(digest).digest(key);
      ipad = new byte[bs];
      opad = new byte[bs];
      for (int i = 0; i < bs; i++) {
        byte k = i < key.length ? key[i] : 0;
        ipad[i] = (byte) (k ^ 0x36);
        opad[i] = (byte) (k ^ 0x5c);
      }
      len = inner.getDigestLength();
      reset();
    }
    public int length() { return len; }
    public void reset() { inner.reset(); inner.update(ipad); }
    public void update(byte[] in, int off, int n) { inner.update(in, off, n); }
    public byte[] doFinal() {
      byte[] h = inner.digest();
      outer.reset();
      outer.update(opad);
      outer.update(h);
      byte[] r = outer.digest();
      reset();
      return r;
    }
  }

  public static final class Cmac implements Core {
    private final BlockCipher aes = new Aes();
    private final byte[] k1 = new byte[16], k2 = new byte[16], x = new byte[16], buf = new byte[16];
    private int bufLen;

    public Cmac(byte[] key) {
      aes.init(true, key);
      byte[] l = new byte[16];
      aes.processBlock(l, 0, l, 0);
      dbl(l, k1);
      dbl(k1, k2);
    }
    private static void dbl(byte[] in, byte[] out) {
      int carry = 0;
      for (int i = 15; i >= 0; i--) {
        int b = in[i] & 0xff;
        out[i] = (byte) ((b << 1) | carry);
        carry = b >>> 7;
      }
      if ((in[0] & 0x80) != 0) out[15] ^= (byte) 0x87;
    }
    public int length() { return 16; }
    public void reset() { java.util.Arrays.fill(x, (byte) 0); bufLen = 0; }
    public void update(byte[] in, int off, int n) {
      while (n > 0) {
        if (bufLen == 16) {
          for (int i = 0; i < 16; i++) x[i] ^= buf[i];
          aes.processBlock(x, 0, x, 0);
          bufLen = 0;
        }
        int k = Math.min(n, 16 - bufLen);
        System.arraycopy(in, off, buf, bufLen, k);
        bufLen += k; off += k; n -= k;
      }
    }
    public byte[] doFinal() {
      byte[] last = new byte[16];
      if (bufLen == 16) {
        for (int i = 0; i < 16; i++) last[i] = (byte) (buf[i] ^ k1[i]);
      } else {
        System.arraycopy(buf, 0, last, 0, bufLen);
        last[bufLen] = (byte) 0x80;
        for (int i = 0; i < 16; i++) last[i] ^= k2[i];
      }
      for (int i = 0; i < 16; i++) x[i] ^= last[i];
      byte[] t = new byte[16];
      aes.processBlock(x, 0, t, 0);
      reset();
      return t;
    }
  }

  public static final class Poly implements Core {
    private final byte[] key;
    private ChaCha.Poly1305 p;
    public Poly(byte[] key) {
      if (key.length != 32) throw new IllegalArgumentException("Poly1305 keys are 32 bytes");
      this.key = key.clone();
      reset();
    }
    public int length() { return 16; }
    public void reset() { p = new ChaCha.Poly1305(key); }
    public void update(byte[] in, int off, int n) { p.update(in, off, n); }
    public byte[] doFinal() { byte[] r = p.doFinal(); reset(); return r; }
  }

  /** PBKDF2 with HMAC over the digest: keyLen bytes */
  public static byte[] pbkdf2(String digest, byte[] password, byte[] salt, int iterations, int keyLen) {
    Hmac prf = new Hmac(digest, password);
    int hLen = prf.length();
    byte[] out = new byte[keyLen];
    int blocks = (keyLen + hLen - 1) / hLen;
    for (int b = 1; b <= blocks; b++) {
      prf.update(salt, 0, salt.length);
      prf.update(new byte[] {(byte) (b >>> 24), (byte) (b >>> 16), (byte) (b >>> 8), (byte) b}, 0, 4);
      byte[] u = prf.doFinal();
      byte[] t = u.clone();
      for (int i = 1; i < iterations; i++) {
        prf.update(u, 0, u.length);
        u = prf.doFinal();
        for (int j = 0; j < t.length; j++) t[j] ^= u[j];
      }
      int o = (b - 1) * hLen;
      System.arraycopy(t, 0, out, o, Math.min(hLen, keyLen - o));
    }
    return out;
  }
}
