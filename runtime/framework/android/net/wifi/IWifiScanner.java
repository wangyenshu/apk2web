// Ported from AOSP platform/packages/modules/Wifi@63706364976a framework/java/android/net/wifi/IWifiScanner.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.wifi;

import android.net.wifi.IScanDataListener;
import android.net.wifi.IWifiScannerListener;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiScanner;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Messenger;
import android.os.RemoteException;
import android.os.WorkSource;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IWifiScanner extends android.os.IInterface {
  Bundle getAvailableChannels(int band, String packageName, String featureId, Bundle extras) throws RemoteException;
  boolean isScanning() throws RemoteException;
  boolean setScanningEnabled(boolean enable, int tid, String packageName) throws RemoteException;
  void registerScanListener(IWifiScannerListener listener, String packageName, String featureId) throws RemoteException;
  void unregisterScanListener(IWifiScannerListener listener, String packageName, String featureId) throws RemoteException;
  void startBackgroundScan(IWifiScannerListener listener, WifiScanner.ScanSettings settings, WorkSource workSource, String packageName, String featureId) throws RemoteException;
  void stopBackgroundScan(IWifiScannerListener listener, String packageName, String featureId) throws RemoteException;
  boolean getScanResults(String packageName, String featureId) throws RemoteException;
  void startScan(IWifiScannerListener listener, WifiScanner.ScanSettings settings, WorkSource workSource, String packageName, String featureId) throws RemoteException;
  void stopScan(IWifiScannerListener listener, String packageName, String featureId) throws RemoteException;
  List<ScanResult> getSingleScanResults(String packageName, String featureId) throws RemoteException;
  void getCachedScanData(String packageName, String featureId, IScanDataListener listener) throws RemoteException;
  void startPnoScan(IWifiScannerListener listener, WifiScanner.ScanSettings scanSettings, WifiScanner.PnoSettings pnoSettings, String packageName, String featureId) throws RemoteException;
  void stopPnoScan(IWifiScannerListener listener, String packageName, String featureId) throws RemoteException;
  void enableVerboseLogging(boolean enabled) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IWifiScanner {
    public static final String DESCRIPTOR = "android.net.wifi.IWifiScanner";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IWifiScanner asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IWifiScanner ? (IWifiScanner) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
