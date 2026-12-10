package a2w.jdk.security.cert;

import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.security.KeyStore;
import a2w.jdk.security.KeyStoreException;
import java.util.Set;

/** java.security.cert.PKIXBuilderParameters */
public class PKIXBuilderParameters extends PKIXParameters {
  private int maxPathLength = 5;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PKIXBuilderParameters(a2w.Hidden hidden) { super(hidden); }
  public PKIXBuilderParameters(Set<TrustAnchor> trustAnchors, CertSelector targetConstraints) throws InvalidAlgorithmParameterException {
    super(trustAnchors);
    setTargetCertConstraints(targetConstraints);
  }
  public PKIXBuilderParameters(KeyStore keystore, CertSelector targetConstraints) throws KeyStoreException, InvalidAlgorithmParameterException {
    super(keystore);
    setTargetCertConstraints(targetConstraints);
  }
  public void setMaxPathLength(int maxPathLength) {
    if (maxPathLength < -1) throw new InvalidParameterException("the maximum path length parameter can not be less than -1");
    this.maxPathLength = maxPathLength;
  }
  public int getMaxPathLength() { return maxPathLength; }
  public String toString() {
    String s = super.toString();
    return s.substring(0, s.length() - 1) + "  Maximum Path Length: " + maxPathLength + "\n]\n";
  }
  private static final class InvalidParameterException extends a2w.jdk.security.InvalidParameterException {
    InvalidParameterException(String m) { super(m); }
  }
}
