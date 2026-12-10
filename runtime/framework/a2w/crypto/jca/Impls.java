package a2w.crypto.jca;

import a2w.crypto.Der;
import a2w.crypto.Des;
import a2w.crypto.Ec;
import a2w.crypto.Macs;
import a2w.crypto.Rsa;
import a2w.jdk.MessageDigest;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.crypto.KeyAgreementSpi;
import a2w.jdk.crypto.KeyGeneratorSpi;
import a2w.jdk.crypto.MacSpi;
import a2w.jdk.crypto.SecretKey;
import a2w.jdk.crypto.SecretKeyFactorySpi;
import a2w.jdk.crypto.ShortBufferException;
import a2w.jdk.crypto.interfaces.PBEKey;
import a2w.jdk.crypto.spec.DESKeySpec;
import a2w.jdk.crypto.spec.DESedeKeySpec;
import a2w.jdk.crypto.spec.GCMParameterSpec;
import a2w.jdk.crypto.spec.IvParameterSpec;
import a2w.jdk.crypto.spec.OAEPParameterSpec;
import a2w.jdk.crypto.spec.PBEKeySpec;
import a2w.jdk.crypto.spec.PSource;
import a2w.jdk.crypto.spec.SecretKeySpec;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.Key;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import a2w.jdk.sec.spec.InvalidKeySpecException;
import a2w.jdk.sec.spec.KeySpec;
import a2w.jdk.security.AlgorithmParametersSpi;
import a2w.jdk.security.KeyFactorySpi;
import a2w.jdk.security.KeyPair;
import a2w.jdk.security.KeyPairGeneratorSpi;
import a2w.jdk.security.PrivateKey;
import a2w.jdk.security.PublicKey;
import a2w.jdk.security.SignatureException;
import a2w.jdk.security.SignatureSpi;
import a2w.jdk.security.interfaces.ECPrivateKey;
import a2w.jdk.security.interfaces.ECPublicKey;
import a2w.jdk.security.interfaces.RSAPrivateCrtKey;
import a2w.jdk.security.interfaces.RSAPrivateKey;
import a2w.jdk.security.interfaces.RSAPublicKey;
import a2w.jdk.security.spec.ECGenParameterSpec;
import a2w.jdk.security.spec.ECParameterSpec;
import a2w.jdk.security.spec.ECPoint;
import a2w.jdk.security.spec.ECPrivateKeySpec;
import a2w.jdk.security.spec.ECPublicKeySpec;
import a2w.jdk.security.spec.InvalidParameterSpecException;
import a2w.jdk.security.spec.MGF1ParameterSpec;
import a2w.jdk.security.spec.PKCS8EncodedKeySpec;
import a2w.jdk.security.spec.PSSParameterSpec;
import a2w.jdk.security.spec.RSAKeyGenParameterSpec;
import a2w.jdk.security.spec.RSAPrivateCrtKeySpec;
import a2w.jdk.security.spec.RSAPrivateKeySpec;
import a2w.jdk.security.spec.RSAPublicKeySpec;
import a2w.jdk.security.spec.X509EncodedKeySpec;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;

/** The provider's MACs, key generators, key factories, signatures, key agreement and algorithm parameters. */
public final class Impls {
  private Impls() {}

  static String digestName(String s) {
    String u = s.toUpperCase(Locale.ENGLISH).replace("-", "");
    switch (u) {
      case "MD5": return "MD5";
      case "SHA1": case "SHA": return "SHA-1";
      case "SHA224": return "SHA-224";
      case "SHA256": return "SHA-256";
      case "SHA384": return "SHA-384";
      case "SHA512": return "SHA-512";
      default: throw new IllegalArgumentException("Unsupported digest " + s);
    }
  }

  // ------------------------------------------------------------------ Mac

  public static final class Mac extends MacSpi implements Cloneable {
    private final String kind;   // a digest name, "AESCMAC" or "POLY1305"
    private Macs.Core core;
    private byte[] key;
    Mac(String kind) { this.kind = kind; }
    protected int engineGetMacLength() {
      if (core != null) return core.length();
      if (kind.equals("AESCMAC") || kind.equals("POLY1305")) return 16;
      return Macs.digest(kind).getDigestLength();
    }
    protected void engineInit(Key k, AlgorithmParameterSpec params) throws InvalidKeyException, InvalidAlgorithmParameterException {
      if (!(k instanceof SecretKey)) throw new InvalidKeyException("Only SecretKey is supported");
      if (params != null) throw new InvalidAlgorithmParameterException("unknown parameter type: " + params.getClass().getName());
      byte[] b = k.getEncoded();
      if (b == null) throw new InvalidKeyException("key.getEncoded() == null");
      key = b;
      try {
        core = kind.equals("AESCMAC") ? new Macs.Cmac(b) : kind.equals("POLY1305") ? new Macs.Poly(b) : new Macs.Hmac(kind, b);
      } catch (IllegalArgumentException e) {
        throw new InvalidKeyException(e.getMessage());
      }
    }
    protected void engineUpdate(byte b) { core.update(new byte[] {b}, 0, 1); }
    protected void engineUpdate(byte[] b, int off, int len) { core.update(b, off, len); }
    protected byte[] engineDoFinal() { return core.doFinal(); }
    protected void engineReset() { if (core != null) core.reset(); }
    public Object clone() throws CloneNotSupportedException {
      // the digest state cannot be copied cheaply here: refuse as an unclonable MacSpi does
      throw new CloneNotSupportedException();
    }
  }

  // ------------------------------------------------------------------ KeyGenerator

