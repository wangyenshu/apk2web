// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/service/controls/IControlsSubscriber.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.controls;

import android.os.IBinder;
import android.os.RemoteException;
import android.service.controls.Control;
import android.service.controls.IControlsSubscription;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IControlsSubscriber extends android.os.IInterface {
  void onSubscribe(IBinder token, IControlsSubscription cs) throws RemoteException;
  void onNext(IBinder token, Control c) throws RemoteException;
  void onError(IBinder token, String s) throws RemoteException;
  void onComplete(IBinder token) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IControlsSubscriber {
    public static final String DESCRIPTOR = "android.service.controls.IControlsSubscriber";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IControlsSubscriber asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IControlsSubscriber ? (IControlsSubscriber) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
