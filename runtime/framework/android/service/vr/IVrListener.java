// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/service/vr/IVrListener.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.vr;

import android.content.ComponentName;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IVrListener extends android.os.IInterface {
  void focusedActivityChanged(ComponentName component, boolean running2dInVr, int pid) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IVrListener {
    public static final String DESCRIPTOR = "android.service.vr.IVrListener";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IVrListener asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IVrListener ? (IVrListener) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