  public static final class KeyGen extends KeyGeneratorSpi {
    private final String alg;
    private int bytes;
    private SecureRandom random;
    KeyGen(String alg, int defaultBits) { this.alg = alg; bytes = defaultBits / 8; }
    protected void engineInit(SecureRandom r) { random = r; }
    protected void engineInit(AlgorithmParameterSpec params, SecureRandom r) throws InvalidAlgorithmParameterException {
      if (params == null) throw new InvalidAlgorithmParameterException("No parameters");
      throw new InvalidAlgorithmParameterException("Unknown param type: " + params.getClass().getName());
    }
    protected void engineInit(int keySize, SecureRandom r) {
      random = r;
      String a = alg.toUpperCase(Locale.ENGLISH);
      if (a.equals("AES")) {
        if (keySize != 128 && keySize != 192 && keySize != 256) throw new a2w.jdk.security.InvalidParameterException("Key size must be either 128, 192, or 256 bits");
      } else if (a.equals("DESEDE")) {
        if (keySize != 112 && keySize != 168) throw new a2w.jdk.security.InvalidParameterException("Key size must be either 112 or 168 bits");
        bytes = 24;
        return;
      } else if (a.equals("DES")) {
        if (keySize != 56) throw new a2w.jdk.security.InvalidParameterException("Key size must be 56 bits");
        bytes = 8;
        return;
      } else if (a.equals("CHACHA20")) {
        if (keySize != 256) throw new a2w.jdk.security.InvalidParameterException("Key size must be 256 bits");
      } else if (keySize % 8 != 0 || keySize <= 0) {
        throw new a2w.jdk.security.InvalidParameterException("Key size must be a positive multiple of 8");
      }
      bytes = keySize / 8;
    }
    protected SecretKey engineGenerateKey() {
      if (random == null) random = new SecureRandom();
      byte[] k = new byte[bytes];
      random.nextBytes(k);
      if (alg.equalsIgnoreCase("DES") || alg.equalsIgnoreCase("DESede")) Des.setParity(k);
      return new SecretKeySpec(k, alg);
    }
  }

  // ------------------------------------------------------------------ SecretKeyFactory

  /** PBKDF2 (UTF-8 passwords, or the low 8 bits of each char for "And8bit"), DES and DESede */
  public static final class SecretFactory extends SecretKeyFactorySpi {
    private final String alg, digest;
    private final boolean eightBit;
    SecretFactory(String alg, String digest, boolean eightBit) { this.alg = alg; this.digest = digest; this.eightBit = eightBit; }
    protected SecretKey engineGenerateSecret(KeySpec spec) throws InvalidKeySpecException {
      if (spec == null) throw new InvalidKeySpecException("key spec == null");
      if (digest != null) {
        if (!(spec instanceof PBEKeySpec)) throw new InvalidKeySpecException("Only PBEKeySpec is supported");
        PBEKeySpec p = (PBEKeySpec) spec;
        if (p.getSalt() == null) throw new InvalidKeySpecException("Salt must be specified");
        if (p.getKeyLength() <= 0) throw new InvalidKeySpecException("Key length must be positive");
        if (p.getIterationCount() <= 0) throw new InvalidKeySpecException("Iteration count must be positive");
        char[] pw = p.getPassword();
        byte[] pwb;
        if (eightBit) {
          pwb = new byte[pw.length];
          for (int i = 0; i < pw.length; i++) pwb[i] = (byte) pw[i];
        } else {
          pwb = new String(pw).getBytes(StandardCharsets.UTF_8);
        }
        byte[] k = Macs.pbkdf2(digest, pwb, p.getSalt(), p.getIterationCount(), (p.getKeyLength() + 7) / 8);
        return new Pbe(alg, pw, p.getSalt(), p.getIterationCount(), k);
      }
      byte[] k;
      if (spec instanceof SecretKeySpec) k = ((SecretKeySpec) spec).getEncoded();
      else if (spec instanceof DESedeKeySpec && alg.equalsIgnoreCase("DESede")) k = ((DESedeKeySpec) spec).getKey();
      else if (spec instanceof DESKeySpec && alg.equalsIgnoreCase("DES")) k = ((DESKeySpec) spec).getKey();
      else throw new InvalidKeySpecException("Unsupported key spec: " + spec.getClass().getName());
      return new SecretKeySpec(k, alg);
    }
    protected KeySpec engineGetKeySpec(SecretKey key, Class<?> spec) throws InvalidKeySpecException {
      if (key == null || spec == null) throw new InvalidKeySpecException("Null argument");
      byte[] k = key.getEncoded();
      try {
        if (spec == SecretKeySpec.class || spec == KeySpec.class) return new SecretKeySpec(k, alg);
        if (spec == DESedeKeySpec.class) return new DESedeKeySpec(k);
        if (spec == DESKeySpec.class) return new DESKeySpec(k);
        if (spec == PBEKeySpec.class && key instanceof PBEKey) {
          PBEKey p = (PBEKey) key;
          return new PBEKeySpec(p.getPassword(), p.getSalt(), p.getIterationCount(), k.length * 8);
        }
      } catch (InvalidKeyException e) {
        throw new InvalidKeySpecException(e.getMessage());
      }
      throw new InvalidKeySpecException("Unsupported key spec: " + spec.getName());
    }
    protected SecretKey engineTranslateKey(SecretKey key) throws InvalidKeyException {
      if (key == null) throw new InvalidKeyException("key == null");
      if (key instanceof PBEKey || digest == null) return new SecretKeySpec(key.getEncoded(), alg);
      return key;
    }
  }

  /** a PBKDF2 key: its password, salt and iterations, and the derived bytes */
  public static final class Pbe implements PBEKey {
    private static final long serialVersionUID = 1L;
    private final String alg;
    private final char[] password;
    private final byte[] salt, key;
    private final int iterations;
    Pbe(String alg, char[] password, byte[] salt, int iterations, byte[] key) {
      this.alg = alg; this.password = password.clone(); this.salt = salt.clone(); this.iterations = iterations; this.key = key;
    }
    public String getAlgorithm() { return alg; }
    public String getFormat() { return "RAW"; }
    public byte[] getEncoded() { return key.clone(); }
    public char[] getPassword() { return password.clone(); }
    public byte[] getSalt() { return salt.clone(); }
    public int getIterationCount() { return iterations; }
  }

  // ------------------------------------------------------------------ KeyPairGenerator

