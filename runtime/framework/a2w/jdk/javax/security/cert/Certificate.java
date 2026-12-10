package a2w.jdk.javax.security.cert;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.PublicKey;
import a2w.jdk.security.SignatureException;
import java.util.Arrays;

/** javax.security.cert.Certificate (deprecated): certificates compare by their encodings. */
public abstract class Certificate {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Certificate(a2w.Hidden hidden) { }
  public Certificate() { }
  public boolean equals(Object other) {
    if (this == other) return true;
    if (!(other instanceof Certificate)) return false;
    try {
      return Arrays.equals(getEncoded(), ((Certificate) other).getEncoded());
    } catch (CertificateException e) {
      return false;
    }
  }
  public int hashCode() {
    try {
      return Arrays.hashCode(getEncoded());
    } catch (CertificateException e) {
      return 0;
    }
  }
  public abstract byte[] getEncoded() throws CertificateEncodingException;
  public abstract void verify(PublicKey key) throws CertificateException, NoSuchAlgorithmException, InvalidKeyException, NoSuchProviderException,
      SignatureException;
  public abstract void verify(PublicKey key, String sigProvider) throws CertificateException, NoSuchAlgorithmException, InvalidKeyException,
      NoSuchProviderException, SignatureException;
  public abstract String toString();
  public abstract PublicKey getPublicKey();
}
