package android.net;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;

/**
 * The page's connectivity as Android networks: one network while the browser is online, of the type the Network
 * Information API reports (Wi-Fi when the browser does not tell), with its bandwidth; offline, none. A reconnection or
 * a change of type is a new network. Callbacks run on the main thread (or the given handler) when the page goes online
 * or offline or its connection changes; the CONNECTIVITY_ACTION broadcast goes to registered receivers.
 */
public class ConnectivityManager {
  public static final String ACTION_BACKGROUND_DATA_SETTING_CHANGED = "android.net.conn.BACKGROUND_DATA_SETTING_CHANGED";
  public static final String ACTION_CAPTIVE_PORTAL_SIGN_IN = "android.net.conn.CAPTIVE_PORTAL";
  public static final String ACTION_RESTRICT_BACKGROUND_CHANGED = "android.net.conn.RESTRICT_BACKGROUND_CHANGED";
  public static final String CONNECTIVITY_ACTION = "android.net.conn.CONNECTIVITY_CHANGE";
  public static final int DEFAULT_NETWORK_PREFERENCE = 1;
  public static final String EXTRA_CAPTIVE_PORTAL = "android.net.extra.CAPTIVE_PORTAL";
  public static final String EXTRA_CAPTIVE_PORTAL_URL = "android.net.extra.CAPTIVE_PORTAL_URL";
  public static final String EXTRA_EXTRA_INFO = "extraInfo";
  public static final String EXTRA_IS_FAILOVER = "isFailover";
  public static final String EXTRA_NETWORK = "android.net.extra.NETWORK";
  public static final String EXTRA_NETWORK_INFO = "networkInfo";
  public static final String EXTRA_NETWORK_REQUEST = "android.net.extra.NETWORK_REQUEST";
  public static final String EXTRA_NETWORK_TYPE = "networkType";
  public static final String EXTRA_NO_CONNECTIVITY = "noConnectivity";
  public static final String EXTRA_OTHER_NETWORK_INFO = "otherNetwork";
  public static final String EXTRA_REASON = "reason";
  public static final int MULTIPATH_PREFERENCE_HANDOVER = 1;
  public static final int MULTIPATH_PREFERENCE_PERFORMANCE = 4;
  public static final int MULTIPATH_PREFERENCE_RELIABILITY = 2;
  public static final int RESTRICT_BACKGROUND_STATUS_DISABLED = 1;
  public static final int RESTRICT_BACKGROUND_STATUS_ENABLED = 3;
  public static final int RESTRICT_BACKGROUND_STATUS_WHITELISTED = 2;
  public static final int TYPE_BLUETOOTH = 7;
  public static final int TYPE_DUMMY = 8;
  public static final int TYPE_ETHERNET = 9;
  public static final int TYPE_MOBILE = 0;
  public static final int TYPE_MOBILE_DUN = 4;
  public static final int TYPE_MOBILE_HIPRI = 5;
  public static final int TYPE_MOBILE_MMS = 2;
  public static final int TYPE_MOBILE_SUPL = 3;
  public static final int TYPE_VPN = 17;
  public static final int TYPE_WIFI = 1;
  public static final int TYPE_WIMAX = 6;
  static final int MAX_NETWORK_TYPE = 18, TYPE_NONE = -1;
  static final int MULTIPATH_PREFERENCE_UNMETERED = MULTIPATH_PREFERENCE_HANDOVER | MULTIPATH_PREFERENCE_RELIABILITY | MULTIPATH_PREFERENCE_PERFORMANCE;

  // ---------------------------------------------------------------- the page's network (shared by all instances)
  private static a2w.Net.State sState;
  private static Network sNetwork;
  private static NetworkCapabilities sCaps;
  private static LinkProperties sLink;
  private static int sNextNetId = 100;
  private static Network sBound;
  private static final ArrayList<Reg> sRegs = new ArrayList<>();
  private static final ArrayList<OnNetworkActiveListener> sActiveListeners = new ArrayList<>();

  public ConnectivityManager() { ensure(); }

