package a2w.jdk.security;

import java.security.Permission;

/** java.security.ProtectionDomain: as on Android (no SecurityManager), an empty domain that implies everything. */
public class ProtectionDomain {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ProtectionDomain(a2w.Hidden hidden) { }
  public ProtectionDomain(CodeSource codesource, PermissionCollection permissions) { }
  public ProtectionDomain(CodeSource codesource, PermissionCollection permissions, ClassLoader classloader, Principal[] principals) { }
  public final CodeSource getCodeSource() { return null; }
  public final ClassLoader getClassLoader() { return null; }
  public final Principal[] getPrincipals() { return new Principal[0]; }
  public final PermissionCollection getPermissions() { return null; }
  public boolean implies(Permission permission) { return true; }
}
