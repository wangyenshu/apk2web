// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/os/IRemoteCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.os;

import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IRemoteCallback extends android.os.IInterface {
  void sendResult(Bundle data) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IRemoteCallback {
    public static final String DESCRIPTOR = "android.os.IRemoteCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IRemoteCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IRemoteCallback ? (IRemoteCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
