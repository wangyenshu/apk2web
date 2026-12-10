package a2w;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.ResolveInfo;
import android.media.AudioManager;
import android.media.IMediaRoute2ProviderService;
import android.media.IMediaRoute2ProviderServiceCallback;
import android.media.IMediaRouter2;
import android.media.IMediaRouterService;
import android.media.MediaRoute2Info;
import android.media.MediaRoute2ProviderInfo;
import android.media.MediaRoute2ProviderService;
import android.media.RouteDiscoveryPreference;
import android.media.RouteListingPreference;
import android.media.RoutingSessionInfo;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.RemoteException;
import android.util.Log;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;

/**
 * The media router service's MediaRouter2 side (MediaRouter2ServiceImpl, SystemMediaRoute2Provider and
 * MediaRoute2ProviderServiceProxy, written again for one process): the system provider's routes (the device's speaker;
 * an app without MODIFY_AUDIO_ROUTING sees it as the default route) and its session, and the route provider services
 * the app declares, bound while a router asks for routes. Routers hear of the routes and of the sessions they make,
 * as AOSP's routers do; requests go to the provider of the route with the route's and session's original ids.
 */
public final class MediaRouterService implements IMediaRouterService {
  private static final String TAG = "MediaRouterService";
  public static final String SYSTEM_PROVIDER_ID = "com.android.server.media/.SystemMediaRoute2Provider";
  static final String SYSTEM_SESSION_ID = "SYSTEM_SESSION";
  private static MediaRouterService sInstance;
  /** set while the service calls a provider (its stub takes calls from the system only) */
  private static boolean sCallingProvider;

  public static synchronized MediaRouterService get() {
    if (sInstance == null) sInstance = new MediaRouterService();
    return sInstance;
  }
  /** (MediaRoute2ProviderService's stub) whether the media router service makes the call */
  public static boolean callingProvider() { return sCallingProvider; }

  private final Object mLock = new Object();
  private final Handler mHandler = new Handler(Looper.getMainLooper());
  private final ArrayList<RouterRecord> mRouters = new ArrayList<>();
  private ArrayList<ProviderProxy> mProviders;
  private final HashMap<Long, Object[]> mPendingRequests = new HashMap<>();
  private int mNextRouterId = 1;
  private MediaRoute2Info mDeviceRoute;
  private boolean mWatchingVolume;

  private static final class RouterRecord {
    final IMediaRouter2 router;
    final String packageName;
    final int id;
    RouteDiscoveryPreference preference = RouteDiscoveryPreference.EMPTY;
    RouteListingPreference listing;
    int scanningState;
    RouterRecord(IMediaRouter2 router, String packageName, int id) { this.router = router; this.packageName = packageName; this.id = id; }
  }

  /** a route provider service of the app, bound while routes are wanted or it has sessions */
  private final class ProviderProxy implements ServiceConnection {
    final ComponentName component;
    final String uniqueId;
    IMediaRoute2ProviderService service;
    boolean binding;
    MediaRoute2ProviderInfo info;
    final ArrayList<RoutingSessionInfo> sessions = new ArrayList<>();
    RouteDiscoveryPreference lastPreference;
    final Callback callback = new Callback();

    ProviderProxy(ComponentName component) { this.component = component; this.uniqueId = component.flattenToShortString(); }

    void updateBinding(RouteDiscoveryPreference preference) {
      boolean want = !preference.getPreferredFeatures().isEmpty() || !sessions.isEmpty();
      if (want && service == null && !binding) {
        binding = true;
        try {
          Intent i = new Intent(MediaRoute2ProviderService.SERVICE_INTERFACE).setComponent(component);
          if (!context().bindService(i, this, Context.BIND_AUTO_CREATE)) binding = false;
        } catch (RuntimeException e) {
          Log.w(TAG, "Cannot bind " + component, e);
          binding = false;
        }
      }
      lastPreference = preference;
      if (service != null) call(() -> service.updateDiscoveryPreference(preference));
    }

