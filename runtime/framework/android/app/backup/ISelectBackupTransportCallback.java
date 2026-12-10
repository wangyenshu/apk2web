// Ported from AOSP platform/frameworks/base@cc8bb19595c6 ISelectBackupTransportCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.backup;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ISelectBackupTransportCallback extends android.os.IInterface {
  void onSuccess(String transportName) throws RemoteException;
  void onFailure(int reason) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ISelectBackupTransportCallback {
    public static final String DESCRIPTOR = "android.app.backup.ISelectBackupTransportCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ISelectBackupTransportCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ISelectBackupTransportCallback ? (ISelectBackupTransportCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
