// Ported from AOSP platform/packages/modules/Wifi@63706364976a framework/java/android/net/wifi/p2p/IWifiP2pListener.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.wifi.p2p;

import android.net.wifi.p2p.WifiP2pDevice;
import android.net.wifi.p2p.WifiP2pDeviceList;
import android.net.wifi.p2p.WifiP2pGroup;
import android.net.wifi.p2p.WifiP2pGroupList;
import android.net.wifi.p2p.WifiP2pInfo;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IWifiP2pListener extends android.os.IInterface {
  void onP2pStateChanged(int state) throws RemoteException;
  void onDiscoveryStateChanged(int state) throws RemoteException;
  void onListenStateChanged(int state) throws RemoteException;
  void onDeviceConfigurationChanged(WifiP2pDevice p2pDevice) throws RemoteException;
  void onPeerListChanged(WifiP2pDeviceList p2pDeviceList) throws RemoteException;
  void onPersistentGroupsChanged(WifiP2pGroupList p2pGroupList) throws RemoteException;
  void onGroupCreating() throws RemoteException;
  void onGroupNegotiationRejectedByUser() throws RemoteException;
  void onGroupCreationFailed(int reason) throws RemoteException;
  void onGroupCreated(WifiP2pInfo p2pInfo, WifiP2pGroup p2pGroup) throws RemoteException;
  void onPeerClientJoined(WifiP2pInfo p2pInfo, WifiP2pGroup p2pGroup) throws RemoteException;
  void onPeerClientDisconnected(WifiP2pInfo p2pInfo, WifiP2pGroup p2pGroup) throws RemoteException;
  void onFrequencyChanged(WifiP2pInfo p2pInfo, WifiP2pGroup p2pGroup) throws RemoteException;
  void onGroupRemoved() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IWifiP2pListener {
    public static final String DESCRIPTOR = "android.net.wifi.p2p.IWifiP2pListener";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IWifiP2pListener asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IWifiP2pListener ? (IWifiP2pListener) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
