package a2w.jdk.javax.security.auth.x500;

import a2w.jdk.security.PrivateKey;
import a2w.jdk.security.cert.X509Certificate;

/** javax.security.auth.x500.X500PrivateCredential: a certificate, its private key and an alias, until destroyed. */
public final class X500PrivateCredential implements a2w.jdk.javax.security.auth.Destroyable {
  private X509Certificate cert;
  private PrivateKey key;
  private String alias;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public X500PrivateCredential(a2w.Hidden hidden) { }
  public X500PrivateCredential(X509Certificate cert, PrivateKey key) {
    if (cert == null || key == null) throw new IllegalArgumentException();
    this.cert = cert;
    this.key = key;
  }
  public X500PrivateCredential(X509Certificate cert, PrivateKey key, String alias) {
    if (cert == null || key == null || alias == null) throw new IllegalArgumentException();
    this.cert = cert;
    this.key = key;
    this.alias = alias;
  }
  public X509Certificate getCertificate() { return cert; }
  public PrivateKey getPrivateKey() { return key; }
  public String getAlias() { return alias; }
  public void destroy() { cert = null; key = null; alias = null; }
  public boolean isDestroyed() { return cert == null && key == null && alias == null; }
}
