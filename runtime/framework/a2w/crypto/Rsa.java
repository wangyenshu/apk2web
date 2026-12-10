package a2w.crypto;

import a2w.jdk.MessageDigest;
import a2w.jdk.crypto.BadPaddingException;
import java.math.BigInteger;
import java.security.SecureRandom;

/** RSA (PKCS #1 v2.2, RFC 8017): key generation, the primitives with CRT, v1.5 and OAEP encryption, v1.5 and PSS signatures. */
public final class Rsa {
  private Rsa() {}
  private static final BigInteger ONE = BigInteger.ONE;

  /** a key: n, e, and for private keys d (with p, q, dp, dq, qinv when known) */
  public static final class Key {
    public final BigInteger n, e, d, p, q, dp, dq, qinv;
    public Key(BigInteger n, BigInteger e, BigInteger d, BigInteger p, BigInteger q, BigInteger dp, BigInteger dq, BigInteger qinv) {
      this.n = n; this.e = e; this.d = d; this.p = p; this.q = q; this.dp = dp; this.dq = dq; this.qinv = qinv;
    }
    public int size() { return (n.bitLength() + 7) / 8; }
  }

  public static Key generate(int bits, BigInteger e, SecureRandom random) {
    if (bits < 512) throw new IllegalArgumentException("RSA keys must be at least 512 bits long");
    while (true) {
      BigInteger p = prime(bits - bits / 2, e, random), q = prime(bits / 2, e, random);
      if (p.equals(q)) continue;
      if (p.compareTo(q) < 0) { BigInteger t = p; p = q; q = t; }
      BigInteger n = p.multiply(q);
      if (n.bitLength() != bits) continue;
      BigInteger phi = p.subtract(ONE).multiply(q.subtract(ONE));
      BigInteger lambda = phi.divide(p.subtract(ONE).gcd(q.subtract(ONE)));
      BigInteger d = e.modInverse(lambda);
      return new Key(n, e, d, p, q, d.mod(p.subtract(ONE)), d.mod(q.subtract(ONE)), q.modInverse(p));
    }
  }

  private static BigInteger prime(int bits, BigInteger e, SecureRandom random) {
    while (true) {
      BigInteger p = new BigInteger(bits, random).setBit(bits - 1).setBit(bits - 2).setBit(0);
      if (!p.subtract(ONE).gcd(e).equals(ONE)) continue;
      if (p.isProbablePrime(64)) return p;
    }
  }

  /** m^e mod n */
  public static BigInteger publicOp(Key k, BigInteger m) {
    if (m.signum() < 0 || m.compareTo(k.n) >= 0) throw new IllegalArgumentException("input too large for RSA cipher");
    return m.modPow(k.e, k.n);
  }

  /** c^d mod n, with the CRT when the factors are known */
  public static BigInteger privateOp(Key k, BigInteger c) {
    if (c.signum() < 0 || c.compareTo(k.n) >= 0) throw new IllegalArgumentException("input too large for RSA cipher");
    if (k.p == null || k.dp == null || k.qinv == null) return c.modPow(k.d, k.n);
    BigInteger m1 = c.mod(k.p).modPow(k.dp, k.p), m2 = c.mod(k.q).modPow(k.dq, k.q);
    BigInteger h = m1.subtract(m2).multiply(k.qinv).mod(k.p);
    return m2.add(h.multiply(k.q));
  }

  public static byte[] i2osp(BigInteger x, int len) { return Der.unsigned(x, len); }
  public static BigInteger os2ip(byte[] b) { return new BigInteger(1, b); }

  // ------------------------------------------------------------------ PKCS #1 v1.5

  /** EME-PKCS1-v1_5 (type 2, random non-zero padding) or EMSA type 1 (0xff padding) */
  public static byte[] pad1(byte[] m, int k, int type, SecureRandom random) {
    if (m.length > k - 11) throw new IllegalArgumentException("Data must not be longer than " + (k - 11) + " bytes");
    byte[] em = new byte[k];
    em[1] = (byte) type;
    int ps = k - 3 - m.length;
    for (int i = 0; i < ps; i++) {
      if (type == 1) { em[2 + i] = (byte) 0xff; continue; }
      byte b;
      do { byte[] r = new byte[1]; random.nextBytes(r); b = r[0]; } while (b == 0);
      em[2 + i] = b;
    }
    System.arraycopy(m, 0, em, 3 + ps, m.length);
    return em;
  }

