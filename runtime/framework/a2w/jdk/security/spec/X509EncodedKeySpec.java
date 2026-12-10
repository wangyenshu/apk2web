package a2w.jdk.security.spec;

/** java.security.spec.X509EncodedKeySpec: a SubjectPublicKeyInfo */
public class X509EncodedKeySpec extends EncodedKeySpec {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public X509EncodedKeySpec(a2w.Hidden hidden) { super(hidden); }
  public X509EncodedKeySpec(byte[] encodedKey) { super(encodedKey); }
  public X509EncodedKeySpec(byte[] encodedKey, String algorithm) { super(encodedKey, algorithm); }
  public byte[] getEncoded() { return super.getEncoded(); }
  public final String getFormat() { return "X.509"; }
}
