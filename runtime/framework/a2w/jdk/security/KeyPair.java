package a2w.jdk.security;

/** java.security.KeyPair */
public final class KeyPair implements java.io.Serializable {
  private static final long serialVersionUID = -7565189502268009837L;
  private final PrivateKey privateKey;
  private final PublicKey publicKey;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public KeyPair(a2w.Hidden hidden) { this(null, null); }
  public KeyPair(PublicKey publicKey, PrivateKey privateKey) { this.publicKey = publicKey; this.privateKey = privateKey; }
  public PublicKey getPublic() { return publicKey; }
  public PrivateKey getPrivate() { return privateKey; }
}
