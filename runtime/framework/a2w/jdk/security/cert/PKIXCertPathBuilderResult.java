package a2w.jdk.security.cert;

import a2w.jdk.security.PublicKey;

/** java.security.cert.PKIXCertPathBuilderResult */
public class PKIXCertPathBuilderResult extends PKIXCertPathValidatorResult implements CertPathBuilderResult {
  private final CertPath certPath;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PKIXCertPathBuilderResult(a2w.Hidden hidden) { super(hidden); certPath = null; }
  public PKIXCertPathBuilderResult(CertPath certPath, TrustAnchor trustAnchor, PolicyNode policyTree, PublicKey subjectPublicKey) {
    super(trustAnchor, policyTree, subjectPublicKey);
    if (certPath == null) throw new NullPointerException("certPath must be non-null");
    this.certPath = certPath;
  }
  public CertPath getCertPath() { return certPath; }
  public String toString() {
    return "PKIXCertPathBuilderResult: [\n  Certification Path: " + certPath + "\n  Trust Anchor: " + getTrustAnchor() + "\n  Policy Tree: "
        + getPolicyTree() + "\n  Subject Public Key: " + getPublicKey() + "\n]";
  }
}
