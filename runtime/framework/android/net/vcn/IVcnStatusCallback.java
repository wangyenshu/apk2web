// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/net/vcn/IVcnStatusCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.vcn;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IVcnStatusCallback extends android.os.IInterface {
  void onVcnStatusChanged(int statusCode) throws RemoteException;
  void onGatewayConnectionError(String gatewayConnectionName, int errorCode, String exceptionClass, String exceptionMessage) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IVcnStatusCallback {
    public static final String DESCRIPTOR = "android.net.vcn.IVcnStatusCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IVcnStatusCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IVcnStatusCallback ? (IVcnStatusCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