  public static final class KeyPairGen extends KeyPairGeneratorSpi {
    private final boolean rsa;
    private int bits;
    private BigInteger e = RSAKeyGenParameterSpec.F4;
    private Ec.Curve curve = Ec.P256;
    private SecureRandom random;
    KeyPairGen(boolean rsa) { this.rsa = rsa; bits = rsa ? 2048 : 256; }
    public void initialize(int keysize, SecureRandom r) {
      random = r;
      if (rsa) {
        if (keysize < 512) throw new a2w.jdk.security.InvalidParameterException("RSA keys must be at least 512 bits long");
        bits = keysize;
      } else {
        Ec.Curve c = Ec.bySize(keysize);
        if (c == null) throw new a2w.jdk.security.InvalidParameterException("unknown key size " + keysize);
        curve = c;
      }
    }
    public void initialize(AlgorithmParameterSpec params, SecureRandom r) throws InvalidAlgorithmParameterException {
      random = r;
      if (rsa) {
        if (!(params instanceof RSAKeyGenParameterSpec)) throw new InvalidAlgorithmParameterException("Only RSAKeyGenParameterSpec supported");
        RSAKeyGenParameterSpec s = (RSAKeyGenParameterSpec) params;
        if (s.getKeysize() < 512) throw new InvalidAlgorithmParameterException("RSA keys must be at least 512 bits long");
        bits = s.getKeysize();
        if (s.getPublicExponent() != null) e = s.getPublicExponent();
        return;
      }
      if (params instanceof ECGenParameterSpec) {
        Ec.Curve c = Ec.byName(((ECGenParameterSpec) params).getName());
        if (c == null) throw new InvalidAlgorithmParameterException("unknown curve name: " + ((ECGenParameterSpec) params).getName());
        curve = c;
      } else if (params instanceof ECParameterSpec) {
        try { curve = Keys.curve((ECParameterSpec) params); } catch (InvalidKeyException x) { throw new InvalidAlgorithmParameterException(x.getMessage()); }
      } else {
        throw new InvalidAlgorithmParameterException("parameter must be ECParameterSpec or ECGenParameterSpec");
      }
    }
    public KeyPair generateKeyPair() {
      if (random == null) random = new SecureRandom();
      if (rsa) {
        Rsa.Key k = Rsa.generate(bits, e, random);
        return new KeyPair(new Keys.RsaPublic(k.n, k.e), new Keys.RsaPrivateCrt(k));
      }
      BigInteger[] k = Ec.generate(curve, random);
      return new KeyPair(new Keys.EcPublic(curve, k[1], k[2]), new Keys.EcPrivate(curve, k[0], new BigInteger[] {k[1], k[2]}));
    }
  }

  // ------------------------------------------------------------------ KeyFactory

  public static final class KeyFact extends KeyFactorySpi {
    private final boolean rsa;
    KeyFact(boolean rsa) { this.rsa = rsa; }
    protected PublicKey engineGeneratePublic(KeySpec spec) throws InvalidKeySpecException {
      if (spec == null) throw new InvalidKeySpecException("keySpec == null");
      if (spec instanceof X509EncodedKeySpec) return checked(Keys.decodePublic(((X509EncodedKeySpec) spec).getEncoded()));
      if (rsa && spec instanceof RSAPublicKeySpec) {
        RSAPublicKeySpec s = (RSAPublicKeySpec) spec;
        return new Keys.RsaPublic(s.getModulus(), s.getPublicExponent());
      }
      if (!rsa && spec instanceof ECPublicKeySpec) {
        ECPublicKeySpec s = (ECPublicKeySpec) spec;
        try {
          Ec.Curve c = Keys.curve(s.getParams());
          ECPoint w = s.getW();
          if (!Ec.onCurve(c, w.getAffineX(), w.getAffineY())) throw new InvalidKeySpecException("Point is not on the curve");
          return new Keys.EcPublic(c, w.getAffineX(), w.getAffineY());
        } catch (InvalidKeyException e) {
          throw new InvalidKeySpecException(e.getMessage());
        }
      }
      throw new InvalidKeySpecException("Must use " + (rsa ? "RSAPublicKeySpec" : "ECPublicKeySpec") + " or X509EncodedKeySpec; was " + spec.getClass().getName());
    }
    protected PrivateKey engineGeneratePrivate(KeySpec spec) throws InvalidKeySpecException {
      if (spec == null) throw new InvalidKeySpecException("keySpec == null");
      if (spec instanceof PKCS8EncodedKeySpec) return checked(Keys.decodePrivate(((PKCS8EncodedKeySpec) spec).getEncoded()));
      if (rsa && spec instanceof RSAPrivateCrtKeySpec) {
        RSAPrivateCrtKeySpec s = (RSAPrivateCrtKeySpec) spec;
        return new Keys.RsaPrivateCrt(s.getModulus(), s.getPublicExponent(), s.getPrivateExponent(), s.getPrimeP(), s.getPrimeQ(),
            s.getPrimeExponentP(), s.getPrimeExponentQ(), s.getCrtCoefficient());
      }
      if (rsa && spec instanceof RSAPrivateKeySpec) {
        RSAPrivateKeySpec s = (RSAPrivateKeySpec) spec;
        return new Keys.RsaPrivate(s.getModulus(), s.getPrivateExponent());
      }
      if (!rsa && spec instanceof ECPrivateKeySpec) {
        ECPrivateKeySpec s = (ECPrivateKeySpec) spec;
        try {
          return new Keys.EcPrivate(Keys.curve(s.getParams()), s.getS(), null);
        } catch (InvalidKeyException e) {
          throw new InvalidKeySpecException(e.getMessage());
        }
      }
      throw new InvalidKeySpecException("Must use " + (rsa ? "RSAPrivateKeySpec" : "ECPrivateKeySpec") + " or PKCS8EncodedKeySpec; was " + spec.getClass().getName());
    }
    private <K> K checked(K k) throws InvalidKeySpecException {
      boolean isRsa = k instanceof RSAPublicKey || k instanceof RSAPrivateKey;
      if (isRsa != rsa) throw new InvalidKeySpecException("Not " + (rsa ? "an RSA" : "an EC") + " key");
      return k;
    }
    @SuppressWarnings("unchecked")
    protected <T extends KeySpec> T engineGetKeySpec(Key key, Class<T> spec) throws InvalidKeySpecException {
      if (key == null) throw new InvalidKeySpecException("key == null");
      if (spec == null) throw new InvalidKeySpecException("keySpec == null");
      try {
        if (spec == X509EncodedKeySpec.class && key instanceof PublicKey) return (T) new X509EncodedKeySpec(engineTranslateKey(key).getEncoded());
        if (spec == PKCS8EncodedKeySpec.class && key instanceof PrivateKey) return (T) new PKCS8EncodedKeySpec(engineTranslateKey(key).getEncoded());
        if (rsa) {
          Rsa.Key k = Keys.rsa(key);
          if (spec == RSAPublicKeySpec.class && key instanceof PublicKey) return (T) new RSAPublicKeySpec(k.n, k.e);
          if (spec == RSAPrivateCrtKeySpec.class && key instanceof PrivateKey) {
            if (k.p == null) throw new InvalidKeySpecException("Not a CRT key");
            return (T) new RSAPrivateCrtKeySpec(k.n, k.e, k.d, k.p, k.q, k.dp, k.dq, k.qinv);
          }
          if (spec == RSAPrivateKeySpec.class && key instanceof PrivateKey) return (T) new RSAPrivateKeySpec(k.n, k.d);
        } else {
          if (spec == ECPublicKeySpec.class && key instanceof PublicKey) {
            Keys.EcPublic p = Keys.ecPublic(key);
            return (T) new ECPublicKeySpec(p.getW(), p.getParams());
          }
          if (spec == ECPrivateKeySpec.class && key instanceof PrivateKey) {
            Keys.EcPrivate p = Keys.ecPrivate(key);
            return (T) new ECPrivateKeySpec(p.getS(), p.getParams());
          }
        }
      } catch (InvalidKeyException e) {
        throw new InvalidKeySpecException(e.getMessage());
      }
      throw new InvalidKeySpecException("Unsupported key spec " + spec.getName() + " for " + key.getClass().getName());
    }
    protected Key engineTranslateKey(Key key) throws InvalidKeyException {
      if (key == null) throw new InvalidKeyException("key == null");
      if (rsa) {
        Rsa.Key k = Keys.rsa(key);
        if (key instanceof PublicKey) return new Keys.RsaPublic(k.n, k.e);
        return k.p != null ? new Keys.RsaPrivateCrt(k) : new Keys.RsaPrivate(k.n, k.d);
      }
      return key instanceof PublicKey ? Keys.ecPublic(key) : Keys.ecPrivate(key);
    }
  }

