// Ported from AOSP platform/packages/modules/Wifi@63706364976a framework/java/android/net/wifi/aware/IWifiAwareEventCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.wifi.aware;

import android.net.wifi.aware.ConfigRequest;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IWifiAwareEventCallback extends android.os.IInterface {
  void onConnectSuccess(int clientId) throws RemoteException;
  void onConnectFail(int reason) throws RemoteException;
  void onIdentityChanged(byte[] mac) throws RemoteException;
  void onAttachTerminate() throws RemoteException;
  void onClusterIdChanged(int clusterEventType, byte[] clusterId) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IWifiAwareEventCallback {
    public static final String DESCRIPTOR = "android.net.wifi.aware.IWifiAwareEventCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IWifiAwareEventCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IWifiAwareEventCallback ? (IWifiAwareEventCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
