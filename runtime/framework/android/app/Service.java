package android.app;

import android.content.*;
import android.os.IBinder;

public abstract class Service extends ContextWrapper implements ComponentCallbacks2 {
  public static final int STOP_FOREGROUND_DETACH = 2;
  public static final int STOP_FOREGROUND_LEGACY = 0;
  public static final int START_STICKY_COMPATIBILITY = 0, START_STICKY = 1, START_NOT_STICKY = 2, START_REDELIVER_INTENT = 3, START_CONTINUATION_MASK = 15,
      START_FLAG_REDELIVERY = 1, START_FLAG_RETRY = 2, STOP_FOREGROUND_REMOVE = 1;
  public Service() { super(null); }
  /** web: what ActivityThread does when it creates a service */
  public final void attachWeb(Context base) { attachBaseContext(base); }
  public final Application getApplication() { return a2w.ActivityThread.application(); }
  public void onCreate() {}
  @Deprecated public void onStart(Intent intent, int startId) {}
  public int onStartCommand(Intent intent, int flags, int startId) { onStart(intent, startId); return START_STICKY; }
  public void onDestroy() {}
  public void onConfigurationChanged(android.content.res.Configuration c) {}
  public void onLowMemory() {}
  public void onTrimMemory(int level) {}
  public abstract IBinder onBind(Intent intent);
  public boolean onUnbind(Intent intent) { return false; }
  public void onRebind(Intent intent) {}
  public void onTaskRemoved(Intent rootIntent) {}
  public final void stopSelf() { a2w.ActivityThread.stopSelf(this, -1); }
  public final void stopSelf(int startId) { a2w.ActivityThread.stopSelf(this, startId); }
  public final boolean stopSelfResult(int startId) { return a2w.ActivityThread.stopSelf(this, startId); }
  // ---- foreground: the service's notification is shown while it is a foreground service (as ActiveServices does)
  private int mForegroundId;
  private int mForegroundType;
  public final void startForeground(int id, Notification notification) {
    startForeground(id, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST);
  }
  public final void startForeground(int id, Notification notification, int foregroundServiceType) {
    if (id == 0) throw new IllegalArgumentException("Foreground service notification id must not be 0");
    if (notification == null) throw new NullPointerException("notification");
    if (getApplicationInfo().targetSdkVersion >= android.os.Build.VERSION_CODES.P
        && checkSelfPermission(android.Manifest.permission.FOREGROUND_SERVICE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
      throw new SecurityException("Permission Denial: startForeground from pid=" + android.os.Process.myPid() + ", uid="
          + android.os.Process.myUid() + " requires android.permission.FOREGROUND_SERVICE");
    }
    if (mForegroundId != 0 && mForegroundId != id) getSystemService(NotificationManager.class).cancel(mForegroundId);
    mForegroundId = id;
    mForegroundType = foregroundServiceType == android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST
        ? manifestForegroundTypes() : foregroundServiceType;
    notification.flags |= Notification.FLAG_FOREGROUND_SERVICE | Notification.FLAG_NO_CLEAR | Notification.FLAG_ONGOING_EVENT;
    getSystemService(NotificationManager.class).notify(id, notification);
  }
  private int manifestForegroundTypes() {
    try {
      android.content.pm.ServiceInfo si = getPackageManager().getServiceInfo(new ComponentName(this, getClass()), 0);
      return si != null ? si.getForegroundServiceType() : 0;
    } catch (Exception e) {
      return 0;
    }
  }
  @Deprecated public final void stopForeground(boolean removeNotification) {
    stopForeground(removeNotification ? STOP_FOREGROUND_REMOVE : STOP_FOREGROUND_LEGACY);
  }
  public final void stopForeground(int notificationBehavior) {
    if (mForegroundId != 0 && (notificationBehavior & STOP_FOREGROUND_REMOVE) != 0) {
      getSystemService(NotificationManager.class).cancel(mForegroundId);
    }
    mForegroundId = 0;
    mForegroundType = 0;
  }
  /** the types it runs as in the foreground (0 when it is not a foreground service) */
  public final int getForegroundServiceType() { return mForegroundId != 0 ? mForegroundType : 0; }
  /** @hide */
  public final boolean isForegroundService() { return mForegroundId != 0; }
  @Deprecated public final void setForeground(boolean isForeground) {}
  /** a time-limited foreground service ran out of time (API 34, 35) */
  public void onTimeout(int startId) {}
  public void onTimeout(int startId, int fgsType) {}
  /** the service's state for dumpsys (no dumpsys on the page; Service's default) */
  protected void dump(a2w.jdk.FileDescriptor fd, java.io.PrintWriter writer, String[] args) { writer.println("nothing to dump"); }
}