  public static byte[] unpad1(byte[] em, int type) throws BadPaddingException {
    boolean bad = em.length < 11 || em[0] != 0 || em[1] != type;
    int i = 2;
    if (!bad) {
      while (i < em.length && em[i] != 0) {
        if (type == 1 && em[i] != (byte) 0xff) bad = true;
        i++;
      }
      bad |= i == em.length || i < 10;
    }
    if (bad) throw new BadPaddingException("Decryption error");
    byte[] m = new byte[em.length - i - 1];
    System.arraycopy(em, i + 1, m, 0, m.length);
    return m;
  }

  /** the DER DigestInfo prefix of EMSA-PKCS1-v1_5 for a digest */
  public static byte[] digestInfoPrefix(String digest) {
    switch (digest.toUpperCase().replace("-", "")) {
      case "MD5": return hex("3020300c06082a864886f70d020505000410");
      case "SHA1": return hex("3021300906052b0e03021a05000414");
      case "SHA224": return hex("302d300d06096086480165030402040500041c");
      case "SHA256": return hex("3031300d060960864801650304020105000420");
      case "SHA384": return hex("3041300d060960864801650304020205000430");
      case "SHA512": return hex("3051300d060960864801650304020305000440");
      default: throw new IllegalArgumentException("Unsupported digest " + digest);
    }
  }

  // ------------------------------------------------------------------ OAEP

  public static byte[] mgf1(String digest, byte[] seed, int len) {
    MessageDigest md = Macs.digest(digest);
    byte[] out = new byte[len];
    int o = 0;
    for (int c = 0; o < len; c++) {
      md.reset();
      md.update(seed);
      md.update(new byte[] {(byte) (c >>> 24), (byte) (c >>> 16), (byte) (c >>> 8), (byte) c});
      byte[] h = md.digest();
      int n = Math.min(h.length, len - o);
      System.arraycopy(h, 0, out, o, n);
      o += n;
    }
    return out;
  }

  public static byte[] oaepPad(byte[] m, int k, String digest, String mgfDigest, byte[] label, SecureRandom random) {
    MessageDigest md = Macs.digest(digest);
    int hLen = md.getDigestLength();
    if (m.length > k - 2 * hLen - 2) throw new IllegalArgumentException("Data must not be longer than " + (k - 2 * hLen - 2) + " bytes");
    byte[] lHash = md.digest(label == null ? new byte[0] : label);
    byte[] db = new byte[k - hLen - 1];
    System.arraycopy(lHash, 0, db, 0, hLen);
    db[db.length - m.length - 1] = 1;
    System.arraycopy(m, 0, db, db.length - m.length, m.length);
    byte[] seed = new byte[hLen];
    random.nextBytes(seed);
    byte[] dbMask = mgf1(mgfDigest, seed, db.length);
    for (int i = 0; i < db.length; i++) db[i] ^= dbMask[i];
    byte[] seedMask = mgf1(mgfDigest, db, hLen);
    for (int i = 0; i < hLen; i++) seed[i] ^= seedMask[i];
    byte[] em = new byte[k];
    System.arraycopy(seed, 0, em, 1, hLen);
    System.arraycopy(db, 0, em, 1 + hLen, db.length);
    return em;
  }