  private static void ensure() {
    if (sState != null) return;
    sState = a2w.Net.state();
    a2w.Net.watch();
    if (sState.online) connect(sState);
  }
  /** the Android transport of the page's connection */
  static int transport(a2w.Net.State s) {
    switch (s.type) {
      case "cellular": return NetworkCapabilities.TRANSPORT_CELLULAR;
      case "ethernet": return NetworkCapabilities.TRANSPORT_ETHERNET;
      case "bluetooth": return NetworkCapabilities.TRANSPORT_BLUETOOTH;
      default: return NetworkCapabilities.TRANSPORT_WIFI;   // wifi, wimax, other, unknown, or a browser that does not tell
    }
  }
  static NetworkCapabilities capsOf(a2w.Net.State s) {
    NetworkCapabilities nc = new NetworkCapabilities();
    int t = transport(s);
    nc.addTransportType(t);
    for (int c : new int[] {NetworkCapabilities.NET_CAPABILITY_VALIDATED, NetworkCapabilities.NET_CAPABILITY_NOT_ROAMING,
        NetworkCapabilities.NET_CAPABILITY_FOREGROUND, NetworkCapabilities.NET_CAPABILITY_NOT_CONGESTED, NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED}) {
      nc.addCapability(c);
    }
    if (t != NetworkCapabilities.TRANSPORT_CELLULAR && !s.saveData) nc.addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED);
    int down = s.downlinkMbps > 0 ? (int) Math.round(s.downlinkMbps * 1000) : t == NetworkCapabilities.TRANSPORT_CELLULAR ? 10000 : 30000;
    nc.setLinkBandwidths(down, down);   // the browser reports only the downlink
    nc.mOwnerUid = android.os.Process.myUid();
    return nc;
  }
  static LinkProperties linkOf(a2w.Net.State s) {
    LinkProperties lp = new LinkProperties();
    int t = transport(s);
    lp.setInterfaceName(t == NetworkCapabilities.TRANSPORT_CELLULAR ? "rmnet0" : t == NetworkCapabilities.TRANSPORT_ETHERNET ? "eth0"
        : t == NetworkCapabilities.TRANSPORT_BLUETOOTH ? "bt-pan" : "wlan0");
    lp.setMtu(1500);
    return lp;
  }
  private static void connect(a2w.Net.State s) {
    sNetwork = new Network(sNextNetId++);
    sCaps = capsOf(s);
    sLink = linkOf(s);
  }

  /** the page went online or offline, or its connection changed */
  public static void onPageChange() {
    if (sState == null) return;   // nobody asked yet: read at first use
    a2w.Net.State s = a2w.Net.state();
    if (s.sameAs(sState)) return;
    a2w.Net.State old = sState;
    sState = s;
    Network lost = null;
    boolean typeChanged = transport(old) != transport(s);
    if (sNetwork != null && (!s.online || typeChanged)) {
      lost = sNetwork;
      sNetwork = null; sCaps = null; sLink = null;
    }
    boolean available = false;
    if (s.online && sNetwork == null) {
      connect(s);
      available = true;
    } else if (s.online) {
      sCaps = capsOf(s);
    }
    for (Reg r : new ArrayList<>(sRegs)) r.update(lost);
    if (available) for (OnNetworkActiveListener l : new ArrayList<>(sActiveListeners)) l.onNetworkActive();
    broadcast(old);
  }
  private static void broadcast(a2w.Net.State old) {
    android.app.Application app = a2w.ActivityThread.application();
    if (app == null) return;
    NetworkInfo info = infoOf(sState, sNetwork != null);
    Intent i = new Intent(CONNECTIVITY_ACTION);
    i.putExtra(EXTRA_NETWORK_INFO, info);
    i.putExtra(EXTRA_NETWORK_TYPE, info.getType());
    if (sNetwork == null) i.putExtra(EXTRA_NO_CONNECTIVITY, true);
    app.sendBroadcast(i);
  }

  static int legacyType(a2w.Net.State s) {
    switch (transport(s)) {
      case NetworkCapabilities.TRANSPORT_CELLULAR: return TYPE_MOBILE;
      case NetworkCapabilities.TRANSPORT_ETHERNET: return TYPE_ETHERNET;
      case NetworkCapabilities.TRANSPORT_BLUETOOTH: return TYPE_BLUETOOTH;
      default: return TYPE_WIFI;
    }
  }
  /** @hide ConnectivityManager.getNetworkTypeName */
  public static String getNetworkTypeName(int type) { return typeName(type); }
  private static String typeName(int type) {
    switch (type) {
      case TYPE_MOBILE: return "MOBILE";
      case TYPE_WIFI: return "WIFI";
      case TYPE_ETHERNET: return "ETHERNET";
      case TYPE_BLUETOOTH: return "BLUETOOTH";
      default: return Integer.toString(type);
    }
  }
  /** the 3GPP network subtype closest to the browser's effective type (cellular only) */
  private static int subtype(a2w.Net.State s) {
    if (transport(s) != NetworkCapabilities.TRANSPORT_CELLULAR) return 0;
    switch (s.effectiveType) {
      case "slow-2g": case "2g": return 2;    // EDGE
      case "3g": return 10;                   // HSPA
      case "4g": return 13;                   // LTE
      default: return 0;
    }
  }
  private static String subtypeName(int subtype) {
    switch (subtype) {
      case 2: return "EDGE";
      case 10: return "HSPA";
      case 13: return "LTE";
      default: return "";
    }
  }
  static NetworkInfo infoOf(a2w.Net.State s, boolean connected) {
    int type = legacyType(s), sub = subtype(s);
    NetworkInfo n = new NetworkInfo(type, sub, typeName(type), subtypeName(sub));
    n.setDetailedState(connected ? NetworkInfo.DetailedState.CONNECTED : NetworkInfo.DetailedState.DISCONNECTED, null, null);
    n.setAvailable(connected);
    return n;
  }

  // ---------------------------------------------------------------- legacy network types
  public static boolean isNetworkTypeValid(int networkType) { return TYPE_NONE < networkType && networkType <= MAX_NETWORK_TYPE; }
  @Deprecated public void setNetworkPreference(int preference) {}
  @Deprecated public int getNetworkPreference() { return TYPE_NONE; }   // (the platform's default since API 21)
  /**
   * (API 1-25) the legacy route request: it holds for the network type the page's network is (a browser routes
   * every address through it), not for others.
   */
  @Deprecated public boolean requestRouteToHost(int networkType, int hostAddress) {
    if (!isNetworkTypeValid(networkType)) return false;
    NetworkInfo active = getActiveNetworkInfo();
    return active != null && active.isConnected() && active.getType() == networkType;
  }
  /**
   * (API 1-25) the legacy mobile features ("enableMMS", "enableSUPL" and the like, ConnectivityService's
   * networkCapabilitiesForFeature): there is no mobile network to bring up for them, so the request fails
   * (PhoneConstants.APN_REQUEST_FAILED); other types and features are not features (-1).
   */
  @Deprecated public int startUsingNetworkFeature(int networkType, String feature) {
    return legacyFeature(networkType, feature) ? 3 : -1;
  }
  /** (API 1-25) nothing was started for a feature, so there is nothing to stop: -1 */
  @Deprecated public int stopUsingNetworkFeature(int networkType, String feature) {
    return -1;
  }
  private static boolean legacyFeature(int networkType, String feature) {
    if (networkType != TYPE_MOBILE || feature == null) return false;
    switch (feature) {
      case "enableCBS": case "enableDUN": case "enableDUNAlways": case "enableFOTA": case "enableHIPRI":
      case "enableIMS": case "enableMMS": case "enableSUPL":
        return true;
      default:
        return false;
    }
  }

  @Deprecated public NetworkInfo getActiveNetworkInfo() { return sNetwork == null ? null : infoOf(sState, true); }
  /** the page's type when it is connected; Wi-Fi and mobile otherwise exist, disconnected, as on a phone */
  @Deprecated public NetworkInfo getNetworkInfo(int networkType) {
    if (sNetwork != null && legacyType(sState) == networkType) return infoOf(sState, true);
    if (networkType == TYPE_WIFI || networkType == TYPE_MOBILE) {
      NetworkInfo n = new NetworkInfo(networkType, 0, typeName(networkType), "");
      n.setDetailedState(NetworkInfo.DetailedState.DISCONNECTED, null, null);
      return n;
    }
    return null;
  }
  @Deprecated public NetworkInfo getNetworkInfo(Network network) { return network != null && network.equals(sNetwork) ? infoOf(sState, true) : null; }
  @Deprecated public NetworkInfo[] getAllNetworkInfo() { return sNetwork == null ? new NetworkInfo[0] : new NetworkInfo[] {infoOf(sState, true)}; }
  @Deprecated public boolean getBackgroundDataSetting() { return true; }

  // ---------------------------------------------------------------- networks
  public Network getActiveNetwork() { return sNetwork; }
  /** a NAT-T keepalive for an IPsec UDP encapsulation socket (refused when started: the page's network offloads none) */
  public SocketKeepalive createSocketKeepalive(Network network, IpSecManager.UdpEncapsulationSocket socket, a2w.jdk.net.InetAddress source,
      a2w.jdk.net.InetAddress destination, java.util.concurrent.Executor executor, SocketKeepalive.Callback callback) {
    return new SocketKeepalive.Natt(network, socket, source, destination, executor, callback);
  }
  public Network[] getAllNetworks() { return sNetwork == null ? new Network[0] : new Network[] {sNetwork}; }
  public LinkProperties getLinkProperties(Network network) {
    if (network == null || !network.equals(sNetwork)) return null;
    LinkProperties lp = new LinkProperties();
    lp.setInterfaceName(sLink.getInterfaceName());
    lp.setMtu(sLink.getMtu());
    return lp;
  }
  public NetworkCapabilities getNetworkCapabilities(Network network) {
    return network != null && network.equals(sNetwork) ? new NetworkCapabilities(sCaps) : null;
  }
  /** metered unless the network says otherwise; with no network, metered (as the platform answers) */
  public boolean isActiveNetworkMetered() { return sCaps == null || !sCaps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED); }
  /** Data Saver is the browser's Save-Data preference */
  public int getRestrictBackgroundStatus() {
    if (sState == null) ensure();
    return sState.saveData && isActiveNetworkMetered() ? RESTRICT_BACKGROUND_STATUS_ENABLED : RESTRICT_BACKGROUND_STATUS_DISABLED;
  }
  public int getMultipathPreference(Network network) {
    NetworkCapabilities nc = getNetworkCapabilities(network != null ? network : sNetwork);
    return nc != null && nc.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) ? MULTIPATH_PREFERENCE_UNMETERED : 0;
  }
  public ProxyInfo getDefaultProxy() { return null; }   // the browser applies its own proxy
  public byte[] getNetworkWatchlistConfigHash() { return null; }
  public int getConnectionOwnerUid(int protocol, a2w.jdk.net.InetSocketAddress local, a2w.jdk.net.InetSocketAddress remote) {
    throw new SecurityException("getConnectionOwnerUid: only the active VPN app may call");
  }
  public boolean bindProcessToNetwork(Network network) {
    if (network != null && !network.equals(sNetwork)) return false;
    sBound = network;
    return true;
  }
  @Deprecated public static boolean setProcessDefaultNetwork(Network network) {
    if (network != null && !network.equals(sNetwork)) return false;
    sBound = network;
    return true;
  }
  public Network getBoundNetworkForProcess() { return sBound; }
  @Deprecated public static Network getProcessDefaultNetwork() { return sBound; }
  /** the page's network reports its own state: nothing to re-evaluate */
  public void reportBadNetwork(Network network) {}
  public void reportNetworkConnectivity(Network network, boolean hasConnectivity) {}
  /** the callbacks registered for the network hear its capabilities again */
  public boolean requestBandwidthUpdate(Network network) {
    if (network == null || !network.equals(sNetwork)) return false;
    for (Reg r : new ArrayList<>(sRegs)) if (network.equals(r.network)) r.post(() -> r.cb.onCapabilitiesChanged(network, new NetworkCapabilities(sCaps)));
    return true;
  }
  public void addDefaultNetworkActiveListener(OnNetworkActiveListener l) { sActiveListeners.add(l); }
  public void removeDefaultNetworkActiveListener(OnNetworkActiveListener l) {
    if (!sActiveListeners.remove(l)) throw new IllegalArgumentException("Listener was not registered.");
  }
  public boolean isDefaultNetworkActive() { return sNetwork != null; }

  // ---------------------------------------------------------------- callbacks
  public static class NetworkCallback {
    public static final int FLAG_INCLUDE_LOCATION_INFO = 1;
    final int mFlags;
    public NetworkCallback() { this(0); }
    public NetworkCallback(int flags) {
      if ((flags & ~FLAG_INCLUDE_LOCATION_INFO) != 0) throw new IllegalArgumentException("Invalid flags");
      mFlags = flags;
    }
    public void onAvailable(Network network) {}
    public void onLosing(Network network, int maxMsToLive) {}
    public void onLost(Network network) {}
    public void onUnavailable() {}
    public void onCapabilitiesChanged(Network network, NetworkCapabilities networkCapabilities) {}
    public void onLinkPropertiesChanged(Network network, LinkProperties linkProperties) {}
    public void onBlockedStatusChanged(Network network, boolean blocked) {}
  }
  public interface OnNetworkActiveListener { void onNetworkActive(); }

  /** a registered callback or pending intent with its request, and the network it was told of */
  private static final class Reg {
    final NetworkRequest request;
    final NetworkCallback cb;
    final PendingIntent op;
    final Handler handler;
    final boolean request_;
    Network network;
    NetworkCapabilities told;
    Runnable timeout;
    Reg(NetworkRequest request, NetworkCallback cb, PendingIntent op, Handler handler, boolean isRequest) {
      this.request = request; this.cb = cb; this.op = op; this.request_ = isRequest;
      this.handler = handler != null ? handler : new Handler(Looper.getMainLooper());
    }
    void post(Runnable r) { handler.post(r); }
    /** tells the callback what changed since it was last told */
    void update(Network lostNetwork) {
      if (network != null && network.equals(lostNetwork)) {
        Network n = network;
        network = null; told = null;
        if (cb != null) post(() -> cb.onLost(n));
      }
      boolean satisfies = sNetwork != null && request.canBeSatisfiedBy(sCaps);
      if (network != null && !satisfies) {
        Network n = network;
        network = null; told = null;
        if (cb != null) post(() -> cb.onLost(n));
      } else if (network == null && satisfies) {
        Network n = network = sNetwork;
        NetworkCapabilities nc = told = new NetworkCapabilities(sCaps);
        LinkProperties lp = new LinkProperties();
        lp.setInterfaceName(sLink.getInterfaceName());
        lp.setMtu(sLink.getMtu());
        if (timeout != null) { handler.removeCallbacks(timeout); timeout = null; }
        if (cb != null) {
          post(() -> {
            cb.onAvailable(n);
            cb.onCapabilitiesChanged(n, nc);
            cb.onLinkPropertiesChanged(n, lp);
            cb.onBlockedStatusChanged(n, false);
          });
        } else if (op != null) {
          android.app.Application app = a2w.ActivityThread.application();
          Intent i = new Intent().putExtra(EXTRA_NETWORK, n).putExtra(EXTRA_NETWORK_REQUEST, request);
          post(() -> { try { op.send(app, 0, i); } catch (PendingIntent.CanceledException e) { sRegs.remove(this); } });
        }
      } else if (network != null && !sCaps.equals(told)) {
        Network n = network;
        NetworkCapabilities nc = told = new NetworkCapabilities(sCaps);
        if (cb != null) post(() -> cb.onCapabilitiesChanged(n, nc));
      }
    }
  }
  private static Reg find(NetworkCallback cb) {
    for (Reg r : sRegs) if (r.cb == cb) return r;
    return null;
  }
  private static Reg find(PendingIntent op) {
    for (Reg r : sRegs) if (r.op != null && r.op.equals(op)) return r;
    return null;
  }
  private Reg add(NetworkRequest request, NetworkCallback cb, PendingIntent op, Handler handler, boolean isRequest) {
    if (request == null) throw new IllegalArgumentException("null NetworkCapabilities");
    if (cb == null && op == null) throw new IllegalArgumentException("null NetworkCallback");
    if (cb != null && find(cb) != null) throw new IllegalArgumentException("NetworkCallback was already registered");
    if (op != null) { Reg old = find(op); if (old != null) sRegs.remove(old); }
    Reg r = new Reg(request, cb, op, handler, isRequest);
    sRegs.add(r);
    r.update(null);
    return r;
  }
  private static NetworkRequest defaultRequest() { return new NetworkRequest.Builder().build(); }

  public void registerNetworkCallback(NetworkRequest request, NetworkCallback networkCallback) { add(request, networkCallback, null, null, false); }
  public void registerNetworkCallback(NetworkRequest request, NetworkCallback networkCallback, Handler handler) { add(request, networkCallback, null, handler, false); }
  public void registerNetworkCallback(NetworkRequest request, PendingIntent operation) {
    if (operation == null) throw new NullPointerException("PendingIntent cannot be null.");
    add(request, null, operation, null, false);
  }
  public void registerDefaultNetworkCallback(NetworkCallback networkCallback) { add(defaultRequest(), networkCallback, null, null, false); }
  public void registerDefaultNetworkCallback(NetworkCallback networkCallback, Handler handler) { add(defaultRequest(), networkCallback, null, handler, false); }
  public void registerBestMatchingNetworkCallback(NetworkRequest request, NetworkCallback networkCallback, Handler handler) {
    add(request, networkCallback, null, handler, false);
  }
  public void requestNetwork(NetworkRequest request, NetworkCallback networkCallback) { add(request, networkCallback, null, null, true); }
  public void requestNetwork(NetworkRequest request, NetworkCallback networkCallback, Handler handler) { add(request, networkCallback, null, handler, true); }
  public void requestNetwork(NetworkRequest request, NetworkCallback networkCallback, int timeoutMs) { requestNetwork(request, networkCallback, null, timeoutMs); }
  /** without a satisfying network within the timeout: onUnavailable, and the request is released */
  public void requestNetwork(NetworkRequest request, NetworkCallback networkCallback, Handler handler, int timeoutMs) {
    if (timeoutMs <= 0) throw new IllegalArgumentException("Non-positive timeoutMs: " + timeoutMs);
    Reg r = add(request, networkCallback, null, handler, true);
    if (r.network == null) {
      r.timeout = () -> {
        if (r.network != null || !sRegs.remove(r)) return;
        networkCallback.onUnavailable();
      };
      r.handler.postDelayed(r.timeout, timeoutMs);
    }
  }
  public void requestNetwork(NetworkRequest request, PendingIntent operation) {
    if (operation == null) throw new NullPointerException("PendingIntent cannot be null.");
    add(request, null, operation, null, true);
  }
  public void releaseNetworkRequest(PendingIntent operation) {
    if (operation == null) throw new NullPointerException("PendingIntent cannot be null.");
    Reg r = find(operation);
    if (r != null) sRegs.remove(r);
  }
  public void unregisterNetworkCallback(NetworkCallback networkCallback) {
    if (networkCallback == null) throw new IllegalArgumentException("null NetworkCallback");
    Reg r = find(networkCallback);
    if (r == null) throw new IllegalArgumentException("NetworkCallback was not registered");
    sRegs.remove(r);
    if (r.timeout != null) r.handler.removeCallbacks(r.timeout);
  }
  public void unregisterNetworkCallback(PendingIntent operation) { releaseNetworkRequest(operation); }
}
