package a2w.jdk.security.cert;

import java.util.Collection;
import java.util.Collections;
import java.util.Set;

/** java.security.cert.PKIXCertPathChecker */
public abstract class PKIXCertPathChecker implements CertPathChecker, Cloneable {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PKIXCertPathChecker(a2w.Hidden hidden) { }
  protected PKIXCertPathChecker() { }
  public abstract void init(boolean forward) throws CertPathValidatorException;
  public abstract boolean isForwardCheckingSupported();
  public abstract Set<String> getSupportedExtensions();
  public abstract void check(Certificate cert, Collection<String> unresolvedCritExts) throws CertPathValidatorException;
  public void check(Certificate cert) throws CertPathValidatorException { check(cert, Collections.<String>emptySet()); }
  public Object clone() {
    try {
      return super.clone();
    } catch (CloneNotSupportedException e) {
      throw new InternalError(e.toString(), e);
    }
  }
}
