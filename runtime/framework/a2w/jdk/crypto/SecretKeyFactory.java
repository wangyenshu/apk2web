package a2w.jdk.crypto;

import a2w.crypto.jca.Providers;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.spec.InvalidKeySpecException;
import a2w.jdk.sec.spec.KeySpec;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Provider;

/** javax.crypto.SecretKeyFactory over a SecretKeyFactorySpi */
public class SecretKeyFactory {
  private final SecretKeyFactorySpi spi;
  private final Provider provider;
  private final String algorithm;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SecretKeyFactory(a2w.Hidden hidden) { this(null, null, null); }
  protected SecretKeyFactory(SecretKeyFactorySpi keyFacSpi, Provider provider, String algorithm) { spi = keyFacSpi; this.provider = provider; this.algorithm = algorithm; }

  public static final SecretKeyFactory getInstance(String algorithm) throws NoSuchAlgorithmException {
    Providers.Found f = Providers.find("SecretKeyFactory", algorithm);
    return new SecretKeyFactory((SecretKeyFactorySpi) f.spi, f.provider, algorithm);
  }
  public static final SecretKeyFactory getInstance(String algorithm, String provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    Providers.Found f = Providers.find("SecretKeyFactory", algorithm, provider);
    return new SecretKeyFactory((SecretKeyFactorySpi) f.spi, f.provider, algorithm);
  }
  public static final SecretKeyFactory getInstance(String algorithm, Provider provider) throws NoSuchAlgorithmException {
    Providers.Found f = Providers.find("SecretKeyFactory", algorithm, provider);
    return new SecretKeyFactory((SecretKeyFactorySpi) f.spi, f.provider, algorithm);
  }
  public final Provider getProvider() { return provider; }
  public final String getAlgorithm() { return algorithm; }
  public final SecretKey generateSecret(KeySpec keySpec) throws InvalidKeySpecException { return spi.engineGenerateSecret(keySpec); }
  @SuppressWarnings("rawtypes")
  public final KeySpec getKeySpec(SecretKey key, Class keySpec) throws InvalidKeySpecException { return spi.engineGetKeySpec(key, keySpec); }
  public final SecretKey translateKey(SecretKey key) throws InvalidKeyException { return spi.engineTranslateKey(key); }
}
