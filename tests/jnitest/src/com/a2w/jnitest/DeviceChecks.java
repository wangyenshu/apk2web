package com.a2w.jnitest;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.GeomagneticField;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Criteria;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Parcel;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.speech.tts.Voice;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Sensors, location and vibration. The math and API checks run anywhere; the event checks need page events (the
 * test harness's synthetic devicemotion/deviceorientation events, and a geolocation override) and report "skipped"
 * without them. Expected values of the math are those of the same AOSP code on a JVM.
 */
final class DeviceChecks {
  private DeviceChecks() {}

  static boolean near(double a, double b, double tol) { return Math.abs(a - b) <= tol; }

  /** checks that finish at once (counted in the summary) */
  static void run(MainActivity t) {
    sensorMath(t);
    sensorList(t);
    locationMath(t);
    locationManager(t);
    vibration(t);
  }

  static void sensorMath(MainActivity t) {
    try {
      StringBuilder b = new StringBuilder();
      float[] R = new float[9], I = new float[9], o = new float[3];
      boolean ok = SensorManager.getRotationMatrix(R, I, new float[] {0, 0, 9.81f}, new float[] {22, 0, -42});
      SensorManager.getOrientation(R, o);
      boolean rot = ok && near(o[0], -Math.PI / 2, 1e-4) && near(SensorManager.getInclination(I), -1.0882831, 1e-4);
      b.append(ok).append(' ').append(o[0]).append(' ');
      float[] out = new float[9];
      SensorManager.remapCoordinateSystem(new float[] {1, 0, 0, 0, 1, 0, 0, 0, 1}, SensorManager.AXIS_Y, SensorManager.AXIS_MINUS_X, out);
      boolean remap = out[1] == 1 && out[3] == -1 && out[8] == 1;
      float s = (float) Math.sin(Math.PI / 4), c = (float) Math.cos(Math.PI / 4);
      SensorManager.getRotationMatrixFromVector(R, new float[] {0, 0, s, c});
      boolean vec = near(R[1], -1, 1e-6) && near(R[3], 1, 1e-6) && near(R[8], 1, 1e-6);
      float[] Q = new float[4];
      SensorManager.getQuaternionFromVector(Q, new float[] {0, 0, s});
      boolean quat = near(Q[0], 0.70710677, 1e-6) && near(Q[3], 0.70710677, 1e-6);
      float alt = SensorManager.getAltitude(1013.25f, 900f);
      float[] change = new float[3];
      float cz = (float) Math.cos(0.1), sz = (float) Math.sin(0.1);
      SensorManager.getAngleChange(change, new float[] {cz, -sz, 0, sz, cz, 0, 0, 0, 1}, new float[] {1, 0, 0, 0, 1, 0, 0, 0, 1});
      b.append(remap).append(vec).append(quat).append(' ').append(alt).append(' ').append(change[0]);
      GeomagneticField g = new GeomagneticField(40f, -105f, 1600f, 1640995200000L);   // Boulder, 2022-01-01
      boolean geo = near(g.getDeclination(), 7.8837953, 1e-3) && near(g.getInclination(), 66.27712, 1e-3) && near(g.getFieldStrength(), 51663.543, 0.5);
      b.append(" | ").append(g.getDeclination()).append(' ').append(g.getInclination()).append(' ').append(g.getFieldStrength());
      t.check("sensor math: rotation matrices, orientation, remapping, quaternions, altitude, angle change, GeomagneticField",
          rot && remap && vec && quat && near(alt, 988.6464, 0.01) && near(change[0], -0.1, 1e-6) && geo, b.toString());
    } catch (Throwable e) { t.check("sensor math", false, String.valueOf(e)); }
  }

  static void sensorList(MainActivity t) {
    try {
      SensorManager sm = (SensorManager) t.getSystemService(Context.SENSOR_SERVICE);
      Sensor acc = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
      List<Sensor> all = sm.getSensorList(Sensor.TYPE_ALL);
      boolean props = acc != null && "android.sensor.accelerometer".equals(acc.getStringType()) && acc.getReportingMode() == Sensor.REPORTING_MODE_CONTINUOUS
          && !acc.isWakeUpSensor() && acc.getMinDelay() > 0 && acc.getMaximumRange() > 9.81f && all.contains(acc);
      boolean none = sm.getDefaultSensor(Sensor.TYPE_PROXIMITY) == null && sm.getDefaultSensor(Sensor.TYPE_SIGNIFICANT_MOTION) == null
          && sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER, true) == null && !sm.isDynamicSensorDiscoverySupported();
      @SuppressWarnings("deprecation") boolean legacy = (sm.getSensors() & SensorManager.SENSOR_ACCELEROMETER) != 0;
      SensorEventListener l = new SensorEventListener() {
        public void onSensorChanged(SensorEvent e) {}
        public void onAccuracyChanged(Sensor s, int a) {}
      };
      boolean reg = sm.registerListener(l, acc, SensorManager.SENSOR_DELAY_UI) && sm.flush(l) && !sm.registerListener(l, null, 0);
      sm.unregisterListener(l);
      boolean unreg = !sm.flush(l);
      StringBuilder names = new StringBuilder();
      for (Sensor s : all) names.append(s.getType()).append(',');
      t.check("sensors: list, default sensors, properties, legacy mask, register/flush/unregister", props && none && legacy && reg && unreg,
          names + " " + (acc == null ? "null" : acc.getName() + " " + acc.getMinDelay()) + " " + props + none + legacy + reg + unreg);
    } catch (Throwable e) { t.check("sensors: list", false, String.valueOf(e)); }
  }

  static void locationMath(MainActivity t) {
    try {
      float[] r = new float[1], r3 = new float[3];
      Location.distanceBetween(0, 0, 0, 1, r);
      Location.distanceBetween(52.52, 13.405, 48.8566, 2.3522, r3);
      boolean dist = near(r[0], 111319.49, 0.01) && near(r3[0], 879699.3, 0.5) && near(r3[1], -113.193214, 1e-4) && near(r3[2], -121.759926, 1e-4);
      String conv = Location.convert(-122.4194, Location.FORMAT_DEGREES) + "|" + Location.convert(-122.4194, Location.FORMAT_MINUTES) + "|"
          + Location.convert(-122.4194, Location.FORMAT_SECONDS) + "|" + Location.convert("12:30:36") + "|" + Location.convert("-0:30");
      boolean convOk = "-122.4194|-122:25.164|-122:25:9.84|12.51|-0.5".equals(conv);
      Location a = new Location("gps");
      a.setLatitude(52.52); a.setLongitude(13.405); a.setAltitude(34); a.setAccuracy(5); a.setBearing(370); a.setSpeed(3);
      a.setVerticalAccuracyMeters(2); a.setTime(1700000000000L); a.setElapsedRealtimeNanos(123456789L);
      Bundle x = new Bundle(); x.putInt("satellites", 7); a.setExtras(x);
      Parcel p = Parcel.obtain();
      a.writeToParcel(p, 0);
      p.setDataPosition(0);
      Location back = Location.CREATOR.createFromParcel(p);
      p.recycle();
      Location bTo = new Location("x"); bTo.setLatitude(48.8566); bTo.setLongitude(2.3522);
      boolean fields = back.equals(a) && a.getBearing() == 10f && a.hasVerticalAccuracy() && a.isComplete() && !new Location("y").isComplete()
          && near(a.bearingTo(bTo), -113.193214, 1e-3) && back.getExtras().getInt("satellites") == 7;
      a.removeAltitude();   // the vertical accuracy is a field of its own
      fields &= !a.hasAltitude() && a.hasVerticalAccuracy();
      t.check("Location: Vincenty distance and bearing, convert, parcel, fields", dist && convOk && fields,
          r[0] + " " + r3[0] + " " + r3[1] + " " + conv + " " + fields + " " + back);
    } catch (Throwable e) { t.check("Location math", false, String.valueOf(e)); }
  }

  static Location fix(String provider, double lat, double lon, long time) {
    Location l = new Location(provider);
    l.setLatitude(lat); l.setLongitude(lon); l.setAccuracy(3); l.setTime(time);
    l.setElapsedRealtimeNanos(android.os.SystemClock.elapsedRealtimeNanos());
    return l;
  }

  static void locationManager(MainActivity t) {
    try {
      LocationManager lm = (LocationManager) t.getSystemService(Context.LOCATION_SERVICE);
      List<String> all = lm.getAllProviders();
      Criteria fine = new Criteria(); fine.setAccuracy(Criteria.ACCURACY_FINE);
      Criteria coarse = new Criteria(); coarse.setAccuracy(Criteria.ACCURACY_COARSE); coarse.setPowerRequirement(Criteria.POWER_LOW);
      boolean providers = all.contains(LocationManager.PASSIVE_PROVIDER) && all.contains(LocationManager.GPS_PROVIDER) && all.contains(LocationManager.NETWORK_PROVIDER)
          && "gps".equals(lm.getBestProvider(fine, false)) && "network".equals(lm.getBestProvider(coarse, false))
          && lm.getProvider("gps").requiresSatellite() && lm.getProvider("network").requiresNetwork() && lm.getProvider("nope") == null
          && !lm.getProvider("passive").meetsCriteria(fine);
      boolean threw = false;
      try { lm.requestLocationUpdates("nope", 0, 0, (LocationListener) l -> {}); } catch (IllegalArgumentException e) { threw = true; }
      // a test provider: fixes reach its listeners (minimum distance applied) and the passive provider's
      lm.addTestProvider("test", false, false, false, false, true, true, true, Criteria.POWER_LOW, Criteria.ACCURACY_FINE);
      final ArrayList<String> got = new ArrayList<>(), passive = new ArrayList<>(), events = new ArrayList<>();
      LocationListener l = new LocationListener() {
        public void onLocationChanged(Location loc) { got.add(loc.getProvider() + (loc.isFromMockProvider() ? "*" : "") + Math.round(loc.getLatitude() * 1e4)); }
        public void onProviderEnabled(String p) { events.add("+" + p); }
        public void onProviderDisabled(String p) { events.add("-" + p); }
        public void onStatusChanged(String p, int s, Bundle b) {}
      };
      lm.requestLocationUpdates("test", 0, 10f, l);     // disabled: onProviderDisabled at once
      lm.setTestProviderEnabled("test", true);
      LocationListener pl = loc -> { if ("test".equals(loc.getProvider())) passive.add(loc.getProvider()); };   // (the page's own fixes may arrive too)
      lm.requestLocationUpdates(LocationManager.PASSIVE_PROVIDER, 0, 0, pl);
      long now = System.currentTimeMillis();
      lm.setTestProviderLocation("test", fix("x", 10.0, 20.0, now));
      lm.setTestProviderLocation("test", fix("x", 10.00003, 20.0, now + 1));   // about 3 m: under the 10 m minimum
      lm.setTestProviderLocation("test", fix("x", 10.001, 20.0, now + 2));     // about 110 m
      boolean incomplete = false;
      try { lm.setTestProviderLocation("test", new Location("x")); } catch (IllegalArgumentException e) { incomplete = true; }
      Location last = lm.getLastKnownLocation("test");
      final boolean early = providers && threw && incomplete && last != null && near(last.getLatitude(), 10.001, 1e-9) && last.isFromMockProvider();
      // PROVIDERS_CHANGED broadcast and onProviderDisabled when the test provider is turned off; a single update
      final ArrayList<String> bc = new ArrayList<>();
      t.registerReceiver(new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { bc.add(i.getStringExtra(LocationManager.EXTRA_PROVIDER_NAME) + i.getBooleanExtra(LocationManager.EXTRA_PROVIDER_ENABLED, true)); }
      }, new IntentFilter(LocationManager.PROVIDERS_CHANGED_ACTION));
      final ArrayList<String> single = new ArrayList<>();
      new Handler().postDelayed(() -> {
        lm.requestSingleUpdate("test", (LocationListener) loc -> single.add("s" + Math.round(loc.getLatitude())), null);
        lm.setTestProviderLocation("test", fix("x", 11.0, 20.0, now + 3));
        lm.setTestProviderLocation("test", fix("x", 12.0, 20.0, now + 4));
        new Handler().postDelayed(() -> {
          lm.setTestProviderEnabled("test", false);
          new Handler().postDelayed(() -> {
            lm.removeUpdates(l);
            lm.removeUpdates(pl);
            lm.removeTestProvider("test");
            String r = got + " " + passive + " " + events + " " + bc + " " + single;
            t.check("LocationManager: providers, criteria, test provider, minimum distance, passive, single update, provider events",
                early && "[test*100000, test*100010, test*110000, test*120000]".equals(got.toString()) && passive.size() == 5
                    && "[-test, +test, -test]".equals(events.toString()) && bc.contains("testfalse") && "[s11]".equals(single.toString()), r);
          }, 100);
        }, 100);
      }, 100);
    } catch (Throwable e) { t.check("LocationManager", false, String.valueOf(e)); }
  }

  static void vibration(MainActivity t) {
    try {
      Vibrator v = (Vibrator) t.getSystemService(Context.VIBRATOR_SERVICE);
      StringBuilder b = new StringBuilder();
      boolean errors = true;
      try { VibrationEffect.createOneShot(0, VibrationEffect.DEFAULT_AMPLITUDE); errors = false; } catch (IllegalArgumentException e) { b.append("a"); }
      try { VibrationEffect.createWaveform(new long[] {0, 100}, new int[] {0}, -1); errors = false; } catch (IllegalArgumentException e) { b.append("b"); }
      try { VibrationEffect.createWaveform(new long[] {0, 100}, 2); errors = false; } catch (IllegalArgumentException e) { b.append("c"); }
      try { VibrationEffect.startComposition().compose(); errors = false; } catch (IllegalStateException e) { b.append("d"); }
      try { v.vibrate(new long[] {0, 100}, 5); errors = false; } catch (ArrayIndexOutOfBoundsException e) { b.append("e"); }
      v.vibrate(0);   // logged, as on a device
      VibrationEffect w = VibrationEffect.createWaveform(new long[] {50, 100, 25, 200}, new int[] {0, 255, 0, 128}, -1);
      Parcel p = Parcel.obtain();
      w.writeToParcel(p, 0);
      p.setDataPosition(0);
      boolean parcel = VibrationEffect.CREATOR.createFromParcel(p).equals(w);
      p.recycle();
      VibrationEffect c = VibrationEffect.startComposition().addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK)
          .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 0.5f, 30).compose();
      v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK));
      v.vibrate(c);
      v.vibrate(new long[] {0, 40, 60, 80}, -1);   // the last pattern: the harness reads it back from the page
      int support = v.areAllEffectsSupported(VibrationEffect.EFFECT_CLICK);
      boolean prims = !v.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK) && !v.hasAmplitudeControl();
      t.check("Vibrator and VibrationEffect: argument checks, waveforms, predefined effects, compositions, parcel",
          errors && parcel && prims && (support == (v.hasVibrator() ? Vibrator.VIBRATION_EFFECT_SUPPORT_UNKNOWN : Vibrator.VIBRATION_EFFECT_SUPPORT_NO)),
          b + " " + parcel + prims + " " + support + " hasVibrator " + v.hasVibrator() + " " + c);
    } catch (Throwable e) { t.check("Vibrator", false, String.valueOf(e)); }
  }

  // ------------------------------------------------------------ events from the page (reported later)
  static final class Collect implements SensorEventListener {
    final float[][] last = new float[64][];
    final int[] count = new int[64];
    int accuracy = -2;
    public void onSensorChanged(SensorEvent e) {
      int t = e.sensor.getType();
      last[t] = e.values.clone();
      count[t]++;
    }
    public void onAccuracyChanged(Sensor s, int a) { accuracy = a; }
  }
  static String fmt(float[] v) {
    if (v == null) return "-";
    StringBuilder b = new StringBuilder();
    for (float f : v) b.append(Math.round(f * 1000) / 1000f).append(',');
    return b.toString();
  }

  /** sensor events: the harness sends a device tilted 30 degrees about y, turning at 10, 20, 30 deg/s about x, y, z */
  static void sensorEvents(MainActivity t) {
    SensorManager sm = (SensorManager) t.getSystemService(Context.SENSOR_SERVICE);
    if (sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) == null || sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) == null) {
      Log.i("JNITEST", "sensor events skipped: the page has no motion events");
      return;
    }
    final Collect game = new Collect(), slow = new Collect();
    int[] types = {Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE, Sensor.TYPE_GRAVITY, Sensor.TYPE_LINEAR_ACCELERATION, Sensor.TYPE_ROTATION_VECTOR,
        Sensor.TYPE_GAME_ROTATION_VECTOR, Sensor.TYPE_MAGNETIC_FIELD, Sensor.TYPE_ORIENTATION};
    for (int type : types) sm.registerListener(game, sm.getDefaultSensor(type), SensorManager.SENSOR_DELAY_GAME);
    sm.registerListener(slow, sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER), SensorManager.SENSOR_DELAY_NORMAL);
    new Handler().postDelayed(() -> {
      sm.unregisterListener(game);
      sm.unregisterListener(slow);
      float[] a = game.last[Sensor.TYPE_ACCELEROMETER], g = game.last[Sensor.TYPE_GYROSCOPE], rv = game.last[Sensor.TYPE_ROTATION_VECTOR],
          m = game.last[Sensor.TYPE_MAGNETIC_FIELD], o = game.last[Sensor.TYPE_ORIENTATION], lin = game.last[Sensor.TYPE_LINEAR_ACCELERATION],
          gr = game.last[Sensor.TYPE_GRAVITY], grv = game.last[Sensor.TYPE_GAME_ROTATION_VECTOR];
      boolean ok = a != null && near(a[0], -4.903, 0.01) && near(a[1], 0, 0.01) && near(a[2], 8.493, 0.01)
          && g != null && near(g[0], Math.toRadians(10), 1e-3) && near(g[1], Math.toRadians(20), 1e-3) && near(g[2], Math.toRadians(30), 1e-3)
          && lin != null && near(lin[0], 0.5, 0.01) && gr != null && near(gr[0], -5.403, 0.01)
          && rv != null && rv.length == 5 && near(rv[1], 0.2588, 1e-3) && near(rv[3], 0.9659, 1e-3) && grv != null && grv.length == 4
          && o != null && near(o[0], 0, 0.5) && near(o[1], 0, 0.5) && near(o[2], -30, 0.5) && m != null && near(m[0], 21, 0.05) && near(m[1], 22, 0.05);
      // the compass from the accelerometer and the magnetic field agrees with the rotation vector
      float[] R = new float[9], orient = new float[3];
      boolean compass = a != null && m != null && SensorManager.getRotationMatrix(R, null, a, m);
      if (compass) {
        SensorManager.getOrientation(R, orient);
        compass = near(orient[0], 0, 0.01) && near(orient[2], Math.toRadians(30), 0.01);
      }
      // SENSOR_DELAY_NORMAL is 5 per second, SENSOR_DELAY_GAME about the page's rate (60 per second; a busy page
      // delivers fewer of either)
      int n = slow.count[Sensor.TYPE_ACCELEROMETER], fast = game.count[Sensor.TYPE_ACCELEROMETER];
      boolean rates = n >= 2 && n <= 12 && fast > 3 * n;
      t.check("sensor events: accelerometer, gyroscope, gravity, linear acceleration, rotation vectors, orientation, magnetic field, rates",
          ok && compass && rates && game.accuracy == SensorManager.SENSOR_STATUS_ACCURACY_HIGH,
          "acc " + fmt(a) + " gyro " + fmt(g) + " lin " + fmt(lin) + " grav " + fmt(gr) + " rv " + fmt(rv) + " grv " + fmt(grv) + " orient " + fmt(o)
              + " mag " + fmt(m) + " compass " + compass + " rates " + n + "/" + fast + " accuracy " + game.accuracy);
    }, 1500);
  }

  /** the browser's geolocation: the harness overrides it with 52.52, 13.405 (accuracy 10 m) */
  static void geolocation(MainActivity t) {
    LocationManager lm = (LocationManager) t.getSystemService(Context.LOCATION_SERVICE);
    final ArrayList<Location> got = new ArrayList<>();
    final ArrayList<Location> current = new ArrayList<>();
    LocationListener l = got::add;
    lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0, 0, l);
    new Handler().postDelayed(() -> {
      lm.removeUpdates(l);
      if (got.isEmpty() && !lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
        Log.i("JNITEST", "geolocation skipped: the page cannot locate");
        return;
      }
      Location f = got.isEmpty() ? null : got.get(0);
      Location last = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER), passive = lm.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER);
      boolean ok = f != null && near(f.getLatitude(), 52.52, 1e-6) && near(f.getLongitude(), 13.405, 1e-6) && near(f.getAccuracy(), 10, 1e-3)
          && "gps".equals(f.getProvider()) && f.getTime() > 1600000000000L && f.getElapsedRealtimeAgeMillis() < 3000 && last != null && passive != null
          && lm.isLocationEnabled();
      t.check("geolocation: gps updates, last known location", ok, got.size() + " " + f);
    }, 2000);
  }

  /**
   * Text to speech: the harness's speechSynthesis has the voices "Test Voice" (en-US, local, default) and "Test
   * Stimme" (de-DE, network); utterances start after 10 ms, report a word, and end 50 ms plus 10 ms per character later.
   */
  static void speech(MainActivity t) {
    final TextToSpeech[] holder = new TextToSpeech[1];
    final ArrayList<String> ev = new ArrayList<>();
    holder[0] = new TextToSpeech(t, status -> {
      TextToSpeech tts = holder[0];
      if (status != TextToSpeech.SUCCESS || tts.getVoices().isEmpty()) {
        Log.i("JNITEST", "speech skipped: " + (status != TextToSpeech.SUCCESS ? "no speech synthesis" : "the browser has no voices"));
        return;
      }
      StringBuilder b = new StringBuilder();
      Voice def = tts.getDefaultVoice();
      int de = tts.setLanguage(Locale.GERMANY), fr = tts.isLanguageAvailable(Locale.FRENCH), en = tts.isLanguageAvailable(Locale.ENGLISH);
      Voice deVoice = tts.getVoice();
      int us = tts.setLanguage(Locale.US);
      boolean setup = de == TextToSpeech.LANG_COUNTRY_AVAILABLE && fr == TextToSpeech.LANG_NOT_SUPPORTED && en == TextToSpeech.LANG_AVAILABLE
          && us == TextToSpeech.LANG_COUNTRY_AVAILABLE && def != null && "Test Voice".equals(def.getName()) && deVoice != null
          && deVoice.isNetworkConnectionRequired() && tts.getAvailableLanguages().contains(Locale.GERMANY)
          && tts.setSpeechRate(1.5f) == TextToSpeech.SUCCESS && tts.setPitch(0.75f) == TextToSpeech.SUCCESS
          && tts.synthesizeToFile("x", null, new java.io.File(t.getCacheDir(), "x.wav"), "f") == TextToSpeech.ERROR
          && tts.getEngines().size() == 2 /* the browser's, the app's TestTtsService */
          && tts.getEngines().get(0).name.equals(tts.getDefaultEngine());
      b.append(de).append(fr).append(en).append(us).append(' ').append(def).append(' ');
      final boolean[] reported = new boolean[1];
      final boolean ok0 = setup;
      final String head = b.toString();
      final Runnable report = () -> {
        if (reported[0]) return;
        reported[0] = true;
        boolean idle = !tts.isSpeaking();
        tts.shutdown();
        boolean after = tts.speak("x", TextToSpeech.QUEUE_ADD, null, "z") == TextToSpeech.ERROR;
        String want = "[start:a, range:a:0-5, done:a, start:s, stop:s:true, stop:d:false, start:c, range:c:0-5, done:c]";
        t.check("TextToSpeech: voices, languages, queue (add, silence, flush), progress callbacks, shutdown",
            ok0 && idle && after && want.equals(ev.toString()), head + " " + ev + " " + idle + after);
      };
      tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
        @Override public void onStart(String id) { ev.add("start:" + id); }
        @Override public void onDone(String id) {
          ev.add("done:" + id);
          // after the first utterance (while the silence plays): a flush drops the silence and what is queued
          if ("a".equals(id)) new Handler().post(() -> tts.speak("last", TextToSpeech.QUEUE_FLUSH, null, "c"));
          if ("c".equals(id)) new Handler().post(report);
        }
        @Override public void onError(String id) { ev.add("error:" + id); }
        @Override public void onError(String id, int code) { ev.add("error:" + id + code); }
        @Override public void onStop(String id, boolean interrupted) { ev.add("stop:" + id + ":" + interrupted); }
        @Override public void onRangeStart(String id, int start, int end, int frame) { ev.add("range:" + id + ":" + start + "-" + end); }
      });
      int r1 = tts.speak("hello there", TextToSpeech.QUEUE_ADD, null, "a");
      int r2 = tts.playSilentUtterance(100, TextToSpeech.QUEUE_ADD, "s");
      int r3 = tts.speak("dropped", TextToSpeech.QUEUE_ADD, null, "d");
      if (r1 != 0 || r2 != 0 || r3 != 0 || !tts.isSpeaking()) ev.add("not queued " + r1 + r2 + r3);
      new Handler().postDelayed(report, 10000);   // the utterances did not finish
    });
  }
}