  // ------------------------------------------------------------------ Signature

  /** <digest>withRSA, <digest>withRSA/PSS, NONEwithRSA, <digest>withECDSA, NONEwithECDSA */
  public static final class Sig extends SignatureSpi {
    private final String digest;   // null for NONE
    private final boolean rsa;
    private boolean pss;
    private String pssDigest, mgfDigest;
    private int saltLen;
    private MessageDigest md;
    private final ByteArrayOutputStream raw = new ByteArrayOutputStream();
    private Rsa.Key rsaKey;
    private boolean signing;
    private Keys.EcPrivate ecPriv;
    private Keys.EcPublic ecPub;

    Sig(String digest, boolean rsa, boolean pss) {
      this.digest = digest; this.rsa = rsa; this.pss = pss;
      if (digest != null) md = Macs.digest(digest);
      if (pss) { pssDigest = mgfDigest = digest; saltLen = md.getDigestLength(); }
    }
    private void reset() { if (md != null) md.reset(); raw.reset(); }
    protected void engineInitVerify(PublicKey k) throws InvalidKeyException {
      signing = false;
      if (rsa) rsaKey = Keys.rsa(k);
      else ecPub = Keys.ecPublic(k);
      if (rsa && !(k instanceof RSAPublicKey) && !"X.509".equals(k.getFormat())) throw new InvalidKeyException("Need RSA public key");
      reset();
    }
    protected void engineInitSign(PrivateKey k) throws InvalidKeyException {
      signing = true;
      if (rsa) rsaKey = Keys.rsa(k);
      else ecPriv = Keys.ecPrivate(k);
      reset();
    }
    protected void engineUpdate(byte b) { if (md != null) md.update(b); else raw.write(b); }
    protected void engineUpdate(byte[] b, int off, int len) { if (md != null) md.update(b, off, len); else raw.write(b, off, len); }
    private byte[] hash() {
      if (md != null) { byte[] h = md.digest(); md.reset(); return h; }
      byte[] r = raw.toByteArray();
      raw.reset();
      return r;
    }
    private SecureRandom random() { return appRandom != null ? appRandom : new SecureRandom(); }
    protected byte[] engineSign() throws SignatureException {
      if (!signing) throw new SignatureException("Not initialized for signing");
      byte[] h = hash();
      try {
        if (rsa) {
          int k = rsaKey.size();
          byte[] em;
          if (pss) em = Rsa.pssEncode(h, rsaKey.n.bitLength(), pssDigest, mgfDigest, saltLen, random());
          else em = Rsa.pad1(digest == null ? h : Der.cat(Rsa.digestInfoPrefix(digest), h), k, 1, random());
          return Rsa.i2osp(Rsa.privateOp(rsaKey, Rsa.os2ip(em)), k);
        }
        BigInteger[] rs = Ec.sign(ecPriv.curve, ecPriv.s, h, random());
        return Ec.encodeSignature(rs[0], rs[1]);
      } catch (IllegalArgumentException e) {
        throw new SignatureException(e.getMessage());
      }
    }
    protected boolean engineVerify(byte[] sig) throws SignatureException {
      if (signing) throw new SignatureException("Not initialized for verification");
      byte[] h = hash();
      try {
        if (rsa) {
          int k = rsaKey.size();
          if (sig.length != k) return false;
          BigInteger s = Rsa.os2ip(sig);
          if (s.compareTo(rsaKey.n) >= 0) return false;
          byte[] em = Rsa.i2osp(Rsa.publicOp(rsaKey, s), k);
          if (pss) return Rsa.pssVerify(h, em, rsaKey.n.bitLength(), pssDigest, mgfDigest, saltLen);
          byte[] want = Rsa.pad1(digest == null ? h : Der.cat(Rsa.digestInfoPrefix(digest), h), k, 1, null);
          return MessageDigest.isEqual(em, want);
        }
        BigInteger[] rs;
        try { rs = Ec.decodeSignature(sig); } catch (IOException e) { return false; }
        return Ec.verify(ecPub.curve, ecPub.point(), h, rs[0], rs[1]);
      } catch (IllegalArgumentException e) {
        return false;
      }
    }
    @Deprecated protected void engineSetParameter(String param, Object value) { throw new a2w.jdk.security.InvalidParameterException("No parameter " + param); }
    protected void engineSetParameter(AlgorithmParameterSpec params) throws InvalidAlgorithmParameterException {
      if (!(params instanceof PSSParameterSpec) || !rsa) throw new InvalidAlgorithmParameterException("Unsupported parameters: " + params);
      PSSParameterSpec p = (PSSParameterSpec) params;
      if (!p.getMGFAlgorithm().equalsIgnoreCase("MGF1")) throw new InvalidAlgorithmParameterException("Unsupported MGF algorithm: " + p.getMGFAlgorithm());
      if (p.getTrailerField() != 1) throw new InvalidAlgorithmParameterException("Unsupported trailer field: " + p.getTrailerField());
      if (digest != null && !digestName(p.getDigestAlgorithm()).equals(digest)) {
        throw new InvalidAlgorithmParameterException("Digest algorithm in parameters (" + p.getDigestAlgorithm() + ") does not match " + digest);
      }
      pss = true;
      try {
        pssDigest = digestName(p.getDigestAlgorithm());
        mgfDigest = p.getMGFParameters() instanceof MGF1ParameterSpec ? digestName(((MGF1ParameterSpec) p.getMGFParameters()).getDigestAlgorithm()) : pssDigest;
      } catch (IllegalArgumentException e) {
        throw new InvalidAlgorithmParameterException(e.getMessage());
      }
      saltLen = p.getSaltLength();
      if (md == null) md = Macs.digest(pssDigest);
    }
    protected a2w.jdk.security.AlgorithmParameters engineGetParameters() {
      if (!pss) return null;
      try {
        a2w.jdk.security.AlgorithmParameters p = a2w.jdk.security.AlgorithmParameters.getInstance("PSS");
        p.init(new PSSParameterSpec(pssDigest, "MGF1", new MGF1ParameterSpec(mgfDigest), saltLen, 1));
        return p;
      } catch (NoSuchAlgorithmException | InvalidParameterSpecException e) {
        return null;
      }
    }
    @Deprecated protected Object engineGetParameter(String param) { return null; }
  }

