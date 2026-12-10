// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IStatusBarNotificationHolder.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.notification;

import android.os.IBinder;
import android.os.RemoteException;
import android.service.notification.StatusBarNotification;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IStatusBarNotificationHolder extends android.os.IInterface {
  StatusBarNotification get() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IStatusBarNotificationHolder {
    public static final String DESCRIPTOR = "android.service.notification.IStatusBarNotificationHolder";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IStatusBarNotificationHolder asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IStatusBarNotificationHolder ? (IStatusBarNotificationHolder) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
