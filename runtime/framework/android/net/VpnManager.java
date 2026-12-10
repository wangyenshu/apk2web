// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in: the platform VPN profile calls of
// AOSP's VpnManager over a2w.VpnManagerService.
package android.net;

public class VpnManager {
  public static final java.lang.String ACTION_VPN_MANAGER_EVENT = "android.net.action.VPN_MANAGER_EVENT";
  public static final java.lang.String CATEGORY_EVENT_ALWAYS_ON_STATE_CHANGED = "android.net.category.EVENT_ALWAYS_ON_STATE_CHANGED";
  public static final java.lang.String CATEGORY_EVENT_DEACTIVATED_BY_USER = "android.net.category.EVENT_DEACTIVATED_BY_USER";
  public static final java.lang.String CATEGORY_EVENT_IKE_ERROR = "android.net.category.EVENT_IKE_ERROR";
  public static final java.lang.String CATEGORY_EVENT_NETWORK_ERROR = "android.net.category.EVENT_NETWORK_ERROR";
  public static final int ERROR_CLASS_NOT_RECOVERABLE = 1;
  public static final int ERROR_CLASS_RECOVERABLE = 2;
  public static final int ERROR_CODE_NETWORK_IO = 3;
  public static final int ERROR_CODE_NETWORK_LOST = 2;
  public static final int ERROR_CODE_NETWORK_PROTOCOL_TIMEOUT = 1;
  public static final int ERROR_CODE_NETWORK_UNKNOWN_HOST = 0;
  public static final java.lang.String EXTRA_ERROR_CLASS = "android.net.extra.ERROR_CLASS";
  public static final java.lang.String EXTRA_ERROR_CODE = "android.net.extra.ERROR_CODE";
  public static final java.lang.String EXTRA_SESSION_KEY = "android.net.extra.SESSION_KEY";
  public static final java.lang.String EXTRA_TIMESTAMP_MILLIS = "android.net.extra.TIMESTAMP_MILLIS";
  public static final java.lang.String EXTRA_UNDERLYING_LINK_PROPERTIES = "android.net.extra.UNDERLYING_LINK_PROPERTIES";
  public static final java.lang.String EXTRA_UNDERLYING_NETWORK = "android.net.extra.UNDERLYING_NETWORK";
  public static final java.lang.String EXTRA_UNDERLYING_NETWORK_CAPABILITIES = "android.net.extra.UNDERLYING_NETWORK_CAPABILITIES";
  public static final java.lang.String EXTRA_VPN_PROFILE_STATE = "android.net.extra.VPN_PROFILE_STATE";
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public VpnManager(a2w.Hidden hidden) { }
  /** @hide */
  public static final int TYPE_VPN_NONE = -1, TYPE_VPN_SERVICE = 1, TYPE_VPN_PLATFORM = 2, TYPE_VPN_LEGACY = 3, TYPE_VPN_OEM = 4;
  private static String pkg() { return a2w.ActivityThread.baseContext().getOpPackageName(); }
  private static IVpnManager service() { return a2w.VpnManagerService.get(); }

  /** Install a VpnProfile configuration keyed on the calling app's package name: the consent intent, or null when the
   *  user has consented already. */
  public android.content.Intent provisionVpnProfile(PlatformVpnProfile profile) {
    java.util.Objects.requireNonNull(profile, "profile");
    try {
      if (service().provisionVpnProfile(profile, pkg())) return null;
    } catch (android.os.RemoteException e) {
      throw e.rethrowFromSystemServer();
    }
    return a2w.VpnManagerService.platformConsentIntent();
  }
  /** Delete the VPN profile configuration that was provisioned by the calling app. */
  public void deleteProvisionedVpnProfile() {
    try { service().deleteVpnProfile(pkg()); } catch (android.os.RemoteException e) { throw e.rethrowFromSystemServer(); }
  }
  /** Request the startup of a previously provisioned VPN. */
  public void startProvisionedVpnProfile() { startProvisionedVpnProfileSession(); }
  /** Request the startup of a previously provisioned VPN; the session key identifies this attempt. */
  public String startProvisionedVpnProfileSession() {
    try { return service().startVpnProfile(pkg()); } catch (android.os.RemoteException e) { throw e.rethrowFromSystemServer(); }
  }
  /** Tear down the VPN provided by the calling app (if any). */
  public void stopProvisionedVpnProfile() {
    try { service().stopVpnProfile(pkg()); } catch (android.os.RemoteException e) { throw e.rethrowFromSystemServer(); }
  }
  /** The state of the provisioned VPN profile, or null if none is provisioned. */
  public VpnProfileState getProvisionedVpnProfileState() {
    try { return service().getProvisionedVpnProfileState(pkg()); } catch (android.os.RemoteException e) { throw e.rethrowFromSystemServer(); }
  }
}