  // ------------------------------------------------------------------ KeyAgreement (ECDH)

  public static final class Ecdh extends KeyAgreementSpi {
    private Keys.EcPrivate priv;
    private byte[] secret;
    protected void engineInit(Key key, SecureRandom r) throws InvalidKeyException {
      if (!(key instanceof PrivateKey)) throw new InvalidKeyException("Not a private key: " + (key == null ? null : key.getClass()));
      priv = Keys.ecPrivate(key);
      secret = null;
    }
    protected void engineInit(Key key, AlgorithmParameterSpec params, SecureRandom r) throws InvalidKeyException, InvalidAlgorithmParameterException {
      if (params != null) throw new InvalidAlgorithmParameterException("No algorithm parameters supported");
      engineInit(key, r);
    }
    protected Key engineDoPhase(Key key, boolean lastPhase) throws InvalidKeyException {
      if (priv == null) throw new IllegalStateException("Not initialized");
      if (!lastPhase) throw new IllegalStateException("ECDH only has one phase");
      Keys.EcPublic pub = Keys.ecPublic(key);
      if (pub.curve != priv.curve) throw new InvalidKeyException("Public and private keys are on different curves");
      secret = Ec.agree(priv.curve, priv.s, pub.point());
      return null;
    }
    protected byte[] engineGenerateSecret() {
      if (secret == null) throw new IllegalStateException("Key agreement not completed");
      byte[] r = secret;
      secret = null;
      return r;
    }
    protected int engineGenerateSecret(byte[] out, int off) throws ShortBufferException {
      if (secret == null) throw new IllegalStateException("Key agreement not completed");
      if (out.length - off < secret.length) throw new ShortBufferException("Needed: " + secret.length + ", available: " + (out.length - off));
      System.arraycopy(secret, 0, out, off, secret.length);
      int n = secret.length;
      secret = null;
      return n;
    }
    protected SecretKey engineGenerateSecret(String algorithm) throws InvalidKeyException, NoSuchAlgorithmException {
      return new SecretKeySpec(engineGenerateSecret(), algorithm);
    }
  }

  // ------------------------------------------------------------------ X25519

  /** Conscrypt's XDH: X25519 key agreement */
  public static final class Xdh extends KeyAgreementSpi {
    private Keys.XdhPrivate priv;
    private byte[] secret;
    protected void engineInit(Key key, SecureRandom r) throws InvalidKeyException {
      if (key == null) throw new InvalidKeyException("key == null");
      priv = Keys.xdhPrivate(key);
      secret = null;
    }
    protected void engineInit(Key key, AlgorithmParameterSpec params, SecureRandom r) throws InvalidKeyException, InvalidAlgorithmParameterException {
      if (params != null) throw new InvalidAlgorithmParameterException("No algorithm parameters supported");
      engineInit(key, r);
    }
    protected Key engineDoPhase(Key key, boolean lastPhase) throws InvalidKeyException {
      if (priv == null) throw new IllegalStateException("Not initialized");
      if (!lastPhase) throw new IllegalStateException("XDH only has one phase");
      byte[] s = a2w.crypto.X25519.scalarMult(priv.k, Keys.xdhPublic(key).u);
      if (a2w.crypto.X25519.isZero(s)) throw new InvalidKeyException("Invalid X25519 public key: the shared secret is zero");
      secret = s;
      return null;
    }
    protected byte[] engineGenerateSecret() {
      if (secret == null) throw new IllegalStateException("Key agreement not completed");
      byte[] r = secret;
      secret = null;
      return r;
    }
    protected int engineGenerateSecret(byte[] out, int off) throws ShortBufferException {
      if (secret == null) throw new IllegalStateException("Key agreement not completed");
      if (out.length - off < secret.length) throw new ShortBufferException("Needed: " + secret.length + ", available: " + (out.length - off));
      System.arraycopy(secret, 0, out, off, secret.length);
      int n = secret.length;
      secret = null;
      return n;
    }
    protected SecretKey engineGenerateSecret(String algorithm) throws InvalidKeyException, NoSuchAlgorithmException {
      return new SecretKeySpec(engineGenerateSecret(), algorithm);
    }
  }

