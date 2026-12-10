package a2w.crypto.jca;

import a2w.crypto.Der;
import a2w.crypto.Ec;
import a2w.crypto.Rsa;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.Key;
import a2w.jdk.sec.spec.InvalidKeySpecException;
import a2w.jdk.security.PrivateKey;
import a2w.jdk.security.PublicKey;
import a2w.jdk.security.interfaces.ECPrivateKey;
import a2w.jdk.security.interfaces.ECPublicKey;
import a2w.jdk.security.interfaces.RSAPrivateCrtKey;
import a2w.jdk.security.interfaces.RSAPrivateKey;
import a2w.jdk.security.interfaces.RSAPublicKey;
import a2w.jdk.security.spec.ECFieldFp;
import a2w.jdk.security.spec.ECParameterSpec;
import a2w.jdk.security.spec.ECPoint;
import a2w.jdk.security.spec.EllipticCurve;
import java.io.IOException;
import java.math.BigInteger;
import java.util.List;

/**
 * The provider's RSA and EC keys, with their standard encodings (X.509 SubjectPublicKeyInfo, PKCS#8 PrivateKeyInfo with
 * RFC 8017 and RFC 5915 inner keys), and conversions from other providers' keys.
 */
public final class Keys {
  private Keys() {}
  static final String RSA_OID = "1.2.840.113549.1.1.1", EC_OID = "1.2.840.10045.2.1";

  // ------------------------------------------------------------------ RSA

  public static final class RsaPublic implements RSAPublicKey {
    private static final long serialVersionUID = 1L;
    final BigInteger n, e;
    RsaPublic(BigInteger n, BigInteger e) { this.n = n; this.e = e; }
    public BigInteger getModulus() { return n; }
    public BigInteger getPublicExponent() { return e; }
    public String getAlgorithm() { return "RSA"; }
    public String getFormat() { return "X.509"; }
    public byte[] getEncoded() {
      return Der.seq(Der.seq(Der.oid(RSA_OID), Der.nul()), Der.bits(Der.seq(Der.integer(n), Der.integer(e))));
    }
    public boolean equals(Object o) {
      return o instanceof RSAPublicKey && n.equals(((RSAPublicKey) o).getModulus()) && e.equals(((RSAPublicKey) o).getPublicExponent());
    }
    public int hashCode() { return n.hashCode() ^ e.hashCode(); }
    public String toString() { return "OpenSSLRSAPublicKey{modulus=" + n.toString(16) + ",publicExponent=" + e.toString(16) + "}"; }
    Rsa.Key key() { return new Rsa.Key(n, e, null, null, null, null, null, null); }
  }

  public static class RsaPrivate implements RSAPrivateKey {
    private static final long serialVersionUID = 1L;
    final BigInteger n, d;
    RsaPrivate(BigInteger n, BigInteger d) { this.n = n; this.d = d; }
    public BigInteger getModulus() { return n; }
    public BigInteger getPrivateExponent() { return d; }
    public String getAlgorithm() { return "RSA"; }
    public String getFormat() { return "PKCS#8"; }
    public byte[] getEncoded() {
      byte[] z = Der.integer(BigInteger.ZERO);
      byte[] inner = Der.seq(Der.integer(0), Der.integer(n), z, Der.integer(d), z, z, z, z, z);
      return pkcs8(Der.seq(Der.oid(RSA_OID), Der.nul()), inner);
    }
    public boolean equals(Object o) {
      return o instanceof RSAPrivateKey && n.equals(((RSAPrivateKey) o).getModulus()) && d.equals(((RSAPrivateKey) o).getPrivateExponent());
    }
    public int hashCode() { return n.hashCode() ^ d.hashCode(); }
    public String toString() { return "OpenSSLRSAPrivateKey{modulus=" + n.toString(16) + "}"; }
    Rsa.Key key() { return new Rsa.Key(n, null, d, null, null, null, null, null); }
  }

