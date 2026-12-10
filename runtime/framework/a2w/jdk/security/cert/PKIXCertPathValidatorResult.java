package a2w.jdk.security.cert;

import a2w.jdk.security.PublicKey;

/** java.security.cert.PKIXCertPathValidatorResult */
public class PKIXCertPathValidatorResult implements CertPathValidatorResult {
  private final TrustAnchor trustAnchor;
  private final PolicyNode policyTree;
  private final PublicKey subjectPublicKey;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PKIXCertPathValidatorResult(a2w.Hidden hidden) { trustAnchor = null; policyTree = null; subjectPublicKey = null; }
  public PKIXCertPathValidatorResult(TrustAnchor trustAnchor, PolicyNode policyTree, PublicKey subjectPublicKey) {
    if (subjectPublicKey == null) throw new NullPointerException("subjectPublicKey must be non-null");
    if (trustAnchor == null) throw new NullPointerException("trustAnchor must be non-null");
    this.trustAnchor = trustAnchor;
    this.policyTree = policyTree;
    this.subjectPublicKey = subjectPublicKey;
  }
  public TrustAnchor getTrustAnchor() { return trustAnchor; }
  public PolicyNode getPolicyTree() { return policyTree; }
  public PublicKey getPublicKey() { return subjectPublicKey; }
  public Object clone() {
    try {
      return super.clone();
    } catch (CloneNotSupportedException e) {
      throw new InternalError(e.toString(), e);
    }
  }
  public String toString() {
    return "PKIXCertPathValidatorResult: [\n  Trust Anchor: " + trustAnchor + "\n  Policy Tree: " + policyTree + "\n  Subject Public Key: "
        + subjectPublicKey + "\n]";
  }
}
