// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/service/controls/IControlsSubscription.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.controls;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IControlsSubscription extends android.os.IInterface {
  void request(long n) throws RemoteException;
  void cancel() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IControlsSubscription {
    public static final String DESCRIPTOR = "android.service.controls.IControlsSubscription";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IControlsSubscription asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IControlsSubscription ? (IControlsSubscription) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