  public static final class RsaPrivateCrt extends RsaPrivate implements RSAPrivateCrtKey {
    private static final long serialVersionUID = 1L;
    final BigInteger e, p, q, dp, dq, qinv;
    RsaPrivateCrt(BigInteger n, BigInteger e, BigInteger d, BigInteger p, BigInteger q, BigInteger dp, BigInteger dq, BigInteger qinv) {
      super(n, d);
      this.e = e; this.p = p; this.q = q; this.dp = dp; this.dq = dq; this.qinv = qinv;
    }
    RsaPrivateCrt(Rsa.Key k) { this(k.n, k.e, k.d, k.p, k.q, k.dp, k.dq, k.qinv); }
    public BigInteger getPublicExponent() { return e; }
    public BigInteger getPrimeP() { return p; }
    public BigInteger getPrimeQ() { return q; }
    public BigInteger getPrimeExponentP() { return dp; }
    public BigInteger getPrimeExponentQ() { return dq; }
    public BigInteger getCrtCoefficient() { return qinv; }
    public byte[] getEncoded() {
      byte[] inner = Der.seq(Der.integer(0), Der.integer(n), Der.integer(e), Der.integer(d), Der.integer(p), Der.integer(q),
          Der.integer(dp), Der.integer(dq), Der.integer(qinv));
      return pkcs8(Der.seq(Der.oid(RSA_OID), Der.nul()), inner);
    }
    public String toString() { return "OpenSSLRSAPrivateCrtKey{modulus=" + n.toString(16) + ",publicExponent=" + e.toString(16) + "}"; }
    Rsa.Key key() { return new Rsa.Key(n, e, d, p, q, dp, dq, qinv); }
  }

  static byte[] pkcs8(byte[] algId, byte[] inner) { return Der.seq(Der.integer(0), algId, Der.octets(inner)); }

  /** any provider's RSA key as the primitives' key */
  static Rsa.Key rsa(Key k) throws InvalidKeyException {
    if (k instanceof RsaPublic) return ((RsaPublic) k).key();
    if (k instanceof RsaPrivate) return ((RsaPrivate) k).key();
    if (k instanceof RSAPrivateCrtKey) {
      RSAPrivateCrtKey c = (RSAPrivateCrtKey) k;
      if (c.getPrimeP() != null) {
        return new Rsa.Key(c.getModulus(), c.getPublicExponent(), c.getPrivateExponent(), c.getPrimeP(), c.getPrimeQ(),
            c.getPrimeExponentP(), c.getPrimeExponentQ(), c.getCrtCoefficient());
      }
    }
    if (k instanceof RSAPrivateKey) return new Rsa.Key(((RSAPrivateKey) k).getModulus(), null, ((RSAPrivateKey) k).getPrivateExponent(), null, null, null, null, null);
    if (k instanceof RSAPublicKey) return new Rsa.Key(((RSAPublicKey) k).getModulus(), ((RSAPublicKey) k).getPublicExponent(), null, null, null, null, null, null);
    if (k != null && "RSA".equalsIgnoreCase(k.getAlgorithm()) && k.getEncoded() != null) {
      try {
        if ("X.509".equals(k.getFormat())) return ((RsaPublic) decodePublic(k.getEncoded())).key();
        if ("PKCS#8".equals(k.getFormat())) return ((RsaPrivate) decodePrivate(k.getEncoded())).key();
      } catch (InvalidKeySpecException | ClassCastException e) {
        throw new InvalidKeyException("Unable to decode the RSA key: " + e.getMessage());
      }
    }
    throw new InvalidKeyException("Need RSA private or public key");
  }

  static boolean isPrivate(Key k) { return k instanceof PrivateKey; }

  // ------------------------------------------------------------------ EC

  /** a named curve's ECParameterSpec */
  public static ECParameterSpec params(Ec.Curve c) {
    ECParameterSpec s = new ECParameterSpec(new EllipticCurve(new ECFieldFp(c.p), c.a, c.b), new ECPoint(c.gx, c.gy), c.n, c.h);
    s.setCurveName(c.name);
    return s;
  }

