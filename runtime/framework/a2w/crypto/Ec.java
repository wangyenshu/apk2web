package a2w.crypto;

import java.math.BigInteger;
import java.security.SecureRandom;

/** Elliptic curves over prime fields (SEC 2): points in Jacobian coordinates, ECDSA, ECDH, point encodings. */
public final class Ec {
  private Ec() {}
  private static final BigInteger TWO = BigInteger.valueOf(2), THREE = BigInteger.valueOf(3);

  public static final class Curve {
    public final String name, oid;
    public final String[] aliases;
    public final BigInteger p, a, b, gx, gy, n;
    public final int h;
    Curve(String name, String oid, String[] aliases, String p, String a, String b, String gx, String gy, String n) {
      this.name = name; this.oid = oid; this.aliases = aliases;
      this.p = new BigInteger(p, 16); this.a = new BigInteger(a, 16); this.b = new BigInteger(b, 16);
      this.gx = new BigInteger(gx, 16); this.gy = new BigInteger(gy, 16); this.n = new BigInteger(n, 16); this.h = 1;
    }
    public int fieldSize() { return p.bitLength(); }
    public int fieldBytes() { return (p.bitLength() + 7) / 8; }
    public BigInteger[] g() { return new BigInteger[] {gx, gy}; }
  }

  public static final Curve P224 = new Curve("secp224r1", "1.3.132.0.33", new String[] {"P-224", "NIST P-224"},
      "ffffffffffffffffffffffffffffffff000000000000000000000001", "fffffffffffffffffffffffffffffffefffffffffffffffffffffffe",
      "b4050a850c04b3abf54132565044b0b7d7bfd8ba270b39432355ffb4", "b70e0cbd6bb4bf7f321390b94a03c1d356c21122343280d6115c1d21",
      "bd376388b5f723fb4c22dfe6cd4375a05a07476444d5819985007e34", "ffffffffffffffffffffffffffff16a2e0b8f03e13dd29455c5c2a3d");
  public static final Curve P256 = new Curve("secp256r1", "1.2.840.10045.3.1.7", new String[] {"prime256v1", "P-256", "NIST P-256"},
      "ffffffff00000001000000000000000000000000ffffffffffffffffffffffff", "ffffffff00000001000000000000000000000000fffffffffffffffffffffffc",
      "5ac635d8aa3a93e7b3ebbd55769886bc651d06b0cc53b0f63bce3c3e27d2604b", "6b17d1f2e12c4247f8bce6e563a440f277037d812deb33a0f4a13945d898c296",
      "4fe342e2fe1a7f9b8ee7eb4a7c0f9e162bce33576b315ececbb6406837bf51f5", "ffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632551");
  public static final Curve P384 = new Curve("secp384r1", "1.3.132.0.34", new String[] {"P-384", "NIST P-384"},
      "fffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffeffffffff0000000000000000ffffffff",
      "fffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffeffffffff0000000000000000fffffffc",
      "b3312fa7e23ee7e4988e056be3f82d19181d9c6efe8141120314088f5013875ac656398d8a2ed19d2a85c8edd3ec2aef",
      "aa87ca22be8b05378eb1c71ef320ad746e1d3b628ba79b9859f741e082542a385502f25dbf55296c3a545e3872760ab7",
      "3617de4a96262c6f5d9e98bf9292dc29f8f41dbd289a147ce9da3113b5f0b8c00a60b1ce1d7e819d7a431d7c90ea0e5f",
      "ffffffffffffffffffffffffffffffffffffffffffffffffc7634d81f4372ddf581a0db248b0a77aecec196accc52973");
  public static final Curve P521 = new Curve("secp521r1", "1.3.132.0.35", new String[] {"P-521", "NIST P-521"},
      "1ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff",
      "1fffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffc",
      "51953eb9618e1c9a1f929a21a0b68540eea2da725b99b315f3b8b489918ef109e156193951ec7e937b1652c0bd3bb1bf073573df883d2c34f1ef451fd46b503f00",
      "c6858e06b70404e9cd9e3ecb662395b4429c648139053fb521f828af606b4d3dbaa14b5e77efe75928fe1dc127a2ffa8de3348b3c1856a429bf97e7e31c2e5bd66",
      "11839296a789a3bc0045c8a5fb42c7d1bd998f54449579b446817afbd17273e662c97ee72995ef42640c550b9013fad0761353c7086a272c24088be94769fd16650",
      "1fffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffa51868783bf2f966b7fcc0148f709a5d03bb5c9b8899c47aebb6fb71e91386409");
  public static final Curve[] CURVES = {P224, P256, P384, P521};

