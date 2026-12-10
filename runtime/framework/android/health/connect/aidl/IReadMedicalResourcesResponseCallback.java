// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/aidl/IReadMedicalResourcesResponseCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.health.connect.aidl;

import android.health.connect.ReadMedicalResourcesResponse;
import android.health.connect.aidl.HealthConnectExceptionParcel;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IReadMedicalResourcesResponseCallback extends android.os.IInterface {
  void onResult(ReadMedicalResourcesResponse parcel) throws RemoteException;
  void onError(HealthConnectExceptionParcel exception) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IReadMedicalResourcesResponseCallback {
    public static final String DESCRIPTOR = "android.health.connect.aidl.IReadMedicalResourcesResponseCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IReadMedicalResourcesResponseCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IReadMedicalResourcesResponseCallback ? (IReadMedicalResourcesResponseCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
