package a2w.crypto.jca;

import a2w.crypto.Aes;
import a2w.crypto.BlockCipher;
import a2w.crypto.BlockMode;
import a2w.crypto.ChaCha;
import a2w.crypto.CipherCore;
import a2w.crypto.Des;
import a2w.crypto.Gcm;
import a2w.crypto.Rsa;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.crypto.BadPaddingException;
import a2w.jdk.crypto.Cipher;
import a2w.jdk.crypto.CipherSpi;
import a2w.jdk.crypto.IllegalBlockSizeException;
import a2w.jdk.crypto.NoSuchPaddingException;
import a2w.jdk.crypto.SecretKey;
import a2w.jdk.crypto.ShortBufferException;
import a2w.jdk.crypto.spec.ChaCha20ParameterSpec;
import a2w.jdk.crypto.spec.GCMParameterSpec;
import a2w.jdk.crypto.spec.IvParameterSpec;
import a2w.jdk.crypto.spec.OAEPParameterSpec;
import a2w.jdk.crypto.spec.PSource;
import a2w.jdk.crypto.spec.SecretKeySpec;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.Key;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import a2w.jdk.sec.spec.InvalidKeySpecException;
import a2w.jdk.security.AlgorithmParameters;
import a2w.jdk.security.spec.InvalidParameterSpecException;
import a2w.jdk.security.spec.MGF1ParameterSpec;
import a2w.jdk.security.spec.PKCS8EncodedKeySpec;
import a2w.jdk.security.spec.X509EncodedKeySpec;
import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.security.SecureRandom;
import java.util.Locale;

/**
 * The provider's ciphers: AES (ECB, CBC, CTR, CFB, CFB8, OFB, GCM), DES and DESede (ECB, CBC, CTR, CFB, OFB), ARC4,
 * ChaCha20 and ChaCha20-Poly1305, and RSA (no padding, PKCS #1 v1.5, OAEP), as Conscrypt names and checks them.
 */
public final class CipherImpl extends CipherSpi {
  private final String alg;   // AES, DES, DESEDE, ARC4, CHACHA20, RSA
  private final int fixedKeySize;   // AES_128 / AES_256: 16 / 32; else 0
  private String mode, padding;
  private CipherCore core;
  private boolean encrypt;
  private int opmode;
  private Key key;
  private byte[] keyBytes;
  private SecureRandom random;

  CipherImpl(String alg, String mode, String padding) {
    String a = alg.toUpperCase(Locale.ENGLISH);
    if (a.equals("AES_128")) { a = "AES"; fixedKeySize = 16; }
    else if (a.equals("AES_256")) { a = "AES"; fixedKeySize = 32; }
    else fixedKeySize = 0;
    if (a.equals("TRIPLEDES") || a.equals("3DES")) a = "DESEDE";
    if (a.equals("RC4") || a.equals("ARCFOUR")) a = "ARC4";
    if (a.equals("CHACHA20-POLY1305")) { a = "CHACHA20"; mode = "POLY1305"; padding = "NOPADDING"; }
    this.alg = a;
    this.mode = mode != null ? mode.toUpperCase(Locale.ENGLISH) : defaultMode(a);
    this.padding = padding != null ? padding.toUpperCase(Locale.ENGLISH) : defaultPadding(a, this.mode);
  }

  private static String defaultMode(String a) {
    switch (a) {
      case "RSA": return "ECB";
      case "ARC4": case "CHACHA20": return "NONE";
      default: return "ECB";
    }
  }
  private static String defaultPadding(String a, String mode) {
    if (a.equals("RSA") || a.equals("ARC4") || a.equals("CHACHA20")) return "NOPADDING";
    if (mode.equals("CTR") || mode.equals("GCM") || mode.startsWith("CFB") || mode.equals("OFB")) return "NOPADDING";
    return "PKCS5PADDING";
  }

  private boolean block() { return alg.equals("AES") || alg.equals("DES") || alg.equals("DESEDE") || alg.equals("RC2"); }

