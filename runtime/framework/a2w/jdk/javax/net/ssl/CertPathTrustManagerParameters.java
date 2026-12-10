package a2w.jdk.javax.net.ssl;

import a2w.jdk.security.cert.CertPathParameters;

/** javax.net.ssl.CertPathTrustManagerParameters: CertPathParameters for a TrustManagerFactory. */
public class CertPathTrustManagerParameters implements ManagerFactoryParameters {
  private final CertPathParameters parameters;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CertPathTrustManagerParameters(a2w.Hidden hidden) { parameters = null; }

  public CertPathTrustManagerParameters(CertPathParameters parameters) {
    this.parameters = (CertPathParameters) parameters.clone();
  }

  public CertPathParameters getParameters() { return (CertPathParameters) parameters.clone(); }
}
