package a2w.jdk.security;

import java.security.PrivilegedAction;
import java.security.PrivilegedExceptionAction;

/** java.security.AccessController: as on Android (no SecurityManager), actions run directly and every check passes. */
public final class AccessController {
  private AccessController() {}

  public static <T> T doPrivileged(PrivilegedAction<T> action) { return action.run(); }
  public static <T> T doPrivilegedWithCombiner(PrivilegedAction<T> action) { return action.run(); }
  public static <T> T doPrivileged(PrivilegedAction<T> action, AccessControlContext context) { return action.run(); }

  public static <T> T doPrivileged(PrivilegedExceptionAction<T> action) throws PrivilegedActionException {
    try {
      return action.run();
    } catch (RuntimeException e) {
      throw e;
    } catch (Exception e) {
      throw new PrivilegedActionException(e);
    }
  }
  public static <T> T doPrivilegedWithCombiner(PrivilegedExceptionAction<T> action) throws PrivilegedActionException { return doPrivileged(action); }
  public static <T> T doPrivileged(PrivilegedExceptionAction<T> action, AccessControlContext context) throws PrivilegedActionException {
    return doPrivileged(action);
  }

  public static AccessControlContext getContext() { return new AccessControlContext(null); }
  public static void checkPermission(java.security.Permission perm) throws java.security.AccessControlException { }
}
