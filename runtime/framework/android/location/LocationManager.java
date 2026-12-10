package android.location;

import a2w.Device;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.location.provider.ProviderProperties;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * Location on the page: the gps, network and fused providers are the browser's geolocation (navigator.geolocation;
 * gps and high-accuracy requests ask for its high accuracy), the passive provider receives every fix delivered to
 * the others, and test providers (addTestProvider) replace a provider of the same name. A provider is enabled while
 * the page may locate (a secure page whose geolocation permission is not denied); the browser asks for the permission
 * at the first request. Requests follow the platform's rules: minimum time and distance between fixes, maximum
 * updates and duration, onProviderDisabled at once for a disabled provider, the provider enabled and disabled as the
 * permission changes. GNSS status, measurements, navigation messages and NMEA answer as on a device without GNSS.
 */
public class LocationManager {
  public static final String ACTION_GNSS_CAPABILITIES_CHANGED = "android.location.action.GNSS_CAPABILITIES_CHANGED";
  public static final String EXTRA_GNSS_CAPABILITIES = "android.location.extra.GNSS_CAPABILITIES";
  public static final String GPS_PROVIDER = "gps", NETWORK_PROVIDER = "network", PASSIVE_PROVIDER = "passive", FUSED_PROVIDER = "fused";
  public static final String KEY_LOCATION_CHANGED = "location", KEY_LOCATIONS = "locations", KEY_PROVIDER_ENABLED = "providerEnabled",
      KEY_STATUS_CHANGED = "status", KEY_PROXIMITY_ENTERING = "entering", KEY_FLUSH_COMPLETE = "flushComplete";
  public static final String PROVIDERS_CHANGED_ACTION = "android.location.PROVIDERS_CHANGED", MODE_CHANGED_ACTION = "android.location.MODE_CHANGED",
      EXTRA_PROVIDER_NAME = "android.location.extra.PROVIDER_NAME", EXTRA_PROVIDER_ENABLED = "android.location.extra.PROVIDER_ENABLED",
      EXTRA_LOCATION_ENABLED = "android.location.extra.LOCATION_ENABLED";
  static final String TAG = "LocationManager";
  /** getCurrentLocation and requestSingleUpdate give up after this; a cached fix younger than it is current */
  private static final long CURRENT_LOCATION_MS = 30000;

  /** not part of the API (Context.getSystemService makes it) */
  public LocationManager(a2w.Hidden hidden) {
    if (sPageEnabled == null) sPageEnabled = pageEnabled();   // changes from here on are reported to the requests
  }

  // ------------------------------------------------------------ state shared by every LocationManager
  private static final class Request {
    final String provider;
    final LocationListener listener;
    final PendingIntent intent;
    final Consumer<Location> consumer;   // getCurrentLocation
    final Proximity proximity;           // addProximityAlert
    final Executor executor;
    final long minIntervalMs, intervalMs;
    final float minDistanceM;
    final boolean high;
    int remaining;
    int watchId;                          // the page's geolocation watch (0: none)
    Location last;
    boolean active = true;
    Request(String provider, LocationListener l, PendingIntent pi, Consumer<Location> c, Proximity px, Executor ex, LocationRequest r) {
      this.provider = provider;
      listener = l;
      intent = pi;
      consumer = c;
      proximity = px;
      executor = ex;
      intervalMs = r.getIntervalMillis();
      minIntervalMs = r.getMinUpdateIntervalMillis();
      minDistanceM = r.getMinUpdateDistanceMeters();
      remaining = r.getMaxUpdates();
      high = r.getQuality() == LocationRequest.QUALITY_HIGH_ACCURACY;
    }
  }
  private static final class Proximity {
    final double lat, lon;
    final float radius;
    final PendingIntent intent;
    Boolean inside;   // unknown until the first fix
    Proximity(double lat, double lon, float radius, PendingIntent intent) { this.lat = lat; this.lon = lon; this.radius = radius; this.intent = intent; }
  }
  private static final class TestProvider {
    final ProviderProperties properties;
    boolean enabled;
    TestProvider(ProviderProperties p) { properties = p; }
  }
  private static final ArrayList<Request> sRequests = new ArrayList<>();
  private static final LinkedHashMap<Integer, Request> sByWatch = new LinkedHashMap<>();
  private static final LinkedHashMap<String, Location> sLast = new LinkedHashMap<>();
  private static final LinkedHashMap<String, TestProvider> sTest = new LinkedHashMap<>();
  private static int sNextWatch = 1;
  private static Boolean sPageEnabled;
  private static Handler sMain;
  private static Handler main() { if (sMain == null) sMain = new Handler(Looper.getMainLooper()); return sMain; }

