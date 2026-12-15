// Ported from AOSP platform/packages/modules/AdServices@563c71466805 sdksandbox/framework/java/android/app/sdksandbox/IRequestSurfacePackageCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.sdksandbox;

import android.app.sdksandbox.SandboxLatencyInfo;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.view.SurfaceControlViewHost.SurfacePackage;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IRequestSurfacePackageCallback extends android.os.IInterface {
  void onSurfacePackageReady(SurfacePackage surfacePackage, int surfacePackageId, Bundle params, SandboxLatencyInfo sandboxLatencyInfo) throws RemoteException;
  void onSurfacePackageError(int errorCode, String errorMsg, SandboxLatencyInfo sandboxLatencyInfo) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IRequestSurfacePackageCallback {
    public static final String DESCRIPTOR = "android.app.sdksandbox.IRequestSurfacePackageCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IRequestSurfacePackageCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IRequestSurfacePackageCallback ? (IRequestSurfacePackageCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
