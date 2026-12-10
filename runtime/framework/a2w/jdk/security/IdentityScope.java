package a2w.jdk.security;

import java.util.Enumeration;

/** java.security.IdentityScope (deprecated): there is no system scope unless one is set. */
@Deprecated
public abstract class IdentityScope extends Identity {
  private static final long serialVersionUID = -2337346281189773310L;
  private static IdentityScope scope;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public IdentityScope(a2w.Hidden hidden) { super(hidden); }
  protected IdentityScope() { this("restoring..."); }
  public IdentityScope(String name) { super(name); }
  public IdentityScope(String name, IdentityScope scope) throws KeyManagementException { super(name, scope); }

  public static IdentityScope getSystemScope() { return scope; }
  protected static void setSystemScope(IdentityScope scope) { IdentityScope.scope = scope; }

  public abstract int size();
  public abstract Identity getIdentity(String name);
  public Identity getIdentity(Principal principal) { return getIdentity(principal.getName()); }
  public abstract Identity getIdentity(PublicKey key);
  public abstract void addIdentity(Identity identity) throws KeyManagementException;
  public abstract void removeIdentity(Identity identity) throws KeyManagementException;
  public abstract Enumeration<Identity> identities();
  public String toString() { return super.toString() + "[" + size() + "]"; }
}