  public static Curve byName(String name) {
    for (Curve c : CURVES) {
      if (c.name.equalsIgnoreCase(name) || c.oid.equals(name)) return c;
      for (String a : c.aliases) if (a.equalsIgnoreCase(name)) return c;
    }
    return null;
  }
  public static Curve bySize(int bits) {
    for (Curve c : CURVES) if (c.fieldSize() == bits) return c;
    return null;
  }
  /** the named curve with these parameters (ECParameterSpec's field, a, b, generator and order) */
  public static Curve byParams(BigInteger p, BigInteger a, BigInteger b, BigInteger gx, BigInteger gy, BigInteger n) {
    for (Curve c : CURVES) {
      if (c.p.equals(p) && c.a.equals(a) && c.b.equals(b) && c.gx.equals(gx) && c.gy.equals(gy) && c.n.equals(n)) return c;
    }
    return null;
  }

  // ------------------------------------------------------------------ points: affine {x, y}, null for infinity

  public static boolean onCurve(Curve c, BigInteger x, BigInteger y) {
    if (x.signum() < 0 || y.signum() < 0 || x.compareTo(c.p) >= 0 || y.compareTo(c.p) >= 0) return false;
    BigInteger l = y.multiply(y).mod(c.p);
    BigInteger r = x.multiply(x).multiply(x).add(c.a.multiply(x)).add(c.b).mod(c.p);
    return l.equals(r);
  }

  /** k * (x, y) */
  public static BigInteger[] multiply(Curve c, BigInteger[] pt, BigInteger k) {
    k = k.mod(c.n);
    BigInteger[] r = null;   // Jacobian {X, Y, Z}
    BigInteger[] q = {pt[0], pt[1], BigInteger.ONE};
    for (int i = k.bitLength() - 1; i >= 0; i--) {
      r = dbl(c, r);
      if (k.testBit(i)) r = add(c, r, q);
    }
    return affine(c, r);
  }

  /** u1*G + u2*Q */
  public static BigInteger[] multiplyAdd(Curve c, BigInteger u1, BigInteger[] q, BigInteger u2) {
    BigInteger[] a = multiply(c, c.g(), u1), b = multiply(c, q, u2);
    if (a == null) return b;
    if (b == null) return a;
    return affine(c, add(c, new BigInteger[] {a[0], a[1], BigInteger.ONE}, new BigInteger[] {b[0], b[1], BigInteger.ONE}));
  }

  private static BigInteger[] affine(Curve c, BigInteger[] j) {
    if (j == null || j[2].signum() == 0) return null;
    BigInteger zi = j[2].modInverse(c.p), zi2 = zi.multiply(zi).mod(c.p);
    return new BigInteger[] {j[0].multiply(zi2).mod(c.p), j[1].multiply(zi2).multiply(zi).mod(c.p)};
  }

  private static BigInteger[] dbl(Curve c, BigInteger[] P) {
    if (P == null || P[1].signum() == 0) return null;
    BigInteger p = c.p, X = P[0], Y = P[1], Z = P[2];
    BigInteger YY = Y.multiply(Y).mod(p);
    BigInteger S = X.multiply(YY).shiftLeft(2).mod(p);
    BigInteger ZZ = Z.multiply(Z).mod(p);
    BigInteger M = X.multiply(X).multiply(THREE).add(c.a.multiply(ZZ).multiply(ZZ)).mod(p);
    BigInteger X3 = M.multiply(M).subtract(S.shiftLeft(1)).mod(p);
    BigInteger Y3 = M.multiply(S.subtract(X3)).subtract(YY.multiply(YY).shiftLeft(3)).mod(p);
    BigInteger Z3 = Y.multiply(Z).shiftLeft(1).mod(p);
    return new BigInteger[] {X3, Y3, Z3};
  }

