package a2w.jdk.lang;

/** java.lang.RuntimePermission: Android's legacy security model, where permission objects grant everything. */
public final class RuntimePermission extends a2w.jdk.security.BasicPermission {
  public RuntimePermission(java.lang.String name) { super(""); }
  public RuntimePermission(java.lang.String name, java.lang.String actions) { super("", ""); }
}
