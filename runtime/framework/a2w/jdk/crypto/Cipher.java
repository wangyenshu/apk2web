package a2w.jdk.crypto;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.Key;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import a2w.jdk.security.AlgorithmParameters;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Provider;
import a2w.jdk.security.Security;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.security.SecureRandom;

/**
 * javax.crypto.Cipher over a CipherSpi: a transformation ("algorithm/mode/padding") is looked up in the providers as
 * Android's Cipher does (the whole transformation, then algorithm/mode, algorithm//padding and the algorithm, setting
 * the rest on the implementation).
 */
public class Cipher {
  public static final int ENCRYPT_MODE = 1, DECRYPT_MODE = 2, WRAP_MODE = 3, UNWRAP_MODE = 4;
  public static final int PUBLIC_KEY = 1, PRIVATE_KEY = 2, SECRET_KEY = 3;
  private CipherSpi spi;
  private Provider provider;
  private final String transformation;
  private int opmode;
  /** made without naming a provider: init may move to another provider whose implementation takes the key */
  private boolean delayed;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Cipher(a2w.Hidden hidden) { this(null, null, null); }

  protected Cipher(CipherSpi cipherSpi, Provider provider, String transformation) {
    this.spi = cipherSpi;
    this.provider = provider;
    this.transformation = transformation;
  }

  private static String[] tokenize(String transformation) throws NoSuchAlgorithmException {
    if (transformation == null || transformation.isEmpty()) throw new NoSuchAlgorithmException("No transformation given");
    String[] r = new String[3];
    int count = 0;
    int start = 0;
    for (int i = 0; i <= transformation.length(); i++) {
      if (i == transformation.length() || transformation.charAt(i) == '/') {
        if (count == 3) throw new NoSuchAlgorithmException("Invalid transformation format:" + transformation);
        String p = transformation.substring(start, i).trim();
        r[count++] = p.isEmpty() ? null : p;
        start = i + 1;
      }
    }
    if (r[0] == null) throw new NoSuchAlgorithmException("Invalid transformation format:" + transformation);
    if (count == 2) throw new NoSuchAlgorithmException("Invalid transformation format:" + transformation);
    return r;
  }

  public static final Cipher getInstance(String transformation) throws NoSuchAlgorithmException, NoSuchPaddingException {
    String[] t = tokenize(transformation);
    for (Provider p : Security.getProviders()) {
      Cipher c = tryProvider(p, t, transformation);
      if (c != null) {
        c.delayed = true;
        return c;
      }
    }
    throw new NoSuchAlgorithmException("Cannot find any provider supporting " + transformation);
  }

  public static final Cipher getInstance(String transformation, String provider)
      throws NoSuchAlgorithmException, NoSuchProviderException, NoSuchPaddingException {
    if (provider == null || provider.isEmpty()) throw new IllegalArgumentException("Missing provider");
    Provider p = Security.getProvider(provider);
    if (p == null) throw new NoSuchProviderException("Provider not available: " + provider);
    return getInstance(transformation, p);
  }

  public static final Cipher getInstance(String transformation, Provider provider) throws NoSuchAlgorithmException, NoSuchPaddingException {
    if (provider == null) throw new IllegalArgumentException("Missing provider");
    String[] t = tokenize(transformation);
    a2w.crypto.jca.Providers.checkBouncyCastleDeprecation(provider, "Cipher", t[0]);
    Cipher c = tryProvider(provider, t, transformation);
    if (c == null) throw new NoSuchAlgorithmException("Provider " + provider.getName() + " does not provide " + transformation);
    return c;
  }

  private static Cipher tryProvider(Provider p, String[] t, String transformation) { return tryProvider(p, t, transformation, null); }
  /** the provider's implementation of the transformation, if it supports the key (when one is given) */
  private static Cipher tryProvider(Provider p, String[] t, String transformation, Key key) {
    String alg = t[0], mode = t[1], pad = t[2];
    String[][] tries = {
        {mode != null && pad != null ? alg + "/" + mode + "/" + pad : null, null, null},
        {mode != null ? alg + "/" + mode : null, null, pad},
        {pad != null ? alg + "//" + pad : null, mode, null},
        {alg, mode, pad}};
    for (String[] tr : tries) {
      if (tr[0] == null) continue;
      Provider.Service s = p.getService("Cipher", tr[0]);
      if (s == null) continue;
      if (key != null && !s.supportsParameter(key)) continue;
      try {
        Object o = s.newInstance(null);
        if (!(o instanceof CipherSpi)) continue;
        CipherSpi spi = (CipherSpi) o;
        if (tr[1] != null) spi.engineSetMode(tr[1]);
        if (tr[2] != null) spi.engineSetPadding(tr[2]);
        return new Cipher(spi, p, transformation);
      } catch (NoSuchAlgorithmException | NoSuchPaddingException | RuntimeException e) {
        // the next form, or the next provider
      }
    }
    return null;
  }

