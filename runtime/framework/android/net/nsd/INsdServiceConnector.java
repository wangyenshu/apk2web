// Ported from AOSP platform/packages/modules/Connectivity@355670c19612 framework-t/src/android/net/nsd/INsdServiceConnector.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.nsd;

import android.net.nsd.AdvertisingRequest;
import android.net.nsd.DiscoveryRequest;
import android.net.nsd.INsdManagerCallback;
import android.net.nsd.IOffloadEngine;
import android.net.nsd.NsdServiceInfo;
import android.os.IBinder;
import android.os.Messenger;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface INsdServiceConnector extends android.os.IInterface {
  void registerService(int listenerKey, AdvertisingRequest advertisingRequest) throws RemoteException;
  void unregisterService(int listenerKey) throws RemoteException;
  void discoverServices(int listenerKey, DiscoveryRequest discoveryRequest) throws RemoteException;
  void stopDiscovery(int listenerKey) throws RemoteException;
  void resolveService(int listenerKey, NsdServiceInfo serviceInfo) throws RemoteException;
  void startDaemon() throws RemoteException;
  void stopResolution(int listenerKey) throws RemoteException;
  void registerServiceInfoCallback(int listenerKey, NsdServiceInfo serviceInfo) throws RemoteException;
  void unregisterServiceInfoCallback(int listenerKey) throws RemoteException;
  void registerOffloadEngine(String ifaceName, IOffloadEngine cb, long offloadCapabilities, long offloadType) throws RemoteException;
  void unregisterOffloadEngine(IOffloadEngine cb) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements INsdServiceConnector {
    public static final String DESCRIPTOR = "android.net.nsd.INsdServiceConnector";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static INsdServiceConnector asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof INsdServiceConnector ? (INsdServiceConnector) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
