// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IRestoreSession.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.backup;

import android.app.backup.IBackupManagerMonitor;
import android.app.backup.IRestoreObserver;
import android.app.backup.RestoreSet;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IRestoreSession extends android.os.IInterface {
  int getAvailableRestoreSets(IRestoreObserver observer, IBackupManagerMonitor monitor) throws RemoteException;
  int restoreAll(long token, IRestoreObserver observer, IBackupManagerMonitor monitor) throws RemoteException;
  int restorePackages(long token, IRestoreObserver observer, String[] packages, IBackupManagerMonitor monitor) throws RemoteException;
  int restorePackage(String packageName, IRestoreObserver observer, IBackupManagerMonitor monitor) throws RemoteException;
  void endRestoreSession() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IRestoreSession {
    public static final String DESCRIPTOR = "android.app.backup.IRestoreSession";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IRestoreSession asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IRestoreSession ? (IRestoreSession) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
