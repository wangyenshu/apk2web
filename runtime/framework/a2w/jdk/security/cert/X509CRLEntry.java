package a2w.jdk.security.cert;

import a2w.jdk.javax.security.auth.x500.X500Principal;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Date;

/** java.security.cert.X509CRLEntry */
public abstract class X509CRLEntry implements X509Extension {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public X509CRLEntry(a2w.Hidden hidden) { }
  public X509CRLEntry() { }

  public boolean equals(Object other) {
    if (this == other) return true;
    if (!(other instanceof X509CRLEntry)) return false;
    try {
      return Arrays.equals(getEncoded(), ((X509CRLEntry) other).getEncoded());
    } catch (CRLException e) {
      return false;
    }
  }
  public int hashCode() {
    try {
      return Arrays.hashCode(getEncoded());
    } catch (CRLException e) {
      return 0;
    }
  }
  public abstract byte[] getEncoded() throws CRLException;
  public abstract BigInteger getSerialNumber();
  public X500Principal getCertificateIssuer() { return null; }
  public abstract Date getRevocationDate();
  public abstract boolean hasExtensions();
  public abstract String toString();
  public CRLReason getRevocationReason() { return a2w.crypto.jca.X509.reason(getExtensionValue("2.5.29.21")); }
}
