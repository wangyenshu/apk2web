package a2w.jdk.security.cert;

import java.util.Collection;

/** java.security.cert.CertStoreSpi */
public abstract class CertStoreSpi {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CertStoreSpi(a2w.Hidden hidden) { }
  public CertStoreSpi(CertStoreParameters params) throws a2w.jdk.sec.InvalidAlgorithmParameterException { }
  public abstract Collection<? extends Certificate> engineGetCertificates(CertSelector selector) throws CertStoreException;
  public abstract Collection<? extends CRL> engineGetCRLs(CRLSelector selector) throws CertStoreException;
}
