package android.content;

/**
 * (hidden) AOSP's PermissionChecker, for the framework code that checks a permission before delivering private data
 * (the microphone's, the camera's): here the app's permission state decides (every permission is granted unless
 * revoked, as for the app's own checks); data delivery has no app op bookkeeping to start or finish.
 */
public final class PermissionChecker {
  /** The permission is granted. */
  public static final int PERMISSION_GRANTED = 0;
  /** The permission is denied; the caller may still get data later (an app op the user may change). */
  public static final int PERMISSION_SOFT_DENIED = 1;
  /** The permission is denied. */
  public static final int PERMISSION_HARD_DENIED = 2;
  /** Constant when the PID for which we check permissions is unknown. */
  public static final int PID_UNKNOWN = -1;

  private PermissionChecker() {}

  private static int check(Context context, String permission, int pid, int uid) {
    return context.checkPermission(permission, pid, uid) == android.content.pm.PackageManager.PERMISSION_GRANTED
        ? PERMISSION_GRANTED : PERMISSION_HARD_DENIED;
  }
  private static int pid(AttributionSource a) { return a.getPid() != -1 ? a.getPid() : android.os.Process.myPid(); }

  public static int checkPermissionForDataDelivery(Context context, String permission, int pid, AttributionSource attributionSource, String message) {
    return check(context, permission, pid, attributionSource.getUid());
  }
  public static int checkPermissionForDataDelivery(Context context, String permission, int pid, AttributionSource attributionSource,
      String message, boolean startDataDelivery) {
    return check(context, permission, pid, attributionSource.getUid());
  }
  public static int checkPermissionAndStartDataDelivery(Context context, String permission, AttributionSource attributionSource, String message) {
    return check(context, permission, pid(attributionSource), attributionSource.getUid());
  }
  public static int checkPermissionForDataDelivery(Context context, String permission, int pid, int uid, String packageName,
      String attributionTag, String message) {
    return check(context, permission, pid, uid);
  }
  public static int checkPermissionForPreflight(Context context, String permission, AttributionSource attributionSource) {
    return check(context, permission, pid(attributionSource), attributionSource.getUid());
  }
  public static int checkPermissionForPreflight(Context context, String permission, int pid, int uid, String packageName) {
    return check(context, permission, pid, uid);
  }
  public static void finishDataDelivery(Context context, String op, AttributionSource attributionSource) {}
  public static int checkSelfPermissionForDataDelivery(Context context, String permission, String message) {
    return check(context, permission, android.os.Process.myPid(), android.os.Process.myUid());
  }
  public static int checkSelfPermissionForPreflight(Context context, String permission) {
    return check(context, permission, android.os.Process.myPid(), android.os.Process.myUid());
  }
  public static int checkCallingPermissionForDataDelivery(Context context, String permission, String callingPackageName,
      String callingAttributionTag, String message) {
    return check(context, permission, android.os.Binder.getCallingPid(), android.os.Binder.getCallingUid());
  }
  public static int checkCallingPermissionForPreflight(Context context, String permission, String packageName) {
    return check(context, permission, android.os.Binder.getCallingPid(), android.os.Binder.getCallingUid());
  }
  public static int checkCallingOrSelfPermissionForDataDelivery(Context context, String permission, String callingAttributionTag, String message) {
    return check(context, permission, android.os.Binder.getCallingPid(), android.os.Binder.getCallingUid());
  }
  public static int checkCallingOrSelfPermissionForPreflight(Context context, String permission) {
    return check(context, permission, android.os.Binder.getCallingPid(), android.os.Binder.getCallingUid());
  }
}
