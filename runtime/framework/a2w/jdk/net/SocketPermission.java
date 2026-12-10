package a2w.jdk.net;

/** java.net.SocketPermission: Android's legacy security model, where permission objects grant everything. */
public final class SocketPermission extends java.security.Permission implements java.io.Serializable {
  public SocketPermission(String host, String action) { super(""); }
  @Override public boolean implies(java.security.Permission p) { return true; }
  @Override public String getActions() { return null; }
  @Override public boolean equals(Object obj) { return obj instanceof SocketPermission; }
  @Override public int hashCode() { return SocketPermission.class.hashCode(); }
}
