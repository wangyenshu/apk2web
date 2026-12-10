package a2w.jdk.security.spec;

/** java.security.spec.PKCS8EncodedKeySpec: a PrivateKeyInfo */
public class PKCS8EncodedKeySpec extends EncodedKeySpec {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PKCS8EncodedKeySpec(a2w.Hidden hidden) { super(hidden); }
  public PKCS8EncodedKeySpec(byte[] encodedKey) { super(encodedKey); }
  public PKCS8EncodedKeySpec(byte[] encodedKey, String algorithm) { super(encodedKey, algorithm); }
  public byte[] getEncoded() { return super.getEncoded(); }
  public final String getFormat() { return "PKCS#8"; }
}
