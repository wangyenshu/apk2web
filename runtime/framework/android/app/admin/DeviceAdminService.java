package android.app.admin;

/** The service a device or profile owner keeps running; the system binds it (here: only the app itself). */
public class DeviceAdminService extends android.app.Service {
  private final android.os.Binder mBinder = new android.os.Binder();
  public DeviceAdminService() {}
  @Override public final android.os.IBinder onBind(android.content.Intent intent) { return mBinder; }
}
