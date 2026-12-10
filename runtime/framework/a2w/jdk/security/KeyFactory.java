package a2w.jdk.security;

import a2w.crypto.jca.Providers;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.Key;
import a2w.jdk.sec.spec.InvalidKeySpecException;
import a2w.jdk.sec.spec.KeySpec;

/** java.security.KeyFactory over a KeyFactorySpi */
public class KeyFactory {
  private final KeyFactorySpi spi;
  private final Provider provider;
  private final String algorithm;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public KeyFactory(a2w.Hidden hidden) { this(null, null, null); }
  protected KeyFactory(KeyFactorySpi keyFacSpi, Provider provider, String algorithm) { spi = keyFacSpi; this.provider = provider; this.algorithm = algorithm; }

  public static KeyFactory getInstance(String algorithm) throws NoSuchAlgorithmException {
    Providers.Found f = Providers.find("KeyFactory", algorithm);
    return new KeyFactory((KeyFactorySpi) f.spi, f.provider, algorithm);
  }
  public static KeyFactory getInstance(String algorithm, String provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    Providers.Found f = Providers.find("KeyFactory", algorithm, provider);
    return new KeyFactory((KeyFactorySpi) f.spi, f.provider, algorithm);
  }
  public static KeyFactory getInstance(String algorithm, Provider provider) throws NoSuchAlgorithmException {
    Providers.Found f = Providers.find("KeyFactory", algorithm, provider);
    return new KeyFactory((KeyFactorySpi) f.spi, f.provider, algorithm);
  }
  public final Provider getProvider() { return provider; }
  public final String getAlgorithm() { return algorithm; }
  public final PublicKey generatePublic(KeySpec keySpec) throws InvalidKeySpecException { return spi.engineGeneratePublic(keySpec); }
  public final PrivateKey generatePrivate(KeySpec keySpec) throws InvalidKeySpecException { return spi.engineGeneratePrivate(keySpec); }
  public final <T extends KeySpec> T getKeySpec(Key key, Class<T> keySpec) throws InvalidKeySpecException { return spi.engineGetKeySpec(key, keySpec); }
  public final Key translateKey(Key key) throws InvalidKeyException { return spi.engineTranslateKey(key); }
}
