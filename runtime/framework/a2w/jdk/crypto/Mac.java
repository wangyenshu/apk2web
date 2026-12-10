package a2w.jdk.crypto;

import a2w.crypto.jca.Providers;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.Key;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Provider;
import java.nio.ByteBuffer;

/** javax.crypto.Mac over a MacSpi */
public class Mac implements Cloneable {
  private MacSpi spi;
  private Provider provider;
  private boolean delayed;
  private final String algorithm;
  private boolean initialized;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Mac(a2w.Hidden hidden) { this(null, null, null); }
  protected Mac(MacSpi macSpi, Provider provider, String algorithm) { spi = macSpi; this.provider = provider; this.algorithm = algorithm; }

  public static final Mac getInstance(String algorithm) throws NoSuchAlgorithmException {
    Providers.Found f = Providers.find("Mac", algorithm);
    Mac m = new Mac((MacSpi) f.spi, f.provider, algorithm);
    m.delayed = true;
    return m;
  }
  public static final Mac getInstance(String algorithm, String provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    Providers.Found f = Providers.find("Mac", algorithm, provider);
    return new Mac((MacSpi) f.spi, f.provider, algorithm);
  }
  public static final Mac getInstance(String algorithm, Provider provider) throws NoSuchAlgorithmException {
    Providers.Found f = Providers.find("Mac", algorithm, provider);
    return new Mac((MacSpi) f.spi, f.provider, algorithm);
  }

  public final String getAlgorithm() { return algorithm; }
  /**
   * delayed provider selection, as Android's Mac makes at every init when no provider was named: the first provider
   * whose implementation supports the key (an Android Keystore key goes to AndroidKeyStoreBCWorkaround)
   */
  private void select(Key key) throws InvalidKeyException {
    for (Provider p : a2w.jdk.security.Security.getProviders()) {
      Provider.Service svc = p.getService("Mac", algorithm);
      if (svc == null || !svc.supportsParameter(key)) continue;
      if (p == provider) return;
      try {
        spi = (MacSpi) svc.newInstance(null);
        provider = p;
        return;
      } catch (NoSuchAlgorithmException | ClassCastException e) {
        // the next provider
      }
    }
    throw new InvalidKeyException("No provider supports the provided key");
  }

  public final Provider getProvider() { return provider; }
  /** @hide */
  public MacSpi getCurrentSpi() { return delayed && !initialized ? null : spi; }   // (no provider chosen before init)
  public final int getMacLength() { return spi.engineGetMacLength(); }

  public final void init(Key key) throws InvalidKeyException {
    try { init(key, null); } catch (InvalidAlgorithmParameterException e) { throw new InvalidKeyException("No parameters: " + e.getMessage()); }
  }
  public final void init(Key key, AlgorithmParameterSpec params) throws InvalidKeyException, InvalidAlgorithmParameterException {
    if (key == null) throw new InvalidKeyException("key == null");
    if (delayed) select(key);
    spi.engineInit(key, params);
    initialized = true;
  }
  private void check() { if (!initialized) throw new IllegalStateException("MAC not initialized"); }

  public final void update(byte input) throws IllegalStateException { check(); spi.engineUpdate(input); }
  public final void update(byte[] input) throws IllegalStateException { check(); if (input != null) spi.engineUpdate(input, 0, input.length); }
  public final void update(byte[] input, int offset, int len) throws IllegalStateException {
    check();
    if (input != null) {
      if (offset < 0 || len < 0 || offset > input.length - len) throw new IllegalArgumentException("Bad arguments");
      spi.engineUpdate(input, offset, len);
    }
  }
  public final void update(ByteBuffer input) {
    check();
    if (input == null) throw new IllegalArgumentException("Buffer must not be null");
    spi.engineUpdate(input);
  }
  public final byte[] doFinal() throws IllegalStateException { check(); byte[] r = spi.engineDoFinal(); spi.engineReset(); return r; }
  public final void doFinal(byte[] output, int outOffset) throws ShortBufferException, IllegalStateException {
    check();
    int len = getMacLength();
    if (output == null || output.length - outOffset < len) throw new ShortBufferException("Cannot store MAC in output buffer");
    byte[] mac = doFinal();
    System.arraycopy(mac, 0, output, outOffset, mac.length);
  }
  public final byte[] doFinal(byte[] input) throws IllegalStateException { check(); update(input); return doFinal(); }
  public final void reset() { spi.engineReset(); }
  public final Object clone() throws CloneNotSupportedException {
    Mac m = (Mac) super.clone();
    m.spi = (MacSpi) spi.clone();
    return m;
  }
}
