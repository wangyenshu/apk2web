// Ported from AOSP platform/frameworks/base@cc8bb19595c6 telephony/java/android/service/carrier/ICarrierService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.carrier;

import android.os.IBinder;
import android.os.PersistableBundle;
import android.os.RemoteException;
import android.os.ResultReceiver;
import android.service.carrier.CarrierIdentifier;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ICarrierService extends android.os.IInterface {
  void getCarrierConfig(int phoneId, CarrierIdentifier id, ResultReceiver result) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ICarrierService {
    public static final String DESCRIPTOR = "android.service.carrier.ICarrierService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ICarrierService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ICarrierService ? (ICarrierService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