  public static final class XdhKeyPairGen extends KeyPairGeneratorSpi {
    private SecureRandom random;
    public void initialize(int keysize, SecureRandom r) {
      if (keysize != 255 && keysize != 256) throw new a2w.jdk.security.InvalidParameterException("Unsupported key size: " + keysize);
      random = r;
    }
    public void initialize(AlgorithmParameterSpec params, SecureRandom r) throws InvalidAlgorithmParameterException {
      if (params instanceof a2w.jdk.security.spec.NamedParameterSpec && ((a2w.jdk.security.spec.NamedParameterSpec) params).getName().equalsIgnoreCase("X25519")
          || params instanceof a2w.jdk.security.spec.ECGenParameterSpec && ((a2w.jdk.security.spec.ECGenParameterSpec) params).getName().equalsIgnoreCase("X25519")) {
        random = r;
        return;
      }
      throw new InvalidAlgorithmParameterException("Unsupported parameters: " + params);
    }
    public KeyPair generateKeyPair() {
      byte[] k = new byte[32];
      (random != null ? random : new SecureRandom()).nextBytes(k);
      Keys.XdhPrivate priv = new Keys.XdhPrivate(k);
      return new KeyPair(priv.publicKey(), priv);
    }
  }

  public static final class XdhKeyFact extends KeyFactorySpi {
    protected PublicKey engineGeneratePublic(KeySpec spec) throws InvalidKeySpecException {
      if (spec instanceof X509EncodedKeySpec) {
        PublicKey k = Keys.decodePublic(((X509EncodedKeySpec) spec).getEncoded());
        if (!(k instanceof Keys.XdhPublic)) throw new InvalidKeySpecException("Not an X25519 key");
        return k;
      }
      if (spec instanceof android.crypto.hpke.XdhKeySpec) {
        try {
          return new Keys.XdhPublic(((android.crypto.hpke.XdhKeySpec) spec).getKey());
        } catch (IllegalArgumentException e) {
          throw new InvalidKeySpecException(e.getMessage());
        }
      }
      throw new InvalidKeySpecException("Unsupported key spec: " + (spec == null ? null : spec.getClass().getName()));
    }
    protected PrivateKey engineGeneratePrivate(KeySpec spec) throws InvalidKeySpecException {
      if (spec instanceof PKCS8EncodedKeySpec) {
        PrivateKey k = Keys.decodePrivate(((PKCS8EncodedKeySpec) spec).getEncoded());
        if (!(k instanceof Keys.XdhPrivate)) throw new InvalidKeySpecException("Not an X25519 key");
        return k;
      }
      if (spec instanceof android.crypto.hpke.XdhKeySpec) {
        try {
          return new Keys.XdhPrivate(((android.crypto.hpke.XdhKeySpec) spec).getKey());
        } catch (IllegalArgumentException e) {
          throw new InvalidKeySpecException(e.getMessage());
        }
      }
      throw new InvalidKeySpecException("Unsupported key spec: " + (spec == null ? null : spec.getClass().getName()));
    }
    @SuppressWarnings("unchecked")
    protected <T extends KeySpec> T engineGetKeySpec(Key key, Class<T> spec) throws InvalidKeySpecException {
      if (key == null) throw new InvalidKeySpecException("key == null");
      if (spec == null) throw new InvalidKeySpecException("keySpec == null");
      try {
        if (key instanceof PublicKey) {
          Keys.XdhPublic p = Keys.xdhPublic(key);
          if (spec.isAssignableFrom(X509EncodedKeySpec.class)) return (T) new X509EncodedKeySpec(p.getEncoded());
          if (spec.isAssignableFrom(android.crypto.hpke.XdhKeySpec.class)) return (T) new android.crypto.hpke.XdhKeySpec(p.u);
        } else {
          Keys.XdhPrivate p = Keys.xdhPrivate(key);
          if (spec.isAssignableFrom(PKCS8EncodedKeySpec.class)) return (T) new PKCS8EncodedKeySpec(p.getEncoded());
          if (spec.isAssignableFrom(android.crypto.hpke.XdhKeySpec.class)) return (T) new android.crypto.hpke.XdhKeySpec(p.k);
        }
      } catch (InvalidKeyException e) {
        throw new InvalidKeySpecException(e.getMessage());
      }
      throw new InvalidKeySpecException("Unsupported key spec " + spec.getName() + " for " + key.getClass().getName());
    }
    protected Key engineTranslateKey(Key key) throws InvalidKeyException {
      if (key == null) throw new InvalidKeyException("key == null");
      return key instanceof PublicKey ? Keys.xdhPublic(key) : Keys.xdhPrivate(key);
    }
  }

  // ------------------------------------------------------------------ AlgorithmParameters

  /** IV parameters (AES, DESede, DES, ChaCha20), GCM, OAEP, PSS and EC, with their ASN.1 encodings */
  public static final class Params extends AlgorithmParametersSpi {
    private final String kind;
    private AlgorithmParameterSpec spec;
    /** PBES2: the scheme (its HMAC and AES key size), from the service name or the encoding */
    private PbeImpl.Scheme pbes2;
    Params(String kind) { this.kind = kind; }
    Params(PbeImpl.Scheme pbes2) { this.kind = "PBES2"; this.pbes2 = pbes2; }

    protected void engineInit(AlgorithmParameterSpec s) throws InvalidParameterSpecException {
      switch (kind) {
        case "PBE":
          if (!(s instanceof a2w.jdk.crypto.spec.PBEParameterSpec)) throw new InvalidParameterSpecException("PBEParameterSpec required to initialise a PKCS12 PBE parameters algorithm parameters object");
          break;
        case "PBES2":
          if (!(s instanceof a2w.jdk.crypto.spec.PBEParameterSpec)) throw new InvalidParameterSpecException("Inappropriate parameter specification");
          if (pbes2 == null) pbes2 = PbeImpl.scheme("PBEWithHmacSHA256AndAES_256");
          break;
        case "IV": if (!(s instanceof IvParameterSpec)) throw new InvalidParameterSpecException("Only IvParameterSpec is supported"); break;
        case "GCM": if (!(s instanceof GCMParameterSpec)) throw new InvalidParameterSpecException("Only GCMParameterSpec is supported"); break;
        case "OAEP": if (!(s instanceof OAEPParameterSpec)) throw new InvalidParameterSpecException("Only OAEPParameterSpec is supported"); break;
        case "PSS": if (!(s instanceof PSSParameterSpec)) throw new InvalidParameterSpecException("Only PSSParameterSpec is supported"); break;
        case "EC":
          if (s instanceof ECGenParameterSpec) {
            Ec.Curve c = Ec.byName(((ECGenParameterSpec) s).getName());
            if (c == null) throw new InvalidParameterSpecException("Unknown EC curve name: " + ((ECGenParameterSpec) s).getName());
            s = Keys.params(c);
          } else if (!(s instanceof ECParameterSpec)) {
            throw new InvalidParameterSpecException("Only ECParameterSpec and ECGenParameterSpec are supported");
          }
          break;
        default: break;
      }
      spec = s;
    }

