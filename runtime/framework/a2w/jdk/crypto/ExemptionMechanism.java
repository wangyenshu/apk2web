package a2w.jdk.crypto;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.Key;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import a2w.jdk.security.AlgorithmParameters;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Provider;

/** javax.crypto.ExemptionMechanism: the engine (Android's providers offer no mechanisms; an app's own provider may). */
public class ExemptionMechanism {
  private final Provider provider;
  private final ExemptionMechanismSpi spi;
  private final String mechanism;
  private boolean initialized, done;
  private Key keyStored;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ExemptionMechanism(a2w.Hidden hidden) { this(null, null, null); }
  protected ExemptionMechanism(ExemptionMechanismSpi exmechSpi, Provider provider, String mechanism) {
    this.spi = exmechSpi;
    this.provider = provider;
    this.mechanism = mechanism;
  }

  private static ExemptionMechanism of(a2w.crypto.jca.Providers.Found f, String algorithm) throws NoSuchAlgorithmException {
    if (!(f.spi instanceof ExemptionMechanismSpi)) throw new NoSuchAlgorithmException(algorithm + " ExemptionMechanism not available");
    return new ExemptionMechanism((ExemptionMechanismSpi) f.spi, f.provider, algorithm);
  }
  public static final ExemptionMechanism getInstance(String algorithm) throws NoSuchAlgorithmException {
    return of(a2w.crypto.jca.Providers.find("ExemptionMechanism", algorithm), algorithm);
  }
  public static final ExemptionMechanism getInstance(String algorithm, String provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    return of(a2w.crypto.jca.Providers.find("ExemptionMechanism", algorithm, provider), algorithm);
  }
  public static final ExemptionMechanism getInstance(String algorithm, Provider provider) throws NoSuchAlgorithmException {
    return of(a2w.crypto.jca.Providers.find("ExemptionMechanism", algorithm, provider), algorithm);
  }

  public final String getName() { return mechanism; }
  public final Provider getProvider() { return provider; }

  public final boolean isCryptoAllowed(Key key) throws ExemptionMechanismException {
    return done && key != null && key.equals(keyStored);
  }

  public final int getOutputSize(int inputLen) throws IllegalStateException {
    if (!initialized) throw new IllegalStateException("ExemptionMechanism not initialized");
    if (inputLen < 0) throw new IllegalArgumentException("Input size must be equal to or greater than zero");
    return spi.engineGetOutputSize(inputLen);
  }

  public final void init(Key key) throws InvalidKeyException, ExemptionMechanismException {
    done = false;
    initialized = false;
    keyStored = key;
    spi.engineInit(key);
    initialized = true;
  }
  public final void init(Key key, AlgorithmParameterSpec params)
      throws InvalidKeyException, InvalidAlgorithmParameterException, ExemptionMechanismException {
    done = false;
    initialized = false;
    keyStored = key;
    spi.engineInit(key, params);
    initialized = true;
  }
  public final void init(Key key, AlgorithmParameters params)
      throws InvalidKeyException, InvalidAlgorithmParameterException, ExemptionMechanismException {
    done = false;
    initialized = false;
    keyStored = key;
    spi.engineInit(key, params);
    initialized = true;
  }

  public final byte[] genExemptionBlob() throws IllegalStateException, ExemptionMechanismException {
    if (!initialized) throw new IllegalStateException("ExemptionMechanism not initialized");
    byte[] blob = spi.engineGenExemptionBlob();
    done = true;
    return blob;
  }
  public final int genExemptionBlob(byte[] output) throws IllegalStateException, ShortBufferException, ExemptionMechanismException {
    return genExemptionBlob(output, 0);
  }
  public final int genExemptionBlob(byte[] output, int outputOffset) throws IllegalStateException, ShortBufferException, ExemptionMechanismException {
    if (!initialized) throw new IllegalStateException("ExemptionMechanism not initialized");
    int n = spi.engineGenExemptionBlob(output, outputOffset);
    done = true;
    return n;
  }
}
