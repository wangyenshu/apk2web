package a2w.jdk.javax.security.auth;

/** javax.security.auth.AuthPermission: Android's legacy security model, where permission objects grant everything. */
public final class AuthPermission extends a2w.jdk.security.BasicPermission {
  public AuthPermission(java.lang.String name) { super(""); }
  public AuthPermission(java.lang.String name, java.lang.String actions) { super("", ""); }
}
