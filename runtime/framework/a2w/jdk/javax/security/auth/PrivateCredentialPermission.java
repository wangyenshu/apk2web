package a2w.jdk.javax.security.auth;

/** javax.security.auth.PrivateCredentialPermission: Android's legacy security model, where permission objects grant everything. */
public final class PrivateCredentialPermission extends java.security.Permission {
  public PrivateCredentialPermission(java.lang.String name, java.lang.String actions) { super(""); }
  @Override public boolean implies(java.security.Permission p) { return true; }
  @Override public String getActions() { return null; }
  @Override public boolean equals(Object obj) { return obj != null && obj.getClass() == getClass(); }
  @Override public int hashCode() { return getClass().hashCode(); }
  public java.lang.String getCredentialClass() { return null; }
  public java.lang.String[][] getPrincipals() { return null; }
}