    @Override public void onServiceConnected(ComponentName name, IBinder binder) {
      binding = false;
      service = IMediaRoute2ProviderService.Stub.asInterface(binder);
      if (service == null) return;
      call(() -> service.setCallback(callback));
      if (lastPreference != null) call(() -> service.updateDiscoveryPreference(lastPreference));
    }
    @Override public void onServiceDisconnected(ComponentName name) {
      service = null;
      info = null;
      routesChanged();
    }

    /** the provider's reports: its routes, sessions made, updated and released, failed requests */
    final class Callback extends IMediaRoute2ProviderServiceCallback.Stub {
      @Override public void notifyProviderUpdated(MediaRoute2ProviderInfo providerInfo) {
        mHandler.post(() -> {
          MediaRoute2ProviderInfo.Builder b = new MediaRoute2ProviderInfo.Builder(providerInfo).setUniqueId(component.getPackageName(), uniqueId);
          info = b.build();
          routesChanged();
        });
      }
      @Override public void notifySessionCreated(long requestId, RoutingSessionInfo sessionInfo) {
        mHandler.post(() -> {
          RoutingSessionInfo s = sessionInfo == null ? null : new RoutingSessionInfo.Builder(sessionInfo).setProviderId(uniqueId).build();
          if (s != null) { replaceSession(s); }
          Object[] pending;
          synchronized (mLock) { pending = mPendingRequests.remove(requestId); }
          if (pending == null) { if (s != null) sessionChanged(s); return; }
          RouterRecord r = (RouterRecord) pending[0];
          int routerRequestId = (Integer) pending[1];
          call(() -> r.router.notifySessionCreated(routerRequestId, s));
        });
      }
      @Override public void notifySessionsUpdated(List<RoutingSessionInfo> sessionInfos) {
        mHandler.post(() -> {
          for (RoutingSessionInfo si : sessionInfos) {
            RoutingSessionInfo s = new RoutingSessionInfo.Builder(si).setProviderId(uniqueId).build();
            replaceSession(s);
            sessionChanged(s);
          }
        });
      }
      @Override public void notifySessionReleased(RoutingSessionInfo sessionInfo) {
        mHandler.post(() -> {
          RoutingSessionInfo s = new RoutingSessionInfo.Builder(sessionInfo).setProviderId(uniqueId).build();
          sessions.removeIf(x -> x.getId().equals(s.getId()));
          for (RouterRecord r : routers()) {
            if (r.packageName.equals(s.getClientPackageName())) call(() -> r.router.notifySessionReleased(s));
          }
        });
      }
      @Override public void notifyRequestFailed(long requestId, int reason) {
        mHandler.post(() -> {
          Object[] pending;
          synchronized (mLock) { pending = mPendingRequests.remove(requestId); }
          if (pending == null) return;
          RouterRecord r = (RouterRecord) pending[0];
          int routerRequestId = (Integer) pending[1];
          call(() -> r.router.notifySessionCreated(routerRequestId, null));
        });
      }
    }

    void replaceSession(RoutingSessionInfo s) {
      for (int i = 0; i < sessions.size(); i++) if (sessions.get(i).getId().equals(s.getId())) { sessions.set(i, s); return; }
      sessions.add(s);
    }
  }

  private interface Call { void run() throws RemoteException; }
  private static void call(Call c) {
    boolean was = sCallingProvider;
    sCallingProvider = true;
    try { c.run(); } catch (RemoteException e) { Log.w(TAG, "call failed", e); } finally { sCallingProvider = was; }
  }

  private static Context context() {
    Context c = ActivityThread.baseContext();
    return c.getApplicationContext() != null ? c.getApplicationContext() : c;
  }
  private ArrayList<RouterRecord> routers() { synchronized (mLock) { return new ArrayList<>(mRouters); } }
  private RouterRecord record(IMediaRouter2 router) {
    synchronized (mLock) { for (RouterRecord r : mRouters) if (r.router == router) return r; }
    return null;
  }

