// Ported from AOSP platform/packages/modules/AdServices@563c71466805 sdksandbox/framework/java/android/app/sdksandbox/ISharedPreferencesSyncCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.sdksandbox;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ISharedPreferencesSyncCallback extends android.os.IInterface {
  int SANDBOX_NOT_AVAILABLE = 1;
  int PREFERENCES_SYNC_INTERNAL_ERROR = 2;
  void onSandboxStart() throws RemoteException;
  void onError(int errorCode, String errorMsg) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ISharedPreferencesSyncCallback {
    public static final String DESCRIPTOR = "android.app.sdksandbox.ISharedPreferencesSyncCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ISharedPreferencesSyncCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ISharedPreferencesSyncCallback ? (ISharedPreferencesSyncCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