  public final Provider getProvider() { return provider; }

  private interface SpiInit { void init(CipherSpi spi) throws InvalidKeyException, InvalidAlgorithmParameterException; }

  /**
   * initializes the implementation. Made without naming a provider, the Cipher is moved, as Android's is at every
   * init, to the first provider whose implementation supports the key (its SupportedKeyClasses and SupportedKeyFormats)
   * and takes it: an Android Keystore key, say, goes to AndroidKeyStoreBCWorkaround
   */
  private void choose(Key key, SpiInit init) throws InvalidKeyException, InvalidAlgorithmParameterException {
    if (!delayed) {
      init.init(spi);
      return;
    }
    String[] t;
    try {
      t = tokenize(transformation);
    } catch (NoSuchAlgorithmException e) {
      throw new InvalidKeyException(e.getMessage());
    }
    Exception cause = null;
    for (Provider p : Security.getProviders()) {
      Cipher c = tryProvider(p, t, transformation, key);
      if (c == null) continue;
      CipherSpi s = p == provider ? spi : c.spi;
      try {
        init.init(s);
      } catch (InvalidKeyException | InvalidAlgorithmParameterException | RuntimeException e) {
        if (cause == null) cause = e;
        continue;
      }
      spi = s;
      provider = p;
      return;
    }
    if (cause instanceof InvalidKeyException) throw (InvalidKeyException) cause;
    if (cause instanceof InvalidAlgorithmParameterException) throw (InvalidAlgorithmParameterException) cause;
    if (cause instanceof RuntimeException) throw (RuntimeException) cause;
    throw new InvalidKeyException("No provider offers " + Arrays.toString(t) + " for " + (key == null ? null : key.getAlgorithm())
        + " key of class " + (key == null ? null : key.getClass().getName()) + " and export format " + (key == null ? null : key.getFormat()));
  }

  public final String getAlgorithm() { return transformation; }
  /** @hide */
  public CipherSpi getCurrentSpi() { return delayed && opmode == 0 ? null : spi; }   // (no provider chosen before init)
  public final int getBlockSize() { return spi.engineGetBlockSize(); }

  public final int getOutputSize(int inputLen) {
    checkInit();
    if (inputLen < 0) throw new IllegalArgumentException("Input size must be equal to or greater than zero");
    return spi.engineGetOutputSize(inputLen);
  }

  public final byte[] getIV() { return spi.engineGetIV(); }
  public final AlgorithmParameters getParameters() { return spi.engineGetParameters(); }
  public final ExemptionMechanism getExemptionMechanism() { return null; }

  private static void checkOpmode(int opmode) {
    if (opmode < ENCRYPT_MODE || opmode > UNWRAP_MODE) throw new a2w.jdk.security.InvalidParameterException("Invalid mode: " + opmode);
  }
  private void checkInit() { if (opmode == 0 && !(this instanceof NullCipher)) throw new IllegalStateException("Cipher not initialized"); }
  private void checkCipher() {
    if (this instanceof NullCipher) return;
    checkInit();
    if (opmode != ENCRYPT_MODE && opmode != DECRYPT_MODE) throw new IllegalStateException("Cipher not initialized for encryption/decryption");
  }

