package a2w.jdk.security;

import a2w.jdk.NoSuchAlgorithmException;
import java.security.Permission;
import java.util.Enumeration;

/** java.security.Policy: as on Android (no SecurityManager), there is no policy and every permission is implied. */
public abstract class Policy {
  public static final PermissionCollection UNSUPPORTED_EMPTY_COLLECTION = new UnsupportedEmptyCollection();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Policy(a2w.Hidden hidden) { }
  public Policy() { }

  public static Policy getPolicy() throws SecurityException { return null; }
  public static void setPolicy(Policy p) { }
  public static Policy getInstance(String type, Policy.Parameters params) throws NoSuchAlgorithmException { return null; }
  public static Policy getInstance(String type, Policy.Parameters params, String provider) throws NoSuchProviderException, NoSuchAlgorithmException {
    return null;
  }
  public static Policy getInstance(String type, Policy.Parameters params, Provider provider) throws NoSuchAlgorithmException { return null; }
  public Provider getProvider() { return null; }
  public String getType() { return null; }
  public Policy.Parameters getParameters() { return null; }
  public PermissionCollection getPermissions(CodeSource codesource) { return null; }
  public PermissionCollection getPermissions(ProtectionDomain domain) { return null; }
  public boolean implies(ProtectionDomain domain, Permission permission) { return true; }
  public void refresh() { }

  public static interface Parameters { }

  private static final class UnsupportedEmptyCollection extends PermissionCollection {
    public void add(Permission permission) { }
    public boolean implies(Permission permission) { return true; }
    public Enumeration<Permission> elements() { return null; }
  }
}
