package a2w.crypto.jca;

import a2w.crypto.Macs;
import a2w.crypto.Pbe;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.crypto.CipherSpi;
import a2w.jdk.crypto.BadPaddingException;
import a2w.jdk.crypto.IllegalBlockSizeException;
import a2w.jdk.crypto.NoSuchPaddingException;
import a2w.jdk.crypto.SecretKey;
import a2w.jdk.crypto.SecretKeyFactorySpi;
import a2w.jdk.crypto.ShortBufferException;
import a2w.jdk.crypto.interfaces.PBEKey;
import a2w.jdk.crypto.spec.IvParameterSpec;
import a2w.jdk.crypto.spec.PBEKeySpec;
import a2w.jdk.crypto.spec.PBEParameterSpec;
import a2w.jdk.crypto.spec.RC2ParameterSpec;
import a2w.jdk.crypto.spec.SecretKeySpec;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.Key;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import a2w.jdk.sec.spec.InvalidKeySpecException;
import a2w.jdk.sec.spec.KeySpec;
import a2w.jdk.security.AlgorithmParameters;
import a2w.jdk.security.spec.InvalidParameterSpecException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Password-based encryption as Bouncy Castle offers it on Android: PKCS #12's schemes (3-key and 2-key DESede, RC2,
 * RC4 and BC's AES ones), PKCS #5 v1's (DES and RC2 over PBKDF1) and PBES2 (PBKDF2 with an HMAC, then AES-CBC);
 * their ciphers, secret key factories and keys.
 */
public final class PbeImpl {
  private PbeImpl() {}

  static final int PKCS12 = 0, PBKDF1 = 1, PBKDF2 = 2;

  /** a scheme: how the key (and IV) come from the password, and the cipher they key */
  public static final class Scheme {
    final String name, digest, cipher, oid, params;
    final int kdf, keyLen, ivLen, rc2Bits;
    final String[] aliases;
    Scheme(String name, int kdf, String digest, String cipher, int keyLen, int ivLen, int rc2Bits, String oid, String... aliases) {
      this.name = name; this.kdf = kdf; this.digest = digest; this.cipher = cipher; this.keyLen = keyLen; this.ivLen = ivLen;
      this.rc2Bits = rc2Bits; this.oid = oid; this.aliases = aliases;
      this.params = kdf == PBKDF2 ? "PBES2" : "PKCS12PBE";
    }
    byte[] passwordBytes(char[] password) {
      switch (kdf) {
        case PKCS12: return Pbe.pkcs12Password(password);
        case PBKDF1: return Pbe.pkcs5Password(password);
        default: return Pbe.utf8Password(password);
      }
    }
    /** {key, iv} */
    byte[][] derive(byte[] password, byte[] salt, int iterations) {
      switch (kdf) {
        case PKCS12:
          return new byte[][] {Pbe.pkcs12(digest, password, salt, iterations, Pbe.KEY, keyLen),
              ivLen == 0 ? null : Pbe.pkcs12(digest, password, salt, iterations, Pbe.IV, ivLen)};
        case PBKDF1: {
          byte[] dk = Pbe.pbkdf1(digest, password, salt, iterations, 16);
          return new byte[][] {Arrays.copyOf(dk, 8), Arrays.copyOfRange(dk, 8, 16)};
        }
        default:
          return new byte[][] {Macs.pbkdf2(digest, password, salt, iterations, keyLen), null};
      }
    }
    /** the PBES2 encryption scheme's OID */
    String encryptionOid() {
      switch (keyLen) {
        case 16: return "2.16.840.1.101.3.4.1.2";
        case 24: return "2.16.840.1.101.3.4.1.22";
        default: return "2.16.840.1.101.3.4.1.42";
      }
    }
  }

