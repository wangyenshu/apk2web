package a2w.jdk.io;

/** java.io.SerializablePermission: Android's legacy security model, where permission objects grant everything. */
public final class SerializablePermission extends a2w.jdk.security.BasicPermission {
  public SerializablePermission(java.lang.String name) { super(""); }
  public SerializablePermission(java.lang.String name, java.lang.String actions) { super("", ""); }
}
