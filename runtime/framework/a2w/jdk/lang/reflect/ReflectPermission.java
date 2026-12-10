package a2w.jdk.lang.reflect;

/** java.lang.reflect.ReflectPermission: Android's legacy security model, where permission objects grant everything. */
public final class ReflectPermission extends a2w.jdk.security.BasicPermission {
  public ReflectPermission(java.lang.String name) { super(""); }
  public ReflectPermission(java.lang.String name, java.lang.String actions) { super("", ""); }
}
