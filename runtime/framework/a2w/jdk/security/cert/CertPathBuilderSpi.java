package a2w.jdk.security.cert;

/** java.security.cert.CertPathBuilderSpi */
public abstract class CertPathBuilderSpi {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CertPathBuilderSpi(a2w.Hidden hidden) { }
  public CertPathBuilderSpi() { }
  public abstract CertPathBuilderResult engineBuild(CertPathParameters params) throws CertPathBuilderException, a2w.jdk.sec.InvalidAlgorithmParameterException;
  public CertPathChecker engineGetRevocationChecker() { throw new UnsupportedOperationException(); }
}
