package a2w.jdk.security;

import java.security.Permission;
import java.util.Enumeration;

/** java.security.Permissions: as on Android, holds nothing and implies everything. */
public final class Permissions extends PermissionCollection implements java.io.Serializable {
  private static final long serialVersionUID = 4858622370623524688L;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Permissions(a2w.Hidden hidden) { }
  public Permissions() { }
  public void add(Permission permission) { }
  public boolean implies(Permission permission) { return true; }
  public Enumeration<Permission> elements() { return null; }
}