  private static final ProviderProperties GPS = new ProviderProperties(null, false, true, false, false, true, true, true,
      ProviderProperties.POWER_USAGE_HIGH, ProviderProperties.ACCURACY_FINE);
  private static final ProviderProperties NETWORK = new ProviderProperties(null, true, false, true, false, false, false, false,
      ProviderProperties.POWER_USAGE_LOW, ProviderProperties.ACCURACY_COARSE);
  private static final ProviderProperties FUSED = new ProviderProperties(null, false, false, false, false, true, true, true,
      ProviderProperties.POWER_USAGE_LOW, ProviderProperties.ACCURACY_FINE);

  private static boolean pageEnabled() {
    String s = Device.geoState();
    return "granted".equals(s) || "prompt".equals(s);
  }
  private static boolean isReal(String p) {
    return GPS_PROVIDER.equals(p) || NETWORK_PROVIDER.equals(p) || PASSIVE_PROVIDER.equals(p)
        || (FUSED_PROVIDER.equals(p) && android.os.Build.VERSION.SDK_INT >= 31);
  }
  private static boolean exists(String p) { return sTest.containsKey(p) || isReal(p); }
  private static ProviderProperties properties(String p) {
    TestProvider t = sTest.get(p);
    if (t != null) return t.properties;
    return GPS_PROVIDER.equals(p) ? GPS : NETWORK_PROVIDER.equals(p) ? NETWORK : FUSED_PROVIDER.equals(p) ? FUSED : null;
  }
  private static boolean enabled(String p) {
    TestProvider t = sTest.get(p);
    if (t != null) return t.enabled;
    return isReal(p) && pageEnabled();
  }
  private static Context context() {
    Context c = a2w.ActivityThread.application();
    return c != null ? c : a2w.ActivityThread.baseContext();
  }
  private static Executor executorOf(Handler h) { return h::post; }
  private static Executor looperExecutor(Looper looper) { return executorOf(looper == null ? new Handler() : new Handler(looper)); }

  // ------------------------------------------------------------ providers
  public List<String> getAllProviders() { return getProviders(false); }
  public List<String> getProviders(boolean enabledOnly) { return providers(null, enabledOnly); }
  public List<String> getProviders(Criteria criteria, boolean enabledOnly) {
    if (criteria == null) throw new IllegalArgumentException("invalid null criteria");
    return providers(criteria, enabledOnly);
  }
  private static List<String> providers(Criteria criteria, boolean enabledOnly) {
    ArrayList<String> all = new ArrayList<>();
    all.add(PASSIVE_PROVIDER);
    all.add(GPS_PROVIDER);
    all.add(NETWORK_PROVIDER);
    if (android.os.Build.VERSION.SDK_INT >= 31) all.add(FUSED_PROVIDER);
    for (String t : sTest.keySet()) if (!all.contains(t)) all.add(t);
    ArrayList<String> out = new ArrayList<>();
    for (String p : all) {
      if (enabledOnly && !enabled(p)) continue;
      if (criteria != null && !LocationProvider.propertiesMeetCriteria(p, properties(p), criteria)) continue;
      out.add(p);
    }
    return out;
  }
  public String getBestProvider(Criteria criteria, boolean enabledOnly) {
    if (criteria == null) throw new IllegalArgumentException("invalid null criteria");
    List<String> l = providers(criteria, enabledOnly);
    if (l.isEmpty()) l = providers(null, enabledOnly);
    if (l.isEmpty()) return null;
    if (l.contains(FUSED_PROVIDER)) return FUSED_PROVIDER;
    if (l.contains(GPS_PROVIDER)) return GPS_PROVIDER;
    if (l.contains(NETWORK_PROVIDER)) return NETWORK_PROVIDER;
    return l.get(0);
  }
  public boolean hasProvider(String provider) {
    if (provider == null) throw new IllegalArgumentException("invalid null provider");
    return exists(provider);
  }
  @Deprecated public LocationProvider getProvider(String name) {
    if (name == null) throw new IllegalArgumentException("invalid null provider");
    return exists(name) ? new LocationProvider(null, name, properties(name)) : null;
  }
  public ProviderProperties getProviderProperties(String provider) {
    if (provider == null) throw new IllegalArgumentException("invalid null provider");
    return properties(provider);
  }
  public boolean isProviderEnabled(String provider) {
    if (provider == null) throw new IllegalArgumentException("invalid null provider");
    return enabled(provider);
  }
  public boolean isLocationEnabled() { return pageEnabled(); }