  public final void init(int opmode, Key key) throws InvalidKeyException { init(opmode, key, new SecureRandom()); }
  public final void init(int opmode, Key key, SecureRandom random) throws InvalidKeyException {
    checkOpmode(opmode);
    try {
      choose(key, s -> s.engineInit(opmode, key, random));
    } catch (InvalidAlgorithmParameterException e) {
      throw new InvalidKeyException(e.getMessage(), e);
    }
    this.opmode = opmode;
  }
  public final void init(int opmode, Key key, AlgorithmParameterSpec params) throws InvalidKeyException, InvalidAlgorithmParameterException {
    init(opmode, key, params, new SecureRandom());
  }
  public final void init(int opmode, Key key, AlgorithmParameterSpec params, SecureRandom random)
      throws InvalidKeyException, InvalidAlgorithmParameterException {
    checkOpmode(opmode);
    choose(key, s -> s.engineInit(opmode, key, params, random));
    this.opmode = opmode;
  }
  public final void init(int opmode, Key key, AlgorithmParameters params) throws InvalidKeyException, InvalidAlgorithmParameterException {
    init(opmode, key, params, new SecureRandom());
  }
  public final void init(int opmode, Key key, AlgorithmParameters params, SecureRandom random)
      throws InvalidKeyException, InvalidAlgorithmParameterException {
    checkOpmode(opmode);
    choose(key, sp -> sp.engineInit(opmode, key, params, random));
    this.opmode = opmode;
  }
  public final void init(int opmode, a2w.jdk.security.cert.Certificate certificate) throws InvalidKeyException {
    init(opmode, certificate, new SecureRandom());
  }
  public final void init(int opmode, a2w.jdk.security.cert.Certificate certificate, SecureRandom random) throws InvalidKeyException {
    checkOpmode(opmode);
    if (certificate == null) throw new NullPointerException("certificate == null");
    if (certificate instanceof a2w.jdk.security.cert.X509Certificate) {
      boolean[] usage = ((a2w.jdk.security.cert.X509Certificate) certificate).getKeyUsage();
      // keyEncipherment (2) for wrapping, dataEncipherment (3) for encryption
      if (usage != null && (opmode == ENCRYPT_MODE && usage.length > 3 && !usage[3] || opmode == WRAP_MODE && usage.length > 2 && !usage[2])) {
        throw new InvalidKeyException("The public key in the certificate cannot be used for " + (opmode == ENCRYPT_MODE ? "ENCRYPT_MODE" : "WRAP_MODE"));
      }
    }
    init(opmode, certificate.getPublicKey(), random);
  }

  public final byte[] update(byte[] input) {
    checkCipher();
    if (input == null) throw new IllegalArgumentException("Null input buffer");
    if (input.length == 0) return null;
    return spi.engineUpdate(input, 0, input.length);
  }
  public final byte[] update(byte[] input, int inputOffset, int inputLen) {
    checkCipher();
    checkInput(input, inputOffset, inputLen);
    if (inputLen == 0) return null;
    return spi.engineUpdate(input, inputOffset, inputLen);
  }
  public final int update(byte[] input, int inputOffset, int inputLen, byte[] output) throws ShortBufferException {
    return update(input, inputOffset, inputLen, output, 0);
  }
  public final int update(byte[] input, int inputOffset, int inputLen, byte[] output, int outputOffset) throws ShortBufferException {
    checkCipher();
    checkInput(input, inputOffset, inputLen);
    if (output == null || outputOffset < 0) throw new IllegalArgumentException("Bad arguments");
    if (inputLen == 0) return 0;
    return spi.engineUpdate(input, inputOffset, inputLen, output, outputOffset);
  }
  public final int update(ByteBuffer input, ByteBuffer output) throws ShortBufferException {
    checkCipher();
    if (input == null || output == null) throw new IllegalArgumentException("Buffers must not be null");
    if (input == output) throw new IllegalArgumentException("Input and output buffers must not be the same object, consider using buffer.duplicate()");
    if (output.isReadOnly()) throw new java.nio.ReadOnlyBufferException();
    return spi.engineUpdate(input, output);
  }

  public final void updateAAD(byte[] src) { updateAAD(src, 0, src == null ? 0 : src.length); }
  public final void updateAAD(byte[] src, int offset, int len) {
    checkInit();
    checkInput(src, offset, len);
    if (len == 0) return;
    spi.engineUpdateAAD(src, offset, len);
  }
  public final void updateAAD(ByteBuffer src) {
    checkInit();
    if (src == null) throw new IllegalArgumentException("src ByteBuffer is null");
    if (src.remaining() == 0) return;
    spi.engineUpdateAAD(src);
  }

