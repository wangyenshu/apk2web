// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IBeginCreateCredentialCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.credentials;

import android.os.IBinder;
import android.os.ICancellationSignal;
import android.os.RemoteException;
import android.service.credentials.BeginCreateCredentialResponse;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IBeginCreateCredentialCallback extends android.os.IInterface {
  void onSuccess(BeginCreateCredentialResponse request) throws RemoteException;
  void onFailure(String errorType, CharSequence message) throws RemoteException;
  void onCancellable(ICancellationSignal cancellation) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IBeginCreateCredentialCallback {
    public static final String DESCRIPTOR = "android.service.credentials.IBeginCreateCredentialCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IBeginCreateCredentialCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IBeginCreateCredentialCallback ? (IBeginCreateCredentialCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
