// Ported from AOSP platform/frameworks/base@cc8bb19595c6 core/java/android/net/vcn/IVcnManagementService.aidl (Apache License 2.0): the AIDL interface as Java, for in-process binders
// (Stub.asInterface returns the local object); written by tools/aidl.py.
package android.net.vcn;

import android.net.LinkProperties;
import android.net.NetworkCapabilities;
import android.net.vcn.IVcnStatusCallback;
import android.net.vcn.IVcnUnderlyingNetworkPolicyListener;
import android.net.vcn.VcnConfig;
import android.net.vcn.VcnUnderlyingNetworkPolicy;
import android.os.IBinder;
import android.os.ParcelUuid;
import android.os.RemoteException;
import java.util.List;
import java.util.Map;

/** @hide */
public interface IVcnManagementService extends android.os.IInterface {
  void setVcnConfig(ParcelUuid subscriptionGroup, VcnConfig config, String opPkgName) throws RemoteException;
  void clearVcnConfig(ParcelUuid subscriptionGroup, String opPkgName) throws RemoteException;
  List<ParcelUuid> getConfiguredSubscriptionGroups(String opPkgName) throws RemoteException;
  void addVcnUnderlyingNetworkPolicyListener(IVcnUnderlyingNetworkPolicyListener listener) throws RemoteException;
  void removeVcnUnderlyingNetworkPolicyListener(IVcnUnderlyingNetworkPolicyListener listener) throws RemoteException;
  VcnUnderlyingNetworkPolicy getUnderlyingNetworkPolicy(NetworkCapabilities nc, LinkProperties lp) throws RemoteException;
  void registerVcnStatusCallback(ParcelUuid subscriptionGroup, IVcnStatusCallback callback, String opPkgName) throws RemoteException;
  void unregisterVcnStatusCallback(IVcnStatusCallback callback) throws RemoteException;

  /** (in process) the service side: asInterface gives the local object */
  abstract class Stub extends android.os.Binder implements IVcnManagementService {
    public static final String DESCRIPTOR = "android.net.vcn.IVcnManagementService";
    public Stub() { attachInterface(this, DESCRIPTOR); }
    public static IVcnManagementService asInterface(IBinder obj) {
      if (obj == null) return null;
      android.os.IInterface i = obj.queryLocalInterface(DESCRIPTOR);
      return i instanceof IVcnManagementService ? (IVcnManagementService) i : null;
    }
    @Override public IBinder asBinder() { return this; }
  }
}
