// Ported from AOSP platform/packages/modules/Wifi@63706364976a framework/java/android/net/wifi/IScanDataListener.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.wifi;

import android.net.wifi.WifiScanner.ScanData;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IScanDataListener extends android.os.IInterface {
  void onResult(ScanData scanData) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IScanDataListener {
    public static final String DESCRIPTOR = "android.net.wifi.IScanDataListener";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IScanDataListener asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IScanDataListener ? (IScanDataListener) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