  @Override protected void engineSetMode(String m) throws NoSuchAlgorithmException {
    String u = m.toUpperCase(Locale.ENGLISH);
    if (u.equals("CFB128")) u = "CFB";
    boolean ok;
    switch (alg) {
      case "AES": ok = u.matches("ECB|CBC|CTR|CFB|CFB8|OFB|GCM|NONE"); if (u.equals("NONE")) u = "ECB"; break;
      case "DES": case "DESEDE": case "RC2": ok = u.matches("ECB|CBC|CTR|CFB|CFB8|OFB|NONE"); if (u.equals("NONE")) u = "ECB"; break;
      case "RSA": ok = u.equals("ECB") || u.equals("NONE"); break;
      case "CHACHA20": ok = u.equals("NONE") || u.equals("POLY1305"); break;
      default: ok = u.equals("NONE") || u.equals("ECB");
    }
    if (!ok) throw new NoSuchAlgorithmException("Unsupported mode " + m);
    mode = u;
    if (padding.equals("PKCS5PADDING") && !mode.equals("ECB") && !mode.equals("CBC") && block()) padding = "NOPADDING";
  }

  @Override protected void engineSetPadding(String p) throws NoSuchPaddingException {
    String u = p.toUpperCase(Locale.ENGLISH);
    if (u.equals("PKCS7PADDING")) u = "PKCS5PADDING";
    boolean ok;
    if (alg.equals("RSA")) {
      ok = u.equals("NOPADDING") || u.equals("PKCS1PADDING") || u.equals("OAEPPADDING") || u.matches("OAEPWITH(MD5|SHA-?1|SHA-?224|SHA-?256|SHA-?384|SHA-?512)ANDMGF1PADDING");
    } else if (block()) {
      ok = u.equals("NOPADDING") || (u.equals("PKCS5PADDING") || u.equals("ISO10126PADDING")) && (mode.equals("ECB") || mode.equals("CBC"));
    } else {
      ok = u.equals("NOPADDING");
    }
    if (!ok) throw new NoSuchPaddingException("Unsupported padding " + p);
    padding = u;
  }

  @Override protected int engineGetBlockSize() {
    switch (alg) {
      case "AES": return 16;
      case "DES": case "DESEDE": case "RC2": return 8;
      default: return 0;
    }
  }

  @Override protected int engineGetOutputSize(int inputLen) {
    if (core == null) throw new IllegalStateException("Cipher not initialized");
    return core.outputSize(inputLen, true);
  }

  @Override protected byte[] engineGetIV() { return core == null ? null : core.iv(); }

  @Override protected AlgorithmParameters engineGetParameters() {
    byte[] iv = engineGetIV();
    try {
      if (alg.equals("RSA") && padding.startsWith("OAEP") && core != null) {
        AlgorithmParameters p = AlgorithmParameters.getInstance("OAEP");
        p.init(((RsaCore) core).oaepSpec());
        return p;
      }
      if (iv == null) return null;
      String name = mode.equals("GCM") ? "GCM" : alg.equals("DESEDE") ? "DESede" : alg.equals("CHACHA20") ? "ChaCha20" : alg;
      AlgorithmParameters p = AlgorithmParameters.getInstance(name);
      p.init(mode.equals("GCM") ? new GCMParameterSpec(((Gcm) core).tagLength() * 8, iv) : new IvParameterSpec(iv));
      return p;
    } catch (NoSuchAlgorithmException | InvalidParameterSpecException e) {
      return null;
    }
  }

  @Override protected int engineGetKeySize(Key k) throws InvalidKeyException {
    if (alg.equals("RSA")) return Keys.rsa(k).n.bitLength();
    byte[] e = k.getEncoded();
    if (e == null) throw new InvalidKeyException("No key bytes");
    return e.length * 8;
  }

  @Override protected void engineInit(int opmode, Key key, SecureRandom random) throws InvalidKeyException {
    try {
      engineInit(opmode, key, (AlgorithmParameterSpec) null, random);
    } catch (InvalidAlgorithmParameterException e) {
      throw new InvalidKeyException(e.getMessage());
    }
  }

