// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/companion/ICompanionDeviceService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.companion;

import android.companion.AssociationInfo;
import android.companion.DevicePresenceEvent;
import android.os.IBinder;
import android.os.ParcelUuid;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ICompanionDeviceService extends android.os.IInterface {
  void onDeviceAppeared(AssociationInfo associationInfo) throws RemoteException;
  void onDeviceDisappeared(AssociationInfo associationInfo) throws RemoteException;
  void onDevicePresenceEvent(DevicePresenceEvent event) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ICompanionDeviceService {
    public static final String DESCRIPTOR = "android.companion.ICompanionDeviceService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ICompanionDeviceService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ICompanionDeviceService ? (ICompanionDeviceService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
