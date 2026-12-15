// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/service/carrier/ICarrierMessagingService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.service.carrier;

import android.net.Uri;
import android.os.IBinder;
import android.os.RemoteException;
import android.service.carrier.ICarrierMessagingCallback;
import android.service.carrier.MessagePdu;
import java.util.List;
import java.util.Map;

/** @hide */
public interface ICarrierMessagingService extends android.os.IInterface {
  void filterSms(MessagePdu pdu, String format, int destPort, int subId, ICarrierMessagingCallback callback) throws RemoteException;
  void sendTextSms(String text, int subId, String destAddress, int sendSmsFlag, ICarrierMessagingCallback callback) throws RemoteException;
  void sendDataSms(byte[] data, int subId, String destAddress, int destPort, int sendSmsFlag, ICarrierMessagingCallback callback) throws RemoteException;
  void sendMultipartTextSms(List<String> parts, int subId, String destAddress, int sendSmsFlag, ICarrierMessagingCallback callback) throws RemoteException;
  void sendMms(Uri pduUri, int subId, Uri location, ICarrierMessagingCallback callback) throws RemoteException;
  void downloadMms(Uri pduUri, int subId, Uri location, ICarrierMessagingCallback callback) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements ICarrierMessagingService {
    public static final String DESCRIPTOR = "android.service.carrier.ICarrierMessagingService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static ICarrierMessagingService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof ICarrierMessagingService ? (ICarrierMessagingService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
