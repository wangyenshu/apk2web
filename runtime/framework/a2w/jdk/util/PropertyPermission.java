package a2w.jdk.util;

/** java.util.PropertyPermission: Android's legacy security model, where permission objects grant everything. */
public final class PropertyPermission extends a2w.jdk.security.BasicPermission {
  public PropertyPermission(java.lang.String name, java.lang.String actions) { super("", ""); }
}
