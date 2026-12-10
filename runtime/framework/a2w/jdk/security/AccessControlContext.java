package a2w.jdk.security;

/** java.security.AccessControlContext: as on Android (no SecurityManager), it grants everything. */
public final class AccessControlContext {
  private final DomainCombiner combiner;
  public AccessControlContext(ProtectionDomain[] context) { combiner = null; }
  public AccessControlContext(AccessControlContext acc, DomainCombiner combiner) { this.combiner = null; }
  public DomainCombiner getDomainCombiner() { return combiner; }
  public void checkPermission(java.security.Permission perm) throws java.security.AccessControlException { }
}
