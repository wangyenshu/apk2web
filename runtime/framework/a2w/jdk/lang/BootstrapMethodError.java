package a2w.jdk.lang;

/** java.lang.BootstrapMethodError: an invokedynamic call site's bootstrap method failed. */
public class BootstrapMethodError extends LinkageError {
  private static final long serialVersionUID = 292L;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public BootstrapMethodError(a2w.Hidden hidden) { super(); }
  public BootstrapMethodError() { super(); }
  public BootstrapMethodError(String s) { super(s); }
  public BootstrapMethodError(String s, Throwable cause) { super(s, cause); }
  public BootstrapMethodError(Throwable cause) {
    super(cause == null ? null : cause.toString());
    initCause(cause);
  }
}
