package a2w.jdk.crypto;

import a2w.crypto.jca.Providers;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.Key;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Provider;
import java.security.SecureRandom;

/** javax.crypto.KeyAgreement over a KeyAgreementSpi */
public class KeyAgreement {
  private KeyAgreementSpi spi;
  private Provider provider;
  private boolean delayed;
  private final String algorithm;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public KeyAgreement(a2w.Hidden hidden) { this(null, null, null); }
  protected KeyAgreement(KeyAgreementSpi keyAgreeSpi, Provider provider, String algorithm) { spi = keyAgreeSpi; this.provider = provider; this.algorithm = algorithm; }

  public static final KeyAgreement getInstance(String algorithm) throws NoSuchAlgorithmException {
    Providers.Found f = Providers.find("KeyAgreement", algorithm);
    KeyAgreement k = new KeyAgreement((KeyAgreementSpi) f.spi, f.provider, algorithm);
    k.delayed = true;
    return k;
  }
  public static final KeyAgreement getInstance(String algorithm, String provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    Providers.Found f = Providers.find("KeyAgreement", algorithm, provider);
    return new KeyAgreement((KeyAgreementSpi) f.spi, f.provider, algorithm);
  }
  public static final KeyAgreement getInstance(String algorithm, Provider provider) throws NoSuchAlgorithmException {
    Providers.Found f = Providers.find("KeyAgreement", algorithm, provider);
    return new KeyAgreement((KeyAgreementSpi) f.spi, f.provider, algorithm);
  }
  public final String getAlgorithm() { return algorithm; }
  public final Provider getProvider() { return provider; }
  /** @hide (as Cipher.getCurrentSpi: the provider's object, once chosen) */
  public KeyAgreementSpi getCurrentSpi() { return spi; }
  public final void init(Key key) throws InvalidKeyException { init(key, new SecureRandom()); }
  public final void init(Key key, SecureRandom random) throws InvalidKeyException {
    try {
      choose(key, s -> s.engineInit(key, random));
    } catch (InvalidAlgorithmParameterException e) {
      throw new InvalidKeyException(e.getMessage(), e);
    }
  }
  public final void init(Key key, AlgorithmParameterSpec params) throws InvalidKeyException, InvalidAlgorithmParameterException {
    init(key, params, new SecureRandom());
  }
  public final void init(Key key, AlgorithmParameterSpec params, SecureRandom random) throws InvalidKeyException, InvalidAlgorithmParameterException {
    choose(key, s -> s.engineInit(key, params, random));
  }

  private interface SpiInit { void init(KeyAgreementSpi spi) throws InvalidKeyException, InvalidAlgorithmParameterException; }

  /**
   * delayed provider selection, as Android's KeyAgreement makes at every init when no provider was named: the first
   * provider whose implementation supports the key (an Android Keystore key goes to AndroidKeyStoreBCWorkaround)
   */
  private void choose(Key key, SpiInit init) throws InvalidKeyException, InvalidAlgorithmParameterException {
    if (delayed) select(key);
    init.init(spi);
  }
  private void select(Key key) throws InvalidKeyException {
    for (Provider p : a2w.jdk.security.Security.getProviders()) {
      Provider.Service svc = p.getService("KeyAgreement", algorithm);
      if (svc == null || !svc.supportsParameter(key)) continue;
      if (p == provider) return;
      try {
        spi = (KeyAgreementSpi) svc.newInstance(null);
        provider = p;
        return;
      } catch (NoSuchAlgorithmException | ClassCastException e) {
        // the next provider
      }
    }
    throw new InvalidKeyException("No provider supports the provided key");
  }

  public final Key doPhase(Key key, boolean lastPhase) throws InvalidKeyException, IllegalStateException { return spi.engineDoPhase(key, lastPhase); }
  public final byte[] generateSecret() throws IllegalStateException { return spi.engineGenerateSecret(); }
  public final int generateSecret(byte[] sharedSecret, int offset) throws IllegalStateException, ShortBufferException {
    return spi.engineGenerateSecret(sharedSecret, offset);
  }
  public final SecretKey generateSecret(String algorithm) throws IllegalStateException, NoSuchAlgorithmException, InvalidKeyException {
    return spi.engineGenerateSecret(algorithm);
  }
}
