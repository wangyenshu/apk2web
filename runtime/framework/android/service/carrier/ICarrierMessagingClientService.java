// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/service/carrier/ICarrierMessagingClientService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.carrier;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ICarrierMessagingClientService extends android.os.IInterface {

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ICarrierMessagingClientService {
    public static final String DESCRIPTOR = "android.service.carrier.ICarrierMessagingClientService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ICarrierMessagingClientService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ICarrierMessagingClientService ? (ICarrierMessagingClientService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
