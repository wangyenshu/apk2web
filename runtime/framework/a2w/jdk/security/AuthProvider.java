package a2w.jdk.security;

/** java.security.AuthProvider */
public abstract class AuthProvider extends Provider {
  private static final long serialVersionUID = 4197859053084546461L;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AuthProvider(a2w.Hidden hidden) { super(hidden); }
  protected AuthProvider(String name, double version, String info) { super(name, version, info); }
  public abstract void login(a2w.jdk.javax.security.auth.Subject subject, a2w.jdk.javax.security.auth.callback.CallbackHandler handler)
      throws a2w.jdk.javax.security.auth.login.LoginException;
  public abstract void logout() throws a2w.jdk.javax.security.auth.login.LoginException;
  public abstract void setCallbackHandler(a2w.jdk.javax.security.auth.callback.CallbackHandler handler);
}
