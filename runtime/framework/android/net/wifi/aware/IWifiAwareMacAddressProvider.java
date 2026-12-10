// Ported from AOSP platform/packages/modules/Wifi@63706364976a framework/java/android/net/wifi/aware/IWifiAwareMacAddressProvider.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.wifi.aware;

import android.net.wifi.aware.MacAddrMapping;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IWifiAwareMacAddressProvider extends android.os.IInterface {
  void macAddress(MacAddrMapping[] peerIdToMacList) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IWifiAwareMacAddressProvider {
    public static final String DESCRIPTOR = "android.net.wifi.aware.IWifiAwareMacAddressProvider";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IWifiAwareMacAddressProvider asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IWifiAwareMacAddressProvider ? (IWifiAwareMacAddressProvider) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
