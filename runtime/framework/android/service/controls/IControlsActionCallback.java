// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/service/controls/IControlsActionCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.controls;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IControlsActionCallback extends android.os.IInterface {
  void accept(IBinder token, String controlId, int response) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IControlsActionCallback {
    public static final String DESCRIPTOR = "android.service.controls.IControlsActionCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IControlsActionCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IControlsActionCallback ? (IControlsActionCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