  @Override protected void engineInit(int opmode, Key key, AlgorithmParameters params, SecureRandom random)
      throws InvalidKeyException, InvalidAlgorithmParameterException {
    AlgorithmParameterSpec spec = null;
    if (params != null) {
      try {
        if (mode.equals("GCM")) spec = params.getParameterSpec(GCMParameterSpec.class);
        else if (alg.equals("RSA")) spec = params.getParameterSpec(OAEPParameterSpec.class);
        else spec = params.getParameterSpec(IvParameterSpec.class);
      } catch (InvalidParameterSpecException e) {
        throw new InvalidAlgorithmParameterException(e.getMessage());
      }
    }
    engineInit(opmode, key, spec, random);
  }

  @Override protected void engineInit(int opmode, Key key, AlgorithmParameterSpec params, SecureRandom random)
      throws InvalidKeyException, InvalidAlgorithmParameterException {
    if (key == null) throw new InvalidKeyException("key == null");
    this.opmode = opmode;
    this.key = key;
    this.random = random != null ? random : new SecureRandom();
    encrypt = opmode == Cipher.ENCRYPT_MODE || opmode == Cipher.WRAP_MODE;
    if (alg.equals("RSA")) {
      Rsa.Key k = Keys.rsa(key);
      core = new RsaCore(k, Keys.isPrivate(key), encrypt, padding, params, this.random);
      return;
    }
    if (key instanceof a2w.jdk.security.PublicKey || key instanceof a2w.jdk.security.PrivateKey) {
      throw new InvalidKeyException("Unsupported key algorithm: " + key.getAlgorithm());
    }
    byte[] k = key.getEncoded();
    if (k == null || !"RAW".equalsIgnoreCase(key.getFormat()) && key.getFormat() != null) {
      if (k == null) throw new InvalidKeyException("key.getEncoded() == null");
    }
    keyBytes = k;
    switch (alg) {
      case "AES":
        if (k.length != 16 && k.length != 24 && k.length != 32 || fixedKeySize != 0 && k.length != fixedKeySize) {
          throw new InvalidKeyException("Unsupported key size: " + k.length + " bytes");
        }
        core = blockCore(new Aes(), k, params);
        return;
      case "DES":
        if (k.length != 8) throw new InvalidKeyException("Wrong key size: " + k.length + " bytes");
        core = blockCore(new Des(false), k, params);
        return;
      case "DESEDE":
        if (k.length != 16 && k.length != 24) throw new InvalidKeyException("Unsupported key size: " + k.length + " bytes");
        core = blockCore(new Des(true), k, params);
        return;
      case "RC2": {
        if (k.length < 1 || k.length > 128) throw new InvalidKeyException("Unsupported key size: " + k.length + " bytes");
        int bits = 0;
        if (params instanceof a2w.jdk.crypto.spec.RC2ParameterSpec) {
          a2w.jdk.crypto.spec.RC2ParameterSpec r = (a2w.jdk.crypto.spec.RC2ParameterSpec) params;
          bits = r.getEffectiveKeyBits();
          params = r.getIV() == null ? null : new IvParameterSpec(r.getIV());
        }
        core = blockCore(new a2w.crypto.Rc2(bits), k, params);
        return;
      }
      case "ARC4":
        if (k.length < 5 || k.length > 256) throw new InvalidKeyException("Unsupported key size: " + k.length + " bytes");
        if (params != null) throw new InvalidAlgorithmParameterException("ARC4 does not use parameters");
        core = new Arc4(k);
        return;
      case "CHACHA20": {
        if (k.length != 32) throw new InvalidKeyException("Unsupported key size: " + k.length + " bytes");
        byte[] nonce;
        int counter = 0;
        if (params instanceof ChaCha20ParameterSpec) {
          nonce = ((ChaCha20ParameterSpec) params).getNonce();
          counter = ((ChaCha20ParameterSpec) params).getCounter();
        } else if (params instanceof IvParameterSpec) {
          nonce = ((IvParameterSpec) params).getIV();
        } else if (params == null) {
          if (!encrypt) throw new InvalidAlgorithmParameterException("IV must be specified when decrypting");
          nonce = new byte[12];
          this.random.nextBytes(nonce);
        } else {
          throw new InvalidAlgorithmParameterException("Unsupported parameters: " + params.getClass().getName());
        }
        if (nonce.length != 12) throw new InvalidAlgorithmParameterException("IV must be 12 bytes long");
        core = new ChaCha(k, nonce, counter, mode.equals("POLY1305"), encrypt);
        return;
      }
      default:
        throw new InvalidKeyException("Unsupported algorithm " + alg);
    }
  }

