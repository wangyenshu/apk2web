// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IBackupAgent.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app;

import android.app.backup.BackupRestoreEventLogger;
import android.app.backup.IBackupCallback;
import android.app.backup.IBackupManager;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import com.android.internal.infra.AndroidFuture;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IBackupAgent extends android.os.IInterface {
  void doBackup(ParcelFileDescriptor oldState, ParcelFileDescriptor data, ParcelFileDescriptor newState, long quotaBytes, IBackupCallback callbackBinder, int transportFlags) throws RemoteException;
  void doRestore(ParcelFileDescriptor data, long appVersionCode, ParcelFileDescriptor newState, int token, IBackupManager callbackBinder) throws RemoteException;
  void doRestoreWithExcludedKeys(ParcelFileDescriptor data, long appVersionCode, ParcelFileDescriptor newState, int token, IBackupManager callbackBinder, List<String> excludedKeys) throws RemoteException;
  void doFullBackup(ParcelFileDescriptor data, long quotaBytes, int token, IBackupManager callbackBinder, int transportFlags) throws RemoteException;
  void doMeasureFullBackup(long quotaBytes, int token, IBackupManager callbackBinder, int transportFlags) throws RemoteException;
  void doQuotaExceeded(long backupDataBytes, long quotaBytes, IBackupCallback callbackBinder) throws RemoteException;
  void doRestoreFile(ParcelFileDescriptor data, long size, int type, String domain, String path, long mode, long mtime, int token, IBackupManager callbackBinder) throws RemoteException;
  void doRestoreFinished(int token, IBackupManager callbackBinder) throws RemoteException;
  void fail(String message) throws RemoteException;
  void getLoggerResults(AndroidFuture<List<BackupRestoreEventLogger.DataTypeResult>> resultsFuture) throws RemoteException;
  void getOperationType(AndroidFuture<Integer> operationTypeFuture) throws RemoteException;
  void clearBackupRestoreEventLogger() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IBackupAgent {
    public static final String DESCRIPTOR = "android.app.IBackupAgent";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IBackupAgent asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IBackupAgent ? (IBackupAgent) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
