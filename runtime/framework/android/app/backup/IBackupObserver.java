// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IBackupObserver.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.backup;

import android.app.backup.BackupProgress;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IBackupObserver extends android.os.IInterface {
  void onUpdate(String currentPackage, BackupProgress backupProgress) throws RemoteException;
  void onResult(String target, int status) throws RemoteException;
  void backupFinished(int status) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IBackupObserver {
    public static final String DESCRIPTOR = "android.app.backup.IBackupObserver";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IBackupObserver asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IBackupObserver ? (IBackupObserver) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