  private static BigInteger[] add(Curve c, BigInteger[] P, BigInteger[] Q) {
    if (P == null) return Q;
    if (Q == null) return P;
    BigInteger p = c.p;
    BigInteger Z1Z1 = P[2].multiply(P[2]).mod(p), Z2Z2 = Q[2].multiply(Q[2]).mod(p);
    BigInteger U1 = P[0].multiply(Z2Z2).mod(p), U2 = Q[0].multiply(Z1Z1).mod(p);
    BigInteger S1 = P[1].multiply(Q[2]).multiply(Z2Z2).mod(p), S2 = Q[1].multiply(P[2]).multiply(Z1Z1).mod(p);
    BigInteger H = U2.subtract(U1).mod(p), R = S2.subtract(S1).mod(p);
    if (H.signum() == 0) return R.signum() == 0 ? dbl(c, P) : null;
    BigInteger HH = H.multiply(H).mod(p), HHH = HH.multiply(H).mod(p), V = U1.multiply(HH).mod(p);
    BigInteger X3 = R.multiply(R).subtract(HHH).subtract(V.shiftLeft(1)).mod(p);
    BigInteger Y3 = R.multiply(V.subtract(X3)).subtract(S1.multiply(HHH)).mod(p);
    BigInteger Z3 = P[2].multiply(Q[2]).multiply(H).mod(p);
    return new BigInteger[] {X3, Y3, Z3};
  }

  // ------------------------------------------------------------------ keys, ECDSA, ECDH

  /** {d, x, y}: a private scalar in [1, n-1] and its public point */
  public static BigInteger[] generate(Curve c, SecureRandom random) {
    BigInteger d;
    do { d = new BigInteger(c.n.bitLength() + 64, random).mod(c.n.subtract(BigInteger.ONE)).add(BigInteger.ONE); } while (d.signum() == 0);
    BigInteger[] q = multiply(c, c.g(), d);
    return new BigInteger[] {d, q[0], q[1]};
  }

  /** the leftmost bits of a hash as an integer (SEC 1, 4.1.3 step 5) */
  private static BigInteger hashToInt(Curve c, byte[] hash) {
    BigInteger z = new BigInteger(1, hash);
    int excess = hash.length * 8 - c.n.bitLength();
    return excess > 0 ? z.shiftRight(excess) : z;
  }

  /** {r, s} */
  public static BigInteger[] sign(Curve c, BigInteger d, byte[] hash, SecureRandom random) {
    BigInteger z = hashToInt(c, hash);
    while (true) {
      BigInteger k = new BigInteger(c.n.bitLength() + 64, random).mod(c.n);
      if (k.signum() == 0) continue;
      BigInteger[] R = multiply(c, c.g(), k);
      if (R == null) continue;
      BigInteger r = R[0].mod(c.n);
      if (r.signum() == 0) continue;
      BigInteger s = k.modInverse(c.n).multiply(z.add(r.multiply(d))).mod(c.n);
      if (s.signum() == 0) continue;
      return new BigInteger[] {r, s};
    }
  }

  public static boolean verify(Curve c, BigInteger[] q, byte[] hash, BigInteger r, BigInteger s) {
    if (r.signum() <= 0 || s.signum() <= 0 || r.compareTo(c.n) >= 0 || s.compareTo(c.n) >= 0) return false;
    BigInteger z = hashToInt(c, hash);
    BigInteger w = s.modInverse(c.n);
    BigInteger[] R = multiplyAdd(c, z.multiply(w).mod(c.n), q, r.multiply(w).mod(c.n));
    return R != null && R[0].mod(c.n).equals(r);
  }

  /** the shared secret: the x coordinate of d*Q, fieldBytes long */
  public static byte[] agree(Curve c, BigInteger d, BigInteger[] q) {
    BigInteger[] s = multiply(c, q, d);
    if (s == null) throw new IllegalStateException("The shared point is the point at infinity");
    return Der.unsigned(s[0], c.fieldBytes());
  }

