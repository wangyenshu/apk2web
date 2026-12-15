// Ported from AOSP platform/packages/modules/AdServices@563c71466805 sdksandbox/framework/java/android/app/sdksandbox/ILoadSdkCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.sdksandbox;

import android.app.sdksandbox.LoadSdkException;
import android.app.sdksandbox.SandboxLatencyInfo;
import android.app.sdksandbox.SandboxedSdk;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ILoadSdkCallback extends android.os.IInterface {
  void onLoadSdkSuccess(SandboxedSdk sandboxedSdkParcel, SandboxLatencyInfo sandboxLatencyInfo) throws RemoteException;
  void onLoadSdkFailure(LoadSdkException exception, SandboxLatencyInfo sandboxLatencyInfo) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ILoadSdkCallback {
    public static final String DESCRIPTOR = "android.app.sdksandbox.ILoadSdkCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ILoadSdkCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ILoadSdkCallback ? (ILoadSdkCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
