// Ported from AOSP platform/packages/modules/AppSearch@5776d8d321cc framework/java/android/app/appsearch/aidl/IAppFunctionService.aidl (Apache License 2.0):
// the AIDL interface as Java, for in-process binders (Stub.asInterface returns the local object).

package android.app.appsearch.aidl;

import android.os.RemoteException;

/** @hide */
public interface IAppFunctionService extends android.os.IInterface {
  void executeAppFunction(android.app.appsearch.functions.ExecuteAppFunctionRequest request, IAppSearchResultCallback callback) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IAppFunctionService {
    public static final String DESCRIPTOR = "android.app.appsearch.aidl.IAppFunctionService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IAppFunctionService asInterface(android.os.IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IAppFunctionService ? (IAppFunctionService) i : null;
    }
    @Override public android.os.IBinder asBinder() { return this; }
  }
}
