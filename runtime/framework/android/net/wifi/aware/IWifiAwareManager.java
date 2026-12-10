// Ported from AOSP platform/packages/modules/Wifi@63706364976a framework/java/android/net/wifi/aware/IWifiAwareManager.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.wifi.aware;

import android.app.PendingIntent;
import android.net.wifi.IBooleanListener;
import android.net.wifi.IIntegerListener;
import android.net.wifi.IListListener;
import android.net.wifi.aware.AwareParams;
import android.net.wifi.aware.AwareResources;
import android.net.wifi.aware.Characteristics;
import android.net.wifi.aware.ConfigRequest;
import android.net.wifi.aware.IWifiAwareDiscoverySessionCallback;
import android.net.wifi.aware.IWifiAwareEventCallback;
import android.net.wifi.aware.IWifiAwareMacAddressProvider;
import android.net.wifi.aware.PublishConfig;
import android.net.wifi.aware.SubscribeConfig;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IWifiAwareManager extends android.os.IInterface {
  boolean isUsageEnabled() throws RemoteException;
  Characteristics getCharacteristics() throws RemoteException;
  AwareResources getAvailableAwareResources() throws RemoteException;
  boolean isDeviceAttached() throws RemoteException;
  void enableInstantCommunicationMode(String callingPackage, boolean enable) throws RemoteException;
  boolean isInstantCommunicationModeEnabled() throws RemoteException;
  boolean isSetChannelOnDataPathSupported() throws RemoteException;
  void setAwareParams(AwareParams parameters) throws RemoteException;
  void resetPairedDevices(String callingPackage) throws RemoteException;
  void removePairedDevice(String callingPackage, String alias) throws RemoteException;
  void getPairedDevices(String callingPackage, IListListener value) throws RemoteException;
  void setOpportunisticModeEnabled(String callingPackage, boolean enable) throws RemoteException;
  void isOpportunisticModeEnabled(String callingPackage, IBooleanListener value) throws RemoteException;
  void connect(IBinder binder, String callingPackage, String callingFeatureId, IWifiAwareEventCallback callback, ConfigRequest configRequest, boolean notifyOnIdentityChanged, Bundle extras, boolean forAwareOffload) throws RemoteException;
  void disconnect(int clientId, IBinder binder) throws RemoteException;
  void setMasterPreference(int clientId, IBinder binder, int mp) throws RemoteException;
  void getMasterPreference(int clientId, IBinder binder, IIntegerListener listener) throws RemoteException;
  void publish(String callingPackage, String callingFeatureId, int clientId, PublishConfig publishConfig, IWifiAwareDiscoverySessionCallback callback, Bundle extras) throws RemoteException;
  void subscribe(String callingPackage, String callingFeatureId, int clientId, SubscribeConfig subscribeConfig, IWifiAwareDiscoverySessionCallback callback, Bundle extras) throws RemoteException;
  void updatePublish(int clientId, int discoverySessionId, PublishConfig publishConfig) throws RemoteException;
  void updateSubscribe(int clientId, int discoverySessionId, SubscribeConfig subscribeConfig) throws RemoteException;
  void sendMessage(int clientId, int discoverySessionId, int peerId, byte[] message, int messageId, int retryCount) throws RemoteException;
  void terminateSession(int clientId, int discoverySessionId) throws RemoteException;
  void initiateNanPairingSetupRequest(int clientId, int sessionId, int peerId, String password, String pairingDeviceAlias, int cipherSuite) throws RemoteException;
  void responseNanPairingSetupRequest(int clientId, int sessionId, int peerId, int requestId, String password, String pairingDeviceAlias, boolean accept, int cipherSuite) throws RemoteException;
  void initiateBootStrappingSetupRequest(int clientId, int sessionId, int peerId, int method) throws RemoteException;
  void suspend(int clientId, int sessionId) throws RemoteException;
  void resume(int clientId, int sessionId) throws RemoteException;
  void requestMacAddresses(int uid, int[] peerIds, IWifiAwareMacAddressProvider callback) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IWifiAwareManager {
    public static final String DESCRIPTOR = "android.net.wifi.aware.IWifiAwareManager";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IWifiAwareManager asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IWifiAwareManager ? (IWifiAwareManager) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
