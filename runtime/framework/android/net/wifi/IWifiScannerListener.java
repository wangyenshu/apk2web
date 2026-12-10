// Ported from AOSP platform/packages/modules/Wifi@63706364976a framework/java/android/net/wifi/IWifiScannerListener.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.wifi;

import android.net.wifi.ScanResult;
import android.net.wifi.WifiScanner;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IWifiScannerListener extends android.os.IInterface {
  void onSuccess() throws RemoteException;
  void onFailure(int reason, String description) throws RemoteException;
  void onResults(WifiScanner.ScanData[] results) throws RemoteException;
  void onFullResult(ScanResult fullScanResult) throws RemoteException;
  void onSingleScanCompleted() throws RemoteException;
  void onPnoNetworkFound(ScanResult[] results) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IWifiScannerListener {
    public static final String DESCRIPTOR = "android.net.wifi.IWifiScannerListener";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IWifiScannerListener asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IWifiScannerListener ? (IWifiScannerListener) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
