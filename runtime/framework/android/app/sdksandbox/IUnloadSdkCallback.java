// Ported from AOSP platform/packages/modules/AdServices@563c71466805 sdksandbox/framework/java/android/app/sdksandbox/IUnloadSdkCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.sdksandbox;

import android.app.sdksandbox.SandboxLatencyInfo;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IUnloadSdkCallback extends android.os.IInterface {
  void onUnloadSdk(SandboxLatencyInfo sandboxLatencyInfo) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IUnloadSdkCallback {
    public static final String DESCRIPTOR = "android.app.sdksandbox.IUnloadSdkCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IUnloadSdkCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IUnloadSdkCallback ? (IUnloadSdkCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