  private CipherCore blockCore(BlockCipher c, byte[] k, AlgorithmParameterSpec params) throws InvalidAlgorithmParameterException {
    int bs = c.blockSize();
    if (mode.equals("GCM")) {
      byte[] iv;
      int tagBits = 128;
      if (params instanceof GCMParameterSpec) {
        iv = ((GCMParameterSpec) params).getIV();
        tagBits = ((GCMParameterSpec) params).getTLen();
      } else if (params instanceof IvParameterSpec) {
        iv = ((IvParameterSpec) params).getIV();
      } else if (params == null) {
        if (!encrypt) throw new InvalidAlgorithmParameterException("IV must be specified in GCM mode");
        iv = new byte[12];
        random.nextBytes(iv);
      } else {
        throw new InvalidAlgorithmParameterException("Unsupported parameter: " + params.getClass().getName());
      }
      if (tagBits < 96 || tagBits > 128 || tagBits % 8 != 0) {
        throw new InvalidAlgorithmParameterException("Tag length must be one of 128, 120, 112, 104, 96 bits: " + tagBits);
      }
      if (iv.length == 0) throw new InvalidAlgorithmParameterException("IV must not be empty");
      c.init(true, k);
      return new Gcm(c, encrypt, iv, tagBits / 8);
    }
    int m;
    switch (mode) {
      case "ECB": m = BlockMode.ECB; break;
      case "CBC": m = BlockMode.CBC; break;
      case "CTR": m = BlockMode.CTR; break;
      case "CFB": m = BlockMode.CFB; break;
      case "CFB8": m = BlockMode.CFB8; break;
      case "OFB": m = BlockMode.OFB; break;
      default: throw new InvalidAlgorithmParameterException("Unsupported mode " + mode);
    }
    byte[] iv = null;
    if (m != BlockMode.ECB) {
      if (params instanceof IvParameterSpec) {
        iv = ((IvParameterSpec) params).getIV();
      } else if (params == null) {
        if (!encrypt) throw new InvalidAlgorithmParameterException("IV must be specified in " + mode + " mode");
        iv = new byte[bs];
        random.nextBytes(iv);
      } else {
        throw new InvalidAlgorithmParameterException("Unsupported parameter: " + params.getClass().getName());
      }
      if (iv.length != bs) throw new InvalidAlgorithmParameterException("expected IV length of " + bs + " but was " + iv.length);
    } else if (params != null && !(params instanceof IvParameterSpec)) {
      throw new InvalidAlgorithmParameterException("Unsupported parameter: " + params.getClass().getName());
    }
    c.init(!BlockMode.needsDecryptingCipher(m, encrypt), k);
    int pad = padding.equals("NOPADDING") ? BlockMode.NO_PADDING : padding.equals("ISO10126PADDING") ? BlockMode.ISO10126 : BlockMode.PKCS5;
    return new BlockMode(c, m, pad, encrypt, iv);
  }

  private void check() { if (core == null) throw new IllegalStateException("Cipher not initialized"); }

  @Override protected byte[] engineUpdate(byte[] input, int off, int len) {
    check();
    return core.update(input, off, len);
  }

  @Override protected int engineUpdate(byte[] input, int off, int len, byte[] output, int outOff) throws ShortBufferException {
    check();
    int need = core.outputSize(len, false);
    if (output.length - outOff < need) throw new ShortBufferException("output buffer too small during update: " + (output.length - outOff) + " < " + need);
    byte[] r = core.update(input, off, len);
    System.arraycopy(r, 0, output, outOff, r.length);
    return r.length;
  }

  @Override protected byte[] engineDoFinal(byte[] input, int off, int len) throws IllegalBlockSizeException, BadPaddingException {
    check();
    return core.doFinal(input == null ? new byte[0] : input, input == null ? 0 : off, input == null ? 0 : len);
  }