  /** the app's route providers, found once in its manifest */
  private ArrayList<ProviderProxy> providers() {
    if (mProviders == null) {
      mProviders = new ArrayList<>();
      try {
        List<ResolveInfo> l = context().getPackageManager().queryIntentServices(new Intent(MediaRoute2ProviderService.SERVICE_INTERFACE), 0);
        for (ResolveInfo ri : l) {
          if (ri.serviceInfo == null) continue;
          mProviders.add(new ProviderProxy(new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name)));
        }
      } catch (RuntimeException e) {
        Log.w(TAG, "Cannot list route providers", e);
      }
    }
    return mProviders;
  }

  // ------------------------------------------------------------------ the system provider

  /** the device route: the built-in speaker, at the music stream's volume (LegacyDeviceRouteController) */
  private MediaRoute2Info deviceRoute() {
    AudioManager am = context().getSystemService(AudioManager.class);
    String name = context().getResources().getText(com.android.internal.R.string.default_audio_route_name).toString();
    return new MediaRoute2Info.Builder(MediaRoute2Info.ROUTE_ID_DEVICE, name)
        .setVolumeHandling(am.isVolumeFixed() ? MediaRoute2Info.PLAYBACK_VOLUME_FIXED : MediaRoute2Info.PLAYBACK_VOLUME_VARIABLE)
        .setVolume(am.getStreamVolume(AudioManager.STREAM_MUSIC))
        .setVolumeMax(am.getStreamMaxVolume(AudioManager.STREAM_MUSIC))
        .setType(MediaRoute2Info.TYPE_BUILTIN_SPEAKER)
        .addFeature(MediaRoute2Info.FEATURE_LIVE_AUDIO)
        .addFeature(MediaRoute2Info.FEATURE_LIVE_VIDEO)
        .addFeature(MediaRoute2Info.FEATURE_LOCAL_PLAYBACK)
        .setConnectionState(MediaRoute2Info.CONNECTION_STATE_CONNECTED)
        .setSystemRoute(true)
        .setProviderId(SYSTEM_PROVIDER_ID)
        .build();
  }
  /** what an app sees of it: the default route, a copy of the selected route */
  private MediaRoute2Info defaultRoute() {
    return new MediaRoute2Info.Builder(MediaRoute2Info.ROUTE_ID_DEFAULT, deviceRoute()).setSystemRoute(true).setProviderId(SYSTEM_PROVIDER_ID).build();
  }
  private boolean systemRoutingPermission() {
    return context().checkSelfPermission("android.permission.MODIFY_AUDIO_ROUTING") == android.content.pm.PackageManager.PERMISSION_GRANTED;
  }
  private List<MediaRoute2Info> systemRoutes() {
    ArrayList<MediaRoute2Info> l = new ArrayList<>();
    l.add(systemRoutingPermission() ? deviceRoute() : defaultRoute());
    return l;
  }
  private RoutingSessionInfo systemSession() {
    String selected = systemRoutingPermission() ? deviceRoute().getOriginalId() : MediaRoute2Info.ROUTE_ID_DEFAULT;
    return new RoutingSessionInfo.Builder(SYSTEM_SESSION_ID, "").setProviderId(SYSTEM_PROVIDER_ID).setSystemSession(true)
        .addSelectedRoute(selected).setTransferReason(RoutingSessionInfo.TRANSFER_REASON_FALLBACK).build();
  }
  /** the speaker's volume changes reach the routers as route updates */
  private void watchVolume() {
    if (mWatchingVolume) return;
    mWatchingVolume = true;
    context().registerReceiver(new android.content.BroadcastReceiver() {
      @Override public void onReceive(Context c, Intent intent) {
        if (intent.getIntExtra(AudioManager.EXTRA_VOLUME_STREAM_TYPE, -1) == AudioManager.STREAM_MUSIC) routesChanged();
      }
    }, new android.content.IntentFilter(AudioManager.VOLUME_CHANGED_ACTION), Context.RECEIVER_NOT_EXPORTED);
  }

  /** every route a router may see: the system's, then the providers' */
  private List<MediaRoute2Info> allRoutes(String packageName) {
    ArrayList<MediaRoute2Info> l = new ArrayList<>(systemRoutes());
    for (ProviderProxy p : providers()) {
      if (p.info == null) continue;
      for (MediaRoute2Info r : p.info.getRoutes()) if (r.isVisibleTo(packageName)) l.add(r);
    }
    return l;
  }
  private void routesChanged() {
    mHandler.post(() -> {
      for (RouterRecord r : routers()) {
        List<MediaRoute2Info> routes = allRoutes(r.packageName);
        call(() -> r.router.notifyRoutesUpdated(routes));
      }
    });
  }
  private void sessionChanged(RoutingSessionInfo s) {
    for (RouterRecord r : routers()) {
      if (r.packageName.equals(s.getClientPackageName())) call(() -> r.router.notifySessionInfoChanged(s));
    }
  }
  /** the discovery preference of all routers together (the providers get it) */
  private void updateDiscovery() {
    ArrayList<RouteDiscoveryPreference> prefs = new ArrayList<>();
    for (RouterRecord r : routers()) prefs.add(r.preference);
    java.util.LinkedHashSet<String> features = new java.util.LinkedHashSet<>();
    boolean active = false;
    for (RouteDiscoveryPreference p : prefs) { features.addAll(p.getPreferredFeatures()); active |= p.shouldPerformActiveScan(); }
    RouteDiscoveryPreference composite = new RouteDiscoveryPreference.Builder(new ArrayList<>(features), active).build();
    for (ProviderProxy p : providers()) p.updateBinding(composite);
  }

  private ProviderProxy providerOf(String providerId) {
    for (ProviderProxy p : providers()) if (p.uniqueId.equals(providerId)) return p;
    return null;
  }
  private static long uniqueRequestId(int routerId, int requestId) { return ((long) routerId << 32) | (requestId & 0xffffffffL); }

  // ------------------------------------------------------------------ IMediaRouterService for MediaRouter2

  @Override public List<MediaRoute2Info> getSystemRoutes(String callerPackageName, boolean isProxyRouter) { watchVolume(); return systemRoutes(); }
  @Override public RoutingSessionInfo getSystemSessionInfo() { return systemSession(); }
  /** (no system output switcher on the page) */
  @Override public boolean showMediaOutputSwitcherWithRouter2(String packageName) { return false; }

  @Override public void registerRouter2(IMediaRouter2 router, String packageName) {
    Objects.requireNonNull(router, "router must not be null");
    RouterRecord r;
    synchronized (mLock) {
      for (RouterRecord x : mRouters) if (x.router == router) return;
      r = new RouterRecord(router, packageName, mNextRouterId++);
      mRouters.add(r);
    }
    watchVolume();
    final RouterRecord rr = r;
    mHandler.post(() -> {
      List<MediaRoute2Info> routes = allRoutes(rr.packageName);
      RoutingSessionInfo system = systemSession();
      call(() -> rr.router.notifyRouterRegistered(routes, system));
    });
  }
  @Override public void unregisterRouter2(IMediaRouter2 router) {
    synchronized (mLock) { mRouters.removeIf(r -> r.router == router); }
    mHandler.post(this::updateDiscovery);
  }
  @Override public void updateScanningStateWithRouter2(IMediaRouter2 router, int scanningState) {
    RouterRecord r = record(router);
    if (r != null) r.scanningState = scanningState;
  }
  @Override public void setDiscoveryRequestWithRouter2(IMediaRouter2 router, RouteDiscoveryPreference preference) {
    RouterRecord r = record(router);
    if (r == null) return;
    r.preference = preference != null ? preference : RouteDiscoveryPreference.EMPTY;
    mHandler.post(this::updateDiscovery);
  }
  @Override public void setRouteListingPreference(IMediaRouter2 router, RouteListingPreference routeListingPreference) {
    RouterRecord r = record(router);
    if (r != null) r.listing = routeListingPreference;
  }
  @Override public void setRouteVolumeWithRouter2(IMediaRouter2 router, MediaRoute2Info route, int volume) {
    if (route.isSystemRoute()) { context().getSystemService(AudioManager.class).setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0); return; }
    ProviderProxy p = providerOf(route.getProviderId());
    if (p != null && p.service != null) call(() -> p.service.setRouteVolume(MediaRoute2ProviderService.REQUEST_ID_NONE, route.getOriginalId(), volume));
  }
  @Override public void requestCreateSessionWithRouter2(IMediaRouter2 router, int requestId, long managerRequestId, RoutingSessionInfo oldSession,
      MediaRoute2Info route, Bundle sessionHints) {
    RouterRecord r = record(router);
    if (r == null) return;
    if (route.isSystemRoute()) {
      // a transfer to the speaker: the system session, as it is
      RoutingSessionInfo system = systemSession();
      mHandler.post(() -> call(() -> r.router.notifySessionCreated(requestId, system)));
      return;
    }
    ProviderProxy p = providerOf(route.getProviderId());
    if (p == null || p.service == null) {
      mHandler.post(() -> call(() -> r.router.notifySessionCreated(requestId, null)));
      return;
    }
    long unique = uniqueRequestId(r.id, requestId);
    synchronized (mLock) { mPendingRequests.put(unique, new Object[] {r, requestId}); }
    call(() -> p.service.requestCreateSession(unique, r.packageName, route.getOriginalId(), sessionHints));
  }
  private ProviderProxy sessionProvider(String sessionId) {
    for (ProviderProxy p : providers()) for (RoutingSessionInfo s : p.sessions) if (s.getId().equals(sessionId)) return p;
    return null;
  }
  private static String originalSessionId(ProviderProxy p, String sessionId) {
    for (RoutingSessionInfo s : p.sessions) if (s.getId().equals(sessionId)) return s.getOriginalId();
    return sessionId;
  }
  @Override public void selectRouteWithRouter2(IMediaRouter2 router, String sessionId, MediaRoute2Info route) {
    ProviderProxy p = sessionProvider(sessionId);
    if (p != null && p.service != null) call(() -> p.service.selectRoute(MediaRoute2ProviderService.REQUEST_ID_NONE, originalSessionId(p, sessionId), route.getOriginalId()));
  }
  @Override public void deselectRouteWithRouter2(IMediaRouter2 router, String sessionId, MediaRoute2Info route) {
    ProviderProxy p = sessionProvider(sessionId);
    if (p != null && p.service != null) call(() -> p.service.deselectRoute(MediaRoute2ProviderService.REQUEST_ID_NONE, originalSessionId(p, sessionId), route.getOriginalId()));
  }
  @Override public void transferToRouteWithRouter2(IMediaRouter2 router, String sessionId, MediaRoute2Info route) {
    if (route.isSystemRoute()) return;
    ProviderProxy p = sessionProvider(sessionId);
    if (p != null && p.service != null) call(() -> p.service.transferToRoute(MediaRoute2ProviderService.REQUEST_ID_NONE, originalSessionId(p, sessionId), route.getOriginalId()));
  }
  @Override public void setSessionVolumeWithRouter2(IMediaRouter2 router, String sessionId, int volume) {
    if (sessionId.equals(systemSession().getId())) { context().getSystemService(AudioManager.class).setStreamVolume(AudioManager.STREAM_MUSIC, volume, 0); return; }
    ProviderProxy p = sessionProvider(sessionId);
    if (p != null && p.service != null) call(() -> p.service.setSessionVolume(MediaRoute2ProviderService.REQUEST_ID_NONE, originalSessionId(p, sessionId), volume));
  }
  @Override public void releaseSessionWithRouter2(IMediaRouter2 router, String sessionId) {
    ProviderProxy p = sessionProvider(sessionId);
    if (p != null && p.service != null) call(() -> p.service.releaseSession(MediaRoute2ProviderService.REQUEST_ID_NONE, originalSessionId(p, sessionId)));
  }
}
