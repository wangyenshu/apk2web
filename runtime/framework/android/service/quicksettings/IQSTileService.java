// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/service/quicksettings/IQSTileService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.quicksettings;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IQSTileService extends android.os.IInterface {
  void onTileAdded() throws RemoteException;
  void onTileRemoved() throws RemoteException;
  void onStartListening() throws RemoteException;
  void onStopListening() throws RemoteException;
  void onClick(IBinder wtoken) throws RemoteException;
  void onUnlockComplete() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IQSTileService {
    public static final String DESCRIPTOR = "android.service.quicksettings.IQSTileService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IQSTileService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IQSTileService ? (IQSTileService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
