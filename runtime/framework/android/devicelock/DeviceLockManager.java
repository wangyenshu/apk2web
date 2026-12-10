// From the Android SDK's declaration (tools/genapi.sh), moved here and written after the DeviceLock module's
// DeviceLockManager (platform/packages/modules/DeviceLock, Apache License 2.0), with its service's state in process.
package android.devicelock;

import android.os.OutcomeReceiver;
import java.util.Map;
import java.util.concurrent.Executor;

/**
 * The device lock controller's interface. Locking and unlocking, and asking whether the device is locked or for its
 * id, need MANAGE_DEVICE_LOCK_STATE (else the callback hears a SecurityException); the lock state is kept in the
 * secure setting "a2w_device_locked". The page's device has no IMEI or MEID, so its id is not available. The kiosk
 * apps are the holders of the financed device kiosk role.
 */
public final class DeviceLockManager {
  public static final int DEVICE_LOCK_ROLE_FINANCING = 0;
  private static final String PERMISSION = "android.permission.MANAGE_DEVICE_LOCK_STATE";
  private static final String ROLE_KIOSK = "android.app.role.FINANCED_DEVICE_KIOSK";
  private static final String SETTING = "a2w_device_locked";
  private final android.content.Context mContext;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DeviceLockManager(a2w.Hidden hidden) { this((android.content.Context) null); }
  /** (runtime) the manager of a context */
  public DeviceLockManager(android.content.Context context) { mContext = context; }

  private android.content.Context ctx() { return mContext != null ? mContext : a2w.ActivityThread.application(); }

  private boolean allowed(Executor executor, OutcomeReceiver<?, Exception> callback) {
    java.util.Objects.requireNonNull(executor);
    java.util.Objects.requireNonNull(callback);
    if (ctx().checkSelfPermission(PERMISSION) == android.content.pm.PackageManager.PERMISSION_GRANTED) return true;
    executor.execute(() -> callback.onError(new SecurityException("Caller does not have required permission " + PERMISSION)));
    return false;
  }

  private void setLocked(boolean locked) {
    android.provider.Settings.runAsSystem(() -> android.provider.Settings.Secure.putInt(ctx().getContentResolver(), SETTING, locked ? 1 : 0));
  }

  public void lockDevice(Executor executor, OutcomeReceiver<Void, Exception> callback) {
    if (!allowed(executor, callback)) return;
    setLocked(true);
    executor.execute(() -> callback.onResult(null));
  }

  public void unlockDevice(Executor executor, OutcomeReceiver<Void, Exception> callback) {
    if (!allowed(executor, callback)) return;
    setLocked(false);
    executor.execute(() -> callback.onResult(null));
  }

  public void isDeviceLocked(Executor executor, OutcomeReceiver<Boolean, Exception> callback) {
    if (!allowed(executor, callback)) return;
    boolean locked = android.provider.Settings.Secure.getInt(ctx().getContentResolver(), SETTING, 0) != 0;
    executor.execute(() -> callback.onResult(locked));
  }

  /** the device has no IMEI or MEID to register */
  public void getDeviceId(Executor executor, OutcomeReceiver<DeviceId, Exception> callback) {
    if (!allowed(executor, callback)) return;
    executor.execute(() -> callback.onError(new Exception("Cannot get device id (empty)")));
  }

  /** the kiosk app of each device lock role: the financed device kiosk role's holder, if any */
  public void getKioskApps(Executor executor, OutcomeReceiver<Map<Integer, String>, Exception> callback) {
    java.util.Objects.requireNonNull(executor);
    java.util.Objects.requireNonNull(callback);
    android.util.ArrayMap<Integer, String> apps = new android.util.ArrayMap<>();
    try {
      android.app.role.RoleManager rm = ctx().getSystemService(android.app.role.RoleManager.class);
      if (rm != null && rm.isRoleHeld(ROLE_KIOSK)) apps.put(DEVICE_LOCK_ROLE_FINANCING, ctx().getPackageName());
    } catch (RuntimeException e) {
      // (no role manager: no kiosk apps)
    }
    executor.execute(() -> callback.onResult(apps));
  }
}
