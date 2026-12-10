package a2w.jdk.javax.security.cert;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Principal;
import a2w.jdk.security.PublicKey;
import a2w.jdk.security.SignatureException;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.math.BigInteger;
import java.util.Date;

/** javax.security.cert.X509Certificate (deprecated): getInstance wraps a java.security.cert X.509 certificate. */
public abstract class X509Certificate extends Certificate {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public X509Certificate(a2w.Hidden hidden) { super(hidden); }
  public X509Certificate() { }

  public static final X509Certificate getInstance(InputStream inStream) throws CertificateException {
    if (inStream == null) throw new CertificateException("inStream == null");
    try {
      a2w.jdk.security.cert.Certificate c = a2w.jdk.security.cert.CertificateFactory.getInstance("X.509").generateCertificate(inStream);
      return new Bridge((a2w.jdk.security.cert.X509Certificate) c);
    } catch (a2w.jdk.security.cert.CertificateException | RuntimeException e) {
      throw new CertificateException(e.getMessage());
    }
  }
  public static final X509Certificate getInstance(byte[] certData) throws CertificateException {
    if (certData == null) throw new CertificateException("certData == null");
    return getInstance(new ByteArrayInputStream(certData));
  }

  public abstract void checkValidity() throws CertificateExpiredException, CertificateNotYetValidException;
  public abstract void checkValidity(Date date) throws CertificateExpiredException, CertificateNotYetValidException;
  public abstract int getVersion();
  public abstract BigInteger getSerialNumber();
  public abstract Principal getIssuerDN();
  public abstract Principal getSubjectDN();
  public abstract Date getNotBefore();
  public abstract Date getNotAfter();
  public abstract String getSigAlgName();
  public abstract String getSigAlgOID();
  public abstract byte[] getSigAlgParams();

  /** the old API over a java.security.cert certificate */
  private static final class Bridge extends X509Certificate {
    private final a2w.jdk.security.cert.X509Certificate c;
    Bridge(a2w.jdk.security.cert.X509Certificate c) { this.c = c; }
    public byte[] getEncoded() throws CertificateEncodingException {
      try {
        return c.getEncoded();
      } catch (a2w.jdk.security.cert.CertificateEncodingException e) {
        throw new CertificateEncodingException(e.getMessage());
      }
    }
    public void verify(PublicKey key) throws CertificateException, NoSuchAlgorithmException, InvalidKeyException, NoSuchProviderException, SignatureException {
      try {
        c.verify(key);
      } catch (a2w.jdk.security.cert.CertificateException e) {
        throw new CertificateException(e.getMessage());
      }
    }
    public void verify(PublicKey key, String sigProvider) throws CertificateException, NoSuchAlgorithmException, InvalidKeyException,
        NoSuchProviderException, SignatureException {
      try {
        c.verify(key, sigProvider);
      } catch (a2w.jdk.security.cert.CertificateException e) {
        throw new CertificateException(e.getMessage());
      }
    }
    public String toString() { return c.toString(); }
    public PublicKey getPublicKey() { return c.getPublicKey(); }
    public void checkValidity() throws CertificateExpiredException, CertificateNotYetValidException { checkValidity(new Date()); }
    public void checkValidity(Date date) throws CertificateExpiredException, CertificateNotYetValidException {
      try {
        c.checkValidity(date);
      } catch (a2w.jdk.security.cert.CertificateExpiredException e) {
        throw new CertificateExpiredException(e.getMessage());
      } catch (a2w.jdk.security.cert.CertificateNotYetValidException e) {
        throw new CertificateNotYetValidException(e.getMessage());
      }
    }
    public int getVersion() { return c.getVersion() - 1; }
    public BigInteger getSerialNumber() { return c.getSerialNumber(); }
    public Principal getIssuerDN() { return c.getIssuerDN(); }
    public Principal getSubjectDN() { return c.getSubjectDN(); }
    public Date getNotBefore() { return c.getNotBefore(); }
    public Date getNotAfter() { return c.getNotAfter(); }
    public String getSigAlgName() { return c.getSigAlgName(); }
    public String getSigAlgOID() { return c.getSigAlgOID(); }
    public byte[] getSigAlgParams() { return c.getSigAlgParams(); }
  }
}
