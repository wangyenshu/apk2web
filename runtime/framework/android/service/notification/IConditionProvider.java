// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IConditionProvider.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.notification;

import android.net.Uri;
import android.os.IBinder;
import android.os.RemoteException;
import android.service.notification.Condition;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IConditionProvider extends android.os.IInterface {
  void onConnected() throws RemoteException;
  void onSubscribe(Uri conditionId) throws RemoteException;
  void onUnsubscribe(Uri conditionId) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IConditionProvider {
    public static final String DESCRIPTOR = "android.service.notification.IConditionProvider";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IConditionProvider asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IConditionProvider ? (IConditionProvider) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
