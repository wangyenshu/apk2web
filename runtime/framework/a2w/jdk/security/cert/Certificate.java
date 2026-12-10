package a2w.jdk.security.cert;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Provider;
import a2w.jdk.security.PublicKey;
import a2w.jdk.security.SignatureException;
import java.io.ObjectStreamException;
import java.util.Arrays;

/** java.security.cert.Certificate: certificates compare by their encodings. */
public abstract class Certificate implements java.io.Serializable {
  private static final long serialVersionUID = -3585440601605666277L;
  private final String type;
  private int hash = -1;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Certificate(a2w.Hidden hidden) { type = null; }
  protected Certificate(String type) { this.type = type; }

  public final String getType() { return type; }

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
    int h = hash;
    if (h == -1) {
      try {
        h = Arrays.hashCode(getEncoded());
      } catch (CertificateException e) {
        h = 0;
      }
      hash = h;
    }
    return h;
  }

  public abstract byte[] getEncoded() throws CertificateEncodingException;
  public abstract void verify(PublicKey key) throws CertificateException, NoSuchAlgorithmException, InvalidKeyException, NoSuchProviderException,
      SignatureException;
  public abstract void verify(PublicKey key, String sigProvider) throws CertificateException, NoSuchAlgorithmException, InvalidKeyException,
      NoSuchProviderException, SignatureException;
  public void verify(PublicKey key, Provider sigProvider) throws CertificateException, NoSuchAlgorithmException, InvalidKeyException, SignatureException {
    throw new UnsupportedOperationException();
  }
  public abstract String toString();
  public abstract PublicKey getPublicKey();

  protected Object writeReplace() throws ObjectStreamException {
    try {
      return new CertificateRep(type, getEncoded());
    } catch (CertificateException e) {
      throw new a2w.jdk.io.NotSerializableException("java.security.cert.Certificate: " + type + ": " + e.getMessage());
    }
  }

  /** a certificate's serialized form: its type and encoding */
  protected static class CertificateRep implements java.io.Serializable {
    private static final long serialVersionUID = -8563758940495660020L;
    private final String type;
    private final byte[] data;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public CertificateRep(a2w.Hidden hidden) { type = null; data = null; }
    protected CertificateRep(String type, byte[] data) { this.type = type; this.data = data; }
    protected Object readResolve() throws ObjectStreamException {
      try {
        return CertificateFactory.getInstance(type).generateCertificate(new java.io.ByteArrayInputStream(data));
      } catch (CertificateException e) {
        throw new a2w.jdk.io.NotSerializableException("java.security.cert.Certificate: " + type + ": " + e.getMessage());
      }
    }
  }
}
