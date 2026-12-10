// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IRestoreObserver.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.backup;

import android.app.backup.RestoreSet;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IRestoreObserver extends android.os.IInterface {
  void restoreSetsAvailable(RestoreSet[] result) throws RemoteException;
  void restoreStarting(int numPackages) throws RemoteException;
  void onUpdate(int nowBeingRestored, String curentPackage) throws RemoteException;
  void restoreFinished(int error) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IRestoreObserver {
    public static final String DESCRIPTOR = "android.app.backup.IRestoreObserver";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IRestoreObserver asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IRestoreObserver ? (IRestoreObserver) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
