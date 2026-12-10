package a2w.jdk.javax.net.ssl;

import a2w.crypto.jca.Providers;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Provider;
import a2w.jdk.security.Security;

/** javax.net.ssl.KeyManagerFactory: a KeyManagerFactorySpi from the providers (AndroidOpenSSL's PKIX). */
public class KeyManagerFactory {
  private final KeyManagerFactorySpi spi;
  private final Provider provider;
  private final String algorithm;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public KeyManagerFactory(a2w.Hidden hidden) { this(null, null, null); }

  protected KeyManagerFactory(KeyManagerFactorySpi factorySpi, Provider provider, String algorithm) {
    this.spi = factorySpi;
    this.provider = provider;
    this.algorithm = algorithm;
  }

  public static final String getDefaultAlgorithm() {
    String a = Security.getProperty("ssl.KeyManagerFactory.algorithm");
    return a != null ? a : "PKIX";
  }

  public final String getAlgorithm() { return algorithm; }

  public static final KeyManagerFactory getInstance(String algorithm) throws NoSuchAlgorithmException {
    if (algorithm == null) throw new NullPointerException("algorithm == null");
    Providers.Found f = Providers.find("KeyManagerFactory", algorithm);
    return new KeyManagerFactory((KeyManagerFactorySpi) f.spi, f.provider, algorithm);
  }

  public static final KeyManagerFactory getInstance(String algorithm, String provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    if (algorithm == null) throw new NullPointerException("algorithm == null");
    Providers.Found f = Providers.find("KeyManagerFactory", algorithm, provider);
    return new KeyManagerFactory((KeyManagerFactorySpi) f.spi, f.provider, algorithm);
  }

  public static final KeyManagerFactory getInstance(String algorithm, Provider provider) throws NoSuchAlgorithmException {
    if (algorithm == null) throw new NullPointerException("algorithm == null");
    Providers.Found f = Providers.find("KeyManagerFactory", algorithm, provider);
    return new KeyManagerFactory((KeyManagerFactorySpi) f.spi, f.provider, algorithm);
  }

  public final Provider getProvider() { return provider; }

  public final void init(a2w.jdk.security.KeyStore ks, char[] password) throws a2w.jdk.security.KeyStoreException, NoSuchAlgorithmException, a2w.jdk.security.UnrecoverableKeyException {
    spi.engineInit(ks, password);
  }

  public final void init(ManagerFactoryParameters spec) throws InvalidAlgorithmParameterException { spi.engineInit(spec); }

  public final KeyManager[] getKeyManagers() { return spi.engineGetKeyManagers(); }
}
