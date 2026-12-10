package a2w;

import android.net.nsd.AdvertisingRequest;
import android.net.nsd.DiscoveryRequest;
import android.net.nsd.INsdManager;
import android.net.nsd.INsdManagerCallback;
import android.net.nsd.INsdServiceConnector;
import android.net.nsd.IOffloadEngine;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.RemoteException;
import android.util.Log;
import a2w.jdk.net.InetAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * (not API) The network service discovery service (NsdService) for the app: the page can't send or hear multicast
 * DNS, so the services discovered are those the app advertises itself, as on a network with only this device. A
 * registration takes a free name (a name in use gets " (2)", " (3)"...), discoveries of its type find it and lose it
 * when it is unregistered, and resolving gives the loopback address with its port and attributes. Every NsdManager
 * client connects with its callback; listener keys are the client's.
 */
public final class NsdService extends INsdManager.Stub {
  private static final String TAG = "NsdService";
  private static NsdService sInstance;
  public static synchronized NsdService get() {
    if (sInstance == null) sInstance = new NsdService();
    return sInstance;
  }
  private NsdService() {}

  /** an advertised service */
  static final class Registration {
    final Client client;
    final int key;
    final NsdServiceInfo info;
    Registration(Client client, int key, NsdServiceInfo info) { this.client = client; this.key = key; this.info = info; }
  }
  /** a discovery going on */
  static final class Discovery {
    final Client client;
    final int key;
    final String type, subtype;
    Discovery(Client client, int key, String type, String subtype) { this.client = client; this.key = key; this.type = type; this.subtype = subtype; }
  }
  /** a service info callback */
  static final class Watch {
    final Client client;
    final int key;
    final String name, type;
    Watch(Client client, int key, String name, String type) { this.client = client; this.key = key; this.name = name; this.type = type; }
  }
  private final ArrayList<Registration> mRegistrations = new ArrayList<>();
  private final ArrayList<Discovery> mDiscoveries = new ArrayList<>();
  private final ArrayList<Watch> mWatches = new ArrayList<>();

  @Override public INsdServiceConnector connect(INsdManagerCallback cb, boolean useJavaBackend) { return new Client(cb); }

  /** "_http._tcp" (case and a trailing dot aside); a subtype given as "_sub._sub._http._tcp" or "_http._tcp,_sub" */
  private static String[] parseType(String t) {
    if (t == null) return new String[] {"", null};
    String s = t.trim().toLowerCase(Locale.ROOT);
    if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
    String sub = null;
    int comma = s.indexOf(',');
    if (comma >= 0) { sub = s.substring(comma + 1); s = s.substring(0, comma); }
    int i = s.indexOf("._sub.");
    if (i >= 0) { sub = s.substring(0, i); s = s.substring(i + 6); }
    return new String[] {s, sub};
  }
  private static boolean matches(Discovery d, NsdServiceInfo info) {
    String[] t = parseType(info.getServiceType());
    if (!t[0].equals(d.type)) return false;
    if (d.subtype == null) return true;
    if (d.subtype.equals(t[1])) return true;
    for (String s : info.getSubtypes()) if (d.subtype.equals(s.toLowerCase(Locale.ROOT))) return true;
    return false;
  }

  /** what discovery reports of a service: its name and type (and the network); resolution adds the rest */
  private static NsdServiceInfo found(NsdServiceInfo info) {
    NsdServiceInfo f = new NsdServiceInfo();
    f.setServiceName(info.getServiceName());
    f.setServiceType(parseType(info.getServiceType())[0] + ".");
    f.setNetwork(info.getNetwork());
    return f;
  }
  /** the resolved service: the loopback address, the port, the attributes and subtypes */
  private static NsdServiceInfo resolved(NsdServiceInfo info) {
    NsdServiceInfo r = new NsdServiceInfo();
    r.setServiceName(info.getServiceName());
    r.setServiceType(parseType(info.getServiceType())[0]);
    r.setPort(info.getPort());
    r.setNetwork(info.getNetwork());
    r.setSubtypes(info.getSubtypes());
    for (Map.Entry<String, byte[]> e : info.getAttributes().entrySet()) {
      byte[] v = e.getValue();
      r.setAttribute(e.getKey(), v == null ? null : new String(v, java.nio.charset.StandardCharsets.UTF_8));
    }
    // the service's own host and addresses, or this device's (the loopback address: the page's only one)
    r.setHostname(info.getHostname());
    if (info.getHostname() != null && !info.getHostAddresses().isEmpty()) r.setHostAddresses(info.getHostAddresses());
    else r.setHostAddresses(Collections.singletonList(InetAddress.getLoopbackAddress()));
    return r;
  }

