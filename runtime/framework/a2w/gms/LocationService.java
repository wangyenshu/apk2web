package a2w.gms;

import android.Manifest;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.SystemClock;
import android.util.Log;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.function.Consumer;

/**
 * IGoogleLocationManagerService, the fused location provider (microG play-services-location aidl: transaction code =
 * the AIDL method number + 1), over the platform's LocationManager (the page's geolocation): last and current
 * location, location updates to callbacks, listeners and pending intents (LocationResult in the intent as bytes, as
 * with the feature use_safe_parcelable_in_intents), availability, settings checks (SUCCESS when location is on and
 * the app may use it; else RESOLUTION_REQUIRED with an activity of Google Play services, which is cancelled), mock
 * mode and locations (delivered to the app's requests). Geofences and activity recognition are not available
 * (GEOFENCE_NOT_AVAILABLE, API_NOT_CONNECTED). The features are microG's: the client picks the newer calls by them.
 */
final class LocationService extends Binder {
  static final String DESCRIPTOR = "com.google.android.gms.location.internal.IGoogleLocationManagerService";
  static final String[][] FEATURES = {{"name_ulr_private", "1"}, {"driving_mode", "6"}, {"name_sleep_segment_request", "1"},
      {"support_context_feature_id", "1"}, {"get_current_location", "2"}, {"get_last_activity_feature_id", "1"},
      {"get_last_location_with_request", "1"}, {"set_mock_mode_with_callback", "1"}, {"set_mock_location_with_callback", "1"},
      {"inject_location_with_callback", "1"}, {"location_updates_with_callback", "1"}, {"user_service_developer_features", "1"},
      {"user_service_location_accuracy", "1"}, {"user_service_safety_and_emergency", "1"}, {"google_location_accuracy_enabled", "1"},
      {"geofences_with_callback", "1"}, {"use_safe_parcelable_in_intents", "1"}};
  static final String STATUS_CALLBACK = "com.google.android.gms.common.api.internal.IStatusCallback",
      LOCATION_STATUS = "com.google.android.gms.location.internal.ILocationStatusCallback",
      AVAILABILITY_STATUS = "com.google.android.gms.location.internal.ILocationAvailabilityStatusCallback",
      LOCATION_CALLBACK = "com.google.android.gms.location.ILocationCallback",
      LOCATION_LISTENER = "com.google.android.gms.location.ILocationListener",
      FUSED_CALLBACK = "com.google.android.gms.location.internal.IFusedLocationProviderCallback",
      SETTINGS_CALLBACKS = "com.google.android.gms.location.internal.ISettingsCallbacks",
      BOOLEAN_STATUS = "com.google.android.gms.location.internal.IBooleanStatusCallback",
      GEOFENCER_CALLBACKS = "com.google.android.gms.location.internal.IGeofencerCallbacks",
      CANCEL_TOKEN = "com.google.android.gms.common.internal.ICancelToken";
  static final String EXTRA_RESULT_BYTES = "com.google.android.gms.location.EXTRA_LOCATION_RESULT_BYTES",
      EXTRA_AVAILABILITY_BYTES = "com.google.android.gms.location.EXTRA_LOCATION_AVAILABILITY_BYTES",
      KEY_LOCATION_CHANGED = "com.google.android.location.LOCATION";
  /** CommonStatusCodes and LocationStatusCodes */
  static final int SUCCESS = 0, RESOLUTION_REQUIRED = 6, ERROR = 13, CANCELED = 16, API_NOT_CONNECTED = 17, GEOFENCE_NOT_AVAILABLE = 1000;
  static final int PRIORITY_HIGH_ACCURACY = 100;

  private static LocationService instance;
  static synchronized LocationService get() { if (instance == null) instance = new LocationService(); return instance; }
  private LocationService() { attachInterface(null, DESCRIPTOR); }

