package a2w.jdk.security.cert;

import java.io.InputStream;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;

/** java.security.cert.CertificateFactorySpi */
public abstract class CertificateFactorySpi {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CertificateFactorySpi(a2w.Hidden hidden) { }
  public CertificateFactorySpi() { }
  public abstract Certificate engineGenerateCertificate(InputStream inStream) throws CertificateException;
  public CertPath engineGenerateCertPath(InputStream inStream) throws CertificateException { throw new UnsupportedOperationException(); }
  public CertPath engineGenerateCertPath(InputStream inStream, String encoding) throws CertificateException { throw new UnsupportedOperationException(); }
  public CertPath engineGenerateCertPath(List<? extends Certificate> certificates) throws CertificateException { throw new UnsupportedOperationException(); }
  public Iterator<String> engineGetCertPathEncodings() { throw new UnsupportedOperationException(); }
  public abstract Collection<? extends Certificate> engineGenerateCertificates(InputStream inStream) throws CertificateException;
  public abstract CRL engineGenerateCRL(InputStream inStream) throws CRLException;
  public abstract Collection<? extends CRL> engineGenerateCRLs(InputStream inStream) throws CRLException;
}
