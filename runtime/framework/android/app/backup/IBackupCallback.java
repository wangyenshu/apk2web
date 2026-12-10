// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IBackupCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.backup;

import android.app.backup.IBackupManager;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IBackupCallback extends android.os.IInterface {
  void operationComplete(long result) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IBackupCallback {
    public static final String DESCRIPTOR = "android.app.backup.IBackupCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IBackupCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IBackupCallback ? (IBackupCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
