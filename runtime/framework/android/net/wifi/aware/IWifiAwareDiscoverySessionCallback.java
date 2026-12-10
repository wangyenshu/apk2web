// Ported from AOSP platform/packages/modules/Wifi@63706364976a framework/java/android/net/wifi/aware/IWifiAwareDiscoverySessionCallback.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.wifi.aware;

import android.net.wifi.OuiKeyedData;
import android.net.wifi.aware.AwarePairingConfig;
import android.os.IBinder;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IWifiAwareDiscoverySessionCallback extends android.os.IInterface {
  void onSessionStarted(int discoverySessionId) throws RemoteException;
  void onSessionConfigSuccess() throws RemoteException;
  void onSessionConfigFail(int reason) throws RemoteException;
  void onSessionTerminated(int reason) throws RemoteException;
  void onSessionSuspendSucceeded() throws RemoteException;
  void onSessionSuspendFail(int reason) throws RemoteException;
  void onSessionResumeSucceeded() throws RemoteException;
  void onSessionResumeFail(int reason) throws RemoteException;
  void onMatch(int peerId, byte[] serviceSpecificInfo, byte[] matchFilter, int peerCipherSuite, byte[] scid, String pairingAlias, AwarePairingConfig pairingConfig, OuiKeyedData[] vendorData) throws RemoteException;
  void onMatchWithDistance(int peerId, byte[] serviceSpecificInfo, byte[] matchFilter, int distanceMm, int peerCipherSuite, byte[] scid, String pairingAlias, AwarePairingConfig pairingConfig, OuiKeyedData[] vendorData) throws RemoteException;
  void onMessageSendSuccess(int messageId) throws RemoteException;
  void onMessageSendFail(int messageId, int reason) throws RemoteException;
  void onMessageReceived(int peerId, byte[] message) throws RemoteException;
  void onMatchExpired(int peerId) throws RemoteException;
  void onPairingSetupRequestReceived(int peerId, int requestId) throws RemoteException;
  void onPairingSetupConfirmed(int peerId, boolean accept, String alias) throws RemoteException;
  void onPairingVerificationConfirmed(int peerId, boolean accept, String alias) throws RemoteException;
  void onBootstrappingVerificationConfirmed(int peerId, boolean accept, int method) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IWifiAwareDiscoverySessionCallback {
    public static final String DESCRIPTOR = "android.net.wifi.aware.IWifiAwareDiscoverySessionCallback";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IWifiAwareDiscoverySessionCallback asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IWifiAwareDiscoverySessionCallback ? (IWifiAwareDiscoverySessionCallback) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
