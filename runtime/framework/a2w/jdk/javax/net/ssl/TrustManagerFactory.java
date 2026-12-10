package a2w.jdk.javax.net.ssl;

import a2w.crypto.jca.Providers;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Provider;
import a2w.jdk.security.Security;

/** javax.net.ssl.TrustManagerFactory: a TrustManagerFactorySpi from the providers (AndroidOpenSSL's PKIX). */
public class TrustManagerFactory {
  private final TrustManagerFactorySpi spi;
  private final Provider provider;
  private final String algorithm;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public TrustManagerFactory(a2w.Hidden hidden) { this(null, null, null); }

  protected TrustManagerFactory(TrustManagerFactorySpi factorySpi, Provider provider, String algorithm) {
    this.spi = factorySpi;
    this.provider = provider;
    this.algorithm = algorithm;
  }

  public static final String getDefaultAlgorithm() {
    String a = Security.getProperty("ssl.TrustManagerFactory.algorithm");
    return a != null ? a : "PKIX";
  }

  public final String getAlgorithm() { return algorithm; }

  public static final TrustManagerFactory getInstance(String algorithm) throws NoSuchAlgorithmException {
    if (algorithm == null) throw new NullPointerException("algorithm == null");
    Providers.Found f = Providers.find("TrustManagerFactory", algorithm);
    return new TrustManagerFactory((TrustManagerFactorySpi) f.spi, f.provider, algorithm);
  }

  public static final TrustManagerFactory getInstance(String algorithm, String provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    if (algorithm == null) throw new NullPointerException("algorithm == null");
    Providers.Found f = Providers.find("TrustManagerFactory", algorithm, provider);
    return new TrustManagerFactory((TrustManagerFactorySpi) f.spi, f.provider, algorithm);
  }

  public static final TrustManagerFactory getInstance(String algorithm, Provider provider) throws NoSuchAlgorithmException {
    if (algorithm == null) throw new NullPointerException("algorithm == null");
    Providers.Found f = Providers.find("TrustManagerFactory", algorithm, provider);
    return new TrustManagerFactory((TrustManagerFactorySpi) f.spi, f.provider, algorithm);
  }

  public final Provider getProvider() { return provider; }

  public final void init(a2w.jdk.security.KeyStore ks) throws a2w.jdk.security.KeyStoreException {
    spi.engineInit(ks);
  }

  public final void init(ManagerFactoryParameters spec) throws InvalidAlgorithmParameterException { spi.engineInit(spec); }

  public final TrustManager[] getTrustManagers() { return spi.engineGetTrustManagers(); }
}