  // ------------------------------------------------------------ last and current location
  public Location getLastKnownLocation(String provider) {
    if (provider == null) throw new IllegalArgumentException("invalid null provider");
    if (!enabled(provider)) return null;
    Location l = sLast.get(provider);
    return l == null ? null : new Location(l);
  }

  public void getCurrentLocation(String provider, CancellationSignal cancellationSignal, Executor executor, Consumer<Location> consumer) {
    getCurrentLocation(provider, new LocationRequest.Builder(0).build(), cancellationSignal, executor, consumer);
  }
  public void getCurrentLocation(String provider, LocationRequest locationRequest, CancellationSignal cancellationSignal, Executor executor,
      Consumer<Location> consumer) {
    if (provider == null) throw new IllegalArgumentException("invalid null provider");
    if (locationRequest == null) throw new IllegalArgumentException("invalid null location request");
    if (executor == null) throw new IllegalArgumentException("invalid null executor");
    if (consumer == null) throw new IllegalArgumentException("invalid null consumer");
    if (!exists(provider)) throw new IllegalArgumentException("provider \"" + provider + "\" does not exist");
    if (cancellationSignal != null) cancellationSignal.throwIfCanceled();
    Location cached = sLast.get(provider);
    if (!enabled(provider) || (cached != null && cached.getElapsedRealtimeAgeMillis() < CURRENT_LOCATION_MS)) {
      Location l = enabled(provider) && cached != null ? new Location(cached) : null;
      executor.execute(() -> consumer.accept(l));
      return;
    }
    LocationRequest r = new LocationRequest.Builder(locationRequest).setMaxUpdates(1).setDurationMillis(CURRENT_LOCATION_MS).build();
    Request q = new Request(provider, null, null, consumer, null, executor, r);
    if (cancellationSignal != null) cancellationSignal.setOnCancelListener(() -> main().post(() -> remove(q)));
    add(q, r);
  }

