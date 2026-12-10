package a2w.jdk.security;

import a2w.crypto.jca.Providers;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import java.security.SecureRandom;

/** java.security.KeyPairGenerator */
public abstract class KeyPairGenerator extends KeyPairGeneratorSpi {
  private final String algorithm;
  Provider provider;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public KeyPairGenerator(a2w.Hidden hidden) { this(""); }
  protected KeyPairGenerator(String algorithm) { this.algorithm = algorithm; }

  private static KeyPairGenerator of(Providers.Found f, String algorithm) {
    if (f.spi instanceof KeyPairGenerator) { KeyPairGenerator g = (KeyPairGenerator) f.spi; g.provider = f.provider; return g; }
    return new Delegate((KeyPairGeneratorSpi) f.spi, f.provider, algorithm);
  }
  public static KeyPairGenerator getInstance(String algorithm) throws NoSuchAlgorithmException { return of(Providers.find("KeyPairGenerator", algorithm), algorithm); }
  public static KeyPairGenerator getInstance(String algorithm, String provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    return of(Providers.find("KeyPairGenerator", algorithm, provider), algorithm);
  }
  public static KeyPairGenerator getInstance(String algorithm, Provider provider) throws NoSuchAlgorithmException {
    return of(Providers.find("KeyPairGenerator", algorithm, provider), algorithm);
  }
  public String getAlgorithm() { return algorithm; }
  public final Provider getProvider() { return provider; }
  public void initialize(int keysize) { initialize(keysize, new SecureRandom()); }
  public void initialize(int keysize, SecureRandom random) { }
  public void initialize(AlgorithmParameterSpec params) throws InvalidAlgorithmParameterException { initialize(params, new SecureRandom()); }
  public void initialize(AlgorithmParameterSpec params, SecureRandom random) throws InvalidAlgorithmParameterException { }
  public final KeyPair genKeyPair() { return generateKeyPair(); }
  public KeyPair generateKeyPair() { return null; }

  private static final class Delegate extends KeyPairGenerator {
    private final KeyPairGeneratorSpi spi;
    Delegate(KeyPairGeneratorSpi spi, Provider p, String algorithm) { super(algorithm); this.spi = spi; provider = p; }
    @Override public void initialize(int keysize, SecureRandom random) { spi.initialize(keysize, random); }
    @Override public void initialize(AlgorithmParameterSpec params, SecureRandom random) throws InvalidAlgorithmParameterException { spi.initialize(params, random); }
    @Override public KeyPair generateKeyPair() { return spi.generateKeyPair(); }
  }
}
