package a2w.jdk.javax.security.auth.callback;

/** javax.security.auth.callback.UnsupportedCallbackException */
public class UnsupportedCallbackException extends Exception {
  private static final long serialVersionUID = -6873556327655666839L;
  private final Callback callback;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public UnsupportedCallbackException(a2w.Hidden hidden) { callback = null; }
  public UnsupportedCallbackException(Callback callback) { this.callback = callback; }
  public UnsupportedCallbackException(Callback callback, String msg) { super(msg); this.callback = callback; }
  public Callback getCallback() { return callback; }
}