    protected void engineInit(byte[] params) throws IOException {
      Der.Value v = Der.read(params);
      switch (kind) {
        case "PBE": {
          List<Der.Value> c = v.children();
          spec = new a2w.jdk.crypto.spec.PBEParameterSpec(c.get(0).octets(), c.get(1).intValue());
          return;
        }
        case "PBES2": {
          List<Der.Value> c = v.children();
          Der.Value kdf = c.get(0), enc = c.get(1);
          if (!kdf.child(0).oid().equals("1.2.840.113549.1.5.12")) throw new IOException("Unsupported key derivation function " + kdf.child(0).oid());
          List<Der.Value> kp = kdf.child(1).children();
          byte[] salt = kp.get(0).octets();
          int iterations = kp.get(1).intValue();
          String prf = "SHA1";
          for (int i = 2; i < kp.size(); i++) {
            if (kp.get(i).tag == Der.SEQUENCE) {
              switch (kp.get(i).child(0).oid()) {
                case "1.2.840.113549.2.7": prf = "SHA1"; break;
                case "1.2.840.113549.2.8": prf = "SHA224"; break;
                case "1.2.840.113549.2.9": prf = "SHA256"; break;
                case "1.2.840.113549.2.10": prf = "SHA384"; break;
                case "1.2.840.113549.2.11": prf = "SHA512"; break;
                default: throw new IOException("Unsupported PRF " + kp.get(i).child(0).oid());
              }
            }
          }
          int bits;
          switch (enc.child(0).oid()) {
            case "2.16.840.1.101.3.4.1.2": bits = 128; break;
            case "2.16.840.1.101.3.4.1.22": bits = 192; break;
            case "2.16.840.1.101.3.4.1.42": bits = 256; break;
            default: throw new IOException("Unsupported encryption scheme " + enc.child(0).oid());
          }
          PbeImpl.Scheme scheme = PbeImpl.scheme("PBEWithHmac" + prf + "AndAES_" + bits);
          if (scheme == null) throw new IOException("Unsupported PBES2 scheme: HMAC " + prf + ", AES " + bits);
          pbes2 = scheme;
          spec = new a2w.jdk.crypto.spec.PBEParameterSpec(salt, iterations, new IvParameterSpec(enc.child(1).octets()));
          return;
        }
        case "IV": spec = new IvParameterSpec(v.octets()); return;
        case "GCM": {
          List<Der.Value> c = v.children();
          spec = new GCMParameterSpec(c.size() > 1 ? c.get(1).intValue() * 8 : 96, c.get(0).octets());
          return;
        }
        case "EC": {
          Ec.Curve c = Ec.byName(v.oid());
          if (c == null) throw new IOException("Unknown EC curve OID: " + v.oid());
          spec = Keys.params(c);
          return;
        }
        case "OAEP": {
          String md = "SHA-1", mgf = "SHA-1";
          byte[] label = new byte[0];
          for (Der.Value e : v.children()) {
            if (e.isContext(0)) md = Oids.digestName(e.child(0).child(0).oid());
            else if (e.isContext(1)) mgf = Oids.digestName(e.child(0).child(1).child(0).oid());
            else if (e.isContext(2)) label = e.child(0).child(1).octets();
          }
          spec = new OAEPParameterSpec(md, "MGF1", new MGF1ParameterSpec(mgf), new PSource.PSpecified(label));
          return;
        }
        case "PSS": {
          String md = "SHA-1", mgf = "SHA-1";
          int salt = 20, trailer = 1;
          for (Der.Value e : v.children()) {
            if (e.isContext(0)) md = Oids.digestName(e.child(0).child(0).oid());
            else if (e.isContext(1)) mgf = Oids.digestName(e.child(0).child(1).child(0).oid());
            else if (e.isContext(2)) salt = e.child(0).intValue();
            else if (e.isContext(3)) trailer = e.child(0).intValue();
          }
          spec = new PSSParameterSpec(md, "MGF1", new MGF1ParameterSpec(mgf), salt, trailer);
          return;
        }
        default: throw new IOException("Unsupported encoding");
      }
    }

    protected void engineInit(byte[] params, String format) throws IOException {
      if (format == null || format.equals("ASN.1") || format.equals("ASN1") || format.equals("DER")) engineInit(params);
      else throw new IOException("Unsupported format: " + format);
    }

    @SuppressWarnings("unchecked")
    protected <T extends AlgorithmParameterSpec> T engineGetParameterSpec(Class<T> c) throws InvalidParameterSpecException {
      if (c != null && c.isInstance(spec)) return (T) spec;
      if (c == ECGenParameterSpec.class && spec instanceof ECParameterSpec) {
        try { return (T) new ECGenParameterSpec(Keys.curve((ECParameterSpec) spec).name); } catch (InvalidKeyException e) { throw new InvalidParameterSpecException(e.getMessage()); }
      }
      throw new InvalidParameterSpecException("Unsupported class: " + (c == null ? null : c.getName()));
    }

