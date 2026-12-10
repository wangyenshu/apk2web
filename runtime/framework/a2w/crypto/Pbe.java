package a2w.crypto;

import a2w.jdk.MessageDigest;

/** Password-based key derivation: PKCS #12's (RFC 7292 appendix B) and PKCS #5 v1's PBKDF1. */
public final class Pbe {
  private Pbe() {}
  public static final int KEY = 1, IV = 2, MAC = 3;

  /** a password as PKCS #12 takes it: big-endian UTF-16 and two zero bytes (Bouncy Castle: nothing for an empty one) */
  public static byte[] pkcs12Password(char[] password) {
    if (password == null || password.length == 0) return new byte[0];
    byte[] b = new byte[(password.length + 1) * 2];
    for (int i = 0; i < password.length; i++) {
      b[2 * i] = (byte) (password[i] >>> 8);
      b[2 * i + 1] = (byte) password[i];
    }
    return b;
  }

  /** PKCS #5's: the low 8 bits of each character */
  public static byte[] pkcs5Password(char[] password) {
    if (password == null) return new byte[0];
    byte[] b = new byte[password.length];
    for (int i = 0; i < password.length; i++) b[i] = (byte) password[i];
    return b;
  }

  public static byte[] utf8Password(char[] password) {
    if (password == null) return new byte[0];
    return new String(password).getBytes(java.nio.charset.StandardCharsets.UTF_8);
  }

  /** n bytes of key, IV or MAC key material (id KEY, IV or MAC) */
  public static byte[] pkcs12(String digest, byte[] password, byte[] salt, int iterations, int id, int n) {
    MessageDigest md = MessageDigest.newDigest(digest);
    int u = md.getDigestLength();
    int v = u > 32 ? 128 : 64;
    byte[] d = new byte[v];
    java.util.Arrays.fill(d, (byte) id);
    byte[] s = repeat(salt, v);
    byte[] p = repeat(password, v);
    byte[] i = new byte[s.length + p.length];
    System.arraycopy(s, 0, i, 0, s.length);
    System.arraycopy(p, 0, i, s.length, p.length);
    byte[] out = new byte[n];
    byte[] b = new byte[v];
    int c = (n + u - 1) / u;
    for (int block = 1; block <= c; block++) {
      md.update(d);
      md.update(i);
      byte[] a = md.digest();
      for (int r = 1; r < iterations; r++) a = md.digest(a);
      for (int k = 0; k < v; k++) b[k] = a[k % u];
      for (int j = 0; j < i.length / v; j++) add(i, j * v, b, v);
      int off = (block - 1) * u;
      System.arraycopy(a, 0, out, off, Math.min(u, n - off));
    }
    return out;
  }

  private static byte[] repeat(byte[] x, int v) {
    if (x == null || x.length == 0) return new byte[0];
    int len = v * ((x.length + v - 1) / v);
    byte[] r = new byte[len];
    for (int k = 0; k < len; k++) r[k] = x[k % x.length];
    return r;
  }

  /** i[off..off+v) = (i[off..off+v) + b + 1) mod 2^(8v) */
  private static void add(byte[] i, int off, byte[] b, int v) {
    int carry = 1;
    for (int k = v - 1; k >= 0; k--) {
      int x = (i[off + k] & 0xff) + (b[k] & 0xff) + carry;
      i[off + k] = (byte) x;
      carry = x >>> 8;
    }
  }

  /** PBKDF1 (MD5 or SHA-1): the digest of password and salt, rehashed; at most the digest's length */
  public static byte[] pbkdf1(String digest, byte[] password, byte[] salt, int iterations, int n) {
    MessageDigest md = MessageDigest.newDigest(digest);
    md.update(password);
    md.update(salt);
    byte[] t = md.digest();
    for (int r = 1; r < iterations; r++) t = md.digest(t);
    return java.util.Arrays.copyOf(t, n);
  }
}