  @Override protected int engineDoFinal(byte[] input, int off, int len, byte[] output, int outOff)
      throws ShortBufferException, IllegalBlockSizeException, BadPaddingException {
    check();
    int need = core.outputSize(input == null ? 0 : len, true);
    if (output.length - outOff < need) throw new ShortBufferException("output buffer too small during doFinal: " + (output.length - outOff) + " < " + need);
    byte[] r = engineDoFinal(input, off, len);
    System.arraycopy(r, 0, output, outOff, r.length);
    return r.length;
  }

  @Override protected void engineUpdateAAD(byte[] src, int offset, int len) {
    check();
    if (!(core instanceof Gcm) && !(core instanceof ChaCha && mode.equals("POLY1305"))) {
      throw new IllegalStateException("AAD only supported for AEAD ciphers (GCM and ChaCha20-Poly1305)");
    }
    core.updateAAD(src, offset, len);
  }

  @Override protected byte[] engineWrap(Key k) throws IllegalBlockSizeException, InvalidKeyException {
    byte[] e = k.getEncoded();
    if (e == null) throw new InvalidKeyException("Cannot wrap key, null encoded form");
    try {
      return engineDoFinal(e, 0, e.length);
    } catch (BadPaddingException x) {
      throw new IllegalBlockSizeException("Cannot wrap key: " + x.getMessage());
    }
  }

  @Override protected Key engineUnwrap(byte[] wrapped, String wrappedKeyAlgorithm, int wrappedKeyType) throws InvalidKeyException, NoSuchAlgorithmException {
    byte[] e;
    try {
      e = engineDoFinal(wrapped, 0, wrapped.length);
    } catch (IllegalBlockSizeException | BadPaddingException x) {
      throw new InvalidKeyException("Unable to unwrap key: " + x.getMessage());
    }
    try {
      switch (wrappedKeyType) {
        case Cipher.SECRET_KEY: return new SecretKeySpec(e, wrappedKeyAlgorithm);
        case Cipher.PUBLIC_KEY: return a2w.jdk.security.KeyFactory.getInstance(wrappedKeyAlgorithm).generatePublic(new X509EncodedKeySpec(e));
        case Cipher.PRIVATE_KEY: return a2w.jdk.security.KeyFactory.getInstance(wrappedKeyAlgorithm).generatePrivate(new PKCS8EncodedKeySpec(e));
        default: throw new UnsupportedOperationException("wrappedKeyType == " + wrappedKeyType);
      }
    } catch (InvalidKeySpecException x) {
      throw new InvalidKeyException(x.getMessage());
    }
  }

  // ------------------------------------------------------------------ RSA and ARC4

  /** RSA with no padding, PKCS #1 v1.5 (type 2 with a public key, type 1 with a private one) or OAEP */
  static final class RsaCore implements CipherCore {
    private final Rsa.Key key;
    private final boolean priv, encrypt;
    private final String padding;
    private final SecureRandom random;
    private final ByteArrayOutputStream buf = new ByteArrayOutputStream();
    private String oaepDigest = "SHA-1", mgfDigest = "SHA-1";
    private byte[] label;

    RsaCore(Rsa.Key key, boolean priv, boolean encrypt, String padding, AlgorithmParameterSpec params, SecureRandom random)
        throws InvalidAlgorithmParameterException, InvalidKeyException {
      this.key = key; this.priv = priv; this.encrypt = encrypt; this.padding = padding; this.random = random;
      if (priv && key.d == null) throw new InvalidKeyException("Need RSA private key");
      if (!priv && key.e == null) throw new InvalidKeyException("Need RSA public key");
      if (padding.startsWith("OAEPWITH")) {
        String d = padding.substring(8, padding.length() - "ANDMGF1PADDING".length());
        oaepDigest = mgfDigest = d.startsWith("SHA") && !d.contains("-") ? "SHA-" + d.substring(3) : d;
      }
      if (params instanceof OAEPParameterSpec) {
        if (!padding.startsWith("OAEP")) throw new InvalidAlgorithmParameterException("OAEPParameterSpec needs OAEP padding");
        OAEPParameterSpec s = (OAEPParameterSpec) params;
        if (!s.getMGFAlgorithm().equalsIgnoreCase("MGF1")) throw new InvalidAlgorithmParameterException("Only MGF1 is supported");
        oaepDigest = s.getDigestAlgorithm();
        if (s.getMGFParameters() instanceof MGF1ParameterSpec) mgfDigest = ((MGF1ParameterSpec) s.getMGFParameters()).getDigestAlgorithm();
        if (s.getPSource() instanceof PSource.PSpecified) label = ((PSource.PSpecified) s.getPSource()).getValue();
      } else if (params != null) {
        throw new InvalidAlgorithmParameterException("Unknown param type: " + params.getClass().getName());
      }
    }

