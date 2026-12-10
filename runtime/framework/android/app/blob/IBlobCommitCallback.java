// Ported from AOSP platform/frameworks/base@cc8bb19595c6 IBlobCommitCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.app.blob;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IBlobCommitCallback extends android.os.IInterface {
  void onResult(int result) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IBlobCommitCallback {
    public static final String DESCRIPTOR = "android.app.blob.IBlobCommitCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IBlobCommitCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IBlobCommitCallback ? (IBlobCommitCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
