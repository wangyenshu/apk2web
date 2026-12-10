package a2w.jdk.security.cert;

/** java.security.cert.CRL */
public abstract class CRL {
  private final String type;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CRL(a2w.Hidden hidden) { type = null; }
  protected CRL(String type) { this.type = type; }
  public final String getType() { return type; }
  public abstract String toString();
  public abstract boolean isRevoked(Certificate cert);
}