  // ------------------------------------------------------------ requests
  public void requestLocationUpdates(String provider, long minTimeMs, float minDistanceM, LocationListener listener) {
    requestLocationUpdates(provider, minTimeMs, minDistanceM, listener, null);
  }
  public void requestLocationUpdates(String provider, long minTimeMs, float minDistanceM, LocationListener listener, Looper looper) {
    if (listener == null) throw new IllegalArgumentException("invalid null listener");
    request(provider, deprecated(provider, minTimeMs, minDistanceM, false), looperExecutor(looper), listener, null);
  }
  public void requestLocationUpdates(String provider, long minTimeMs, float minDistanceM, Executor executor, LocationListener listener) {
    request(provider, deprecated(provider, minTimeMs, minDistanceM, false), executor, listener, null);
  }
  public void requestLocationUpdates(String provider, long minTimeMs, float minDistanceM, PendingIntent pendingIntent) {
    request(provider, deprecated(provider, minTimeMs, minDistanceM, false), null, null, pendingIntent);
  }
  @Deprecated public void requestLocationUpdates(long minTimeMs, float minDistanceM, Criteria criteria, LocationListener listener, Looper looper) {
    if (listener == null) throw new IllegalArgumentException("invalid null listener");
    String p = criteriaProvider(criteria);
    request(p, deprecated(p, minTimeMs, minDistanceM, false), looperExecutor(looper), listener, null);
  }
  @Deprecated public void requestLocationUpdates(long minTimeMs, float minDistanceM, Criteria criteria, Executor executor, LocationListener listener) {
    String p = criteriaProvider(criteria);
    request(p, deprecated(p, minTimeMs, minDistanceM, false), executor, listener, null);
  }
  @Deprecated public void requestLocationUpdates(long minTimeMs, float minDistanceM, Criteria criteria, PendingIntent pendingIntent) {
    String p = criteriaProvider(criteria);
    request(p, deprecated(p, minTimeMs, minDistanceM, false), null, null, pendingIntent);
  }
  public void requestLocationUpdates(String provider, LocationRequest locationRequest, Executor executor, LocationListener listener) {
    request(provider, locationRequest, executor, listener, null);
  }
  public void requestLocationUpdates(String provider, LocationRequest locationRequest, PendingIntent pendingIntent) {
    request(provider, locationRequest, null, null, pendingIntent);
  }
  @Deprecated public void requestSingleUpdate(String provider, LocationListener listener, Looper looper) {
    if (listener == null) throw new IllegalArgumentException("invalid null listener");
    request(provider, deprecated(provider, 0, 0, true), looperExecutor(looper), listener, null);
  }
  @Deprecated public void requestSingleUpdate(Criteria criteria, LocationListener listener, Looper looper) {
    if (listener == null) throw new IllegalArgumentException("invalid null listener");
    String p = criteriaProvider(criteria);
    request(p, deprecated(p, 0, 0, true), looperExecutor(looper), listener, null);
  }
  @Deprecated public void requestSingleUpdate(String provider, PendingIntent pendingIntent) {
    request(provider, deprecated(provider, 0, 0, true), null, null, pendingIntent);
  }
  @Deprecated public void requestSingleUpdate(Criteria criteria, PendingIntent pendingIntent) {
    String p = criteriaProvider(criteria);
    request(p, deprecated(p, 0, 0, true), null, null, pendingIntent);
  }
  private String criteriaProvider(Criteria criteria) {
    if (criteria == null) throw new IllegalArgumentException("invalid null criteria");
    String p = getBestProvider(criteria, true);
    return p != null ? p : getBestProvider(criteria, false);
  }
  /** LocationRequest.createFromDeprecatedProvider; single updates expire after 30 seconds */
  private static LocationRequest deprecated(String provider, long intervalMs, float minDistance, boolean single) {
    if (provider == null) throw new IllegalArgumentException("invalid null provider");
    if (intervalMs < 0) intervalMs = 0;
    else if (intervalMs == LocationRequest.PASSIVE_INTERVAL) intervalMs = Long.MAX_VALUE - 1;
    if (minDistance < 0) minDistance = 0;
    LocationRequest.Builder b = new LocationRequest.Builder(intervalMs).setMinUpdateIntervalMillis(intervalMs).setMinUpdateDistanceMeters(minDistance)
        .setQuality(GPS_PROVIDER.equals(provider) ? LocationRequest.QUALITY_HIGH_ACCURACY : LocationRequest.QUALITY_BALANCED_POWER_ACCURACY);
    if (single) b.setMaxUpdates(1).setDurationMillis(CURRENT_LOCATION_MS);
    return b.build();
  }

  private static void request(String provider, LocationRequest r, Executor executor, LocationListener listener, PendingIntent pi) {
    if (provider == null) throw new IllegalArgumentException("invalid null provider");
    if (r == null) throw new IllegalArgumentException("invalid null location request");
    if (pi == null) {
      if (executor == null) throw new IllegalArgumentException("invalid null executor");
      if (listener == null) throw new IllegalArgumentException("invalid null listener");
    }
    if (!exists(provider)) throw new IllegalArgumentException("provider \"" + provider + "\" does not exist");
    // a listener or intent has one request: a new one replaces it
    for (Request q : new ArrayList<>(sRequests)) {
      if ((listener != null && q.listener == listener) || (pi != null && pi.equals(q.intent))) remove(q);
    }
    Request q = new Request(provider, listener, pi, null, null, executor, r);
    add(q, r);
    if (!enabled(provider)) providerChanged(q, false);   // as the platform does: the client learns at once
  }
  private static void add(Request q, LocationRequest r) {
    sRequests.add(q);
    startWatch(q);
    if (r.getDurationMillis() != Long.MAX_VALUE) main().postDelayed(() -> expire(q), Math.min(r.getDurationMillis(), Integer.MAX_VALUE));
  }
  private static void expire(Request q) {
    if (!q.active) return;
    remove(q);
    if (q.consumer != null) q.executor.execute(() -> q.consumer.accept(null));   // no fix in time
  }
  /** a page geolocation watch, for requests of the browser's providers */
  private static void startWatch(Request q) {
    if (q.watchId != 0 || PASSIVE_PROVIDER.equals(q.provider) || sTest.containsKey(q.provider) || !pageEnabled()) return;
    q.watchId = sNextWatch++;
    sByWatch.put(q.watchId, q);
    boolean high = q.high || GPS_PROVIDER.equals(q.provider);
    if (q.consumer != null || q.remaining == 1) Device.geoOnce(q.watchId, high, CURRENT_LOCATION_MS, CURRENT_LOCATION_MS);
    else Device.geoWatch(q.watchId, high, 0);
  }
  private static void stopWatch(Request q) {
    if (q.watchId == 0) return;
    Device.geoClear(q.watchId);
    sByWatch.remove(q.watchId);
    q.watchId = 0;
  }
  private static void remove(Request q) {
    q.active = false;
    stopWatch(q);
    sRequests.remove(q);
  }

