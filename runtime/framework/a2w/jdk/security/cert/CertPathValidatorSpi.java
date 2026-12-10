package a2w.jdk.security.cert;

/** java.security.cert.CertPathValidatorSpi */
public abstract class CertPathValidatorSpi {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CertPathValidatorSpi(a2w.Hidden hidden) { }
  public CertPathValidatorSpi() { }
  public abstract CertPathValidatorResult engineValidate(CertPath certPath, CertPathParameters params)
      throws CertPathValidatorException, a2w.jdk.sec.InvalidAlgorithmParameterException;
  public CertPathChecker engineGetRevocationChecker() { throw new UnsupportedOperationException(); }
}
