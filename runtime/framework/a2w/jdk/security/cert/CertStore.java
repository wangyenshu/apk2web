package a2w.jdk.security.cert;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Provider;
import a2w.jdk.security.Security;
import java.util.Collection;

/** java.security.cert.CertStore: BC's Collection store, or an app provider's. */
public class CertStore {
  private final CertStoreSpi storeSpi;
  private final Provider provider;
  private final String type;
  private final CertStoreParameters params;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CertStore(a2w.Hidden hidden) { this(null, null, null, null); }
  protected CertStore(CertStoreSpi storeSpi, Provider provider, String type, CertStoreParameters params) {
    this.storeSpi = storeSpi;
    this.provider = provider;
    this.type = type;
    this.params = params == null ? null : (CertStoreParameters) params.clone();
  }

  public final Collection<? extends Certificate> getCertificates(CertSelector selector) throws CertStoreException {
    return storeSpi.engineGetCertificates(selector);
  }
  public final Collection<? extends CRL> getCRLs(CRLSelector selector) throws CertStoreException { return storeSpi.engineGetCRLs(selector); }

  private static CertStore of(String type, CertStoreParameters params, Object provider) throws InvalidAlgorithmParameterException,
      NoSuchAlgorithmException, NoSuchProviderException {
    Provider.Service s;
    Provider p;
    if (provider == null) {
      p = null;
      s = null;
      for (Provider x : Security.getProviders()) {
        s = x.getService("CertStore", type);
        if (s != null) { p = x; break; }
      }
      if (s == null) throw new NoSuchAlgorithmException(type + " CertStore not available");
    } else {
      if (provider instanceof String) {
        if (((String) provider).isEmpty()) throw new IllegalArgumentException("missing provider");
        p = Security.getProvider((String) provider);
        if (p == null) throw new NoSuchProviderException("no such provider: " + provider);
      } else {
        p = (Provider) provider;
      }
      s = p.getService("CertStore", type);
      if (s == null) throw new NoSuchAlgorithmException("no such algorithm: " + type + " for provider " + p.getName());
    }
    Object spi;
    try {
      spi = s.newInstance(params);
    } catch (NoSuchAlgorithmException e) {
      if (e.getCause() instanceof InvalidAlgorithmParameterException) throw (InvalidAlgorithmParameterException) e.getCause();
      throw e;
    }
    if (!(spi instanceof CertStoreSpi)) throw new NoSuchAlgorithmException(type + " CertStore not available");
    return new CertStore((CertStoreSpi) spi, p, type, params);
  }

  /** a CertStoreSpi's constructor rejects the parameters: InvalidAlgorithmParameterException, through the service */
  static RuntimeException unwrap(RuntimeException e) throws InvalidAlgorithmParameterException {
    if (e.getCause() instanceof InvalidAlgorithmParameterException) throw (InvalidAlgorithmParameterException) e.getCause();
    return e;
  }

  public static CertStore getInstance(String type, CertStoreParameters params) throws InvalidAlgorithmParameterException, NoSuchAlgorithmException {
    try {
      return of(type, params, null);
    } catch (NoSuchProviderException e) {
      throw new NoSuchAlgorithmException(e.getMessage());
    } catch (RuntimeException e) {
      throw unwrap(e);
    }
  }
  public static CertStore getInstance(String type, CertStoreParameters params, String provider)
      throws InvalidAlgorithmParameterException, NoSuchAlgorithmException, NoSuchProviderException {
    try {
      return of(type, params, provider);
    } catch (RuntimeException e) {
      throw unwrap(e);
    }
  }
  public static CertStore getInstance(String type, CertStoreParameters params, Provider provider)
      throws NoSuchAlgorithmException, InvalidAlgorithmParameterException {
    if (provider == null) throw new IllegalArgumentException("missing provider");
    try {
      return of(type, params, provider);
    } catch (NoSuchProviderException e) {
      throw new NoSuchAlgorithmException(e.getMessage());
    } catch (RuntimeException e) {
      throw unwrap(e);
    }
  }

  public final CertStoreParameters getCertStoreParameters() { return params == null ? null : (CertStoreParameters) params.clone(); }
  public final String getType() { return type; }
  public final Provider getProvider() { return provider; }
  public static final String getDefaultType() {
    String t = Security.getProperty("certstore.type");
    return t == null ? "LDAP" : t;
  }
}
