package a2w.jdk.javax.net.ssl;

/** javax.net.ssl.SNIMatcher. */
public abstract class SNIMatcher {
  private final int type;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SNIMatcher(a2w.Hidden hidden) { type = 0; }

  protected SNIMatcher(int type) {
    if (type < 0) throw new IllegalArgumentException("Server name type cannot be less than zero");
    if (type > 255) throw new IllegalArgumentException("Server name type cannot be greater than 255");
    this.type = type;
  }
  public final int getType() { return type; }
  public abstract boolean matches(SNIServerName serverName);
}