  static final Map<String, Scheme> SCHEMES = new LinkedHashMap<>();
  private static void scheme(Scheme s) {
    SCHEMES.put(s.name.toUpperCase(Locale.ENGLISH), s);
    for (String a : s.aliases) SCHEMES.put(a.toUpperCase(Locale.ENGLISH), s);
  }
  static {
    scheme(new Scheme("PBEWITHSHAAND3-KEYTRIPLEDES-CBC", PKCS12, "SHA-1", "DESEDE", 24, 8, 0, "1.2.840.113549.1.12.1.3",
        "PBEWITHSHA1AND3-KEYTRIPLEDES-CBC", "PBEWithSHA1AndDESede", "1.2.840.113549.1.12.1.3"));
    scheme(new Scheme("PBEWITHSHAAND2-KEYTRIPLEDES-CBC", PKCS12, "SHA-1", "DESEDE", 16, 8, 0, "1.2.840.113549.1.12.1.4",
        "PBEWITHSHA1AND2-KEYTRIPLEDES-CBC", "1.2.840.113549.1.12.1.4"));
    scheme(new Scheme("PBEWITHSHAAND128BITRC2-CBC", PKCS12, "SHA-1", "RC2", 16, 8, 128, "1.2.840.113549.1.12.1.5",
        "PBEWITHSHA1AND128BITRC2-CBC", "PBEWithSHA1AndRC2_128", "1.2.840.113549.1.12.1.5"));
    scheme(new Scheme("PBEWITHSHAAND40BITRC2-CBC", PKCS12, "SHA-1", "RC2", 5, 8, 40, "1.2.840.113549.1.12.1.6",
        "PBEWITHSHA1AND40BITRC2-CBC", "PBEWithSHA1AndRC2_40", "1.2.840.113549.1.12.1.6"));
    scheme(new Scheme("PBEWITHSHAAND128BITRC4", PKCS12, "SHA-1", "ARC4", 16, 0, 0, "1.2.840.113549.1.12.1.1",
        "PBEWITHSHA1AND128BITRC4", "PBEWithSHA1AndRC4_128", "1.2.840.113549.1.12.1.1"));
    scheme(new Scheme("PBEWITHSHAAND40BITRC4", PKCS12, "SHA-1", "ARC4", 5, 0, 0, "1.2.840.113549.1.12.1.2",
        "PBEWITHSHA1AND40BITRC4", "PBEWithSHA1AndRC4_40", "1.2.840.113549.1.12.1.2"));
    for (int bits : new int[] {128, 192, 256}) {
      scheme(new Scheme("PBEWITHSHAAND" + bits + "BITAES-CBC-BC", PKCS12, "SHA-1", "AES", bits / 8, 16, 0, null, "PBEWITHSHA1AND" + bits + "BITAES-CBC-BC"));
      scheme(new Scheme("PBEWITHSHA256AND" + bits + "BITAES-CBC-BC", PKCS12, "SHA-256", "AES", bits / 8, 16, 0, null, "PBEWITHSHA-256AND" + bits + "BITAES-CBC-BC"));
    }
    scheme(new Scheme("PBEWITHMD5ANDDES", PBKDF1, "MD5", "DES", 8, 8, 0, "1.2.840.113549.1.5.3", "1.2.840.113549.1.5.3"));
    scheme(new Scheme("PBEWITHSHA1ANDDES", PBKDF1, "SHA-1", "DES", 8, 8, 0, "1.2.840.113549.1.5.10", "1.2.840.113549.1.5.10"));
    scheme(new Scheme("PBEWITHMD5ANDRC2", PBKDF1, "MD5", "RC2", 8, 8, 64, "1.2.840.113549.1.5.6", "1.2.840.113549.1.5.6"));
    scheme(new Scheme("PBEWITHSHA1ANDRC2", PBKDF1, "SHA-1", "RC2", 8, 8, 64, "1.2.840.113549.1.5.11", "1.2.840.113549.1.5.11"));
    for (String d : new String[] {"SHA1", "SHA224", "SHA256", "SHA384", "SHA512"}) {
      for (int bits : new int[] {128, 256}) {
        scheme(new Scheme("PBEWITHHMAC" + d + "ANDAES_" + bits, PBKDF2, Impls.digestName(d), "AES", bits / 8, 16, 0, "1.2.840.113549.1.5.13"));
      }
    }
  }