  /** a request for updates: what the app gave (a callback binder or a pending intent) and how often */
  final class Req implements LocationListener {
    final Object key;
    final IBinder binder;   // ILocationCallback or ILocationListener
    final PendingIntent intent;
    final long minInterval, expiresAt;
    final int maxUpdates;
    int delivered;
    long lastAt = Long.MIN_VALUE / 2;
    Req(Object key, IBinder binder, PendingIntent intent, long minInterval, long expiresAt, int maxUpdates) {
      this.key = key; this.binder = binder; this.intent = intent; this.minInterval = minInterval; this.expiresAt = expiresAt; this.maxUpdates = maxUpdates;
    }
    @Override public void onLocationChanged(Location l) {
      if (reqs.get(key) != this) return;
      long now = SystemClock.elapsedRealtime();
      if (now - lastAt < minInterval) return;
      if (now > expiresAt) { remove(key); return; }
      lastAt = now;
      delivered++;
      deliver(this, l);
      if (delivered >= maxUpdates) remove(key);
    }
    @Override public void onProviderEnabled(String provider) { availability(this, true); }
    @Override public void onProviderDisabled(String provider) { availability(this, false); }
  }
  final HashMap<Object, Req> reqs = new HashMap<>();
  private Location mock;
  private boolean mockMode;
  private Handler handler;
  Handler handler() { if (handler == null) handler = new Handler(Looper.getMainLooper()); return handler; }

