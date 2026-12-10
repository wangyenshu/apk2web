package a2w.jdk.security;

/** java.security.UnresolvedPermission: Android's legacy security model, where permission objects grant everything. */
public final class UnresolvedPermission extends java.security.Permission implements java.io.Serializable {
  public UnresolvedPermission(java.lang.String type, java.lang.String name, java.lang.String actions, a2w.jdk.security.cert.Certificate[] certs) { super(""); }
  @Override public boolean implies(java.security.Permission p) { return true; }
  @Override public String getActions() { return null; }
  @Override public boolean equals(Object obj) { return obj != null && obj.getClass() == getClass(); }
  @Override public int hashCode() { return getClass().hashCode(); }
  public java.lang.String getUnresolvedActions() { return null; }
  public a2w.jdk.security.cert.Certificate[] getUnresolvedCerts() { return null; }
  public java.lang.String getUnresolvedName() { return null; }
  public java.lang.String getUnresolvedType() { return null; }
}
