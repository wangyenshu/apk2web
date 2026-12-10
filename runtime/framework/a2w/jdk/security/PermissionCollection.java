package a2w.jdk.security;

import java.security.Permission;
import java.util.Enumeration;

/** java.security.PermissionCollection: legacy security, which Android doesn't enforce (always read-only). */
public abstract class PermissionCollection implements java.io.Serializable {
  private static final long serialVersionUID = -6727011328946861783L;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PermissionCollection(a2w.Hidden hidden) { }
  public PermissionCollection() { }
  public abstract void add(Permission permission);
  public abstract boolean implies(Permission permission);
  public abstract Enumeration<Permission> elements();
  public void setReadOnly() { }
  public boolean isReadOnly() { return true; }
}