  static Context context() { return Gms.context(); }
  static LocationManager lm() { return (LocationManager) context().getSystemService(Context.LOCATION_SERVICE); }
  static boolean permitted() {
    Context c = context();
    return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        || c.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
  }
  static void checkPermission() {
    if (!permitted()) throw new SecurityException("Client must have ACCESS_COARSE_LOCATION or ACCESS_FINE_LOCATION permission to perform any location operations.");
  }
  /** the platform provider for a priority: GPS for high accuracy, else the network's (whichever is on) */
  static String provider(int priority) {
    LocationManager m = lm();
    String want = priority == PRIORITY_HIGH_ACCURACY ? LocationManager.GPS_PROVIDER : LocationManager.NETWORK_PROVIDER;
    String other = priority == PRIORITY_HIGH_ACCURACY ? LocationManager.NETWORK_PROVIDER : LocationManager.GPS_PROVIDER;
    return m.isProviderEnabled(want) || !m.isProviderEnabled(other) ? want : other;
  }
  /** the newest location a provider has (or the mock location), no older than maxAge */
  Location last(long maxAge) {
    if (mockMode) return mock == null ? null : new Location(mock);
    LocationManager m = lm();
    Location best = null;
    for (String p : new String[] {LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
      Location l = m.isProviderEnabled(p) ? m.getLastKnownLocation(p) : null;
      if (l != null && (best == null || l.getElapsedRealtimeNanos() > best.getElapsedRealtimeNanos())) best = l;
    }
    if (best != null && best.getElapsedRealtimeAgeMillis() > maxAge) best = null;
    if (best != null) best.setProvider(LocationManager.FUSED_PROVIDER);
    return best;
  }

  @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
    if (code == INTERFACE_TRANSACTION) { if (reply != null) reply.writeString(DESCRIPTOR); return true; }
    data.enforceInterface(DESCRIPTOR);
    try {
      if (!dispatch(code, data, reply)) return false;
    } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
      if (reply == null) throw e;
      reply.setDataSize(0);
      reply.writeException(e);
    }
    return true;
  }

  private boolean dispatch(int code, Parcel data, Parcel reply) {
    switch (code) {
      case 7: case 21: case 80: {   // getLastLocation(), getLastLocationWithPackage(String), getLastLocationWith(String)
        checkPermission();
        Location l = last(Long.MAX_VALUE);
        ok(reply);
        writeLocation(reply, l);
        return true;
      }
      case 82: case 90: {   // getLastLocationWithRequest(LastLocationRequest, ILocationStatusCallback), ...WithReceiver(.., LocationReceiver)
        SafeParcels.Fields r = SafeParcels.read(data);
        IBinder cb = code == 82 ? data.readStrongBinder() : receiver(SafeParcels.read(data));
        checkPermission();
        long maxAge = r == null ? Long.MAX_VALUE : r.getLong(1, Long.MAX_VALUE);
        Location l = last(maxAge);
        Gms.post(() -> locationStatus(cb, SafeParcels.SUCCESS, l));
        ok(reply);
        return true;
      }
      case 87: case 92: {   // getCurrentLocation(CurrentLocationRequest, ILocationStatusCallback), ...WithReceiver: ICancelToken
        SafeParcels.Fields r = SafeParcels.read(data);
        IBinder cb = code == 87 ? data.readStrongBinder() : receiver(SafeParcels.read(data));
        checkPermission();
        ok(reply);
        reply.writeStrongBinder(current(r, cb));
        return true;
      }
      case 88: {   // requestLocationUpdatesWithCallback(LocationReceiver, LocationRequest, IStatusCallback)
        SafeParcels.Fields rcv = SafeParcels.read(data), r = SafeParcels.read(data);
        IBinder status = data.readStrongBinder();
        checkPermission();
        request(rcv, r);
        Gms.post(() -> result(status, SafeParcels.SUCCESS));
        ok(reply);
        return true;
      }
      case 89: {   // removeLocationUpdatesWithCallback(LocationReceiver, IStatusCallback)
        SafeParcels.Fields rcv = SafeParcels.read(data);
        IBinder status = data.readStrongBinder();
        Object key = rcv == null ? null : keyOf(rcv);
        if (key != null) remove(key);
        Gms.post(() -> result(status, SafeParcels.SUCCESS));
        ok(reply);
        return true;
      }
      case 59: {   // updateLocationRequest(LocationRequestUpdateData): the older calls
        SafeParcels.Fields u = SafeParcels.read(data);
        if (u != null) update(u);
        ok(reply);
        return true;
      }
      case 91: {   // getLocationAvailabilityWithReceiver(LocationAvailabilityRequest, LocationReceiver)
        SafeParcels.read(data);
        IBinder cb = receiver(SafeParcels.read(data));
        checkPermission();
        boolean on = lm().isLocationEnabled();
        Gms.post(() -> Gms.call(cb, AVAILABILITY_STATUS, 1, p -> { SafeParcels.arg(p, SafeParcels.SUCCESS); SafeParcels.arg(p, availability(on)); }));
        ok(reply);
        return true;
      }
      case 34: {   // getLocationAvailabilityWithPackage(String): LocationAvailability
        checkPermission();
        ok(reply);
        SafeParcels.arg(reply, availability(lm().isLocationEnabled()));
        return true;
      }
      case 63: {   // requestLocationSettingsDialog(LocationSettingsRequest, ISettingsCallbacks, String)
        SafeParcels.read(data);
        IBinder cb = data.readStrongBinder();
        boolean on = lm().isLocationEnabled(), allowed = permitted();
        Gms.post(() -> Gms.call(cb, SETTINGS_CALLBACKS, 1, p -> SafeParcels.arg(p, settingsResult(on, allowed))));
        ok(reply);
        return true;
      }
      case 67: {   // flushLocations(IFusedLocationProviderCallback)
        IBinder cb = data.readStrongBinder();
        Gms.post(() -> fused(cb));
        ok(reply);
        return true;
      }
      case 95: {   // isGoogleLocationAccuracyEnabled(IBooleanStatusCallback)
        IBinder cb = data.readStrongBinder();
        Gms.post(() -> Gms.call(cb, BOOLEAN_STATUS, 1, p -> { SafeParcels.arg(p, SafeParcels.SUCCESS); p.writeInt(1); }));
        ok(reply);
        return true;
      }
      case 12: case 84: {   // setMockMode(boolean), setMockModeWithCallback(boolean, IStatusCallback)
        boolean on = data.readInt() != 0;
        IBinder status = code == 84 ? data.readStrongBinder() : null;
        checkPermission();
        mockMode = on;
        if (!on) mock = null;
        if (status != null) Gms.post(() -> result(status, SafeParcels.SUCCESS));
        ok(reply);
        return true;
      }
      case 13: case 85: {   // setMockLocation(Location), setMockLocationWithCallback(Location, IStatusCallback)
        Location l = data.readInt() != 0 ? Location.CREATOR.createFromParcel(data) : null;
        IBinder status = code == 85 ? data.readStrongBinder() : null;
        checkPermission();
        if (l != null && mockMode) {
          mock = new Location(l);
          for (Req q : new ArrayList<>(reqs.values())) handler().post(() -> q.onLocationChanged(new Location(mock)));
        }
        IBinder st = status;
        if (st != null) {
          Consumer<Parcel> s = mockMode ? SafeParcels.SUCCESS : SafeParcels.status(ERROR, "mock mode not enabled");
          Gms.post(() -> result(st, s));
        }
        ok(reply);
        return true;
      }
      case 97: case 98: {   // addGeofences / removeGeofences (with IStatusCallback)
        SafeParcels.read(data);
        if (code == 97) { if (data.readInt() != 0) PendingIntent.CREATOR.createFromParcel(data); }
        IBinder status = data.readStrongBinder();
        Gms.post(() -> result(status, SafeParcels.status(GEOFENCE_NOT_AVAILABLE, "GEOFENCE_NOT_AVAILABLE")));
        ok(reply);
        return true;
      }
      case 57: {   // addGeofences(GeofencingRequest, PendingIntent, IGeofencerCallbacks)
        SafeParcels.read(data);
        if (data.readInt() != 0) PendingIntent.CREATOR.createFromParcel(data);
        IBinder cb = data.readStrongBinder();
        Gms.post(() -> Gms.call(cb, GEOFENCER_CALLBACKS, 1, p -> { p.writeInt(GEOFENCE_NOT_AVAILABLE); p.writeStringArray(new String[0]); }));
        ok(reply);
        return true;
      }
      case 70: case 72: case 73: case 69: case 79: {   // activity recognition, transitions, sleep (IStatusCallback last)
        Gms.post(() -> Log.i(Gms.TAG, "Activity recognition is not available"));
        IBinder status = lastBinder(data);
        Gms.post(() -> result(status, SafeParcels.status(API_NOT_CONNECTED, "activity recognition is not available")));
        ok(reply);
        return true;
      }
      default:
        Log.w(Gms.TAG, "IGoogleLocationManagerService: transaction " + code + " not available");
        return false;
    }
  }

  static void ok(Parcel reply) { if (reply != null) reply.writeNoException(); }
  static void writeLocation(Parcel p, Location l) {
    if (p == null) return;
    if (l == null) { p.writeInt(0); return; }
    p.writeInt(1);
    l.writeToParcel(p, 0);
  }
  /** the binder an AIDL call ends with (a status callback after arguments this service does not read) */
  static IBinder lastBinder(Parcel data) {
    IBinder b = null;
    int end = data.dataSize();
    for (int pos = data.dataPosition(); pos + 4 <= end; pos += 4) {
      data.setDataPosition(pos);
      IBinder x;
      try { x = data.readStrongBinder(); } catch (RuntimeException e) { x = null; }
      if (x != null) b = x;
    }
    return b;
  }
  /** a LocationReceiver's callback binder (field 3; field 2 in older clients) */
  static IBinder receiver(SafeParcels.Fields r) {
    if (r == null) return null;
    IBinder b = r.getBinder(3);
    return b != null ? b : r.getBinder(2);
  }
  static Object keyOf(SafeParcels.Fields rcv) {
    IBinder b = receiver(rcv);
    if (b != null) return b;
    return rcv.getParcelable(4, PendingIntent.CREATOR);
  }

  // ------------------------------------------------------------ updates
  /** requestLocationUpdatesWithCallback: the receiver (callback, listener or pending intent) and the request */
  void request(SafeParcels.Fields rcv, SafeParcels.Fields r) {
    if (rcv == null || r == null) throw new IllegalArgumentException("invalid null request");
    IBinder b = receiver(rcv);
    PendingIntent pi = b == null ? rcv.getParcelable(4, PendingIntent.CREATOR) : null;
    if (b == null && pi == null) throw new IllegalArgumentException("no receiver");
    add(b != null ? b : pi, b, pi, r);
  }
  /** LocationRequestUpdateData: 1 operation (1 request, 2 remove), 2 LocationRequestInternal (1: the request), 3 listener, 4 intent, 5 callback, 6 result */
  void update(SafeParcels.Fields u) {
    int op = u.getInt(1, 1);
    IBinder b = u.getBinder(5);
    if (b == null) b = u.getBinder(3);
    PendingIntent pi = b == null ? u.getParcelable(4, PendingIntent.CREATOR) : null;
    IBinder fusedCb = u.getBinder(6);
    Object key = b != null ? b : pi;
    if (op == 2) {
      if (key != null) remove(key);
    } else {
      SafeParcels.Fields internal = u.getObject(2);
      SafeParcels.Fields r = internal == null ? null : internal.getObject(1);
      if (key == null || r == null) throw new IllegalArgumentException("invalid request");
      checkPermission();
      add(key, b, pi, r);
    }
    Gms.post(() -> fused(fusedCb));
  }
  /** LocationRequest: 1 priority, 2 interval, 3 fastest interval, 5 expiration (elapsed realtime), 6 max updates, 7 min distance, 10 duration */
  void add(Object key, IBinder b, PendingIntent pi, SafeParcels.Fields r) {
    remove(key);
    int priority = r.getInt(1, 102);
    long interval = r.getLong(2, 3600000L);
    long fastest = r.getLong(3, interval);
    long now = SystemClock.elapsedRealtime();
    long duration = r.getLong(10, Long.MAX_VALUE);
    long expiresAt = r.has(10) ? (duration >= Long.MAX_VALUE - now ? Long.MAX_VALUE : now + duration) : r.getLong(5, Long.MAX_VALUE);
    int maxUpdates = r.getInt(6, Integer.MAX_VALUE);
    float minDistance = r.getFloat(7, 0f);
    Req q = new Req(key, b, pi, Math.min(fastest, interval), expiresAt, maxUpdates <= 0 ? Integer.MAX_VALUE : maxUpdates);
    reqs.put(key, q);
    Log.i(Gms.TAG, "Location updates every " + interval + " ms (priority " + priority + ") to " + (b != null ? descriptor(b) : "a pending intent"));
    if (!mockMode) lm().requestLocationUpdates(provider(priority), interval, minDistance, q, Looper.getMainLooper());
    boolean on = lm().isLocationEnabled();
    handler().post(() -> availability(q, on));
    if (expiresAt != Long.MAX_VALUE) handler().postDelayed(() -> { if (reqs.get(key) == q) remove(key); }, Math.max(0, expiresAt - now));
  }
  void remove(Object key) {
    Req q = reqs.remove(key);
    if (q != null) lm().removeUpdates(q);
  }
  static String descriptor(IBinder b) { try { return b.getInterfaceDescriptor(); } catch (Exception e) { return null; } }

  /** a location to a request: LocationResult to a callback, the location to a listener, an intent with both */
  void deliver(Req q, Location l) {
    Location loc = new Location(l);
    loc.setProvider(LocationManager.FUSED_PROVIDER);
    Gms.asGms(() -> {
      if (q.binder != null) {
        String d = descriptor(q.binder);
        if (LOCATION_LISTENER.equals(d)) Gms.call(q.binder, LOCATION_LISTENER, 1, p -> writeLocation(p, loc));
        else Gms.call(q.binder, LOCATION_CALLBACK, 1, p -> SafeParcels.arg(p, result(loc)));
      } else if (q.intent != null) {
        Intent fill = new Intent();
        fill.putExtra(KEY_LOCATION_CHANGED, loc);
        fill.putExtra(EXTRA_RESULT_BYTES, bytes(result(loc)));
        try { q.intent.send(context(), 0, fill); } catch (PendingIntent.CanceledException e) { remove(q.key); }
      }
    });
  }
  /** LocationAvailability to a callback request */
  void availability(Req q, boolean on) {
    if (reqs.get(q.key) != q) return;
    Gms.asGms(() -> {
      if (q.binder != null && LOCATION_CALLBACK.equals(descriptor(q.binder))) {
        Gms.call(q.binder, LOCATION_CALLBACK, 2, p -> SafeParcels.arg(p, availability(on)));
      } else if (q.intent != null) {
        Intent fill = new Intent();
        fill.putExtra(EXTRA_AVAILABILITY_BYTES, bytes(availability(on)));
        try { q.intent.send(context(), 0, fill); } catch (PendingIntent.CanceledException e) { remove(q.key); }
      }
    });
  }
  /** a SafeParcelable's bytes (SafeParcelableSerializer: the object alone) */
  static byte[] bytes(Consumer<Parcel> body) {
    Parcel p = Parcel.obtain();
    try { SafeParcels.object(p, body); return p.marshall(); } finally { p.recycle(); }
  }

  // ------------------------------------------------------------ current location
  /** CurrentLocationRequest: 1 max age (60 s), 3 priority, 4 duration; the answer goes to an ILocationStatusCallback */
  IBinder current(SafeParcels.Fields r, IBinder cb) {
    long maxAge = r == null ? 60000 : r.getLong(1, 60000);
    int priority = r == null ? 102 : r.getInt(3, 102);
    long duration = r == null ? Long.MAX_VALUE : r.getLong(4, Long.MAX_VALUE);
    boolean[] done = {false};
    Consumer<Location> answer = l -> {
      if (done[0]) return;
      done[0] = true;
      Gms.post(() -> locationStatus(cb, SafeParcels.SUCCESS, l));
    };
    Location fresh = last(maxAge);
    LocationListener[] listener = {null};
    if (fresh != null || !lm().isLocationEnabled()) {
      answer.accept(fresh);
    } else if (mockMode) {
      answer.accept(null);
    } else {
      listener[0] = new LocationListener() {
        @Override public void onLocationChanged(Location l) {
          lm().removeUpdates(this);
          Location loc = new Location(l);
          loc.setProvider(LocationManager.FUSED_PROVIDER);
          answer.accept(loc);
        }
        @Override public void onProviderDisabled(String provider) { lm().removeUpdates(this); answer.accept(null); }
      };
      lm().requestLocationUpdates(provider(priority), 0, 0f, listener[0], Looper.getMainLooper());
      long timeout = Math.min(duration, 30000);
      handler().postDelayed(() -> { if (!done[0]) { lm().removeUpdates(listener[0]); answer.accept(null); } }, timeout);
    }
    Binder token = new Binder() {
      @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
        if (code == INTERFACE_TRANSACTION) { if (reply != null) reply.writeString(CANCEL_TOKEN); return true; }
        if (listener[0] != null) lm().removeUpdates(listener[0]);
        if (!done[0]) { done[0] = true; Gms.post(() -> locationStatus(cb, SafeParcels.status(CANCELED, "cancelled"), null)); }
        if (reply != null) reply.writeNoException();
        return true;
      }
    };
    token.attachInterface(null, CANCEL_TOKEN);
    return token;
  }

  // ------------------------------------------------------------ results
  static void result(IBinder statusCallback, Consumer<Parcel> status) {
    Gms.call(statusCallback, STATUS_CALLBACK, 1, p -> SafeParcels.arg(p, status));
  }
  static void locationStatus(IBinder cb, Consumer<Parcel> status, Location l) {
    Gms.call(cb, LOCATION_STATUS, 1, p -> { SafeParcels.arg(p, status); writeLocation(p, l); });
  }
  static void fused(IBinder cb) {
    if (cb == null) return;
    Gms.call(cb, FUSED_CALLBACK, 1, p -> SafeParcels.arg(p, q -> SafeParcels.field(q, 1, SafeParcels.SUCCESS)));
  }
  /** LocationResult (1: the locations) */
  static Consumer<Parcel> result(Location l) {
    List<Location> list = new ArrayList<>();
    list.add(l);
    return p -> SafeParcels.parcelables(p, 1, list);
  }
  /** LocationAvailability (1, 2: cell and wifi status, 3: time, 4: status, under 1000 when available; 6: available) */
  static Consumer<Parcel> availability(boolean on) {
    int status = on ? 0 : 1000;
    return p -> {
      SafeParcelWriter.write(p, 1, on ? 1 : 1000);
      SafeParcelWriter.write(p, 2, on ? 1 : 1000);
      SafeParcelWriter.write(p, 3, SystemClock.elapsedRealtimeNanos());
      SafeParcelWriter.write(p, 4, status);
      SafeParcelWriter.write(p, 6, on);
    };
  }
  /** LocationSettingsResult (1: Status, 2: LocationSettingsStates: GPS, network and BLE usable, then present) */
  static Consumer<Parcel> settingsResult(boolean on, boolean allowed) {
    boolean ok = on && allowed;
    Consumer<Parcel> status;
    if (ok) {
      status = SafeParcels.SUCCESS;
    } else {
      Intent i = new Intent("com.google.android.gms.location.settings.CHECK_LOCATION_SETTINGS").setPackage(Gms.PACKAGE);
      PendingIntent pi = PendingIntent.getActivity(context(), 0, i, PendingIntent.FLAG_IMMUTABLE);
      status = p -> {
        SafeParcelWriter.write(p, 1000, 1);
        SafeParcelWriter.write(p, 1, RESOLUTION_REQUIRED);
        SafeParcelWriter.write(p, 2, "RESOLUTION_REQUIRED", false);
        SafeParcelWriter.write(p, 3, pi, 0, false);
      };
    }
    Consumer<Parcel> st = status;
    return p -> {
      SafeParcels.field(p, 1, st);
      SafeParcels.field(p, 2, q -> {
        SafeParcelWriter.write(q, 1, on);
        SafeParcelWriter.write(q, 2, on);
        SafeParcelWriter.write(q, 3, false);
        SafeParcelWriter.write(q, 4, true);
        SafeParcelWriter.write(q, 5, true);
        SafeParcelWriter.write(q, 6, false);
      });
    };
  }
}