    protected byte[] engineGetEncoded() throws IOException {
      switch (kind) {
        case "PBE": {
          a2w.jdk.crypto.spec.PBEParameterSpec p = (a2w.jdk.crypto.spec.PBEParameterSpec) spec;
          return Der.seq(Der.octets(p.getSalt()), Der.integer(p.getIterationCount()));
        }
        case "PBES2": {
          a2w.jdk.crypto.spec.PBEParameterSpec p = (a2w.jdk.crypto.spec.PBEParameterSpec) spec;
          String d = pbes2.digest.replace("-", "");
          String prf = d.equals("SHA1") ? "1.2.840.113549.2.7" : d.equals("SHA224") ? "1.2.840.113549.2.8" : d.equals("SHA256") ? "1.2.840.113549.2.9"
              : d.equals("SHA384") ? "1.2.840.113549.2.10" : "1.2.840.113549.2.11";
          byte[] iv = p.getParameterSpec() instanceof IvParameterSpec ? ((IvParameterSpec) p.getParameterSpec()).getIV() : new byte[16];
          byte[] kdf = Der.seq(Der.oid("1.2.840.113549.1.5.12"), Der.seq(Der.octets(p.getSalt()), Der.integer(p.getIterationCount()),
              Der.integer(pbes2.keyLen), Der.seq(Der.oid(prf), Der.nul())));
          return Der.seq(kdf, Der.seq(Der.oid(pbes2.encryptionOid()), Der.octets(iv)));
        }
        case "IV": return Der.octets(((IvParameterSpec) spec).getIV());
        case "GCM": {
          GCMParameterSpec g = (GCMParameterSpec) spec;
          return Der.seq(Der.octets(g.getIV()), Der.integer(g.getTLen() / 8));
        }
        case "EC":
          try { return Der.oid(Keys.curve((ECParameterSpec) spec).oid); } catch (InvalidKeyException e) { throw new IOException(e.getMessage()); }
        case "OAEP": {
          OAEPParameterSpec o = (OAEPParameterSpec) spec;
          String mgf = o.getMGFParameters() instanceof MGF1ParameterSpec ? ((MGF1ParameterSpec) o.getMGFParameters()).getDigestAlgorithm() : "SHA-1";
          byte[] label = o.getPSource() instanceof PSource.PSpecified ? ((PSource.PSpecified) o.getPSource()).getValue() : new byte[0];
          return Der.seq(Der.ctx(0, true, Oids.digestAlgId(o.getDigestAlgorithm())), Der.ctx(1, true, Oids.mgf1AlgId(mgf)),
              Der.ctx(2, true, Der.seq(Der.oid("1.2.840.113549.1.1.9"), Der.octets(label))));
        }
        case "PSS": {
          PSSParameterSpec p = (PSSParameterSpec) spec;
          String mgf = p.getMGFParameters() instanceof MGF1ParameterSpec ? ((MGF1ParameterSpec) p.getMGFParameters()).getDigestAlgorithm() : "SHA-1";
          return Der.seq(Der.ctx(0, true, Oids.digestAlgId(p.getDigestAlgorithm())), Der.ctx(1, true, Oids.mgf1AlgId(mgf)),
              p.getSaltLength() == 20 ? new byte[0] : Der.ctx(2, true, Der.integer(p.getSaltLength())),
              p.getTrailerField() == 1 ? new byte[0] : Der.ctx(3, true, Der.integer(p.getTrailerField())));
        }
        default: throw new IOException("Unsupported");
      }
    }

    protected byte[] engineGetEncoded(String format) throws IOException {
      if (format == null || format.equals("ASN.1") || format.equals("ASN1") || format.equals("DER")) return engineGetEncoded();
      throw new IOException("Unsupported format: " + format);
    }

    protected String engineToString() {
      if (kind.equals("PBES2")) return pbes2 == null ? "PBES2" : "PBEWithHmac" + pbes2.digest.replace("-", "") + "AndAES_" + pbes2.keyLen * 8;
      if (spec instanceof IvParameterSpec) return "IV: " + hex(((IvParameterSpec) spec).getIV());
      if (spec instanceof GCMParameterSpec) return "GCM IV: " + hex(((GCMParameterSpec) spec).getIV()) + ", tag length: " + ((GCMParameterSpec) spec).getTLen();
      return kind + " parameters: " + spec;
    }

    private static String hex(byte[] b) {
      StringBuilder sb = new StringBuilder();
      for (byte x : b) sb.append(Character.forDigit((x >> 4) & 0xf, 16)).append(Character.forDigit(x & 0xf, 16));
      return sb.toString();
    }
  }

  // ------------------------------------------------------------------ AlgorithmParameterGenerator

  /** BC's AES, DES and DESede generators: a random IV of the cipher's block size */
  public static final class IvParamGen extends a2w.jdk.security.AlgorithmParameterGeneratorSpi {
    private final String alg;
    private final int blockSize;
    private SecureRandom random;
    IvParamGen(String alg, int blockSize) { this.alg = alg; this.blockSize = blockSize; }
    protected void engineInit(int size, SecureRandom r) { random = r; }
    protected void engineInit(AlgorithmParameterSpec spec, SecureRandom r) throws InvalidAlgorithmParameterException {
      throw new InvalidAlgorithmParameterException("No supported AlgorithmParameterSpec for " + alg + " parameter generation.");
    }
    protected a2w.jdk.security.AlgorithmParameters engineGenerateParameters() {
      if (random == null) random = new SecureRandom();
      byte[] iv = new byte[blockSize];
      random.nextBytes(iv);
      try {
        a2w.jdk.security.AlgorithmParameters p = a2w.jdk.security.AlgorithmParameters.getInstance(alg, "BC");
        p.init(new IvParameterSpec(iv));
        return p;
      } catch (Exception e) {
        throw new RuntimeException(e.getMessage());
      }
    }
  }

  /** digest OIDs */
  static final class Oids {
    static String oid(String digest) {
      switch (Impls.digestName(digest)) {
        case "MD5": return "1.2.840.113549.2.5";
        case "SHA-1": return "1.3.14.3.2.26";
        case "SHA-224": return "2.16.840.1.101.3.4.2.4";
        case "SHA-256": return "2.16.840.1.101.3.4.2.1";
        case "SHA-384": return "2.16.840.1.101.3.4.2.2";
        default: return "2.16.840.1.101.3.4.2.3";
      }
    }
    static String digestName(String oid) throws IOException {
      switch (oid) {
        case "1.2.840.113549.2.5": return "MD5";
        case "1.3.14.3.2.26": return "SHA-1";
        case "2.16.840.1.101.3.4.2.4": return "SHA-224";
        case "2.16.840.1.101.3.4.2.1": return "SHA-256";
        case "2.16.840.1.101.3.4.2.2": return "SHA-384";
        case "2.16.840.1.101.3.4.2.3": return "SHA-512";
        default: throw new IOException("Unknown digest OID " + oid);
      }
    }
    static byte[] digestAlgId(String digest) { return Der.seq(Der.oid(oid(digest)), Der.nul()); }
    static byte[] mgf1AlgId(String digest) { return Der.seq(Der.oid("1.2.840.113549.1.1.8"), digestAlgId(digest)); }
  }
}