  public void removeUpdates(LocationListener listener) {
    if (listener == null) throw new IllegalArgumentException("invalid null listener");
    for (Request q : new ArrayList<>(sRequests)) if (q.listener == listener) remove(q);
  }
  public void removeUpdates(PendingIntent pendingIntent) {
    if (pendingIntent == null) throw new IllegalArgumentException("invalid null pending intent");
    for (Request q : new ArrayList<>(sRequests)) if (pendingIntent.equals(q.intent)) remove(q);
  }

  public void requestFlush(String provider, LocationListener listener, int requestCode) {
    if (provider == null) throw new IllegalArgumentException("invalid null provider");
    if (listener == null) throw new IllegalArgumentException("invalid null listener");
    for (Request q : sRequests) {
      if (q.listener == listener) {
        q.executor.execute(() -> { if (q.active) listener.onFlushComplete(requestCode); });
        return;
      }
    }
    throw new IllegalArgumentException("unregistered listener cannot be flushed");
  }
  public void requestFlush(String provider, PendingIntent pendingIntent, int requestCode) {
    if (provider == null) throw new IllegalArgumentException("invalid null provider");
    if (pendingIntent == null) throw new IllegalArgumentException("invalid null pending intent");
    for (Request q : sRequests) {
      if (pendingIntent.equals(q.intent)) {
        send(q.intent, new Intent().putExtra(KEY_FLUSH_COMPLETE, requestCode));
        return;
      }
    }
    throw new IllegalArgumentException("unregistered pending intent cannot be flushed");
  }

  // ------------------------------------------------------------ proximity alerts
  public void addProximityAlert(double latitude, double longitude, float radius, long expiration, PendingIntent pendingIntent) {
    if (pendingIntent == null) throw new IllegalArgumentException("invalid null pending intent");
    if (radius <= 0 || !(latitude >= -90 && latitude <= 90) || !(longitude >= -180 && longitude <= 180)) {
      throw new IllegalArgumentException("invalid geofence (" + latitude + ", " + longitude + ", " + radius + ")");
    }
    removeProximityAlert(pendingIntent);
    String p = android.os.Build.VERSION.SDK_INT >= 31 ? FUSED_PROVIDER : GPS_PROVIDER;
    LocationRequest.Builder b = new LocationRequest.Builder(0).setQuality(LocationRequest.QUALITY_HIGH_ACCURACY);
    if (expiration >= 0) b.setDurationMillis(Math.max(1, expiration));
    LocationRequest r = b.build();
    add(new Request(p, null, null, null, new Proximity(latitude, longitude, radius, pendingIntent), Runnable::run, r), r);
  }
  public void removeProximityAlert(PendingIntent intent) {
    if (intent == null) throw new IllegalArgumentException("invalid null pending intent");
    for (Request q : new ArrayList<>(sRequests)) if (q.proximity != null && intent.equals(q.proximity.intent)) remove(q);
  }