  public static byte[] oaepUnpad(byte[] em, String digest, String mgfDigest, byte[] label) throws BadPaddingException {
    MessageDigest md = Macs.digest(digest);
    int hLen = md.getDigestLength(), k = em.length;
    if (k < 2 * hLen + 2) throw new BadPaddingException("Decryption error");
    byte[] lHash = md.digest(label == null ? new byte[0] : label);
    byte[] seed = new byte[hLen], db = new byte[k - hLen - 1];
    System.arraycopy(em, 1, seed, 0, hLen);
    System.arraycopy(em, 1 + hLen, db, 0, db.length);
    byte[] seedMask = mgf1(mgfDigest, db, hLen);
    for (int i = 0; i < hLen; i++) seed[i] ^= seedMask[i];
    byte[] dbMask = mgf1(mgfDigest, seed, db.length);
    for (int i = 0; i < db.length; i++) db[i] ^= dbMask[i];
    int bad = em[0];
    for (int i = 0; i < hLen; i++) bad |= db[i] ^ lHash[i];
    int i = hLen;
    while (i < db.length && db[i] == 0) i++;
    if (bad != 0 || i == db.length || db[i] != 1) throw new BadPaddingException("Decryption error");
    byte[] m = new byte[db.length - i - 1];
    System.arraycopy(db, i + 1, m, 0, m.length);
    return m;
  }

  // ------------------------------------------------------------------ PSS

  /** EMSA-PSS-ENCODE of the message hash mHash for a modulus of modBits */
  public static byte[] pssEncode(byte[] mHash, int modBits, String digest, String mgfDigest, int sLen, SecureRandom random) {
    MessageDigest md = Macs.digest(digest);
    int hLen = md.getDigestLength();
    int emBits = modBits - 1, emLen = (emBits + 7) / 8;
    if (emLen < hLen + sLen + 2) throw new IllegalArgumentException("Key too small for the digest and salt");
    byte[] salt = new byte[sLen];
    random.nextBytes(salt);
    md.update(new byte[8]);
    md.update(mHash);
    md.update(salt);
    byte[] h = md.digest();
    byte[] db = new byte[emLen - hLen - 1];
    db[emLen - sLen - hLen - 2] = 1;
    System.arraycopy(salt, 0, db, db.length - sLen, sLen);
    byte[] mask = mgf1(mgfDigest, h, db.length);
    for (int i = 0; i < db.length; i++) db[i] ^= mask[i];
    db[0] &= (byte) (0xff >>> (8 * emLen - emBits));
    byte[] em = new byte[emLen];
    System.arraycopy(db, 0, em, 0, db.length);
    System.arraycopy(h, 0, em, db.length, hLen);
    em[emLen - 1] = (byte) 0xbc;
    return em;
  }

  public static boolean pssVerify(byte[] mHash, byte[] em, int modBits, String digest, String mgfDigest, int sLen) {
    MessageDigest md = Macs.digest(digest);
    int hLen = md.getDigestLength();
    int emBits = modBits - 1, emLen = (emBits + 7) / 8;
    if (em.length > emLen) {
      for (int i = 0; i < em.length - emLen; i++) if (em[i] != 0) return false;
      byte[] t = new byte[emLen];
      System.arraycopy(em, em.length - emLen, t, 0, emLen);
      em = t;
    }
    if (emLen < hLen + sLen + 2 || em[emLen - 1] != (byte) 0xbc) return false;
    byte[] db = new byte[emLen - hLen - 1], h = new byte[hLen];
    System.arraycopy(em, 0, db, 0, db.length);
    System.arraycopy(em, db.length, h, 0, hLen);
    if ((db[0] & ~(0xff >>> (8 * emLen - emBits))) != 0) return false;
    byte[] mask = mgf1(mgfDigest, h, db.length);
    for (int i = 0; i < db.length; i++) db[i] ^= mask[i];
    db[0] &= (byte) (0xff >>> (8 * emLen - emBits));
    for (int i = 0; i < emLen - hLen - sLen - 2; i++) if (db[i] != 0) return false;
    if (db[emLen - hLen - sLen - 2] != 1) return false;
    md.update(new byte[8]);
    md.update(mHash);
    md.update(db, db.length - sLen, sLen);
    return MessageDigest.isEqual(md.digest(), h);
  }

  static byte[] hex(String s) {
    byte[] b = new byte[s.length() / 2];
    for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
    return b;
  }
}
