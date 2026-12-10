package a2w.jdk.security.cert;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Provider;
import a2w.jdk.security.Security;

/** java.security.cert.CertPathBuilder: PKIX (a2w.crypto.jca.Pkix), or an app provider's. */
public class CertPathBuilder {
  private final CertPathBuilderSpi builderSpi;
  private final Provider provider;
  private final String algorithm;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CertPathBuilder(a2w.Hidden hidden) { this(null, null, null); }
  protected CertPathBuilder(CertPathBuilderSpi builderSpi, Provider provider, String algorithm) {
    this.builderSpi = builderSpi;
    this.provider = provider;
    this.algorithm = algorithm;
  }
  private static CertPathBuilder of(a2w.crypto.jca.Providers.Found f, String algorithm) throws NoSuchAlgorithmException {
    if (!(f.spi instanceof CertPathBuilderSpi)) throw new NoSuchAlgorithmException(algorithm + " CertPathBuilder not available");
    return new CertPathBuilder((CertPathBuilderSpi) f.spi, f.provider, algorithm);
  }
  public static CertPathBuilder getInstance(String algorithm) throws NoSuchAlgorithmException {
    return of(a2w.crypto.jca.Providers.find("CertPathBuilder", algorithm), algorithm);
  }
  public static CertPathBuilder getInstance(String algorithm, String provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    return of(a2w.crypto.jca.Providers.find("CertPathBuilder", algorithm, provider), algorithm);
  }
  public static CertPathBuilder getInstance(String algorithm, Provider provider) throws NoSuchAlgorithmException {
    return of(a2w.crypto.jca.Providers.find("CertPathBuilder", algorithm, provider), algorithm);
  }
  public final Provider getProvider() { return provider; }
  public final String getAlgorithm() { return algorithm; }
  public final CertPathBuilderResult build(CertPathParameters params) throws CertPathBuilderException, InvalidAlgorithmParameterException {
    return builderSpi.engineBuild(params);
  }
  public static final String getDefaultType() {
    String t = Security.getProperty("certpathbuilder.type");
    return t == null ? "PKIX" : t;
  }
  public final CertPathChecker getRevocationChecker() { return builderSpi.engineGetRevocationChecker(); }
}
