// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IClearCredentialStateCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.credentials;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IClearCredentialStateCallback extends android.os.IInterface {
  void onSuccess() throws RemoteException;
  void onError(String errorType, String message) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IClearCredentialStateCallback {
    public static final String DESCRIPTOR = "android.credentials.IClearCredentialStateCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IClearCredentialStateCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IClearCredentialStateCallback ? (IClearCredentialStateCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
