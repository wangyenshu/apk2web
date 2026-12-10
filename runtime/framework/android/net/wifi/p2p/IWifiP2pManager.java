// Ported from AOSP platform/packages/modules/Wifi@63706364976a framework/java/android/net/wifi/p2p/IWifiP2pManager.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.wifi.p2p;

import android.net.wifi.p2p.IWifiP2pListener;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Messenger;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IWifiP2pManager extends android.os.IInterface {
  Messenger getMessenger(IBinder binder, String packageName, Bundle extras) throws RemoteException;
  Messenger getP2pStateMachineMessenger() throws RemoteException;
  void close(IBinder binder) throws RemoteException;
  void setMiracastMode(int mode) throws RemoteException;
  void checkConfigureWifiDisplayPermission() throws RemoteException;
  long getSupportedFeatures() throws RemoteException;
  void registerWifiP2pListener(IWifiP2pListener listener, String packageName, Bundle extras) throws RemoteException;
  void unregisterWifiP2pListener(IWifiP2pListener listener) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IWifiP2pManager {
    public static final String DESCRIPTOR = "android.net.wifi.p2p.IWifiP2pManager";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IWifiP2pManager asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IWifiP2pManager ? (IWifiP2pManager) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
