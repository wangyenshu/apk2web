// Ported from AOSP platform/packages/modules/AppSearch@5776d8d321cc framework/java/android/app/appsearch/aidl/IAppSearchObserverProxy.aidl (Apache License 2.0):
// the AIDL interface as Java, for in-process binders (Stub.asInterface returns the local object).

package android.app.appsearch.aidl;

import android.os.RemoteException;

/** @hide */
public interface IAppSearchObserverProxy extends android.os.IInterface {
  void onSchemaChanged(String packageName, String databaseName, java.util.List<String> changedSchemaNames) throws RemoteException;
  void onDocumentChanged(String packageName, String databaseName, String namespace, String schemaName, java.util.List<String> changedDocumentIds) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IAppSearchObserverProxy {
    public static final String DESCRIPTOR = "android.app.appsearch.aidl.IAppSearchObserverProxy";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IAppSearchObserverProxy asInterface(android.os.IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IAppSearchObserverProxy ? (IAppSearchObserverProxy) i : null;
    }
    @Override public android.os.IBinder asBinder() { return this; }
  }
}
