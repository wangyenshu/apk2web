package a2w.jdk.security.cert;

import a2w.jdk.javax.security.auth.x500.X500Principal;
import a2w.jdk.security.PublicKey;

/** java.security.cert.TrustAnchor: a trusted CA, as a certificate or as a name and public key. */
public class TrustAnchor {
  private final PublicKey pubKey;
  private final String caName;
  private final X500Principal caPrincipal;
  private final X509Certificate trustedCert;
  private final byte[] ncBytes;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public TrustAnchor(a2w.Hidden hidden) { pubKey = null; caName = null; caPrincipal = null; trustedCert = null; ncBytes = null; }
  public TrustAnchor(X509Certificate trustedCert, byte[] nameConstraints) {
    if (trustedCert == null) throw new NullPointerException("the trustedCert parameter must be non-null");
    this.trustedCert = trustedCert;
    this.pubKey = null;
    this.caName = null;
    this.caPrincipal = null;
    this.ncBytes = nameConstraints(nameConstraints);
  }
  public TrustAnchor(X500Principal caPrincipal, PublicKey pubKey, byte[] nameConstraints) {
    if (caPrincipal == null || pubKey == null) throw new NullPointerException();
    this.trustedCert = null;
    this.caPrincipal = caPrincipal;
    this.caName = caPrincipal.getName();
    this.pubKey = pubKey;
    this.ncBytes = nameConstraints(nameConstraints);
  }
  public TrustAnchor(String caName, PublicKey pubKey, byte[] nameConstraints) {
    if (pubKey == null) throw new NullPointerException("the pubKey parameter must be non-null");
    if (caName == null) throw new NullPointerException("the caName parameter must be non-null");
    if (caName.isEmpty()) throw new IllegalArgumentException("the caName parameter must be a non-empty String");
    this.caPrincipal = new X500Principal(caName);
    this.pubKey = pubKey;
    this.caName = caName;
    this.trustedCert = null;
    this.ncBytes = nameConstraints(nameConstraints);
  }
  private static byte[] nameConstraints(byte[] bytes) {
    if (bytes == null) return null;
    try {
      a2w.crypto.Der.read(bytes).expect(a2w.crypto.Der.SEQUENCE);
    } catch (java.io.IOException e) {
      throw new IllegalArgumentException(e.getMessage(), e);
    }
    return bytes.clone();
  }
  public final X509Certificate getTrustedCert() { return trustedCert; }
  public final X500Principal getCA() { return caPrincipal; }
  public final String getCAName() { return caName; }
  public final PublicKey getCAPublicKey() { return pubKey; }
  public final byte[] getNameConstraints() { return ncBytes == null ? null : ncBytes.clone(); }
  public String toString() {
    StringBuilder sb = new StringBuilder("[\n");
    if (pubKey != null) {
      sb.append("  Trusted CA Public Key: ").append(pubKey).append('\n');
      sb.append("  Trusted CA Issuer Name: ").append(caName).append('\n');
    } else {
      sb.append("  Trusted CA cert: ").append(trustedCert).append('\n');
    }
    if (ncBytes != null) sb.append("  Name Constraints: ").append(a2w.crypto.jca.X509.hexOf(ncBytes)).append('\n');
    return sb.toString();
  }
}
