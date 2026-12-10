package a2w.jdk.security.cert;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Provider;
import a2w.jdk.security.Security;

/** java.security.cert.CertPathValidator: PKIX (a2w.crypto.jca.Pkix), or an app provider's. */
public class CertPathValidator {
  private final CertPathValidatorSpi validatorSpi;
  private final Provider provider;
  private final String algorithm;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CertPathValidator(a2w.Hidden hidden) { this(null, null, null); }
  protected CertPathValidator(CertPathValidatorSpi validatorSpi, Provider provider, String algorithm) {
    this.validatorSpi = validatorSpi;
    this.provider = provider;
    this.algorithm = algorithm;
  }
  private static CertPathValidator of(a2w.crypto.jca.Providers.Found f, String algorithm) throws NoSuchAlgorithmException {
    if (!(f.spi instanceof CertPathValidatorSpi)) throw new NoSuchAlgorithmException(algorithm + " CertPathValidator not available");
    return new CertPathValidator((CertPathValidatorSpi) f.spi, f.provider, algorithm);
  }
  public static CertPathValidator getInstance(String algorithm) throws NoSuchAlgorithmException {
    return of(a2w.crypto.jca.Providers.find("CertPathValidator", algorithm), algorithm);
  }
  public static CertPathValidator getInstance(String algorithm, String provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    return of(a2w.crypto.jca.Providers.find("CertPathValidator", algorithm, provider), algorithm);
  }
  public static CertPathValidator getInstance(String algorithm, Provider provider) throws NoSuchAlgorithmException {
    return of(a2w.crypto.jca.Providers.find("CertPathValidator", algorithm, provider), algorithm);
  }
  public final Provider getProvider() { return provider; }
  public final String getAlgorithm() { return algorithm; }
  public final CertPathValidatorResult validate(CertPath certPath, CertPathParameters params)
      throws CertPathValidatorException, InvalidAlgorithmParameterException {
    return validatorSpi.engineValidate(certPath, params);
  }
  public static final String getDefaultType() {
    String t = Security.getProperty("certpathvalidator.type");
    return t == null ? "PKIX" : t;
  }
  public final CertPathChecker getRevocationChecker() { return validatorSpi.engineGetRevocationChecker(); }
}