  public static Scheme scheme(String name) { return name == null ? null : SCHEMES.get(name.toUpperCase(Locale.ENGLISH)); }

  /** the canonical (JDK) name of a PBE algorithm OID, for EncryptedPrivateKeyInfo */
  public static String nameOf(String oid) {
    switch (oid) {
      case "1.2.840.113549.1.5.3": return "PBEWithMD5AndDES";
      case "1.2.840.113549.1.5.6": return "PBEWithMD5AndRC2";
      case "1.2.840.113549.1.5.10": return "PBEWithSHA1AndDES";
      case "1.2.840.113549.1.5.11": return "PBEWithSHA1AndRC2";
      case "1.2.840.113549.1.12.1.1": return "PBEWithSHA1AndRC4_128";
      case "1.2.840.113549.1.12.1.2": return "PBEWithSHA1AndRC4_40";
      case "1.2.840.113549.1.12.1.3": return "PBEWithSHA1AndDESede";
      case "1.2.840.113549.1.12.1.4": return "PBEWithSHAAnd2-KeyTripleDES-CBC";
      case "1.2.840.113549.1.12.1.5": return "PBEWithSHA1AndRC2_128";
      case "1.2.840.113549.1.12.1.6": return "PBEWithSHA1AndRC2_40";
      case "1.2.840.113549.1.5.13": return "PBES2";
      default: return null;
    }
  }
  public static String oidOf(String name) {
    if (name.equalsIgnoreCase("PBES2") || name.equals("1.2.840.113549.1.5.13")) return "1.2.840.113549.1.5.13";
    Scheme s = scheme(name);
    return s == null ? null : s.oid;
  }

  // ------------------------------------------------------------------ keys

  /** a PBE key: its password, and its salt, iteration count and derived key when the key spec gave them */
  public static final class PbeKey implements PBEKey {
    private static final long serialVersionUID = 1L;
    private final String algorithm;
    private final char[] password;
    private final byte[] salt, encoded;
    private final int iterations;
    PbeKey(String algorithm, char[] password, byte[] salt, int iterations, byte[] encoded) {
      this.algorithm = algorithm;
      this.password = password == null ? new char[0] : password.clone();
      this.salt = salt == null ? null : salt.clone();
      this.iterations = iterations;
      this.encoded = encoded;
    }
    public String getAlgorithm() { return algorithm; }
    public String getFormat() { return "RAW"; }
    public byte[] getEncoded() { return encoded.clone(); }
    public char[] getPassword() { return password.clone(); }
    public byte[] getSalt() { return salt == null ? null : salt.clone(); }
    public int getIterationCount() { return iterations; }
  }

  public static final class KeyFactory extends SecretKeyFactorySpi {
    private final Scheme scheme;
    KeyFactory(Scheme scheme) { this.scheme = scheme; }
    protected SecretKey engineGenerateSecret(KeySpec spec) throws InvalidKeySpecException {
      if (!(spec instanceof PBEKeySpec)) throw new InvalidKeySpecException("Invalid KeySpec");
      PBEKeySpec p = (PBEKeySpec) spec;
      byte[] pw = scheme.passwordBytes(p.getPassword());
      if (p.getSalt() == null) return new PbeKey(scheme.name, p.getPassword(), null, 0, pw);
      if (p.getIterationCount() <= 0) throw new InvalidKeySpecException("positive iteration count required");
      return new PbeKey(scheme.name, p.getPassword(), p.getSalt(), p.getIterationCount(), scheme.derive(pw, p.getSalt(), p.getIterationCount())[0]);
    }
    protected KeySpec engineGetKeySpec(SecretKey key, Class<?> spec) throws InvalidKeySpecException {
      if (spec == null || key == null) throw new InvalidKeySpecException("keySpec parameter is null");
      if (spec == PBEKeySpec.class && key instanceof PBEKey) {
        PBEKey k = (PBEKey) key;
        return k.getSalt() == null ? new PBEKeySpec(k.getPassword()) : new PBEKeySpec(k.getPassword(), k.getSalt(), k.getIterationCount(), scheme.keyLen * 8);
      }
      if (spec == SecretKeySpec.class) return new SecretKeySpec(key.getEncoded(), key.getAlgorithm());
      throw new InvalidKeySpecException("Invalid KeySpec");
    }
    protected SecretKey engineTranslateKey(SecretKey key) throws InvalidKeyException {
      if (key == null) throw new InvalidKeyException("key parameter is null");
      if (!key.getAlgorithm().equalsIgnoreCase(scheme.name) && scheme(key.getAlgorithm()) != scheme) throw new InvalidKeyException("Key not of type " + scheme.name);
      return key;
    }
  }

