package android.net.wifi;

import android.net.DhcpInfo;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Wi-Fi as a browser sees it: enabled, connected while the page is online over Wi-Fi (or a connection whose type the
 * browser does not tell), never scanning and with no saved networks (as for an app targeting API 29+). The page cannot
 * turn Wi-Fi on or off, connect, or start hotspots; calls that need system permissions throw SecurityException.
 */
public class WifiManager {
  /** (hidden) the bundle key of the caller's attribution source in calls' extras */
  public static final String EXTRA_PARAM_KEY_ATTRIBUTION_SOURCE = "EXTRA_PARAM_KEY_ATTRIBUTION_SOURCE";
  /** (hidden) the all-zeros MAC address */
  public static final android.net.MacAddress ALL_ZEROS_MAC_ADDRESS = android.net.MacAddress.fromString("00:00:00:00:00:00");
  public static final String ACTION_PICK_WIFI_NETWORK = "android.net.wifi.PICK_WIFI_NETWORK";
  public static final int ACTION_REMOVE_SUGGESTION_DISCONNECT = 2;
  public static final int ACTION_REMOVE_SUGGESTION_LINGER = 1;
  public static final String ACTION_REQUEST_SCAN_ALWAYS_AVAILABLE = "android.net.wifi.action.REQUEST_SCAN_ALWAYS_AVAILABLE";
  public static final String ACTION_WIFI_NETWORK_SUGGESTION_POST_CONNECTION = "android.net.wifi.action.WIFI_NETWORK_SUGGESTION_POST_CONNECTION";
  public static final String ACTION_WIFI_SCAN_AVAILABILITY_CHANGED = "android.net.wifi.action.WIFI_SCAN_AVAILABILITY_CHANGED";
  public static final String CHANNEL_DATA_KEY_FREQUENCY_MHZ = "CHANNEL_DATA_KEY_FREQUENCY_MHZ";
  public static final String CHANNEL_DATA_KEY_NUM_AP = "CHANNEL_DATA_KEY_NUM_AP";
  public static final int ERROR_AUTHENTICATING = 1;
  public static final String EXTRA_BSSID = "bssid";
  public static final String EXTRA_NETWORK_INFO = "networkInfo";
  public static final String EXTRA_NETWORK_SUGGESTION = "android.net.wifi.extra.NETWORK_SUGGESTION";
  public static final String EXTRA_NEW_RSSI = "newRssi";
  public static final String EXTRA_NEW_STATE = "newState";
  public static final String EXTRA_PREVIOUS_WIFI_STATE = "previous_wifi_state";
  public static final String EXTRA_RESULTS_UPDATED = "resultsUpdated";
  public static final String EXTRA_SCAN_AVAILABLE = "android.net.wifi.extra.SCAN_AVAILABLE";
  public static final String EXTRA_SUPPLICANT_CONNECTED = "connected";
  public static final String EXTRA_SUPPLICANT_ERROR = "supplicantError";
  public static final String EXTRA_WIFI_INFO = "wifiInfo";
  public static final String EXTRA_WIFI_STATE = "wifi_state";
  public static final int FLAG_SEND_DHCP_HOSTNAME_RESTRICTION_OPEN = 1;
  public static final int FLAG_SEND_DHCP_HOSTNAME_RESTRICTION_SECURE = 2;
  public static final String NETWORK_IDS_CHANGED_ACTION = "android.net.wifi.NETWORK_IDS_CHANGED";
  public static final String NETWORK_STATE_CHANGED_ACTION = "android.net.wifi.STATE_CHANGE";
  public static final int ROAMING_MODE_AGGRESSIVE = 2;
  public static final int ROAMING_MODE_NONE = 0;
  public static final int ROAMING_MODE_NORMAL = 1;
  public static final String RSSI_CHANGED_ACTION = "android.net.wifi.RSSI_CHANGED";
  public static final String SCAN_RESULTS_AVAILABLE_ACTION = "android.net.wifi.SCAN_RESULTS";
  public static final int STATUS_LOCAL_ONLY_CONNECTION_FAILURE_ASSOCIATION = 1;
  public static final int STATUS_LOCAL_ONLY_CONNECTION_FAILURE_AUTHENTICATION = 2;
  public static final int STATUS_LOCAL_ONLY_CONNECTION_FAILURE_IP_PROVISIONING = 3;
  public static final int STATUS_LOCAL_ONLY_CONNECTION_FAILURE_NOT_FOUND = 4;
  public static final int STATUS_LOCAL_ONLY_CONNECTION_FAILURE_NO_RESPONSE = 5;
  public static final int STATUS_LOCAL_ONLY_CONNECTION_FAILURE_UNKNOWN = 0;
  public static final int STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_DUPLICATE = 3;
  public static final int STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_EXCEEDS_MAX_PER_APP = 4;
  public static final int STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_INVALID = 7;
  public static final int STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_NOT_ALLOWED = 6;
  public static final int STATUS_NETWORK_SUGGESTIONS_ERROR_APP_DISALLOWED = 2;
  public static final int STATUS_NETWORK_SUGGESTIONS_ERROR_INTERNAL = 1;
  public static final int STATUS_NETWORK_SUGGESTIONS_ERROR_REMOVE_INVALID = 5;
  public static final int STATUS_NETWORK_SUGGESTIONS_ERROR_RESTRICTED_BY_ADMIN = 8;
  public static final int STATUS_NETWORK_SUGGESTIONS_SUCCESS = 0;
  public static final int STATUS_SUGGESTION_APPROVAL_APPROVED_BY_CARRIER_PRIVILEGE = 4;
  public static final int STATUS_SUGGESTION_APPROVAL_APPROVED_BY_USER = 2;
  public static final int STATUS_SUGGESTION_APPROVAL_PENDING = 1;
  public static final int STATUS_SUGGESTION_APPROVAL_REJECTED_BY_USER = 3;
  public static final int STATUS_SUGGESTION_APPROVAL_UNKNOWN = 0;
  public static final int STATUS_SUGGESTION_CONNECTION_FAILURE_ASSOCIATION = 1;
  public static final int STATUS_SUGGESTION_CONNECTION_FAILURE_AUTHENTICATION = 2;
  public static final int STATUS_SUGGESTION_CONNECTION_FAILURE_IP_PROVISIONING = 3;
  public static final int STATUS_SUGGESTION_CONNECTION_FAILURE_UNKNOWN = 0;
  public static final String SUPPLICANT_CONNECTION_CHANGE_ACTION = "android.net.wifi.supplicant.CONNECTION_CHANGE";
  public static final String SUPPLICANT_STATE_CHANGED_ACTION = "android.net.wifi.supplicant.STATE_CHANGE";
  public static final String UNKNOWN_SSID = "<unknown ssid>";
  public static final int WIFI_INTERFACE_TYPE_AP = 1;
  public static final int WIFI_INTERFACE_TYPE_AWARE = 2;
  public static final int WIFI_INTERFACE_TYPE_DIRECT = 3;
  public static final int WIFI_INTERFACE_TYPE_STA = 0;
  public static final int WIFI_MODE_FULL = 1;
  public static final int WIFI_MODE_FULL_HIGH_PERF = 3;
  public static final int WIFI_MODE_FULL_LOW_LATENCY = 4;
  public static final int WIFI_MODE_SCAN_ONLY = 2;
  public static final int WIFI_MULTI_INTERNET_MODE_DBS_AP = 1;
  public static final int WIFI_MULTI_INTERNET_MODE_DISABLED = 0;
  public static final int WIFI_MULTI_INTERNET_MODE_MULTI_AP = 2;
  public static final String WIFI_STATE_CHANGED_ACTION = "android.net.wifi.WIFI_STATE_CHANGED";
  public static final int WIFI_STATE_DISABLED = 1;
  public static final int WIFI_STATE_DISABLING = 0;
  public static final int WIFI_STATE_ENABLED = 3;
  public static final int WIFI_STATE_ENABLING = 2;
  public static final int WIFI_STATE_UNKNOWN = 4;
  public static final int WPS_AUTH_FAILURE = 6;
  public static final int WPS_OVERLAP_ERROR = 3;
  public static final int WPS_TIMED_OUT = 7;
  public static final int WPS_TKIP_ONLY_PROHIBITED = 5;
  public static final int WPS_WEP_PROHIBITED = 4;
  private static final ArrayList<WifiNetworkSuggestion> sSuggestions = new ArrayList<>();
  private static final ArrayList<Object> sListeners = new ArrayList<>();
  public WifiManager() {}

