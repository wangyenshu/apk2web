package a2w.jdk.security;

/** java.security.PolicySpi */
public abstract class PolicySpi {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PolicySpi(a2w.Hidden hidden) { }
  public PolicySpi() { }
  protected abstract boolean engineImplies(ProtectionDomain domain, java.security.Permission permission);
  protected void engineRefresh() { }
  protected PermissionCollection engineGetPermissions(CodeSource codesource) { return Policy.UNSUPPORTED_EMPTY_COLLECTION; }
  protected PermissionCollection engineGetPermissions(ProtectionDomain domain) { return Policy.UNSUPPORTED_EMPTY_COLLECTION; }
}
