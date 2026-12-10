package a2w.crypto;

import java.math.BigInteger;

/** X25519 (RFC 7748): the Montgomery ladder on Curve25519, over little-endian 32-byte strings. */
public final class X25519 {
  private X25519() {}

  public static final int KEY_SIZE = 32;
  private static final BigInteger P = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19));
  private static final BigInteger A24 = BigInteger.valueOf(121665);
  private static final BigInteger P_MINUS_2 = P.subtract(BigInteger.valueOf(2));
  /** the base point's u-coordinate */
  public static final byte[] BASE = new byte[32];
  static { BASE[0] = 9; }

  /** the scalar's clamping: the low three bits cleared, bit 255 cleared and bit 254 set */
  public static byte[] clamp(byte[] k) {
    byte[] c = k.clone();
    c[0] &= (byte) 248;
    c[31] &= 127;
    c[31] |= 64;
    return c;
  }

  /** k·u: the shared secret of a private scalar and a public u-coordinate */
  public static byte[] scalarMult(byte[] k, byte[] u) {
    if (k.length != 32 || u.length != 32) throw new IllegalArgumentException("X25519 keys are 32 bytes");
    BigInteger kk = decode(clamp(k));
    byte[] um = u.clone();
    um[31] &= 127;   // the most significant bit is masked
    BigInteger x1 = decode(um).mod(P);
    BigInteger x2 = BigInteger.ONE, z2 = BigInteger.ZERO, x3 = x1, z3 = BigInteger.ONE;
    boolean swap = false;
    for (int t = 254; t >= 0; t--) {
      boolean kt = kk.testBit(t);
      if (swap ^ kt) {
        BigInteger x = x2; x2 = x3; x3 = x;
        BigInteger z = z2; z2 = z3; z3 = z;
      }
      swap = kt;
      BigInteger a = x2.add(z2).mod(P), aa = a.multiply(a).mod(P);
      BigInteger b = x2.subtract(z2).mod(P), bb = b.multiply(b).mod(P);
      BigInteger e = aa.subtract(bb).mod(P);
      BigInteger c = x3.add(z3).mod(P), d = x3.subtract(z3).mod(P);
      BigInteger da = d.multiply(a).mod(P), cb = c.multiply(b).mod(P);
      BigInteger s = da.add(cb).mod(P), m = da.subtract(cb).mod(P);
      x3 = s.multiply(s).mod(P);
      z3 = x1.multiply(m.multiply(m)).mod(P);
      x2 = aa.multiply(bb).mod(P);
      z2 = e.multiply(aa.add(A24.multiply(e))).mod(P);
    }
    if (swap) {
      x2 = x3;
      z2 = z3;
    }
    return encode(x2.multiply(z2.modPow(P_MINUS_2, P)).mod(P));
  }

  /** the public key of a private key */
  public static byte[] publicKey(byte[] k) { return scalarMult(k, BASE); }

  /** whether a shared secret is all zeros (a small-order public key) */
  public static boolean isZero(byte[] s) {
    int acc = 0;
    for (byte b : s) acc |= b;
    return acc == 0;
  }

  private static BigInteger decode(byte[] le) {
    byte[] be = new byte[33];
    for (int i = 0; i < 32; i++) be[32 - i] = le[i];
    return new BigInteger(be);
  }
  private static byte[] encode(BigInteger v) {
    byte[] be = v.toByteArray(), le = new byte[32];
    for (int i = 0; i < 32 && i < be.length; i++) le[i] = be[be.length - 1 - i];
    return le;
  }
}