  // ------------------------------------------------------------------ the cipher

  public static final class PbeCipher extends CipherSpi {
    private final Scheme scheme;
    private CipherImpl inner;
    private byte[] salt, iv;
    private int iterations;

    PbeCipher(Scheme scheme) { this.scheme = scheme; }

    protected void engineSetMode(String mode) throws NoSuchAlgorithmException {
      String m = mode.toUpperCase(Locale.ENGLISH);
      if (!(scheme.ivLen > 0 ? m.equals("CBC") : m.equals("ECB") || m.equals("NONE"))) throw new NoSuchAlgorithmException("can't support mode " + mode);
    }
    protected void engineSetPadding(String padding) throws NoSuchPaddingException {
      String p = padding.toUpperCase(Locale.ENGLISH);
      if (!(scheme.ivLen > 0 ? p.equals("PKCS5PADDING") || p.equals("PKCS7PADDING") : p.equals("NOPADDING"))) {
        throw new NoSuchPaddingException("Padding " + padding + " unknown.");
      }
    }
    protected int engineGetBlockSize() { return scheme.ivLen; }
    protected int engineGetOutputSize(int inputLen) {
      if (inner == null) throw new IllegalStateException("Cipher not initialized");
      return inner.engineGetOutputSize(inputLen);
    }
    protected byte[] engineGetIV() { return iv == null ? null : iv.clone(); }
    protected AlgorithmParameters engineGetParameters() {
      if (salt == null) return null;
      try {
        AlgorithmParameters p = AlgorithmParameters.getInstance(scheme.name);
        p.init(scheme.kdf == PBKDF2 ? new PBEParameterSpec(salt, iterations, new IvParameterSpec(iv)) : new PBEParameterSpec(salt, iterations));
        return p;
      } catch (NoSuchAlgorithmException | InvalidParameterSpecException e) {
        return null;
      }
    }
    protected int engineGetKeySize(Key key) { return scheme.keyLen * 8; }