  /** the named curve an ECParameterSpec describes */
  public static Ec.Curve curve(ECParameterSpec s) throws InvalidKeyException {
    if (s == null) throw new InvalidKeyException("Missing EC parameters");
    if (s.getCurveName() != null && Ec.byName(s.getCurveName()) != null) return Ec.byName(s.getCurveName());
    EllipticCurve ec = s.getCurve();
    if (ec.getField() instanceof ECFieldFp) {
      Ec.Curve c = Ec.byParams(((ECFieldFp) ec.getField()).getP(), ec.getA(), ec.getB(), s.getGenerator().getAffineX(),
          s.getGenerator().getAffineY(), s.getOrder());
      if (c != null) return c;
    }
    throw new InvalidKeyException("Unsupported EC curve: only the named prime curves are supported");
  }

  public static final class EcPublic implements ECPublicKey {
    private static final long serialVersionUID = 1L;
    final Ec.Curve curve;
    final BigInteger x, y;
    EcPublic(Ec.Curve curve, BigInteger x, BigInteger y) { this.curve = curve; this.x = x; this.y = y; }
    public ECPoint getW() { return new ECPoint(x, y); }
    public ECParameterSpec getParams() { return params(curve); }
    public String getAlgorithm() { return "EC"; }
    public String getFormat() { return "X.509"; }
    public byte[] getEncoded() {
      return Der.seq(Der.seq(Der.oid(EC_OID), Der.oid(curve.oid)), Der.bits(Ec.encodePoint(curve, x, y)));
    }
    public boolean equals(Object o) {
      if (!(o instanceof ECPublicKey)) return false;
      ECPoint w = ((ECPublicKey) o).getW();
      return x.equals(w.getAffineX()) && y.equals(w.getAffineY());
    }
    public int hashCode() { return x.hashCode() ^ y.hashCode(); }
    public String toString() { return "OpenSSLECPublicKey{X=" + x.toString(16) + ",Y=" + y.toString(16) + "}"; }
    BigInteger[] point() { return new BigInteger[] {x, y}; }
  }

  public static final class EcPrivate implements ECPrivateKey {
    private static final long serialVersionUID = 1L;
    final Ec.Curve curve;
    final BigInteger s;
    private BigInteger[] pub;
    EcPrivate(Ec.Curve curve, BigInteger s, BigInteger[] pub) { this.curve = curve; this.s = s; this.pub = pub; }
    public BigInteger getS() { return s; }
    /** its public key (the point s·G) */
    public EcPublic publicKey() {
      if (pub == null) pub = Ec.multiply(curve, curve.g(), s);
      return new EcPublic(curve, pub[0], pub[1]);
    }
    public ECParameterSpec getParams() { return params(curve); }
    public String getAlgorithm() { return "EC"; }
    public String getFormat() { return "PKCS#8"; }
    public byte[] getEncoded() {
      if (pub == null) pub = Ec.multiply(curve, curve.g(), s);
      // as OpenSSL writes it: the curve only in the algorithm identifier, the public key included
      byte[] inner = Der.seq(Der.integer(1), Der.octets(Der.unsigned(s, (curve.n.bitLength() + 7) / 8)),
          Der.ctx(1, true, Der.bits(Ec.encodePoint(curve, pub[0], pub[1]))));
      return pkcs8(Der.seq(Der.oid(EC_OID), Der.oid(curve.oid)), inner);
    }
    public boolean equals(Object o) { return o instanceof ECPrivateKey && s.equals(((ECPrivateKey) o).getS()); }
    public int hashCode() { return s.hashCode(); }
    public String toString() { return "OpenSSLECPrivateKey{params={" + curve.name + "}}"; }
  }