  public final byte[] doFinal() throws IllegalBlockSizeException, BadPaddingException {
    checkCipher();
    return spi.engineDoFinal(null, 0, 0);
  }
  public final int doFinal(byte[] output, int outputOffset) throws IllegalBlockSizeException, ShortBufferException, BadPaddingException {
    checkCipher();
    if (output == null || outputOffset < 0) throw new IllegalArgumentException("Bad arguments");
    return spi.engineDoFinal(null, 0, 0, output, outputOffset);
  }
  public final byte[] doFinal(byte[] input) throws IllegalBlockSizeException, BadPaddingException {
    checkCipher();
    if (input == null) throw new IllegalArgumentException("Null input buffer");
    return spi.engineDoFinal(input, 0, input.length);
  }
  public final byte[] doFinal(byte[] input, int inputOffset, int inputLen) throws IllegalBlockSizeException, BadPaddingException {
    checkCipher();
    checkInput(input, inputOffset, inputLen);
    return spi.engineDoFinal(input, inputOffset, inputLen);
  }
  public final int doFinal(byte[] input, int inputOffset, int inputLen, byte[] output)
      throws ShortBufferException, IllegalBlockSizeException, BadPaddingException {
    return doFinal(input, inputOffset, inputLen, output, 0);
  }
  public final int doFinal(byte[] input, int inputOffset, int inputLen, byte[] output, int outputOffset)
      throws ShortBufferException, IllegalBlockSizeException, BadPaddingException {
    checkCipher();
    checkInput(input, inputOffset, inputLen);
    if (output == null || outputOffset < 0) throw new IllegalArgumentException("Bad arguments");
    return spi.engineDoFinal(input, inputOffset, inputLen, output, outputOffset);
  }
  public final int doFinal(ByteBuffer input, ByteBuffer output) throws ShortBufferException, IllegalBlockSizeException, BadPaddingException {
    checkCipher();
    if (input == null || output == null) throw new IllegalArgumentException("Buffers must not be null");
    if (input == output) throw new IllegalArgumentException("Input and output buffers must not be the same object, consider using buffer.duplicate()");
    if (output.isReadOnly()) throw new java.nio.ReadOnlyBufferException();
    return spi.engineDoFinal(input, output);
  }

  public final byte[] wrap(Key key) throws IllegalBlockSizeException, InvalidKeyException {
    checkInit();
    if (opmode != WRAP_MODE) throw new IllegalStateException("Cipher not initialized for wrapping keys");
    return spi.engineWrap(key);
  }
  public final Key unwrap(byte[] wrappedKey, String wrappedKeyAlgorithm, int wrappedKeyType) throws InvalidKeyException, NoSuchAlgorithmException {
    checkInit();
    if (opmode != UNWRAP_MODE) throw new IllegalStateException("Cipher not initialized for unwrapping keys");
    if (wrappedKeyType != SECRET_KEY && wrappedKeyType != PRIVATE_KEY && wrappedKeyType != PUBLIC_KEY) {
      throw new a2w.jdk.security.InvalidParameterException("Invalid key type");
    }
    return spi.engineUnwrap(wrappedKey, wrappedKeyAlgorithm, wrappedKeyType);
  }

  private static void checkInput(byte[] input, int off, int len) {
    if (input == null || off < 0 || len < 0 || len > input.length - off) throw new IllegalArgumentException("Bad arguments");
  }

  public static final int getMaxAllowedKeyLength(String transformation) throws NoSuchAlgorithmException {
    if (transformation == null) throw new NullPointerException("transformation == null");
    tokenize(transformation);
    return Integer.MAX_VALUE;
  }

  public static final AlgorithmParameterSpec getMaxAllowedParameterSpec(String transformation) throws NoSuchAlgorithmException {
    if (transformation == null) throw new NullPointerException("transformation == null");
    tokenize(transformation);
    return null;
  }

  public String toString() {
    String mode = opmode == ENCRYPT_MODE ? "encryption" : opmode == DECRYPT_MODE ? "decryption" : opmode == WRAP_MODE ? "key wrapping"
        : opmode == UNWRAP_MODE ? "key unwrapping" : "not initialized";
    return "Cipher." + transformation + ", mode: " + mode + ", algorithm from: " + (provider == null ? "(no provider)" : provider.getName());
  }
}
