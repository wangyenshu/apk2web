// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/service/controls/IControlsProvider.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.controls;

import android.os.IBinder;
import android.os.RemoteException;
import android.service.controls.IControlsActionCallback;
import android.service.controls.IControlsSubscriber;
import android.service.controls.actions.ControlActionWrapper;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IControlsProvider extends android.os.IInterface {
  void load(IControlsSubscriber subscriber) throws RemoteException;
  void loadSuggested(IControlsSubscriber subscriber) throws RemoteException;
  void subscribe(List<String> controlIds, IControlsSubscriber subscriber) throws RemoteException;
  void action(String controlId, ControlActionWrapper action, IControlsActionCallback cb) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IControlsProvider {
    public static final String DESCRIPTOR = "android.service.controls.IControlsProvider";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IControlsProvider asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IControlsProvider ? (IControlsProvider) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