  /** a service with a port: a registration of a host alone, or of a name reserved with a key, isn't one to find */
  private static boolean discoverable(Registration r) {
    return r.info.getServiceName() != null && !r.info.getServiceName().isEmpty() && r.info.getPort() > 0;
  }

  private synchronized Registration byName(String name, String type) {
    if (name == null) return null;
    String t = parseType(type)[0];
    for (Registration r : mRegistrations) {
      if (discoverable(r) && r.info.getServiceName().equalsIgnoreCase(name) && parseType(r.info.getServiceType())[0].equals(t)) return r;
    }
    return null;
  }

  /** one NsdManager's connection */
  final class Client extends INsdServiceConnector.Stub {
    final INsdManagerCallback cb;
    Client(INsdManagerCallback cb) { this.cb = cb; }

    private void call(Callback c) {
      try { c.run(); } catch (RemoteException | RuntimeException e) { Log.w(TAG, "callback", e); }
    }

    @Override public void registerService(int key, AdvertisingRequest request) {
      NsdServiceInfo in = request.getServiceInfo();
      String type = parseType(in.getServiceType())[0];
      boolean hasService = in.getServiceName() != null && !in.getServiceName().isEmpty();
      if (hasService && !type.matches("_[a-z0-9-]+\\._(tcp|udp)") || in.getPort() < 0 || in.getPort() > 65535) {
        call(() -> cb.onRegisterServiceFailed(key, NsdManager.FAILURE_BAD_PARAMETERS));
        return;
      }
      Registration reg;
      synchronized (NsdService.this) {
        for (Registration r : mRegistrations) {
          if (r.client == this && r.key == key) {
            call(() -> cb.onRegisterServiceFailed(key, NsdManager.FAILURE_ALREADY_ACTIVE));
            return;
          }
        }
        NsdServiceInfo info = new NsdServiceInfo();
        if (hasService) {
          // a name in use: the next free "name (n)", as the mDNS responder renames a conflicting service
          String name = in.getServiceName();
          for (int n = 2; byName(name, type) != null; n++) name = in.getServiceName() + " (" + n + ")";
          info.setServiceName(name);
          info.setServiceType(type);
        }
        info.setPort(in.getPort());
        info.setNetwork(in.getNetwork());
        info.setSubtypes(in.getSubtypes());
        info.setHostname(in.getHostname());
        info.setHostAddresses(in.getHostAddresses());
        for (Map.Entry<String, byte[]> e : in.getAttributes().entrySet()) {
          byte[] v = e.getValue();
          info.setAttribute(e.getKey(), v == null ? null : new String(v, java.nio.charset.StandardCharsets.UTF_8));
        }
        reg = new Registration(this, key, info);
        mRegistrations.add(reg);
      }
      NsdServiceInfo done = new NsdServiceInfo();
      done.setServiceName(reg.info.getServiceName());
      done.setServiceType(reg.info.getServiceType());
      done.setPort(reg.info.getPort());
      done.setHostname(reg.info.getHostname());
      call(() -> cb.onRegisterServiceSucceeded(key, done));
      if (discoverable(reg)) announce(reg, true);
    }

    @Override public void unregisterService(int key) {
      Registration gone = null;
      synchronized (NsdService.this) {
        for (Registration r : mRegistrations) if (r.client == this && r.key == key) gone = r;
        if (gone != null) mRegistrations.remove(gone);
      }
      if (gone == null) {
        call(() -> cb.onUnregisterServiceFailed(key, NsdManager.FAILURE_INTERNAL_ERROR));
        return;
      }
      call(() -> cb.onUnregisterServiceSucceeded(key));
      if (discoverable(gone)) announce(gone, false);
    }

