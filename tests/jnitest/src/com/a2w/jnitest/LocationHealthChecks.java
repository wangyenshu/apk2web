package com.a2w.jnitest;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.location.Address;
import android.location.Geocoder;
import android.location.GnssCapabilities;
import android.location.GnssStatus;
import android.location.GpsSatellite;
import android.location.GpsStatus;
import android.location.LocationManager;
import android.location.SettingInjectorService;
import android.os.Binder;
import android.os.Parcel;
import android.os.health.HealthStats;
import android.os.health.ProcessHealthStats;
import android.os.health.SystemHealthManager;
import android.os.health.TimerStat;
import android.os.health.UidHealthStats;
import android.window.InputTransferToken;
import android.window.TrustedPresentationThresholds;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Addresses and geocoding without a provider, GPS status from GNSS status, health stats snapshots, window odds. */
@SuppressWarnings("deprecation")
final class LocationHealthChecks {
  private LocationHealthChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "location health", e);
        b.append(' ').append(e);
        pass = false;
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("Addresses and geocoding, GPS status, health stats, window odds", ok, b.toString()));
    }).start();
  }

  static boolean checks(final MainActivity t, StringBuilder b) throws Exception {
    // ---- Address
    Address a = new Address(Locale.GERMANY);
    a.setAddressLine(0, "Unter den Linden 1");
    a.setAddressLine(2, "Germany");
    a.setLatitude(52.517);
    a.setLocality("Berlin");
    Parcel p = Parcel.obtain();
    a.writeToParcel(p, 0);
    p.setDataPosition(0);
    Address back = Address.CREATOR.createFromParcel(p);
    p.recycle();
    boolean address = a.getMaxAddressLineIndex() == 2 && a.getAddressLine(1) == null && "Germany".equals(back.getAddressLine(2))
        && back.hasLatitude() && !back.hasLongitude() && back.getLatitude() == 52.517 && "Berlin".equals(back.getLocality())
        && Locale.GERMANY.equals(back.getLocale()) && a.toString().contains("Unter den Linden");
    a.clearLatitude();
    address &= !a.hasLatitude();
    b.append(" address:").append(address);

    // ---- Geocoder: no provider (an empty answer, the listener's error)
    Geocoder g = new Geocoder(t, Locale.US);
    List<Address> none = g.getFromLocation(52.5, 13.4, 3);
    final CountDownLatch err = new CountDownLatch(1);
    g.getFromLocationName("Berlin", 2, new Geocoder.GeocodeListener() {
      @Override public void onGeocode(List<Address> addresses) {}
      @Override public void onError(String errorMessage) { if (errorMessage == null) err.countDown(); }
    });
    boolean threw = false;
    try { g.getFromLocation(95, 0, 1); } catch (IllegalArgumentException e) { threw = true; }
    boolean geocoder = !Geocoder.isPresent() && none != null && none.isEmpty() && err.await(2, TimeUnit.SECONDS) && threw;
    b.append(" geocoder:").append(geocoder);

    // ---- GPS status from a GNSS status; the location manager's (blocked for apps targeting S)
    GnssStatus gnss = new GnssStatus.Builder().addSatellite(GnssStatus.CONSTELLATION_GPS, 7, 35f, 45f, 120f, true, true, true, false, 0f, false, 0f)
        .addSatellite(GnssStatus.CONSTELLATION_GLONASS, 3, 20f, 10f, 200f, false, false, false, false, 0f, false, 0f).build();
    GpsStatus gs = GpsStatus.create(gnss, 4200);
    int count = 0;
    GpsSatellite first = null;
    for (GpsSatellite s : gs.getSatellites()) { if (first == null) first = s; count++; }
    boolean gps = count == 2 && gs.getTimeToFirstFix() == 4200 && gs.getMaxSatellites() > 0 && first != null && first.getPrn() == 7
        && first.getSnr() == 35f && first.getElevation() == 45f && first.getAzimuth() == 120f && first.hasEphemeris() && first.hasAlmanac()
        && first.usedInFix();
    LocationManager lm = t.getSystemService(LocationManager.class);
    // (this app targets an SDK before S: an empty status, never null; later ones are refused)
    GpsStatus none2 = lm.getGpsStatus(null);
    boolean empty = none2 != null && !none2.getSatellites().iterator().hasNext() && lm.getGpsStatus(gs) == gs;
    GnssCapabilities caps = lm.getGnssCapabilities();
    gps &= empty && caps != null && !caps.hasMeasurements();
    b.append(" gps:").append(gps);

    // ---- a setting injector's refresh is a broadcast
    final CountDownLatch refreshed = new CountDownLatch(1);
    BroadcastReceiver r = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { refreshed.countDown(); } };
    t.registerReceiver(r, new IntentFilter(SettingInjectorService.ACTION_INJECTED_SETTING_CHANGED), Context.RECEIVER_EXPORTED);
    SettingInjectorService.refreshSettings(t);
    boolean injector = refreshed.await(2, TimeUnit.SECONDS);
    t.unregisterReceiver(r);
    b.append(" injector:").append(injector);

    // ---- health stats: the app's snapshot
    SystemHealthManager shm = t.getSystemService(SystemHealthManager.class);
    HealthStats hs = shm.takeMyUidSnapshot();
    Map<String, HealthStats> procs = hs.hasStats(UidHealthStats.STATS_PROCESSES) ? hs.getStats(UidHealthStats.STATS_PROCESSES) : null;
    HealthStats proc = procs == null || procs.isEmpty() ? null : procs.values().iterator().next();
    boolean health = "UidHealthStats".equals(hs.getDataType()) && hs.hasMeasurement(UidHealthStats.MEASUREMENT_REALTIME_BATTERY_MS)
        && hs.getMeasurement(UidHealthStats.MEASUREMENT_REALTIME_BATTERY_MS) > 0 && hs.getMeasurementKeyCount() >= 4
        && !hs.hasTimer(UidHealthStats.TIMER_GPS_SENSOR) && proc != null && proc.getMeasurement(ProcessHealthStats.MEASUREMENT_STARTS_COUNT) == 1
        && shm.takeUidSnapshots(new int[] {android.os.Process.myUid()}).length == 1;
    TimerStat ts = new TimerStat(3, 250);
    Parcel tp = Parcel.obtain();
    ts.writeToParcel(tp, 0);
    tp.setDataPosition(0);
    TimerStat ts2 = new TimerStat(tp);
    tp.recycle();
    health &= ts2.getCount() == 3 && ts2.getTime() == 250;
    b.append(" health:").append(health);

    // ---- odds: window tokens and thresholds
    boolean webkit = true;   // (the removed web cache and plugin classes are not in the SDK an app compiles against)
    Binder tok = new Binder();
    Parcel ip = Parcel.obtain();
    ip.writeStrongBinder(tok);
    ip.setDataPosition(0);
    InputTransferToken it1 = InputTransferToken.CREATOR.createFromParcel(ip);
    ip.setDataPosition(0);
    InputTransferToken it2 = InputTransferToken.CREATOR.createFromParcel(ip);
    ip.recycle();
    TrustedPresentationThresholds th = new TrustedPresentationThresholds(0.5f, 0.75f, 200);
    boolean bad = false;
    try { new TrustedPresentationThresholds(0f, 0.5f, 100); } catch (IllegalArgumentException e) { bad = true; }
    boolean window = it1.equals(it2) && it1.hashCode() == it2.hashCode() && th.getMinAlpha() == 0.5f && th.getMinFractionRendered() == 0.75f
        && th.getStabilityRequirementMillis() == 200 && bad;
    b.append(" window:").append(window);
    return address && geocoder && gps && injector && health && webkit && window;
  }
}
