// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/service/dreams/IDreamService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.dreams;

import android.os.IBinder;
import android.os.IRemoteCallback;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IDreamService extends android.os.IInterface {
  void attach(IBinder windowToken, boolean canDoze, boolean isPreviewMode, IRemoteCallback started) throws RemoteException;
  void detach() throws RemoteException;
  void wakeUp() throws RemoteException;
  void comeToFront() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IDreamService {
    public static final String DESCRIPTOR = "android.service.dreams.IDreamService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IDreamService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IDreamService ? (IDreamService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
