// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/service/carrier/ICarrierMessagingCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.carrier;

import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ICarrierMessagingCallback extends android.os.IInterface {
  void onFilterComplete(int result) throws RemoteException;
  void onSendSmsComplete(int result, int messageRef) throws RemoteException;
  void onSendMultipartSmsComplete(int result, int[] messageRefs) throws RemoteException;
  void onSendMmsComplete(int result, byte[] sendConfPdu) throws RemoteException;
  void onDownloadMmsComplete(int result) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ICarrierMessagingCallback {
    public static final String DESCRIPTOR = "android.service.carrier.ICarrierMessagingCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ICarrierMessagingCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ICarrierMessagingCallback ? (ICarrierMessagingCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
