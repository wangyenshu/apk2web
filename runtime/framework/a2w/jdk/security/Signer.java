package a2w.jdk.security;

/** java.security.Signer (deprecated): an Identity with a private key. */
@Deprecated
public abstract class Signer extends Identity {
  private static final long serialVersionUID = -1763464102261361480L;
  private PrivateKey privateKey;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Signer(a2w.Hidden hidden) { super(hidden); }
  protected Signer() { super(); }
  public Signer(String name) { super(name); }
  public Signer(String name, IdentityScope scope) throws KeyManagementException { super(name, scope); }

  public PrivateKey getPrivateKey() { return privateKey; }

  public final void setKeyPair(KeyPair pair) throws InvalidParameterException, KeyException {
    PublicKey pub = pair.getPublic();
    PrivateKey priv = pair.getPrivate();
    if (pub == null || priv == null) throw new InvalidParameterException();
    setPublicKey(pub);
    privateKey = priv;
  }

  public String toString() { return "[Signer]" + super.toString(); }
}
