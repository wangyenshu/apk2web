package a2w.jdk.security;

/** java.security.AllPermission: Android's legacy security model, where permission objects grant everything. */
public final class AllPermission extends java.security.Permission {
  public AllPermission() { super(""); }
  public AllPermission(java.lang.String name, java.lang.String actions) { super(""); }
  @Override public boolean implies(java.security.Permission p) { return true; }
  @Override public String getActions() { return null; }
  @Override public boolean equals(Object obj) { return obj != null && obj.getClass() == getClass(); }
  @Override public int hashCode() { return getClass().hashCode(); }
}