    protected void engineInit(int opmode, Key key, SecureRandom random) throws InvalidKeyException {
      try {
        engineInit(opmode, key, (AlgorithmParameterSpec) null, random);
      } catch (InvalidAlgorithmParameterException e) {
        throw new InvalidKeyException(e.getMessage());
      }
    }
    protected void engineInit(int opmode, Key key, AlgorithmParameters params, SecureRandom random) throws InvalidKeyException, InvalidAlgorithmParameterException {
      AlgorithmParameterSpec spec = null;
      if (params != null) {
        try {
          spec = params.getParameterSpec(PBEParameterSpec.class);
        } catch (InvalidParameterSpecException e) {
          throw new InvalidAlgorithmParameterException("Wrong parameter type: PBE expected");
        }
      }
      engineInit(opmode, key, spec, random);
    }
    protected void engineInit(int opmode, Key key, AlgorithmParameterSpec params, SecureRandom random)
        throws InvalidKeyException, InvalidAlgorithmParameterException {
      if (key == null) throw new InvalidKeyException("key == null");
      if (random == null) random = new SecureRandom();
      boolean encrypt = opmode == a2w.jdk.crypto.Cipher.ENCRYPT_MODE || opmode == a2w.jdk.crypto.Cipher.WRAP_MODE;
      byte[] pw;
      byte[] s = null;
      int it = 0;
      if (key instanceof PBEKey) {
        PBEKey k = (PBEKey) key;
        pw = scheme.passwordBytes(k.getPassword());
        s = k.getSalt();
        it = k.getIterationCount();
      } else {
        pw = key.getEncoded();
        if (pw == null) throw new InvalidKeyException("Missing password");
      }
      AlgorithmParameterSpec ivSpec = null;
      if (params instanceof PBEParameterSpec) {
        PBEParameterSpec p = (PBEParameterSpec) params;
        s = p.getSalt();
        it = p.getIterationCount();
        ivSpec = p.getParameterSpec();
      } else if (params != null) {
        throw new InvalidAlgorithmParameterException("Wrong parameter type: PBE expected");
      }
      if (s == null) {
        if (!encrypt || scheme.kdf != PBKDF2) throw new InvalidAlgorithmParameterException("PBE requires PBE parameters to be set.");
        s = new byte[16];
        random.nextBytes(s);
        it = 1000;
      }
      if (it <= 0) throw new InvalidAlgorithmParameterException("Iteration count must be positive");
      byte[][] d = scheme.derive(pw, s, it);
      byte[] ivBytes = d[1];
      if (scheme.kdf == PBKDF2) {
        if (ivSpec instanceof IvParameterSpec) {
          ivBytes = ((IvParameterSpec) ivSpec).getIV();
        } else if (encrypt) {
          ivBytes = new byte[16];
          random.nextBytes(ivBytes);
        } else {
          throw new InvalidAlgorithmParameterException("Missing parameter type: IV expected");
        }
      }
      salt = s.clone();
      iterations = it;
      iv = ivBytes;
      inner = new CipherImpl(scheme.cipher, scheme.ivLen > 0 ? "CBC" : null, scheme.ivLen > 0 ? "PKCS5Padding" : null);
      AlgorithmParameterSpec innerSpec = ivBytes == null ? null
          : scheme.cipher.equals("RC2") ? new RC2ParameterSpec(scheme.rc2Bits, ivBytes) : new IvParameterSpec(ivBytes);
      inner.engineInit(opmode, new SecretKeySpec(d[0], scheme.cipher.equals("DESEDE") ? "DESede" : scheme.cipher), innerSpec, random);
    }

    private CipherImpl inner() {
      if (inner == null) throw new IllegalStateException("Cipher not initialized");
      return inner;
    }
    protected byte[] engineUpdate(byte[] input, int off, int len) { return inner().engineUpdate(input, off, len); }
    protected int engineUpdate(byte[] input, int off, int len, byte[] output, int outOff) throws ShortBufferException {
      return inner().engineUpdate(input, off, len, output, outOff);
    }
    protected byte[] engineDoFinal(byte[] input, int off, int len) throws IllegalBlockSizeException, BadPaddingException {
      return inner().engineDoFinal(input, off, len);
    }
    protected int engineDoFinal(byte[] input, int off, int len, byte[] output, int outOff)
        throws ShortBufferException, IllegalBlockSizeException, BadPaddingException {
      return inner().engineDoFinal(input, off, len, output, outOff);
    }
    protected byte[] engineWrap(Key key) throws IllegalBlockSizeException, InvalidKeyException { return inner().engineWrap(key); }
    protected Key engineUnwrap(byte[] wrappedKey, String wrappedKeyAlgorithm, int wrappedKeyType) throws InvalidKeyException, NoSuchAlgorithmException {
      return inner().engineUnwrap(wrappedKey, wrappedKeyAlgorithm, wrappedKeyType);
    }
  }

  /** the scheme names, for the provider's registrations */
  static List<Scheme> all() { return new ArrayList<>(new java.util.LinkedHashSet<>(SCHEMES.values())); }
}
