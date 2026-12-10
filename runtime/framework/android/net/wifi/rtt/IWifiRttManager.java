// Ported from AOSP platform/packages/modules/Wifi@63706364976a framework/java/android/net/wifi/rtt/IWifiRttManager.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.wifi.rtt;

import android.net.wifi.rtt.IRttCallback;
import android.net.wifi.rtt.RangingRequest;
import android.os.Bundle;
import android.os.IBinder;
import android.os.RemoteException;
import android.os.WorkSource;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IWifiRttManager extends android.os.IInterface {
  boolean isAvailable() throws RemoteException;
  void startRanging(IBinder binder, String callingPackage, String callingFeatureId, WorkSource workSource, RangingRequest request, IRttCallback callback, Bundle extras) throws RemoteException;
  void cancelRanging(WorkSource workSource) throws RemoteException;
  Bundle getRttCharacteristics() throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IWifiRttManager {
    public static final String DESCRIPTOR = "android.net.wifi.rtt.IWifiRttManager";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IWifiRttManager asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IWifiRttManager ? (IWifiRttManager) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
