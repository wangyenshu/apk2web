package a2w.jdk.security;

/** java.security.BasicPermission: Android's legacy security model, where permission objects grant everything. */
public abstract class BasicPermission extends java.security.Permission implements java.io.Serializable {
  public BasicPermission(String name) { super(""); }
  public BasicPermission(String name, String actions) { super(""); }
  @Override public boolean implies(java.security.Permission p) { return true; }
  @Override public String getActions() { return ""; }
  @Override public boolean equals(Object obj) { return obj != null && obj.getClass() == getClass(); }
  @Override public int hashCode() { return getClass().hashCode(); }
}