  static EcPublic ecPublic(Key k) throws InvalidKeyException {
    if (k instanceof EcPublic) return (EcPublic) k;
    if (k instanceof ECPublicKey) {
      ECPublicKey p = (ECPublicKey) k;
      Ec.Curve c = curve(p.getParams());
      ECPoint w = p.getW();
      if (!Ec.onCurve(c, w.getAffineX(), w.getAffineY())) throw new InvalidKeyException("Point is not on the curve");
      return new EcPublic(c, w.getAffineX(), w.getAffineY());
    }
    if (k != null && "EC".equalsIgnoreCase(k.getAlgorithm()) && "X.509".equals(k.getFormat())) {
      try { return (EcPublic) decodePublic(k.getEncoded()); } catch (InvalidKeySpecException | ClassCastException e) { throw new InvalidKeyException(e.getMessage()); }
    }
    throw new InvalidKeyException("Need EC public key");
  }

  static EcPrivate ecPrivate(Key k) throws InvalidKeyException {
    if (k instanceof EcPrivate) return (EcPrivate) k;
    if (k instanceof ECPrivateKey) return new EcPrivate(curve(((ECPrivateKey) k).getParams()), ((ECPrivateKey) k).getS(), null);
    if (k != null && "EC".equalsIgnoreCase(k.getAlgorithm()) && "PKCS#8".equals(k.getFormat())) {
      try { return (EcPrivate) decodePrivate(k.getEncoded()); } catch (InvalidKeySpecException | ClassCastException e) { throw new InvalidKeyException(e.getMessage()); }
    }
    throw new InvalidKeyException("Need EC private key");
  }

  // ------------------------------------------------------------------ decoding

  // ------------------------------------------------------------------ X25519 (RFC 8410's encodings)

  static final String X25519_OID = "1.3.101.110";

  /** Conscrypt's OpenSSLX25519PublicKey: the u-coordinate */
  public static final class XdhPublic implements PublicKey {
    private static final long serialVersionUID = 1L;
    final byte[] u;
    public XdhPublic(byte[] u) {
      if (u.length != 32) throw new IllegalArgumentException("Invalid X25519 public key length: " + u.length);
      this.u = u.clone();
    }
    public byte[] getU() { return u.clone(); }
    public String getAlgorithm() { return "XDH"; }
    public String getFormat() { return "X.509"; }
    public byte[] getEncoded() { return Der.seq(Der.seq(Der.oid(X25519_OID)), Der.bits(u)); }
    public boolean equals(Object o) { return o instanceof XdhPublic && java.util.Arrays.equals(u, ((XdhPublic) o).u); }
    public int hashCode() { return java.util.Arrays.hashCode(u); }
  }

  /** Conscrypt's OpenSSLX25519PrivateKey: the scalar */
  public static final class XdhPrivate implements PrivateKey {
    private static final long serialVersionUID = 1L;
    final byte[] k;
    public XdhPrivate(byte[] k) {
      if (k.length != 32) throw new IllegalArgumentException("Invalid X25519 private key length: " + k.length);
      this.k = k.clone();
    }
    public byte[] getU() { return k.clone(); }
    public XdhPublic publicKey() { return new XdhPublic(a2w.crypto.X25519.publicKey(k)); }
    public String getAlgorithm() { return "XDH"; }
    public String getFormat() { return "PKCS#8"; }
    public byte[] getEncoded() { return pkcs8(Der.seq(Der.oid(X25519_OID)), Der.octets(k)); }
    public boolean equals(Object o) { return o instanceof XdhPrivate && java.util.Arrays.equals(k, ((XdhPrivate) o).k); }
    public int hashCode() { return java.util.Arrays.hashCode(k); }
  }