  // ------------------------------------------------------------ test providers
  public void addTestProvider(String provider, boolean requiresNetwork, boolean requiresSatellite, boolean requiresCell, boolean hasMonetaryCost,
      boolean supportsAltitude, boolean supportsSpeed, boolean supportsBearing, int powerRequirement, int accuracy) {
    addTestProvider(provider, new ProviderProperties(null, requiresNetwork, requiresSatellite, requiresCell, hasMonetaryCost, supportsAltitude,
        supportsSpeed, supportsBearing, powerRequirement, accuracy));
  }
  public void addTestProvider(String provider, ProviderProperties properties) { addTestProvider(provider, properties, java.util.Collections.emptySet()); }
  public void addTestProvider(String provider, ProviderProperties properties, Set<String> extraAttributionTags) {
    if (provider == null) throw new IllegalArgumentException("invalid null provider");
    if (properties == null) throw new IllegalArgumentException("invalid null properties");
    if (PASSIVE_PROVIDER.equals(provider)) throw new IllegalArgumentException("cannot provide a mock passive provider");
    boolean was = enabled(provider);
    sTest.put(provider, new TestProvider(properties));   // disabled until setTestProviderEnabled
    // the browser's fixes no longer reach requests of this provider
    for (Request q : sRequests) if (provider.equals(q.provider)) stopWatch(q);
    if (was) notifyProvider(provider, false);
  }
  public void removeTestProvider(String provider) {
    if (provider == null) throw new IllegalArgumentException("invalid null provider");
    TestProvider t = sTest.remove(provider);
    if (t == null) return;
    if (t.enabled != enabled(provider)) notifyProvider(provider, enabled(provider));
    for (Request q : sRequests) if (provider.equals(q.provider)) startWatch(q);
  }
  private static TestProvider test(String provider) {
    if (provider == null) throw new IllegalArgumentException("invalid null provider");
    TestProvider t = sTest.get(provider);
    if (t == null) throw new IllegalArgumentException("provider \"" + provider + "\" is not a test provider");
    return t;
  }
  public void setTestProviderEnabled(String provider, boolean enabled) {
    TestProvider t = test(provider);
    if (t.enabled == enabled) return;
    t.enabled = enabled;
    notifyProvider(provider, enabled);
  }
  @Deprecated public void clearTestProviderEnabled(String provider) { setTestProviderEnabled(provider, false); }
  public void setTestProviderLocation(String provider, Location location) {
    TestProvider t = test(provider);
    if (location == null) throw new IllegalArgumentException("invalid null location");
    if (!location.isComplete()) throw new IllegalArgumentException("incomplete location object, missing timestamp or accuracy?");
    if (!t.enabled) return;
    Location l = new Location(location);
    l.setProvider(provider);
    l.setMock(true);
    deliver(provider, l);
  }
  @Deprecated public void clearTestProviderLocation(String provider) { test(provider); }
  @Deprecated public void setTestProviderStatus(String provider, int status, Bundle extras, long updateTime) { test(provider); }
  @Deprecated public void clearTestProviderStatus(String provider) { test(provider); }
  public boolean sendExtraCommand(String provider, String command, Bundle extras) {
    if (provider == null) throw new IllegalArgumentException("invalid null provider");
    if (command == null) throw new IllegalArgumentException("invalid null command");
    return false;
  }

  // ------------------------------------------------------------ GNSS: the page has no satellite receiver
  // as on a device without GNSS: registrations are accepted and never called back
  private static void need(Object o, String what) { if (o == null) throw new IllegalArgumentException("invalid null " + what); }
  public boolean registerGnssStatusCallback(GnssStatus.Callback callback) { need(callback, "callback"); return true; }
  public boolean registerGnssStatusCallback(GnssStatus.Callback callback, Handler handler) { need(callback, "callback"); return true; }
  public boolean registerGnssStatusCallback(Executor executor, GnssStatus.Callback callback) { need(executor, "executor"); need(callback, "callback"); return true; }
  public void unregisterGnssStatusCallback(GnssStatus.Callback callback) {}
  public boolean registerGnssMeasurementsCallback(GnssMeasurementsEvent.Callback callback) { need(callback, "callback"); return true; }
  public boolean registerGnssMeasurementsCallback(GnssMeasurementsEvent.Callback callback, Handler handler) { need(callback, "callback"); return true; }
  public boolean registerGnssMeasurementsCallback(Executor executor, GnssMeasurementsEvent.Callback callback) { need(executor, "executor"); need(callback, "callback"); return true; }
  public boolean registerGnssMeasurementsCallback(GnssMeasurementRequest request, Executor executor, GnssMeasurementsEvent.Callback callback) {
    need(request, "request"); need(executor, "executor"); need(callback, "callback"); return true;
  }
  public void unregisterGnssMeasurementsCallback(GnssMeasurementsEvent.Callback callback) {}
  public boolean registerGnssNavigationMessageCallback(GnssNavigationMessage.Callback callback) { need(callback, "callback"); return true; }
  public boolean registerGnssNavigationMessageCallback(GnssNavigationMessage.Callback callback, Handler handler) { need(callback, "callback"); return true; }
  public boolean registerGnssNavigationMessageCallback(Executor executor, GnssNavigationMessage.Callback callback) { need(executor, "executor"); need(callback, "callback"); return true; }
  public void unregisterGnssNavigationMessageCallback(GnssNavigationMessage.Callback callback) {}
  public boolean registerAntennaInfoListener(Executor executor, GnssAntennaInfo.Listener listener) { need(executor, "executor"); need(listener, "listener"); return true; }
  public void unregisterAntennaInfoListener(GnssAntennaInfo.Listener listener) {}
  public boolean addNmeaListener(OnNmeaMessageListener listener) { need(listener, "listener"); return true; }
  public boolean addNmeaListener(OnNmeaMessageListener listener, Handler handler) { need(listener, "listener"); return true; }
  public boolean addNmeaListener(Executor executor, OnNmeaMessageListener listener) { need(executor, "executor"); need(listener, "listener"); return true; }
  @Deprecated public boolean addNmeaListener(GpsStatus.NmeaListener listener) { need(listener, "listener"); return true; }
  public void removeNmeaListener(OnNmeaMessageListener listener) {}
  @Deprecated public void removeNmeaListener(GpsStatus.NmeaListener listener) {}
  @Deprecated public boolean addGpsStatusListener(GpsStatus.Listener listener) { need(listener, "listener"); return true; }
  /** the page's location is not from a GNSS receiver: no capabilities */
  public GnssCapabilities getGnssCapabilities() { return new GnssCapabilities.Builder().build(); }
  /**
   * as the platform's: blocked for apps targeting S and later (BLOCK_GPS_STATUS_USAGE); otherwise there has been no
   * GNSS status, so an empty status (the given one unchanged)
   */
  @Deprecated public GpsStatus getGpsStatus(GpsStatus status) {
    if (a2w.Res.targetSdk() > android.os.Build.VERSION_CODES.R) {
      throw new UnsupportedOperationException("GpsStatus APIs not supported, please use GnssStatus APIs instead");
    }
    return status != null ? status : GpsStatus.createEmpty();
  }
  @Deprecated public void removeGpsStatusListener(GpsStatus.Listener listener) {}
  public int getGnssYearOfHardware() { return 0; }
  public String getGnssHardwareModelName() { return null; }
  public List<GnssAntennaInfo> getGnssAntennaInfos() { return null; }

