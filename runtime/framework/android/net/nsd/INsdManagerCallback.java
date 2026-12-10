// Ported from AOSP platform/packages/modules/Connectivity@355670c19612 framework-t/src/android/net/nsd/INsdManagerCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.nsd;

import android.net.nsd.DiscoveryRequest;
import android.net.nsd.NsdServiceInfo;
import android.os.IBinder;
import android.os.Messenger;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface INsdManagerCallback extends android.os.IInterface {
  void onDiscoverServicesStarted(int listenerKey, DiscoveryRequest discoveryRequest) throws RemoteException;
  void onDiscoverServicesFailed(int listenerKey, int error) throws RemoteException;
  void onServiceFound(int listenerKey, NsdServiceInfo info) throws RemoteException;
  void onServiceLost(int listenerKey, NsdServiceInfo info) throws RemoteException;
  void onStopDiscoveryFailed(int listenerKey, int error) throws RemoteException;
  void onStopDiscoverySucceeded(int listenerKey) throws RemoteException;
  void onRegisterServiceFailed(int listenerKey, int error) throws RemoteException;
  void onRegisterServiceSucceeded(int listenerKey, NsdServiceInfo info) throws RemoteException;
  void onUnregisterServiceFailed(int listenerKey, int error) throws RemoteException;
  void onUnregisterServiceSucceeded(int listenerKey) throws RemoteException;
  void onResolveServiceFailed(int listenerKey, int error) throws RemoteException;
  void onResolveServiceSucceeded(int listenerKey, NsdServiceInfo info) throws RemoteException;
  void onStopResolutionFailed(int listenerKey, int error) throws RemoteException;
  void onStopResolutionSucceeded(int listenerKey) throws RemoteException;
  void onServiceInfoCallbackRegistrationFailed(int listenerKey, int error) throws RemoteException;
  void onServiceUpdated(int listenerKey, NsdServiceInfo info) throws RemoteException;
  void onServiceUpdatedLost(int listenerKey) throws RemoteException;
  void onServiceInfoCallbackUnregistered(int listenerKey) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements INsdManagerCallback {
    public static final String DESCRIPTOR = "android.net.nsd.INsdManagerCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static INsdManagerCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof INsdManagerCallback ? (INsdManagerCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
