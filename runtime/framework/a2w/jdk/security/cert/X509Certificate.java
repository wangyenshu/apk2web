package a2w.jdk.security.cert;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.javax.security.auth.x500.X500Principal;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.security.Principal;
import a2w.jdk.security.Provider;
import a2w.jdk.security.PublicKey;
import a2w.jdk.security.SignatureException;
import java.math.BigInteger;
import java.util.Collection;
import java.util.Date;
import java.util.List;

/**
 * java.security.cert.X509Certificate. Its concrete methods read a subclass's encoding with the runtime's X.509 decoder
 * (a2w.crypto.jca.X509), as the JDK's read theirs with X509CertImpl.
 */
public abstract class X509Certificate extends Certificate implements X509Extension {
  private static final long serialVersionUID = -2491127588187038216L;
  private transient a2w.crypto.jca.X509.Cert decoded;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public X509Certificate(a2w.Hidden hidden) { super(hidden); }
  protected X509Certificate() { super("X.509"); }

  private a2w.crypto.jca.X509.Cert decoded() throws CertificateParsingException {
    if (decoded == null) {
      try {
        decoded = new a2w.crypto.jca.X509.Cert(getEncoded());
      } catch (CertificateEncodingException e) {
        throw new CertificateParsingException(e.getMessage());
      }
    }
    return decoded;
  }

  public abstract void checkValidity() throws CertificateExpiredException, CertificateNotYetValidException;
  public abstract void checkValidity(Date date) throws CertificateExpiredException, CertificateNotYetValidException;
  public abstract int getVersion();
  public abstract BigInteger getSerialNumber();
  public abstract Principal getIssuerDN();
  public X500Principal getIssuerX500Principal() {
    try {
      return decoded().getIssuerX500Principal();
    } catch (CertificateParsingException e) {
      return null;
    }
  }
  public abstract Principal getSubjectDN();
  public X500Principal getSubjectX500Principal() {
    try {
      return decoded().getSubjectX500Principal();
    } catch (CertificateParsingException e) {
      return null;
    }
  }
  public abstract Date getNotBefore();
  public abstract Date getNotAfter();
  public abstract byte[] getTBSCertificate() throws CertificateEncodingException;
  public abstract byte[] getSignature();
  public abstract String getSigAlgName();
  public abstract String getSigAlgOID();
  public abstract byte[] getSigAlgParams();
  public abstract boolean[] getIssuerUniqueID();
  public abstract boolean[] getSubjectUniqueID();
  public abstract boolean[] getKeyUsage();
  public List<String> getExtendedKeyUsage() throws CertificateParsingException {
    return a2w.crypto.jca.X509.extendedKeyUsageOf(getExtensionValue("2.5.29.37"));
  }
  public abstract int getBasicConstraints();
  public Collection<List<?>> getSubjectAlternativeNames() throws CertificateParsingException {
    return a2w.crypto.jca.X509.generalNamesOf(getExtensionValue("2.5.29.17"));
  }
  public Collection<List<?>> getIssuerAlternativeNames() throws CertificateParsingException {
    return a2w.crypto.jca.X509.generalNamesOf(getExtensionValue("2.5.29.18"));
  }
  public void verify(PublicKey key, Provider sigProvider) throws CertificateException, NoSuchAlgorithmException, InvalidKeyException, SignatureException {
    decoded().verify(key, sigProvider);
  }
}