  // ------------------------------------------------------------ fixes and state from the page (main thread)
  /** a fix of the page's geolocation for the request with this watch id */
  public static void onFix(int id, double lat, double lon, double alt, double acc, double altAcc, double heading, double speed, double timeMs) {
    Request q = sByWatch.get(id);
    if (q == null || !q.active) return;
    Location l = new Location(q.provider);
    l.setLatitude(lat);
    l.setLongitude(lon);
    l.setTime((long) timeMs);
    l.setElapsedRealtimeNanos(SystemClock.elapsedRealtimeNanos());
    l.setAccuracy(Double.isNaN(acc) ? 100f : (float) acc);
    if (!Double.isNaN(alt)) l.setAltitude(alt);
    if (!Double.isNaN(alt) && !Double.isNaN(altAcc)) l.setVerticalAccuracyMeters((float) altAcc);
    if (!Double.isNaN(speed)) l.setSpeed((float) speed);
    if (!Double.isNaN(heading) && !(speed == 0)) l.setBearing((float) heading);
    checkPageState();
    deliver(q.provider, l);
  }
  public static void onError(int id, int code, String message) {
    Request q = sByWatch.get(id);
    if (code == 1) checkPageState();   // the permission was refused: the providers are disabled
    else android.util.Log.w(TAG, "location: " + (code == 3 ? "timeout" : "unavailable") + (message.isEmpty() ? "" : ": " + message));
    if (q != null && q.consumer != null && q.active) {
      remove(q);
      q.executor.execute(() -> q.consumer.accept(null));
    } else if (q != null && q.remaining == 1 && code != 1 && q.active) {
      // a single update that failed: ask again while the request lasts
      stopWatch(q);
      main().postDelayed(() -> { if (q.active) startWatch(q); }, 1000);
    }
  }
  /** the page's geolocation permission changed */
  public static void onPageState() { checkPageState(); }
  private static void checkPageState() {
    boolean now = pageEnabled();
    if (sPageEnabled == null || sPageEnabled == now) {
      sPageEnabled = now;
      return;
    }
    sPageEnabled = now;
    for (Request q : new ArrayList<>(sRequests)) {
      if (sTest.containsKey(q.provider)) continue;
      if (now) startWatch(q);
      else stopWatch(q);
      providerChanged(q, now);
    }
    for (String p : new String[] {GPS_PROVIDER, NETWORK_PROVIDER, FUSED_PROVIDER}) {
      if (!sTest.containsKey(p) && isReal(p)) broadcastProvider(p, now);
    }
    Context c = context();
    if (c != null) c.sendBroadcast(new Intent(MODE_CHANGED_ACTION).putExtra(EXTRA_LOCATION_ENABLED, now));
  }
  private static void notifyProvider(String provider, boolean enabled) {
    for (Request q : new ArrayList<>(sRequests)) if (provider.equals(q.provider)) providerChanged(q, enabled);
    broadcastProvider(provider, enabled);
  }
  private static void broadcastProvider(String provider, boolean enabled) {
    Context c = context();
    if (c != null) c.sendBroadcast(new Intent(PROVIDERS_CHANGED_ACTION).putExtra(EXTRA_PROVIDER_NAME, provider).putExtra(EXTRA_PROVIDER_ENABLED, enabled));
  }
  private static void providerChanged(Request q, boolean enabled) {
    if (q.listener != null) {
      q.executor.execute(() -> {
        if (!q.active) return;
        if (enabled) q.listener.onProviderEnabled(q.provider);
        else q.listener.onProviderDisabled(q.provider);
      });
    } else if (q.intent != null) {
      send(q.intent, new Intent().putExtra(KEY_PROVIDER_ENABLED, enabled));
    } else if (q.consumer != null && !enabled) {
      remove(q);
      q.executor.execute(() -> q.consumer.accept(null));
    }
  }

