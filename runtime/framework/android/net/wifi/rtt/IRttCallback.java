// Ported from AOSP platform/packages/modules/Wifi@63706364976a framework/java/android/net/wifi/rtt/IRttCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.wifi.rtt;

import android.net.wifi.rtt.RangingResult;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IRttCallback extends android.os.IInterface {
  void onRangingFailure(int status) throws RemoteException;
  void onRangingResults(List<RangingResult> results) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IRttCallback {
    public static final String DESCRIPTOR = "android.net.wifi.rtt.IRttCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IRttCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IRttCallback ? (IRttCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
