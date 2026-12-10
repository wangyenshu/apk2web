package a2w.jdk.security.cert;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Provider;
import java.io.InputStream;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;

/** java.security.cert.CertificateFactory: AndroidOpenSSL's X.509 (a2w.crypto.jca.X509), or an app provider's. */
public class CertificateFactory {
  private final String type;
  private final Provider provider;
  private final CertificateFactorySpi spi;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CertificateFactory(a2w.Hidden hidden) { this(null, null, null); }
  protected CertificateFactory(CertificateFactorySpi certFacSpi, Provider provider, String type) {
    this.spi = certFacSpi;
    this.provider = provider;
    this.type = type;
  }

  private static CertificateFactory of(a2w.crypto.jca.Providers.Found f, String type) throws CertificateException {
    if (!(f.spi instanceof CertificateFactorySpi)) throw new CertificateException(type + " not found");
    return new CertificateFactory((CertificateFactorySpi) f.spi, f.provider, type);
  }
  public static final CertificateFactory getInstance(String type) throws CertificateException {
    try {
      return of(a2w.crypto.jca.Providers.find("CertificateFactory", type), type);
    } catch (NoSuchAlgorithmException e) {
      throw new CertificateException(type + " not found", e);
    }
  }
  public static final CertificateFactory getInstance(String type, String provider) throws CertificateException, NoSuchProviderException {
    try {
      return of(a2w.crypto.jca.Providers.find("CertificateFactory", type, provider), type);
    } catch (NoSuchAlgorithmException e) {
      throw new CertificateException(type + " not found", e);
    }
  }
  public static final CertificateFactory getInstance(String type, Provider provider) throws CertificateException {
    try {
      return of(a2w.crypto.jca.Providers.find("CertificateFactory", type, provider), type);
    } catch (NoSuchAlgorithmException e) {
      throw new CertificateException(type + " not found", e);
    }
  }

  public final Provider getProvider() { return provider; }
  public final String getType() { return type; }
  public final Certificate generateCertificate(InputStream inStream) throws CertificateException { return spi.engineGenerateCertificate(inStream); }
  public final Iterator<String> getCertPathEncodings() { return spi.engineGetCertPathEncodings(); }
  public final CertPath generateCertPath(InputStream inStream) throws CertificateException { return spi.engineGenerateCertPath(inStream); }
  public final CertPath generateCertPath(InputStream inStream, String encoding) throws CertificateException { return spi.engineGenerateCertPath(inStream, encoding); }
  public final CertPath generateCertPath(List<? extends Certificate> certificates) throws CertificateException { return spi.engineGenerateCertPath(certificates); }
  public final Collection<? extends Certificate> generateCertificates(InputStream inStream) throws CertificateException {
    return spi.engineGenerateCertificates(inStream);
  }
  public final CRL generateCRL(InputStream inStream) throws CRLException { return spi.engineGenerateCRL(inStream); }
  public final Collection<? extends CRL> generateCRLs(InputStream inStream) throws CRLException { return spi.engineGenerateCRLs(inStream); }
}