    @Override public void discoverServices(int key, DiscoveryRequest request) {
      String[] t = parseType(request.getServiceType());
      if (!t[0].matches("_[a-z0-9-]+\\._(tcp|udp)")) {
        call(() -> cb.onDiscoverServicesFailed(key, NsdManager.FAILURE_INTERNAL_ERROR));
        return;
      }
      String sub = request.getSubtype() != null ? request.getSubtype().toLowerCase(Locale.ROOT) : t[1];
      Discovery d = new Discovery(this, key, t[0], sub);
      ArrayList<Registration> now;
      synchronized (NsdService.this) {
        mDiscoveries.add(d);
        now = new ArrayList<>(mRegistrations);
      }
      call(() -> cb.onDiscoverServicesStarted(key, request));
      for (Registration r : now) if (discoverable(r) && matches(d, r.info)) call(() -> cb.onServiceFound(key, found(r.info)));
    }

    @Override public void stopDiscovery(int key) {
      boolean removed;
      synchronized (NsdService.this) { removed = mDiscoveries.removeIf(d -> d.client == this && d.key == key); }
      if (removed) call(() -> cb.onStopDiscoverySucceeded(key));
      else call(() -> cb.onStopDiscoveryFailed(key, NsdManager.FAILURE_OPERATION_NOT_RUNNING));
    }

    @Override public void resolveService(int key, NsdServiceInfo info) {
      Registration r = byName(info.getServiceName(), info.getServiceType());
      if (r == null) call(() -> cb.onResolveServiceFailed(key, NsdManager.FAILURE_INTERNAL_ERROR));
      else call(() -> cb.onResolveServiceSucceeded(key, resolved(r.info)));
    }

    @Override public void stopResolution(int key) { call(() -> cb.onStopResolutionSucceeded(key)); }

    @Override public void registerServiceInfoCallback(int key, NsdServiceInfo info) {
      Watch w = new Watch(this, key, info.getServiceName(), parseType(info.getServiceType())[0]);
      synchronized (NsdService.this) { mWatches.add(w); }
      Registration r = byName(info.getServiceName(), info.getServiceType());
      if (r != null) call(() -> cb.onServiceUpdated(key, resolved(r.info)));
    }

    @Override public void unregisterServiceInfoCallback(int key) {
      synchronized (NsdService.this) { mWatches.removeIf(w -> w.client == this && w.key == key); }
      call(() -> cb.onServiceInfoCallbackUnregistered(key));
    }

    @Override public void startDaemon() {}
    /** no interface offloads mDNS here: engines are kept, and never asked */
    @Override public void registerOffloadEngine(String ifaceName, IOffloadEngine engine, long capabilities, long type) {
      ActivityThread.baseContext().enforceCallingOrSelfPermission("android.permission.NETWORK_SETTINGS", "registerOffloadEngine");
    }
    @Override public void unregisterOffloadEngine(IOffloadEngine engine) {}
  }

  interface Callback { void run() throws RemoteException; }

  /** a service registered (or unregistered): the discoveries of its type find (lose) it, its callbacks hear */
  private void announce(Registration r, boolean up) {
    ArrayList<Discovery> ds;
    ArrayList<Watch> ws;
    synchronized (this) {
      ds = new ArrayList<>(mDiscoveries);
      ws = new ArrayList<>(mWatches);
    }
    for (Discovery d : ds) {
      if (!matches(d, r.info)) continue;
      d.client.call(() -> {
        if (up) d.client.cb.onServiceFound(d.key, found(r.info));
        else d.client.cb.onServiceLost(d.key, found(r.info));
      });
    }
    String type = parseType(r.info.getServiceType())[0];
    for (Watch w : ws) {
      if (!w.name.equalsIgnoreCase(r.info.getServiceName()) || !w.type.equals(type)) continue;
      w.client.call(() -> {
        if (up) w.client.cb.onServiceUpdated(w.key, resolved(r.info));
        else w.client.cb.onServiceUpdatedLost(w.key);
      });
    }
  }
}
