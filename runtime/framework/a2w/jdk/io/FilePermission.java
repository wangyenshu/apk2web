package a2w.jdk.io;

/** java.io.FilePermission: Android's legacy security model, where permission objects grant everything. */
public final class FilePermission extends java.security.Permission implements java.io.Serializable {
  public FilePermission(java.lang.String path, java.lang.String actions) { super(""); }
  @Override public boolean implies(java.security.Permission p) { return true; }
  @Override public String getActions() { return null; }
  @Override public boolean equals(Object obj) { return obj != null && obj.getClass() == getClass(); }
  @Override public int hashCode() { return getClass().hashCode(); }
}
