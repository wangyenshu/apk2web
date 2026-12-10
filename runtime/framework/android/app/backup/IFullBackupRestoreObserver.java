// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IFullBackupRestoreObserver.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.backup;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IFullBackupRestoreObserver extends android.os.IInterface {
  void onStartBackup() throws RemoteException;
  void onBackupPackage(String name) throws RemoteException;
  void onEndBackup() throws RemoteException;
  void onStartRestore() throws RemoteException;
  void onRestorePackage(String name) throws RemoteException;
  void onEndRestore() throws RemoteException;
  void onTimeout() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IFullBackupRestoreObserver {
    public static final String DESCRIPTOR = "android.app.backup.IFullBackupRestoreObserver";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IFullBackupRestoreObserver asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IFullBackupRestoreObserver ? (IFullBackupRestoreObserver) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