    OAEPParameterSpec oaepSpec() {
      return new OAEPParameterSpec(oaepDigest, "MGF1", new MGF1ParameterSpec(mgfDigest),
          label == null ? PSource.PSpecified.DEFAULT : new PSource.PSpecified(label));
    }

    public int blockSize() { return 0; }
    public int outputSize(int len, boolean fin) { return fin ? key.size() : 0; }
    public byte[] update(byte[] in, int off, int len) { buf.write(in, off, len); return new byte[0]; }

    public byte[] doFinal(byte[] in, int off, int len) throws IllegalBlockSizeException, BadPaddingException {
      buf.write(in, off, len);
      byte[] data = buf.toByteArray();
      buf.reset();
      int k = key.size();
      if (data.length > k) throw new IllegalBlockSizeException("input must be under " + (k + 1) + " bytes");
      if (encrypt) {
        byte[] em;
        try {
          if (padding.equals("NOPADDING")) {
            em = new byte[k];
            System.arraycopy(data, 0, em, k - data.length, data.length);
          } else if (padding.equals("PKCS1PADDING")) {
            em = Rsa.pad1(data, k, priv ? 1 : 2, random);
          } else {
            em = Rsa.oaepPad(data, k, oaepDigest, mgfDigest, label, random);
          }
        } catch (IllegalArgumentException e) {
          throw new IllegalBlockSizeException(e.getMessage());
        }
        BigInteger m = Rsa.os2ip(em);
        if (m.compareTo(key.n) >= 0) throw new BadPaddingException("Message is larger than modulus");
        return Rsa.i2osp(priv ? Rsa.privateOp(key, m) : Rsa.publicOp(key, m), k);
      }
      BigInteger c = Rsa.os2ip(data);
      if (c.compareTo(key.n) >= 0) throw new BadPaddingException("Message is larger than modulus");
      byte[] em = Rsa.i2osp(priv ? Rsa.privateOp(key, c) : Rsa.publicOp(key, c), k);
      if (padding.equals("NOPADDING")) return em;
      if (padding.equals("PKCS1PADDING")) return Rsa.unpad1(em, priv ? 2 : 1);
      return Rsa.oaepUnpad(em, oaepDigest, mgfDigest, label);
    }
  }

  /** ARC4 (RC4) */
  static final class Arc4 implements CipherCore {
    private final byte[] key;
    private final int[] s = new int[256];
    private int i, j;
    Arc4(byte[] key) { this.key = key.clone(); reset(); }
    private void reset() {
      for (int n = 0; n < 256; n++) s[n] = n;
      for (int n = 0, m = 0; n < 256; n++) {
        m = (m + s[n] + key[n % key.length]) & 0xff;
        int t = s[n]; s[n] = s[m]; s[m] = t;
      }
      i = j = 0;
    }
    public int blockSize() { return 0; }
    public int outputSize(int len, boolean fin) { return len; }
    public byte[] update(byte[] in, int off, int len) {
      byte[] out = new byte[len];
      for (int n = 0; n < len; n++) {
        i = (i + 1) & 0xff;
        j = (j + s[i]) & 0xff;
        int t = s[i]; s[i] = s[j]; s[j] = t;
        out[n] = (byte) (in[off + n] ^ s[(s[i] + s[j]) & 0xff]);
      }
      return out;
    }
    public byte[] doFinal(byte[] in, int off, int len) {
      byte[] r = update(in, off, len);
      reset();
      return r;
    }
  }
}
