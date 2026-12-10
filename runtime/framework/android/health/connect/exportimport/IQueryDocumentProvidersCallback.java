// Ported from AOSP platform/packages/modules/HealthFitness@37f52da6d15b framework/java/android/health/connect/exportimport/IQueryDocumentProvidersCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.health.connect.exportimport;

import android.health.connect.aidl.HealthConnectExceptionParcel;
import android.health.connect.exportimport.ExportImportDocumentProvider;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IQueryDocumentProvidersCallback extends android.os.IInterface {
  void onResult(List<ExportImportDocumentProvider> providers) throws RemoteException;
  void onError(HealthConnectExceptionParcel exception) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IQueryDocumentProvidersCallback {
    public static final String DESCRIPTOR = "android.health.connect.exportimport.IQueryDocumentProvidersCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IQueryDocumentProvidersCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IQueryDocumentProvidersCallback ? (IQueryDocumentProvidersCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