  /** an X25519 public key: ours, or one with its X.509 encoding */
  static XdhPublic xdhPublic(Key k) throws InvalidKeyException {
    if (k instanceof XdhPublic) return (XdhPublic) k;
    if (k instanceof PublicKey && "X.509".equals(k.getFormat()) && k.getEncoded() != null) {
      try {
        PublicKey p = decodePublic(k.getEncoded());
        if (p instanceof XdhPublic) return (XdhPublic) p;
      } catch (InvalidKeySpecException e) {
        throw new InvalidKeyException(e.getMessage());
      }
    }
    throw new InvalidKeyException("Unsupported X25519 public key: " + (k == null ? null : k.getClass().getName()));
  }
  static XdhPrivate xdhPrivate(Key k) throws InvalidKeyException {
    if (k instanceof XdhPrivate) return (XdhPrivate) k;
    if (k instanceof PrivateKey && "PKCS#8".equals(k.getFormat()) && k.getEncoded() != null) {
      try {
        PrivateKey p = decodePrivate(k.getEncoded());
        if (p instanceof XdhPrivate) return (XdhPrivate) p;
      } catch (InvalidKeySpecException e) {
        throw new InvalidKeyException(e.getMessage());
      }
    }
    throw new InvalidKeyException("Unsupported X25519 private key: " + (k == null ? null : k.getClass().getName()));
  }

  public static PublicKey decodePublic(byte[] spki) throws InvalidKeySpecException {
    try {
      Der.Value v = Der.read(spki);
      v.expect(Der.SEQUENCE);
      List<Der.Value> c = v.children();
      Der.Value alg = c.get(0);
      String oid = alg.child(0).oid();
      byte[] key = c.get(1).bits();
      if (oid.equals(RSA_OID)) {
        Der.Value k = Der.read(key);
        return new RsaPublic(k.child(0).integer(), k.child(1).integer());
      }
      if (oid.equals(X25519_OID)) return new XdhPublic(key);
      if (oid.equals(EC_OID)) {
        Ec.Curve curve = Ec.byName(alg.child(1).oid());
        if (curve == null) throw new InvalidKeySpecException("Unsupported EC curve " + alg.child(1).oid());
        BigInteger[] q = Ec.decodePoint(curve, key);
        return new EcPublic(curve, q[0], q[1]);
      }
      throw new InvalidKeySpecException("Unsupported key algorithm " + oid);
    } catch (IOException | RuntimeException e) {
      throw new InvalidKeySpecException("Unable to decode the key: " + e.getMessage());
    }
  }

  public static PrivateKey decodePrivate(byte[] pkcs8) throws InvalidKeySpecException {
    try {
      Der.Value v = Der.read(pkcs8);
      v.expect(Der.SEQUENCE);
      List<Der.Value> c = v.children();
      Der.Value alg = c.get(1);
      String oid = alg.child(0).oid();
      byte[] key = c.get(2).octets();
      if (oid.equals(X25519_OID)) return new XdhPrivate(Der.read(key).octets());
      if (oid.equals(RSA_OID)) {
        List<Der.Value> k = Der.read(key).children();
        BigInteger n = k.get(1).integer(), e = k.get(2).integer(), d = k.get(3).integer(), p = k.get(4).integer();
        if (p.signum() == 0) return new RsaPrivate(n, d);
        return new RsaPrivateCrt(n, e, d, p, k.get(5).integer(), k.get(6).integer(), k.get(7).integer(), k.get(8).integer());
      }
      if (oid.equals(EC_OID)) {
        Ec.Curve curve = alg.children().size() > 1 && alg.child(1).tag == Der.OID ? Ec.byName(alg.child(1).oid()) : null;
        List<Der.Value> k = Der.read(key).children();
        BigInteger s = new BigInteger(1, k.get(1).octets());
        BigInteger[] pub = null;
        for (int i = 2; i < k.size(); i++) {
          Der.Value x = k.get(i);
          if (x.isContext(0) && curve == null) curve = Ec.byName(x.child(0).oid());
          if (x.isContext(1) && curve != null) pub = Ec.decodePoint(curve, x.child(0).bits());
        }
        if (curve == null) throw new InvalidKeySpecException("Unsupported EC curve");
        return new EcPrivate(curve, s, pub);
      }
      throw new InvalidKeySpecException("Unsupported key algorithm " + oid);
    } catch (IOException | RuntimeException e) {
      throw new InvalidKeySpecException("Unable to decode the key: " + e.getMessage());
    }
  }
}