  /** a fix of a provider: to that provider's requests and the passive provider's */
  private static void deliver(String provider, Location l) {
    sLast.put(provider, l);
    sLast.put(PASSIVE_PROVIDER, l);
    for (Request q : new ArrayList<>(sRequests)) {
      if (!q.active || !(provider.equals(q.provider) || PASSIVE_PROVIDER.equals(q.provider))) continue;
      if (!accept(q, l)) continue;
      q.last = l;
      Location copy = new Location(l);
      if (--q.remaining <= 0) remove(q);
      // LocationProviderManager notes the location op for the receiver as it delivers (an asynchronous note)
      Object receiver = q.listener != null ? q.listener : q.consumer != null ? q.consumer : q.intent;
      android.app.AppOpsManager.noteAsync(locationOp(), null,
          receiver == null ? "null" : receiver.getClass().getName() + "@" + System.identityHashCode(receiver));
      if (q.proximity != null) proximity(q.proximity, copy);
      else if (q.consumer != null) q.executor.execute(() -> q.consumer.accept(copy));
      else if (q.listener != null) q.executor.execute(() -> { if (q.active || q.remaining <= 0) q.listener.onLocationChanged(copy); });
      else if (q.intent != null) send(q.intent, new Intent().putExtra(KEY_LOCATION_CHANGED, copy));
    }
  }
  /** LocationPermissions.asAppOp: the fine location op for an app that holds fine location */
  private static String locationOp() {
    String[] p = a2w.Res.permissions();
    return p != null && java.util.Arrays.asList(p).contains(android.Manifest.permission.ACCESS_FINE_LOCATION)
        ? android.app.AppOpsManager.OPSTR_FINE_LOCATION : android.app.AppOpsManager.OPSTR_COARSE_LOCATION;
  }
  /** the platform's filter: the minimum update interval (with 10% jitter, at most 30 s) and distance */
  private static boolean accept(Request q, Location l) {
    if (q.last == null) return true;
    long deltaMs = (l.getElapsedRealtimeNanos() - q.last.getElapsedRealtimeNanos()) / 1000000L;
    long jitter = Math.min((long) (0.10 * q.intervalMs), 30000L);
    if (deltaMs < q.minIntervalMs - jitter) return false;
    return !(q.minDistanceM > 0 && l.distanceTo(q.last) <= q.minDistanceM);
  }
  private static void proximity(Proximity p, Location l) {
    float[] d = new float[1];
    Location.distanceBetween(p.lat, p.lon, l.getLatitude(), l.getLongitude(), d);
    boolean inside = d[0] <= p.radius;
    if (p.inside != null && p.inside == inside) return;
    boolean entering = inside;
    boolean report = p.inside != null || inside;   // the first fix reports entering only
    p.inside = inside;
    if (report) send(p.intent, new Intent().putExtra(KEY_PROXIMITY_ENTERING, entering));
  }
  private static void send(PendingIntent pi, Intent fill) {
    try {
      pi.send(context(), 0, fill);
    } catch (PendingIntent.CanceledException e) {
      for (Request q : new ArrayList<>(sRequests)) {
        if (pi.equals(q.intent) || (q.proximity != null && pi.equals(q.proximity.intent))) remove(q);
      }
    }
  }
}
