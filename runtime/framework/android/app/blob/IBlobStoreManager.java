// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IBlobStoreManager.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.blob;

import android.app.blob.BlobHandle;
import android.app.blob.BlobInfo;
import android.app.blob.IBlobStoreSession;
import android.app.blob.LeaseInfo;
import android.os.IBinder;
import android.os.ParcelFileDescriptor;
import android.os.RemoteCallback;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IBlobStoreManager extends android.os.IInterface {
  long createSession(BlobHandle handle, String packageName) throws RemoteException;
  IBlobStoreSession openSession(long sessionId, String packageName) throws RemoteException;
  ParcelFileDescriptor openBlob(BlobHandle handle, String packageName) throws RemoteException;
  void abandonSession(long sessionId, String packageName) throws RemoteException;
  void acquireLease(BlobHandle handle, int descriptionResId, CharSequence description, long leaseTimeoutMillis, String packageName) throws RemoteException;
  void releaseLease(BlobHandle handle, String packageName) throws RemoteException;
  void releaseAllLeases(String packageName) throws RemoteException;
  long getRemainingLeaseQuotaBytes(String packageName) throws RemoteException;
  void waitForIdle(RemoteCallback callback) throws RemoteException;
  List<BlobInfo> queryBlobsForUser(int userId) throws RemoteException;
  void deleteBlob(long blobId) throws RemoteException;
  List<BlobHandle> getLeasedBlobs(String packageName) throws RemoteException;
  LeaseInfo getLeaseInfo(BlobHandle blobHandle, String packageName) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IBlobStoreManager {
    public static final String DESCRIPTOR = "android.app.blob.IBlobStoreManager";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IBlobStoreManager asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IBlobStoreManager ? (IBlobStoreManager) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
