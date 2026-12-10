package a2w;

import android.content.Context;
import android.content.pm.PackageManager;
import android.net.LinkProperties;
import android.net.NetworkCapabilities;
import android.net.vcn.IVcnManagementService;
import android.net.vcn.IVcnStatusCallback;
import android.net.vcn.IVcnUnderlyingNetworkPolicyListener;
import android.net.vcn.VcnConfig;
import android.net.vcn.VcnManager;
import android.net.vcn.VcnUnderlyingNetworkPolicy;
import android.os.IBinder;
import android.os.ParcelUuid;
import android.os.RemoteException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;

/**
 * (not API) The VCN management service (AOSP's VcnManagementService) in process, with its checks: configuring a
 * subscription group's VCN takes carrier privileges for a subscription in it, and the page has no subscriptions, so
 * apps can't; status callbacks hear that the group is not configured; network policies take NETWORK_FACTORY or
 * MANAGE_TEST_NETWORKS.
 */
public final class VcnService extends IVcnManagementService.Stub {
  private static VcnService sInstance;
  public static synchronized VcnService get() {
    if (sInstance == null) sInstance = new VcnService();
    return sInstance;
  }
  private VcnService() {}
  private final HashMap<ParcelUuid, VcnConfig> mConfigs = new HashMap<>();
  private final HashMap<IBinder, IVcnStatusCallback> mStatusCallbacks = new HashMap<>();

  private static Context ctx() { return ActivityThread.baseContext(); }
  private static void checkPackage(String opPkgName) {
    if (!opPkgName.equals(ctx().getPackageName())) throw new SecurityException("Specified package " + opPkgName + " under uid " + android.os.Process.myUid() + " but it is not");
  }
  private static boolean granted(String permission) { return ctx().checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED; }
  /** (VcnManagementService's enforceCallingUserAndCarrierPrivilege) a carrier-privileged active subscription in the group: none here */
  private void enforceCarrierPrivilege(ParcelUuid group, String pkg) {
    android.telephony.SubscriptionManager sm = ctx().getSystemService(android.telephony.SubscriptionManager.class);
    List<android.telephony.SubscriptionInfo> subs = null;
    try { subs = sm == null ? null : sm.getSubscriptionsInGroup(group); } catch (RuntimeException ignored) { }
    if (subs != null && !subs.isEmpty()) {
      android.telephony.TelephonyManager tm = ctx().getSystemService(android.telephony.TelephonyManager.class);
      for (android.telephony.SubscriptionInfo info : subs) {
        if (tm != null && tm.createForSubscriptionId(info.getSubscriptionId()).hasCarrierPrivileges()) return;
      }
    }
    throw new SecurityException("Carrier privilege required for subscription group to set VCN Config");
  }
  private static void enforceAnyPermissionOf(String... permissions) {
    for (String p : permissions) if (granted(p)) return;
    throw new SecurityException("Requires one of the following permissions: " + String.join(", ", permissions) + ".");
  }

