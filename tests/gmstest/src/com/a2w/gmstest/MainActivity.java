package com.a2w.gmstest;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.location.Location;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Message;
import android.os.Messenger;
import android.os.Parcel;
import android.util.Log;
import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.Geofence;
import com.google.android.gms.location.GeofencingRequest;
import com.google.android.gms.location.LocationAvailability;
import com.google.android.gms.location.LocationCallback;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationResult;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.LocationSettingsRequest;
import com.google.android.gms.location.Priority;
import com.google.android.gms.security.ProviderInstaller;
import com.google.android.gms.tasks.Task;
import com.android.installreferrer.api.InstallReferrerClient;
import com.android.installreferrer.api.InstallReferrerStateListener;
import com.google.android.play.core.appupdate.AppUpdateManagerFactory;
import com.google.android.play.core.assetpacks.AssetPackLocation;
import com.google.android.play.core.assetpacks.AssetPackManager;
import com.google.android.play.core.assetpacks.AssetPackManagerFactory;
import com.google.android.play.core.assetpacks.model.AssetPackStatus;
import com.google.android.play.core.assetpacks.model.AssetPackStorageMethod;
import com.google.android.play.core.install.model.UpdateAvailability;
import com.google.android.play.core.integrity.IntegrityManagerFactory;
import com.google.android.play.core.integrity.IntegrityServiceException;
import com.google.android.play.core.integrity.IntegrityTokenRequest;
import com.google.android.play.core.review.ReviewInfo;
import com.google.android.play.core.review.ReviewManager;
import com.google.android.play.core.review.ReviewManagerFactory;
import com.google.android.play.core.splitinstall.SplitInstallException;
import com.google.android.play.core.splitinstall.SplitInstallManager;
import com.google.android.play.core.splitinstall.SplitInstallManagerFactory;
import com.google.android.play.core.splitinstall.SplitInstallRequest;
import com.google.android.play.core.splitinstall.model.SplitInstallErrorCode;
import java.security.MessageDigest;
import java.util.ArrayDeque;

/**
 * Google Play services through Google's own client libraries, as an app uses them, against the page's (a2w.gms):
 * availability, the packages' identity, the fused location provider (last, current, updates to a callback and to a
 * pending intent, availability, settings, mock locations), an API that is not there (geofences), ProviderInstaller,
 * and the raw protocols of the advertising id and push registration services; the Play Store's services through
 * Google's Play libraries (in-app review, in-app updates, the install referrer, Play Integrity), and the app
 * bundle's on-demand asset pack and modules as feature and asset delivery find them. Prints PASS/FAIL lines, then GMS
 * DONE.
 * Run with a geolocation (run.mjs --geo 52.52,13.405,10).
 */
public class MainActivity extends Activity {
  static final String TAG = "GMSTEST";
  final Handler main = new Handler(Looper.getMainLooper());
  final ArrayDeque<Runnable> steps = new ArrayDeque<>();
  int pass, fail;
  FusedLocationProviderClient flp;
  static MainActivity current;

