package a2w.jdk.security.cert;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.javax.security.auth.x500.X500Principal;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Principal;
import a2w.jdk.security.Provider;
import a2w.jdk.security.PublicKey;
import a2w.jdk.security.SignatureException;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.Date;
import java.util.Set;

/** java.security.cert.X509CRL (its concrete methods read a subclass's encoding with a2w.crypto.jca.X509). */
public abstract class X509CRL extends CRL implements X509Extension {
  private transient a2w.crypto.jca.X509.Crl decoded;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public X509CRL(a2w.Hidden hidden) { super(hidden); }
  protected X509CRL() { super("X.509"); }

  private a2w.crypto.jca.X509.Crl decoded() throws CRLException {
    if (decoded == null) decoded = new a2w.crypto.jca.X509.Crl(getEncoded());
    return decoded;
  }

  public boolean equals(Object other) {
    if (this == other) return true;
    if (!(other instanceof X509CRL)) return false;
    try {
      return Arrays.equals(getEncoded(), ((X509CRL) other).getEncoded());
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
  public abstract void verify(PublicKey key) throws CRLException, NoSuchAlgorithmException, InvalidKeyException, NoSuchProviderException, SignatureException;
  public abstract void verify(PublicKey key, String sigProvider) throws CRLException, NoSuchAlgorithmException, InvalidKeyException,
      NoSuchProviderException, SignatureException;
  public void verify(PublicKey key, Provider sigProvider) throws CRLException, NoSuchAlgorithmException, InvalidKeyException, SignatureException {
    decoded().verify(key, sigProvider);
  }
  public abstract int getVersion();
  public abstract Principal getIssuerDN();
  public X500Principal getIssuerX500Principal() {
    try {
      return decoded().getIssuerX500Principal();
    } catch (CRLException e) {
      return null;
    }
  }
  public abstract Date getThisUpdate();
  public abstract Date getNextUpdate();
  public abstract X509CRLEntry getRevokedCertificate(BigInteger serialNumber);
  public X509CRLEntry getRevokedCertificate(X509Certificate certificate) {
    X500Principal certIssuer = certificate.getIssuerX500Principal();
    X500Principal crlIssuer = getIssuerX500Principal();
    if (certIssuer == null || !certIssuer.equals(crlIssuer)) return null;
    return getRevokedCertificate(certificate.getSerialNumber());
  }
  public abstract Set<? extends X509CRLEntry> getRevokedCertificates();
  public abstract byte[] getTBSCertList() throws CRLException;
  public abstract byte[] getSignature();
  public abstract String getSigAlgName();
  public abstract String getSigAlgOID();
  public abstract byte[] getSigAlgParams();
}