  // ------------------------------------------------------------------ encodings

  /** X9.62 uncompressed point (04 x y) */
  public static byte[] encodePoint(Curve c, BigInteger x, BigInteger y) {
    int n = c.fieldBytes();
    byte[] r = new byte[1 + 2 * n];
    r[0] = 4;
    System.arraycopy(Der.unsigned(x, n), 0, r, 1, n);
    System.arraycopy(Der.unsigned(y, n), 0, r, 1 + n, n);
    return r;
  }

  /** an uncompressed or compressed point, checked to be on the curve */
  public static BigInteger[] decodePoint(Curve c, byte[] b) {
    int n = c.fieldBytes();
    if (b.length == 1 + 2 * n && b[0] == 4) {
      byte[] x = new byte[n], y = new byte[n];
      System.arraycopy(b, 1, x, 0, n);
      System.arraycopy(b, 1 + n, y, 0, n);
      BigInteger X = new BigInteger(1, x), Y = new BigInteger(1, y);
      if (!onCurve(c, X, Y)) throw new IllegalArgumentException("Point is not on the curve");
      return new BigInteger[] {X, Y};
    }
    if (b.length == 1 + n && (b[0] == 2 || b[0] == 3)) {
      byte[] x = new byte[n];
      System.arraycopy(b, 1, x, 0, n);
      BigInteger X = new BigInteger(1, x);
      BigInteger rhs = X.multiply(X).multiply(X).add(c.a.multiply(X)).add(c.b).mod(c.p);
      BigInteger Y = sqrt(rhs, c.p);
      if (Y == null) throw new IllegalArgumentException("Point is not on the curve");
      if (Y.testBit(0) != (b[0] == 3)) Y = c.p.subtract(Y);
      return new BigInteger[] {X, Y};
    }
    throw new IllegalArgumentException("Unsupported point encoding");
  }

  /** a square root mod the prime p (Tonelli-Shanks), or null */
  static BigInteger sqrt(BigInteger a, BigInteger p) {
    if (a.signum() == 0) return a;
    if (!a.modPow(p.subtract(BigInteger.ONE).shiftRight(1), p).equals(BigInteger.ONE)) return null;
    if (p.testBit(1)) return a.modPow(p.add(BigInteger.ONE).shiftRight(2), p);   // p = 3 mod 4
    BigInteger q = p.subtract(BigInteger.ONE);
    int s = q.getLowestSetBit();
    q = q.shiftRight(s);
    BigInteger z = TWO;
    while (z.modPow(p.subtract(BigInteger.ONE).shiftRight(1), p).equals(BigInteger.ONE)) z = z.add(BigInteger.ONE);
    BigInteger m = BigInteger.valueOf(s), c = z.modPow(q, p), t = a.modPow(q, p), r = a.modPow(q.add(BigInteger.ONE).shiftRight(1), p);
    while (!t.equals(BigInteger.ONE)) {
      int i = 0;
      BigInteger t2 = t;
      while (!t2.equals(BigInteger.ONE)) { t2 = t2.multiply(t2).mod(p); i++; }
      BigInteger b = c.modPow(BigInteger.ONE.shiftLeft(m.intValue() - i - 1), p);
      m = BigInteger.valueOf(i);
      c = b.multiply(b).mod(p);
      t = t.multiply(c).mod(p);
      r = r.multiply(b).mod(p);
    }
    return r;
  }

  /** ECDSA signature DER: SEQUENCE { r INTEGER, s INTEGER } */
  public static byte[] encodeSignature(BigInteger r, BigInteger s) { return Der.seq(Der.integer(r), Der.integer(s)); }
  public static BigInteger[] decodeSignature(byte[] sig) throws java.io.IOException {
    Der.Value v = Der.read(sig);
    v.expect(Der.SEQUENCE);
    java.util.List<Der.Value> c = v.children();
    if (c.size() != 2) throw new java.io.IOException("Not an ECDSA signature");
    return new BigInteger[] {c.get(0).integer(), c.get(1).integer()};
  }
}
