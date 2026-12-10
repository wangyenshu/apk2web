// Ported from AOSP platform/packages/modules/AppSearch@5776d8d321cc framework/java/android/app/appsearch/aidl/IAppSearchResultCallback.aidl (Apache License 2.0):
// the AIDL interface as Java, for in-process binders (Stub.asInterface returns the local object).

package android.app.appsearch.aidl;

import android.os.RemoteException;

/** @hide */
public interface IAppSearchResultCallback extends android.os.IInterface {
  void onResult(AppSearchResultParcel resultParcel) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IAppSearchResultCallback {
    public static final String DESCRIPTOR = "android.app.appsearch.aidl.IAppSearchResultCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IAppSearchResultCallback asInterface(android.os.IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IAppSearchResultCallback ? (IAppSearchResultCallback) i : null;
    }
    @Override public android.os.IBinder asBinder() { return this; }
  }
}
