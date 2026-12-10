// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IBlobStoreSession.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.blob;

import android.app.blob.IBlobCommitCallback;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IBlobStoreSession extends android.os.IInterface {
  ParcelFileDescriptor openWrite(long offsetBytes, long lengthBytes) throws RemoteException;
  ParcelFileDescriptor openRead() throws RemoteException;
  void allowPackageAccess(String packageName, byte[] certificate) throws RemoteException;
  void allowSameSignatureAccess() throws RemoteException;
  void allowPublicAccess() throws RemoteException;
  boolean isPackageAccessAllowed(String packageName, byte[] certificate) throws RemoteException;
  boolean isSameSignatureAccessAllowed() throws RemoteException;
  boolean isPublicAccessAllowed() throws RemoteException;
  long getSize() throws RemoteException;
  void close() throws RemoteException;
  void abandon() throws RemoteException;
  void commit(IBlobCommitCallback callback) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IBlobStoreSession {
    public static final String DESCRIPTOR = "android.app.blob.IBlobStoreSession";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IBlobStoreSession asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IBlobStoreSession ? (IBlobStoreSession) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