  private static SecurityException settings(String what) {
    return new SecurityException(what + ": uid " + android.os.Process.myUid() + " does not have android.permission.NETWORK_SETTINGS.");
  }
  private static boolean wifiConnected() {
    android.net.ConnectivityManager cm = new android.net.ConnectivityManager();
    android.net.NetworkCapabilities nc = cm.getNetworkCapabilities(cm.getActiveNetwork());
    return nc != null && nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI);
  }

  // ---------------------------------------------------------------- state
  public int getWifiState() { return WIFI_STATE_ENABLED; }
  public boolean isWifiEnabled() { return getWifiState() == WIFI_STATE_ENABLED; }
  /** apps cannot toggle Wi-Fi (API 29+), and the page cannot at all */
  @Deprecated public boolean setWifiEnabled(boolean enabled) { return false; }
  public WifiInfo getConnectionInfo() {
    boolean c = wifiConnected();
    return pageInfo(c, c ? a2w.Net.state().downlinkMbps : -1);
  }
  @Deprecated public DhcpInfo getDhcpInfo() { return new DhcpInfo(); }
  @Deprecated public boolean pingSupplicant() { return isWifiEnabled(); }

  // ---------------------------------------------------------------- scanning: none
  @Deprecated public boolean startScan() { return false; }
  public List<ScanResult> getScanResults() { return new ArrayList<>(); }
  public boolean isScanAlwaysAvailable() { return false; }
  public boolean isScanThrottleEnabled() { return true; }
  public void getChannelData(Executor executor, Consumer<List<android.os.Bundle>> resultsCallback) {
    executor.execute(() -> resultsCallback.accept(new ArrayList<>()));
  }
  public void registerScanResultsCallback(Executor executor, ScanResultsCallback callback) {
    if (executor == null) throw new IllegalArgumentException("executor cannot be null");
    if (callback == null) throw new IllegalArgumentException("callback cannot be null");
    sListeners.add(callback);
  }
  public void unregisterScanResultsCallback(ScanResultsCallback callback) {
    if (callback == null) throw new IllegalArgumentException("callback cannot be null");
    sListeners.remove(callback);
  }
  public List<WifiAvailableChannel> getAllowedChannels(int band, int mode) { throw new UnsupportedOperationException("channel information is not available on the page"); }
  public List<WifiAvailableChannel> getUsableChannels(int band, int mode) { throw new UnsupportedOperationException("channel information is not available on the page"); }

  // ---------------------------------------------------------------- saved networks: none visible, none can be added
  @Deprecated public List<WifiConfiguration> getConfiguredNetworks() { return new ArrayList<>(); }
  public List<WifiConfiguration> getCallerConfiguredNetworks() { return new ArrayList<>(); }
  @Deprecated public int addNetwork(WifiConfiguration config) { return -1; }
  public AddNetworkResult addNetworkPrivileged(WifiConfiguration config) { throw settings("addNetworkPrivileged"); }
  @Deprecated public int updateNetwork(WifiConfiguration config) { return -1; }
  @Deprecated public boolean removeNetwork(int netId) { return false; }
  public boolean removeNonCallerConfiguredNetworks() { throw new SecurityException("removeNonCallerConfiguredNetworks: caller is not a device owner"); }
  @Deprecated public boolean enableNetwork(int netId, boolean attemptConnect) { return false; }
  @Deprecated public boolean disableNetwork(int netId) { return false; }
  @Deprecated public boolean disconnect() { return false; }
  @Deprecated public boolean reconnect() { return false; }
  @Deprecated public boolean reassociate() { return false; }
  @Deprecated public boolean saveConfiguration() { return false; }

  // ---------------------------------------------------------------- suggestions: kept, as the platform keeps them
  public int addNetworkSuggestions(List<WifiNetworkSuggestion> networkSuggestions) {
    if (networkSuggestions == null) throw new IllegalArgumentException("networkSuggestions cannot be null");
    if (sSuggestions.size() + networkSuggestions.size() > getMaxNumberOfNetworkSuggestionsPerApp()) return STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_EXCEEDS_MAX_PER_APP;
    for (WifiNetworkSuggestion s : networkSuggestions) {
      sSuggestions.remove(s);
      sSuggestions.add(s);
    }
    return STATUS_NETWORK_SUGGESTIONS_SUCCESS;
  }
  public int removeNetworkSuggestions(List<WifiNetworkSuggestion> networkSuggestions) {
    return removeNetworkSuggestions(networkSuggestions, ACTION_REMOVE_SUGGESTION_DISCONNECT);
  }
  public int removeNetworkSuggestions(List<WifiNetworkSuggestion> networkSuggestions, int action) {
    if (networkSuggestions == null) throw new IllegalArgumentException("networkSuggestions cannot be null");
    if (networkSuggestions.isEmpty()) { sSuggestions.clear(); return STATUS_NETWORK_SUGGESTIONS_SUCCESS; }
    if (!sSuggestions.containsAll(networkSuggestions)) return STATUS_NETWORK_SUGGESTIONS_ERROR_REMOVE_INVALID;
    sSuggestions.removeAll(networkSuggestions);
    return STATUS_NETWORK_SUGGESTIONS_SUCCESS;
  }
  public List<WifiNetworkSuggestion> getNetworkSuggestions() { return new ArrayList<>(sSuggestions); }
  public int getMaxNumberOfNetworkSuggestionsPerApp() { return 1024; }
  public void addSuggestionConnectionStatusListener(Executor executor, SuggestionConnectionStatusListener listener) {
    if (listener == null) throw new IllegalArgumentException("Listener cannot be null");
    sListeners.add(listener);
  }
  public void removeSuggestionConnectionStatusListener(SuggestionConnectionStatusListener listener) {
    if (listener == null) throw new IllegalArgumentException("Listener cannot be null");
    sListeners.remove(listener);
  }
  /** the user never sees suggestions to approve here: the status is reported once as pending */
  public void addSuggestionUserApprovalStatusListener(Executor executor, SuggestionUserApprovalStatusListener listener) {
    if (listener == null) throw new IllegalArgumentException("Listener cannot be null");
    sListeners.add(listener);
    executor.execute(() -> listener.onUserApprovalStatusChange(STATUS_SUGGESTION_APPROVAL_PENDING));
  }
  public void removeSuggestionUserApprovalStatusListener(SuggestionUserApprovalStatusListener listener) {
    if (listener == null) throw new IllegalArgumentException("Listener cannot be null");
    sListeners.remove(listener);
  }
  public void addLocalOnlyConnectionFailureListener(Executor executor, LocalOnlyConnectionFailureListener listener) {
    if (listener == null) throw new IllegalArgumentException("Listener cannot be null");
    sListeners.add(listener);
  }
  public void removeLocalOnlyConnectionFailureListener(LocalOnlyConnectionFailureListener listener) {
    if (listener == null) throw new IllegalArgumentException("Listener cannot be null");
    sListeners.remove(listener);
  }
  public void registerSubsystemRestartTrackingCallback(Executor executor, SubsystemRestartTrackingCallback callback) {
    if (callback == null) throw new IllegalArgumentException("callback must not be null");
    sListeners.add(callback);
  }
  public void unregisterSubsystemRestartTrackingCallback(SubsystemRestartTrackingCallback callback) {
    if (callback == null) throw new IllegalArgumentException("callback must not be null");
    sListeners.remove(callback);
  }

  // ---------------------------------------------------------------- Passpoint: system only
  public void addOrUpdatePasspointConfiguration(android.net.wifi.hotspot2.PasspointConfiguration config) { throw settings("addOrUpdatePasspointConfiguration"); }
  public void removePasspointConfiguration(String fqdn) { throw settings("removePasspointConfiguration"); }
  public List<android.net.wifi.hotspot2.PasspointConfiguration> getPasspointConfigurations() { throw settings("getPasspointConfigurations"); }
  public void flushPasspointAnqpCache() { throw settings("flushPasspointAnqpCache"); }
  public boolean isWifiPasspointEnabled() { return false; }
  public boolean isCarrierNetworkOffloadEnabled(int subscriptionId, boolean merged) { return true; }

  // ---------------------------------------------------------------- capabilities: the page does not know the adapter
  public boolean isP2pSupported() { return false; }
  public boolean isStaApConcurrencySupported() { return false; }
  public boolean isStaConcurrencyForLocalOnlyConnectionsSupported() { return false; }
  public boolean isMakeBeforeBreakWifiSwitchingSupported() { return false; }
  public boolean isStaConcurrencyForMultiInternetSupported() { return false; }
  public boolean isDeviceToApRttSupported() { return false; }
  public boolean isPreferredNetworkOffloadSupported() { return false; }
  public boolean isTdlsSupported() { return false; }
  public boolean isEnhancedPowerReportingSupported() { return false; }
  public boolean is24GHzBandSupported() { return true; }
  public boolean is5GHzBandSupported() { return false; }
  public boolean is60GHzBandSupported() { return false; }
  public boolean is6GHzBandSupported() { return false; }
  public boolean isWifiStandardSupported(int standard) { return standard == ScanResult.WIFI_STANDARD_LEGACY; }
  public boolean isStaBridgedApConcurrencySupported() { return false; }
  public boolean isBridgedApConcurrencySupported() { return false; }
  public boolean isD2dSupportedWhenInfraStaDisabled() { return false; }
  public boolean isWpa3SaeSupported() { return false; }
  public boolean isWpa3SuiteBSupported() { return false; }
  public boolean isEnhancedOpenSupported() { return false; }
  public boolean isEasyConnectSupported() { return false; }
  public boolean isEasyConnectEnrolleeResponderModeSupported() { return false; }
  public boolean isWapiSupported() { return false; }
  public boolean isWpa3SaePublicKeySupported() { return false; }
  public boolean isPasspointTermsAndConditionsSupported() { return false; }
  public boolean isWpa3SaeH2eSupported() { return false; }
  public boolean isWifiDisplayR2Supported() { return false; }
  public boolean isDecoratedIdentitySupported() { return false; }
  public boolean isTrustOnFirstUseSupported() { return false; }
  public boolean isEasyConnectDppAkmSupported() { return false; }
  public boolean isTlsMinimumVersionSupported() { return false; }
  public boolean isTlsV13Supported() { return false; }
  public boolean isDualBandSimultaneousSupported() { return false; }
  public boolean isTidToLinkMappingNegotiationSupported() { return false; }
  public boolean isWepSupported() { return false; }
  public boolean isWpaPersonalSupported() { return true; }
  public boolean isAutoWakeupEnabled() { return false; }
  public boolean isAggressiveRoamingModeSupported() { return false; }
  public int getStaConcurrencyForMultiInternetMode() { return WIFI_MULTI_INTERNET_MODE_DISABLED; }
  public int getMaxNumberOfChannelsPerNetworkSpecifierRequest() { return 5; }
  public void reportCreateInterfaceImpact(int interfaceType, boolean requireNewInterface, Executor executor,
      java.util.function.BiConsumer<Boolean, java.util.Set<InterfaceCreationImpact>> resultCallback) {
    throw new SecurityException("reportCreateInterfaceImpact: uid " + android.os.Process.myUid() + " does not have android.permission.MANAGE_WIFI_INTERFACES.");
  }
  public void setSendDhcpHostnameRestriction(int restriction) { throw settings("setSendDhcpHostnameRestriction"); }
  public void querySendDhcpHostnameRestriction(Executor executor, java.util.function.IntConsumer resultsCallback) { throw settings("querySendDhcpHostnameRestriction"); }
  public void setPerSsidRoamingMode(WifiSsid ssid, int roamingMode) { throw settings("setPerSsidRoamingMode"); }
  public void removePerSsidRoamingMode(WifiSsid ssid) { throw settings("removePerSsidRoamingMode"); }
  public void getPerSsidRoamingModes(Executor executor, Consumer<java.util.Map<String, Integer>> resultsCallback) { throw settings("getPerSsidRoamingModes"); }
  public void allowAutojoinGlobal(boolean allowAutojoin) { throw settings("allowAutojoinGlobal"); }
  public void queryAutojoinGlobal(Executor executor, Consumer<Boolean> resultsCallback) { throw settings("queryAutojoinGlobal"); }

  // ---------------------------------------------------------------- signal levels (the platform's formulas)
  private static final int MIN_RSSI = -100, MAX_RSSI = -55;
  private static final int[] RSSI_THRESHOLDS = {-88, -77, -66, -55};
  @Deprecated public static int calculateSignalLevel(int rssi, int numLevels) {
    if (rssi <= MIN_RSSI) return 0;
    if (rssi >= MAX_RSSI) return numLevels - 1;
    float inputRange = MAX_RSSI - MIN_RSSI, outputRange = numLevels - 1;
    return (int) ((float) (rssi - MIN_RSSI) * outputRange / inputRange);
  }
  public int calculateSignalLevel(int rssi) {
    int level = 0;
    for (int t : RSSI_THRESHOLDS) if (rssi >= t) level++;
    return level;
  }
  public int getMaxSignalLevel() { return RSSI_THRESHOLDS.length; }
  public static int compareSignalLevel(int rssiA, int rssiB) { return rssiA - rssiB; }

  // ---------------------------------------------------------------- hotspots, TDLS and WPS: not available
  public boolean validateSoftApConfiguration(SoftApConfiguration config) { throw settings("validateSoftApConfiguration"); }
  public void startLocalOnlyHotspot(LocalOnlyHotspotCallback callback, Handler handler) {
    Handler h = handler != null ? handler : new Handler(Looper.getMainLooper());
    h.post(() -> callback.onFailed(LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE));
  }
  public void setTdlsEnabled(a2w.jdk.net.InetAddress remoteIPAddress, boolean enable) {}
  public void setTdlsEnabled(a2w.jdk.net.InetAddress remoteIPAddress, boolean enable, Executor executor, Consumer<Boolean> resultsCallback) {
    executor.execute(() -> resultsCallback.accept(false));
  }
  public void setTdlsEnabledWithMacAddress(String remoteMacAddress, boolean enable) {}
  public void setTdlsEnabledWithMacAddress(String remoteMacAddress, boolean enable, Executor executor, Consumer<Boolean> resultsCallback) {
    executor.execute(() -> resultsCallback.accept(false));
  }
  public void isTdlsOperationCurrentlyAvailable(Executor executor, Consumer<Boolean> resultsCallback) { executor.execute(() -> resultsCallback.accept(false)); }
  public void getMaxSupportedConcurrentTdlsSessions(Executor executor, Consumer<Integer> resultsCallback) { executor.execute(() -> resultsCallback.accept(0)); }
  public void getNumberOfEnabledTdlsSessions(Executor executor, Consumer<Integer> resultsCallback) { executor.execute(() -> resultsCallback.accept(0)); }
  /** (WPS is no longer supported: the callback fails, as on the platform) */
  @Deprecated public void startWps(WpsInfo config, WpsCallback listener) { if (listener != null) listener.onFailed(0 /* ERROR */); }
  @Deprecated public void cancelWps(WpsCallback listener) { if (listener != null) listener.onFailed(0 /* ERROR */); }

  // ---------------------------------------------------------------- locks (reference counted as on the platform; nothing to keep awake)
  public WifiLock createWifiLock(int lockType, String tag) { return new WifiLock(lockType, tag); }
  @Deprecated public WifiLock createWifiLock(String tag) { return new WifiLock(WIFI_MODE_FULL, tag); }
  public MulticastLock createMulticastLock(String tag) { return new MulticastLock(tag); }

  public class WifiLock {
    private final String mTag;
    private final int mLockType;
    private int mRefCount;
    private boolean mRefCounted = true, mHeld;
    private android.os.WorkSource mWorkSource;
    WifiLock(int lockType, String tag) { mTag = tag; mLockType = lockType; }
    public void acquire() {
      if (mRefCounted ? (++mRefCount == 1) : (!mHeld)) mHeld = true;
    }
    public void release() {
      if (mRefCounted ? (--mRefCount == 0) : (mHeld)) mHeld = false;
      if (mRefCount < 0) throw new RuntimeException("WifiLock under-locked " + mTag);
    }
    public void setReferenceCounted(boolean refCounted) { mRefCounted = refCounted; }
    public boolean isHeld() { return mHeld; }
    public void setWorkSource(android.os.WorkSource ws) { mWorkSource = ws; }
    @Override public String toString() {
      return "WifiLock{ " + mTag + "; type=" + mLockType + (mRefCounted ? "; refcounted: refcount = " + mRefCount : "; not refcounted")
          + "; held: " + (mHeld ? "yes" : "no") + " }";
    }
  }
  public class MulticastLock {
    private final String mTag;
    private int mRefCount;
    private boolean mRefCounted = true, mHeld;
    MulticastLock(String tag) { mTag = tag; }
    public void acquire() {
      if (mRefCounted ? (++mRefCount == 1) : (!mHeld)) mHeld = true;
    }
    public void release() {
      if (mRefCounted ? (--mRefCount == 0) : (mHeld)) mHeld = false;
      if (mRefCount < 0) throw new RuntimeException("MulticastLock under-locked " + mTag);
    }
    public void setReferenceCounted(boolean refCounted) { mRefCounted = refCounted; }
    public boolean isHeld() { return mHeld; }
    @Override public String toString() {
      return "MulticastLock{ " + mTag + (mRefCounted ? "; refcounted: refcount = " + mRefCount : "; not refcounted") + "; held: " + (mHeld ? "yes" : "no") + " }";
    }
  }

  // ---------------------------------------------------------------- callback types
  public static class LocalOnlyHotspotCallback {
    public static final int ERROR_NO_CHANNEL = 1, ERROR_GENERIC = 2, ERROR_INCOMPATIBLE_MODE = 3, ERROR_TETHERING_DISALLOWED = 4;
    public LocalOnlyHotspotCallback() {}
    public void onStarted(LocalOnlyHotspotReservation reservation) {}
    public void onStopped() {}
    public void onFailed(int reason) {}
  }
  /** a started local-only hotspot (never on the page) */
  public class LocalOnlyHotspotReservation implements AutoCloseable {
    private final SoftApConfiguration mConfig;
    LocalOnlyHotspotReservation(SoftApConfiguration config) { mConfig = config; }
    @Deprecated public WifiConfiguration getWifiConfiguration() { return null; }
    public SoftApConfiguration getSoftApConfiguration() { return mConfig; }
    @Override public void close() {}
  }
  public abstract static class ScanResultsCallback {
    public ScanResultsCallback() {}
    public abstract void onScanResultsAvailable();
  }
  public abstract static class SubsystemRestartTrackingCallback {
    public SubsystemRestartTrackingCallback() {}
    public abstract void onSubsystemRestarting();
    public abstract void onSubsystemRestarted();
  }
  public interface SuggestionConnectionStatusListener { void onConnectionStatus(WifiNetworkSuggestion wifiNetworkSuggestion, int failureReason); }
  public interface SuggestionUserApprovalStatusListener { void onUserApprovalStatusChange(int status); }
  public interface LocalOnlyConnectionFailureListener { void onConnectionFailed(WifiNetworkSpecifier wifiNetworkSpecifier, int failureReason); }
  @Deprecated public abstract static class WpsCallback {
    public WpsCallback() {}
    public abstract void onStarted(String pin);
    public abstract void onSucceeded();
    public abstract void onFailed(int reason);
  }
  /** the result of {@link #addNetworkPrivileged} */
  public static final class AddNetworkResult implements android.os.Parcelable {
    public static final int STATUS_SUCCESS = 0, STATUS_FAILURE_UNKNOWN = 1, STATUS_NO_PERMISSION = 2, STATUS_ADD_PASSPOINT_FAILURE = 3,
        STATUS_ADD_WIFI_CONFIG_FAILURE = 4, STATUS_INVALID_CONFIGURATION = 5, STATUS_NO_PERMISSION_MODIFY_CONFIG = 6,
        STATUS_NO_PERMISSION_MODIFY_PROXY_SETTING = 7, STATUS_NO_PERMISSION_MODIFY_MAC_RANDOMIZATION = 8, STATUS_FAILURE_UPDATE_NETWORK_KEYS = 9,
        STATUS_INVALID_CONFIGURATION_ENTERPRISE = 10;
    public final int statusCode, networkId;
    public AddNetworkResult(int statusCode, int networkId) { this.statusCode = statusCode; this.networkId = networkId; }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel dest, int flags) { dest.writeInt(statusCode); dest.writeInt(networkId); }
    public static final android.os.Parcelable.Creator<AddNetworkResult> CREATOR = new android.os.Parcelable.Creator<AddNetworkResult>() {
      @Override public AddNetworkResult createFromParcel(android.os.Parcel in) { return new AddNetworkResult(in.readInt(), in.readInt()); }
      @Override public AddNetworkResult[] newArray(int size) { return new AddNetworkResult[size]; }
    };
  }
  /** what creating an interface would cost other apps */
  public static class InterfaceCreationImpact {
    private final int mInterfaceType;
    private final java.util.Set<String> mPackages;
    public InterfaceCreationImpact(int interfaceType, java.util.Set<String> packages) { mInterfaceType = interfaceType; mPackages = packages; }
    public int getInterfaceType() { return mInterfaceType; }
    public java.util.Set<String> getPackages() { return mPackages; }
    @Override public boolean equals(Object that) {
      return that instanceof InterfaceCreationImpact && ((InterfaceCreationImpact) that).mInterfaceType == mInterfaceType
          && java.util.Objects.equals(((InterfaceCreationImpact) that).mPackages, mPackages);
    }
    @Override public int hashCode() { return java.util.Objects.hash(mInterfaceType, mPackages); }
  }
  /** the page's connection: connected (to an unnamed network), with the browser's downlink estimate as the link speed, or disconnected */
  static WifiInfo pageInfo(boolean connected, double downlinkMbps) {
    WifiInfo w = new WifiInfo();
    if (connected) {
      w.setSupplicantState(SupplicantState.COMPLETED);
      w.setBSSID(WifiInfo.DEFAULT_MAC_ADDRESS);
      if (downlinkMbps > 0) {
        w.setLinkSpeed((int) Math.round(downlinkMbps));
        w.setRxLinkSpeedMbps((int) Math.round(downlinkMbps));
      }
    } else {
      w.setSupplicantState(SupplicantState.DISCONNECTED);
    }
    return w;
  }
}