  void check(String what, boolean ok, String detail) {
    if (ok) pass++; else fail++;
    Log.i(TAG, (ok ? "PASS " : "FAIL ") + "GMS: " + what + (detail == null ? "" : "  [" + detail + "]"));
  }
  /** the next step, after the current one finished (or timed out) */
  void next() {
    Runnable r = steps.poll();
    if (r == null) { Log.i(TAG, "GMS DONE " + pass + " passed, " + fail + " failed"); return; }
    main.post(() -> {
      try { r.run(); } catch (Throwable t) { check("step threw", false, String.valueOf(t)); next(); }
    });
  }
  /** a step that waits for an answer: fails with "timeout" when none comes */
  interface Step { void run(Runnable done); }
  void step(String what, long timeoutMs, Step s) {
    steps.add(() -> {
      boolean[] finished = {false};
      Runnable done = () -> { if (!finished[0]) { finished[0] = true; next(); } };
      main.postDelayed(() -> { if (!finished[0]) { check(what, false, "timeout"); done.run(); } }, timeoutMs);
      s.run(done);
    });
  }

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    current = this;
    flp = LocationServices.getFusedLocationProviderClient(this);
    step("availability", 5000, done -> {
      int r = GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(this);
      check("isGooglePlayServicesAvailable", r == ConnectionResult.SUCCESS, "result " + r);
      done.run();
    });
    step("packages", 5000, done -> { packages(); done.run(); });
    step("last location", 10000, done -> flp.getLastLocation().addOnCompleteListener(t -> {
      check("getLastLocation", t.isSuccessful(), t.isSuccessful() ? String.valueOf(t.getResult()) : String.valueOf(t.getException()));
      done.run();
    }));
    step("current location", 20000, done -> flp.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).addOnCompleteListener(t -> {
      Location l = t.isSuccessful() ? t.getResult() : null;
      check("getCurrentLocation", l != null && Math.abs(l.getLatitude() - 52.52) < 1e-6 && Math.abs(l.getLongitude() - 13.405) < 1e-6,
          t.isSuccessful() ? String.valueOf(l) : String.valueOf(t.getException()));
      done.run();
    }));
    step("location updates", 20000, done -> {
      LocationRequest req = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 500).setMaxUpdates(2).build();
      int[] n = {0};
      LocationCallback cb = new LocationCallback() {
        @Override public void onLocationResult(LocationResult r) {
          if (++n[0] != 1) return;
          Location l = r.getLastLocation();
          check("requestLocationUpdates: callback result", l != null && Math.abs(l.getLatitude() - 52.52) < 1e-6, String.valueOf(l));
          flp.removeLocationUpdates(this).addOnCompleteListener(t -> {
            check("removeLocationUpdates", t.isSuccessful(), String.valueOf(t.getException()));
            done.run();
          });
        }
        @Override public void onLocationAvailability(LocationAvailability a) {
          if (n[0] == 0) check("requestLocationUpdates: availability", a.isLocationAvailable(), String.valueOf(a));
        }
      };
      flp.requestLocationUpdates(req, cb, Looper.getMainLooper()).addOnCompleteListener(t ->
          check("requestLocationUpdates: registered", t.isSuccessful(), String.valueOf(t.getException())));
    });
    step("pending intent updates", 20000, done -> {
      LocationRequest req = new LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 500).setMaxUpdates(1).build();
      PendingIntent pi = PendingIntent.getBroadcast(this, 1, new Intent(this, LocationReceiver.class),
          PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE);
      LocationReceiver.onResult = l -> {
        LocationReceiver.onResult = null;
        check("requestLocationUpdates(PendingIntent): LocationResult.extractResult", l != null && Math.abs(l.getLongitude() - 13.405) < 1e-6, String.valueOf(l));
        flp.removeLocationUpdates(pi).addOnCompleteListener(t -> done.run());
      };
      flp.requestLocationUpdates(req, pi);
    });
    step("availability", 10000, done -> flp.getLocationAvailability().addOnCompleteListener(t -> {
      check("getLocationAvailability", t.isSuccessful() && t.getResult().isLocationAvailable(), t.isSuccessful() ? String.valueOf(t.getResult()) : String.valueOf(t.getException()));
      done.run();
    }));
    step("settings", 10000, done -> {
      LocationRequest req = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000).build();
      LocationServices.getSettingsClient(this).checkLocationSettings(new LocationSettingsRequest.Builder().addLocationRequest(req).build())
          .addOnCompleteListener(t -> {
            check("checkLocationSettings", t.isSuccessful() && t.getResult().getLocationSettingsStates().isGpsUsable()
                && t.getResult().getLocationSettingsStates().isLocationUsable(), t.isSuccessful() ? "ok" : String.valueOf(t.getException()));
            done.run();
          });
    });
    step("mock location", 10000, done -> flp.setMockMode(true).continueWithTask(t -> {
      Location m = new Location("test");
      m.setLatitude(48.8584); m.setLongitude(2.2945); m.setAccuracy(3); m.setTime(System.currentTimeMillis());
      m.setElapsedRealtimeNanos(android.os.SystemClock.elapsedRealtimeNanos());
      return flp.setMockLocation(m);
    }).continueWithTask(t -> flp.getLastLocation()).addOnCompleteListener(t -> {
      Location l = t.isSuccessful() ? t.getResult() : null;
      check("setMockMode, setMockLocation, getLastLocation", l != null && Math.abs(l.getLatitude() - 48.8584) < 1e-6,
          t.isSuccessful() ? String.valueOf(l) : String.valueOf(t.getException()));
      flp.setMockMode(false).addOnCompleteListener(x -> done.run());
    }));
    step("geofences", 10000, done -> {
      Geofence g = new Geofence.Builder().setRequestId("home").setCircularRegion(52.52, 13.405, 100)
          .setExpirationDuration(Geofence.NEVER_EXPIRE).setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER).build();
      PendingIntent pi = PendingIntent.getBroadcast(this, 2, new Intent(this, LocationReceiver.class), PendingIntent.FLAG_MUTABLE);
      LocationServices.getGeofencingClient(this).addGeofences(new GeofencingRequest.Builder().addGeofence(g).build(), pi)
          .addOnCompleteListener(t -> {
            Exception e = t.getException();
            check("addGeofences: not available", !t.isSuccessful() && e instanceof ApiException && ((ApiException) e).getStatusCode() == 1000, String.valueOf(e));
            done.run();
          });
    });
    step("provider installer", 10000, done -> {
      try { ProviderInstaller.installIfNeeded(this); check("ProviderInstaller.installIfNeeded", true, null); }
      catch (Exception e) { check("ProviderInstaller.installIfNeeded", false, String.valueOf(e)); }
      done.run();
    });
    step("advertising id", 10000, this::advertisingId);
    step("push register (messenger)", 10000, this::pushMessenger);
    step("push register (intent)", 10000, this::pushIntent);
    step("in-app review", 10000, done -> {
      ReviewManager rm = ReviewManagerFactory.create(this);
      rm.requestReviewFlow().addOnCompleteListener(t -> {
        if (!t.isSuccessful()) { check("requestReviewFlow", false, String.valueOf(t.getException())); done.run(); return; }
        ReviewInfo info = t.getResult();
        rm.launchReviewFlow(this, info).addOnCompleteListener(l -> {
          check("in-app review: requestReviewFlow, launchReviewFlow", l.isSuccessful(), String.valueOf(l.getException()));
          done.run();
        });
      });
    });
    step("in-app update", 10000, done -> AppUpdateManagerFactory.create(this).getAppUpdateInfo().addOnCompleteListener(t -> {
      check("in-app updates: getAppUpdateInfo, no update", t.isSuccessful() && t.getResult().updateAvailability() == UpdateAvailability.UPDATE_NOT_AVAILABLE,
          t.isSuccessful() ? "availability " + t.getResult().updateAvailability() : String.valueOf(t.getException()));
      done.run();
    }));
    step("install referrer", 10000, done -> {
      InstallReferrerClient c = InstallReferrerClient.newBuilder(this).build();
      c.startConnection(new InstallReferrerStateListener() {
        @Override public void onInstallReferrerSetupFinished(int code) {
          String r = null;
          try { if (code == InstallReferrerClient.InstallReferrerResponse.OK) r = c.getInstallReferrer().getInstallReferrer(); } catch (Exception e) { r = String.valueOf(e); }
          check("install referrer: an organic install", code == InstallReferrerClient.InstallReferrerResponse.OK && r != null && r.contains("utm_medium=organic"),
              "code " + code + " " + r);
          c.endConnection();
          done.run();
        }
        @Override public void onInstallReferrerServiceDisconnected() {}
      });
    });
    step("play integrity", 10000, done -> IntegrityManagerFactory.create(this)
        .requestIntegrityToken(IntegrityTokenRequest.builder().setNonce("YTJ3LWdtc3Rlc3Qtbm9uY2UtMDEyMzQ1Njc4OQ").build())
        .addOnCompleteListener(t -> {
          Exception e = t.getException();
          // no Google account: IntegrityErrorCode.PLAY_STORE_ACCOUNT_NOT_FOUND
          check("Play Integrity: no token without a Google account", !t.isSuccessful() && e instanceof IntegrityServiceException
              && ((IntegrityServiceException) e).getErrorCode() == -4, String.valueOf(e));
          done.run();
        }));
    step("feature delivery", 10000, done -> {
      SplitInstallManager sm = SplitInstallManagerFactory.create(this);
      boolean installed = sm.getInstalledModules().contains("padpack");
      sm.startInstall(SplitInstallRequest.newBuilder().addModule("nosuchmodule").build()).addOnCompleteListener(t -> {
        Exception e = t.getException();
        check("feature delivery: bundle modules installed, others unavailable", installed && !t.isSuccessful() && e instanceof SplitInstallException
            && ((SplitInstallException) e).getErrorCode() == SplitInstallErrorCode.MODULE_UNAVAILABLE, sm.getInstalledModules() + " " + e);
        done.run();
      });
    });
    step("asset delivery", 10000, done -> {
      AssetPackManager am = AssetPackManagerFactory.getInstance(this);
      AssetPackLocation loc = am.getPackLocation("padpack");
      String text = null;
      try (java.io.InputStream in = getAssets().open("padpack_hello.txt")) {
        byte[] d = new byte[64];
        int n = in.read(d);
        text = new String(d, 0, Math.max(n, 0), "UTF-8").trim();
      } catch (Exception e) { text = String.valueOf(e); }
      String t0 = text;
      am.getPackStates(java.util.Collections.singletonList("padpack")).addOnCompleteListener(t -> {
        // (its state is Play's for a pack it did not download: the library counts what it extracted itself)
        int status = t.isSuccessful() ? t.getResult().packStates().get("padpack").status() : -1;
        check("asset delivery: the on-demand pack in the app's assets", loc != null && loc.packStorageMethod() == AssetPackStorageMethod.APK_ASSETS
            && "hello from padpack".equals(t0) && t.isSuccessful() && status != AssetPackStatus.FAILED,
            (loc == null ? "no location" : "storage " + loc.packStorageMethod()) + " " + t0 + " status " + status + " " + t.getException());
        done.run();
      });
    });
    step("sign-in activity", 10000, done -> {
      onResult = (code, data) -> { check("GOOGLE_SIGN_IN: RESULT_CANCELED", code == RESULT_CANCELED, "result " + code); done.run(); };
      startActivityForResult(new Intent("com.google.android.gms.auth.GOOGLE_SIGN_IN").setPackage("com.google.android.gms"), 7);
    });
    next();
  }

  void packages() {
    PackageManager pm = getPackageManager();
    try {
      PackageInfo g = pm.getPackageInfo("com.google.android.gms", PackageManager.GET_SIGNATURES);
      String sha1 = hex(MessageDigest.getInstance("SHA-1").digest(g.signatures[0].toByteArray()));
      check("Google Play services: Google's certificate", "38918a453d07199354f8b19af05ec6562ced5788".equals(sha1), sha1);
      check("Google Play services: microG's version", g.versionCode == 252432036, String.valueOf(g.versionCode));
      check("Play Store: same certificate", pm.checkSignatures("com.google.android.gms", "com.android.vending") == PackageManager.SIGNATURE_MATCH, null);
      int uid = pm.getPackageUid("com.google.android.gms", 0);
      String[] p = pm.getPackagesForUid(uid);
      check("packages of Google Play services' uid", p != null && java.util.Arrays.asList(p).contains("com.google.android.gms"),
          java.util.Arrays.toString(p));
      Context c = createPackageContext("com.google.android.gms", Context.CONTEXT_INCLUDE_CODE | Context.CONTEXT_IGNORE_SECURITY);
      check("createPackageContext", "com.google.android.gms".equals(c.getPackageName()), c.getPackageName());
      PackageInfo me = pm.getPackageInfo(getPackageName(), PackageManager.GET_SIGNATURES);
      String mine = hex(MessageDigest.getInstance("SHA-256").digest(me.signatures[0].toByteArray()));
      check("the app's own certificate (from the APK signature)", mine.equals(getString(R.string.expected_cert)), mine);
      check("the app's certificate in SigningInfo", me.signingInfo != null && me.signingInfo.getApkContentsSigners()[0].equals(me.signatures[0]), null);
      Intent i = new Intent("com.google.android.c2dm.intent.REGISTER").setPackage("com.google.android.gms");
      check("queryIntentServices(c2dm REGISTER)", pm.queryIntentServices(i, 0).size() == 1, null);
    } catch (Exception e) {
      check("packages", false, String.valueOf(e));
    }
  }

  /** AdvertisingIdClient's protocol: IAdvertisingIdService over a binding */
  void advertisingId(Runnable done) {
    Intent i = new Intent("com.google.android.gms.ads.identifier.service.START").setPackage("com.google.android.gms");
    boolean ok = bindService(i, new ServiceConnection() {
      @Override public void onServiceConnected(ComponentName n, IBinder b) {
        String id = null; boolean limited = false;
        Parcel d = Parcel.obtain(), r = Parcel.obtain();
        try {
          d.writeInterfaceToken("com.google.android.gms.ads.identifier.internal.IAdvertisingIdService");
          b.transact(1, d, r, 0); r.readException(); id = r.readString();
          d.recycle(); r.recycle(); d = Parcel.obtain(); r = Parcel.obtain();
          d.writeInterfaceToken("com.google.android.gms.ads.identifier.internal.IAdvertisingIdService");
          d.writeInt(1);
          b.transact(2, d, r, 0); r.readException(); limited = r.readInt() != 0;
        } catch (Exception e) {
          id = String.valueOf(e);
        } finally { d.recycle(); r.recycle(); }
        check("advertising id: zero id, tracking limited", "00000000-0000-0000-0000-000000000000".equals(id) && limited, id);
        unbindService(this);
        done.run();
      }
      @Override public void onServiceDisconnected(ComponentName n) {}
    }, BIND_AUTO_CREATE);
    if (!ok) { check("advertising id: bind", false, null); done.run(); }
  }

  /** Firebase's Rpc over MessengerIpcClient: message 1 to the REGISTER messenger, the answer in data.data */
  void pushMessenger(Runnable done) {
    Intent i = new Intent("com.google.android.c2dm.intent.REGISTER").setPackage("com.google.android.gms");
    boolean ok = bindService(i, new ServiceConnection() {
      @Override public void onServiceConnected(ComponentName n, IBinder b) {
        ServiceConnection self = this;
        Messenger reply = new Messenger(new Handler(Looper.getMainLooper()) {
          @Override public void handleMessage(Message m) {
            Bundle d = m.getData().getBundle("data");
            String err = d == null ? null : d.getString("error");
            check("push register (messenger): SERVICE_NOT_AVAILABLE", m.arg1 == 5 && "SERVICE_NOT_AVAILABLE".equals(err), err);
            unbindService(self);
            done.run();
          }
        });
        Message m = Message.obtain();
        m.what = 1; m.arg1 = 5; m.replyTo = reply;
        Bundle data = new Bundle();
        data.putString("pkg", getPackageName());
        Bundle sub = new Bundle();
        sub.putString("sender", "123456789");
        data.putBundle("data", sub);
        data.putBoolean("oneWay", false);
        m.setData(data);
        try { new Messenger(b).send(m); } catch (Exception e) { check("push register (messenger)", false, String.valueOf(e)); done.run(); }
      }
      @Override public void onServiceDisconnected(ComponentName n) {}
    }, BIND_AUTO_CREATE);
    if (!ok) { check("push register (messenger): bind", false, null); done.run(); }
  }

  /** the older Rpc: startService with google.messenger and the request id in kid */
  void pushIntent(Runnable done) {
    Messenger reply = new Messenger(new Handler(Looper.getMainLooper()) {
      @Override public void handleMessage(Message m) {
        Intent out = m.obj instanceof Intent ? (Intent) m.obj : null;
        String err = out == null ? null : out.getStringExtra("error");
        check("push register (intent): REGISTRATION error with the request id",
            out != null && "com.google.android.c2dm.intent.REGISTRATION".equals(out.getAction()) && "|ID|7|SERVICE_NOT_AVAILABLE".equals(err), err);
        done.run();
      }
    });
    Intent i = new Intent("com.google.android.c2dm.intent.REGISTER").setPackage("com.google.android.gms");
    i.putExtra("google.messenger", reply);
    i.putExtra("kid", "|ID|7|");
    i.putExtra("sender", "123456789");
    i.putExtra("app", PendingIntent.getBroadcast(this, 0, new Intent(), PendingIntent.FLAG_IMMUTABLE));
    if (startService(i) == null) { check("push register (intent): startService", false, null); done.run(); }
  }

  interface Result { void on(int code, Intent data); }
  Result onResult;
  @Override protected void onActivityResult(int req, int code, Intent data) {
    Result r = onResult;
    onResult = null;
    if (r != null) r.on(code, data);
  }

  static String hex(byte[] b) {
    StringBuilder s = new StringBuilder();
    for (byte x : b) s.append(String.format("%02x", x & 0xff));
    return s.toString();
  }
}
