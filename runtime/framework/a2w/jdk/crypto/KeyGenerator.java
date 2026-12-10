package a2w.jdk.crypto;

import a2w.crypto.jca.Providers;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Provider;
import java.security.SecureRandom;

/** javax.crypto.KeyGenerator over a KeyGeneratorSpi */
public class KeyGenerator {
  private final KeyGeneratorSpi spi;
  private final Provider provider;
  private final String algorithm;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public KeyGenerator(a2w.Hidden hidden) { this(null, null, null); }
  protected KeyGenerator(KeyGeneratorSpi keyGenSpi, Provider provider, String algorithm) { spi = keyGenSpi; this.provider = provider; this.algorithm = algorithm; }

  public static final KeyGenerator getInstance(String algorithm) throws NoSuchAlgorithmException {
    Providers.Found f = Providers.find("KeyGenerator", algorithm);
    return new KeyGenerator((KeyGeneratorSpi) f.spi, f.provider, algorithm);
  }
  public static final KeyGenerator getInstance(String algorithm, String provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    Providers.Found f = Providers.find("KeyGenerator", algorithm, provider);
    return new KeyGenerator((KeyGeneratorSpi) f.spi, f.provider, algorithm);
  }
  public static final KeyGenerator getInstance(String algorithm, Provider provider) throws NoSuchAlgorithmException {
    Providers.Found f = Providers.find("KeyGenerator", algorithm, provider);
    return new KeyGenerator((KeyGeneratorSpi) f.spi, f.provider, algorithm);
  }
  public final String getAlgorithm() { return algorithm; }
  public final Provider getProvider() { return provider; }
  public final void init(SecureRandom random) { spi.engineInit(random); }
  public final void init(AlgorithmParameterSpec params) throws InvalidAlgorithmParameterException { spi.engineInit(params, new SecureRandom()); }
  public final void init(AlgorithmParameterSpec params, SecureRandom random) throws InvalidAlgorithmParameterException { spi.engineInit(params, random); }
  public final void init(int keysize) { spi.engineInit(keysize, new SecureRandom()); }
  public final void init(int keysize, SecureRandom random) { spi.engineInit(keysize, random); }
  public final SecretKey generateKey() { return spi.engineGenerateKey(); }
}