  @Override public synchronized void setVcnConfig(ParcelUuid subscriptionGroup, VcnConfig config, String opPkgName) {
    Objects.requireNonNull(subscriptionGroup, "subscriptionGroup was null");
    Objects.requireNonNull(config, "config was null");
    Objects.requireNonNull(opPkgName, "opPkgName was null");
    if (!config.getProvisioningPackageName().equals(opPkgName)) throw new IllegalArgumentException("Mismatched caller and VcnConfig creator");
    checkPackage(config.getProvisioningPackageName());
    if (config.isTestModeProfile() && !granted("android.permission.MANAGE_TEST_NETWORKS")) {
      throw new SecurityException("Test-mode require the MANAGE_TEST_NETWORKS permission");
    }
    enforceCarrierPrivilege(subscriptionGroup, opPkgName);
    mConfigs.put(subscriptionGroup, config);
  }
  @Override public synchronized void clearVcnConfig(ParcelUuid subscriptionGroup, String opPkgName) {
    Objects.requireNonNull(subscriptionGroup, "subscriptionGroup was null");
    Objects.requireNonNull(opPkgName, "opPkgName was null");
    checkPackage(opPkgName);
    VcnConfig c = mConfigs.get(subscriptionGroup);
    if (c == null || !opPkgName.equals(c.getProvisioningPackageName())) enforceCarrierPrivilege(subscriptionGroup, opPkgName);
    if (mConfigs.remove(subscriptionGroup) != null) notifyStatus(VcnManager.VCN_STATUS_CODE_NOT_CONFIGURED);
  }
  @Override public synchronized List<ParcelUuid> getConfiguredSubscriptionGroups(String opPkgName) {
    Objects.requireNonNull(opPkgName, "opPkgName was null");
    checkPackage(opPkgName);
    ArrayList<ParcelUuid> out = new ArrayList<>();
    for (ParcelUuid g : mConfigs.keySet()) if (opPkgName.equals(mConfigs.get(g).getProvisioningPackageName())) out.add(g);
    return out;
  }
  @Override public void addVcnUnderlyingNetworkPolicyListener(IVcnUnderlyingNetworkPolicyListener listener) {
    Objects.requireNonNull(listener, "listener was null");
    enforceAnyPermissionOf("android.permission.NETWORK_FACTORY", "android.permission.MANAGE_TEST_NETWORKS");
  }
  @Override public void removeVcnUnderlyingNetworkPolicyListener(IVcnUnderlyingNetworkPolicyListener listener) {
    Objects.requireNonNull(listener, "listener was null");
    enforceAnyPermissionOf("android.permission.NETWORK_FACTORY", "android.permission.MANAGE_TEST_NETWORKS");
  }
  /** a network's policy: no VCN manages any network here, so it is left as it is */
  @Override public VcnUnderlyingNetworkPolicy getUnderlyingNetworkPolicy(NetworkCapabilities nc, LinkProperties lp) {
    Objects.requireNonNull(nc, "networkCapabilities was null");
    Objects.requireNonNull(lp, "linkProperties was null");
    enforceAnyPermissionOf("android.permission.NETWORK_FACTORY", "android.permission.MANAGE_TEST_NETWORKS");
    if (!granted("android.permission.NETWORK_FACTORY") && !nc.hasTransport(NetworkCapabilities.TRANSPORT_TEST)) {
      throw new IllegalStateException("NetworkCapabilities must be for Test Network if using permission MANAGE_TEST_NETWORKS");
    }
    return new VcnUnderlyingNetworkPolicy(false, new NetworkCapabilities(nc));
  }
  @Override public synchronized void registerVcnStatusCallback(ParcelUuid subscriptionGroup, IVcnStatusCallback callback, String opPkgName) {
    Objects.requireNonNull(subscriptionGroup, "subGroup must not be null");
    Objects.requireNonNull(callback, "callback must not be null");
    Objects.requireNonNull(opPkgName, "opPkgName must not be null");
    checkPackage(opPkgName);
    if (mStatusCallbacks.containsKey(callback.asBinder())) throw new IllegalStateException("Attempting to register a callback that is already in use");
    mStatusCallbacks.put(callback.asBinder(), callback);
    // (the VCN's current status: no VCN runs here, so a configured group is inactive)
    int status = mConfigs.containsKey(subscriptionGroup) ? VcnManager.VCN_STATUS_CODE_INACTIVE : VcnManager.VCN_STATUS_CODE_NOT_CONFIGURED;
    try { callback.onVcnStatusChanged(status); } catch (RemoteException ignored) { }
  }
  @Override public synchronized void unregisterVcnStatusCallback(IVcnStatusCallback callback) {
    Objects.requireNonNull(callback, "callback must not be null");
    mStatusCallbacks.remove(callback.asBinder());
  }
  private void notifyStatus(int status) {
    for (IVcnStatusCallback cb : mStatusCallbacks.values()) {
      try { cb.onVcnStatusChanged(status); } catch (RemoteException ignored) { }
    }
  }
}
