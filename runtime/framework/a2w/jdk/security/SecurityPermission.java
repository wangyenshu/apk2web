package a2w.jdk.security;

/** java.security.SecurityPermission: Android's legacy security model, where permission objects grant everything. */
public final class SecurityPermission extends a2w.jdk.security.BasicPermission {
  public SecurityPermission(java.lang.String name) { super(""); }
  public SecurityPermission(java.lang.String name, java.lang.String actions) { super("", ""); }
}
