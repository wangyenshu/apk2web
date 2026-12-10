package com.a2w.jnitest;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.verify.domain.DomainVerificationManager;
import android.content.pm.verify.domain.DomainVerificationUserState;
import android.devicelock.DeviceLockManager;
import android.graphics.Rect;
import android.hardware.biometrics.PromptContentItemPlainText;
import android.os.Handler;
import android.os.Looper;
import android.os.OutcomeReceiver;
import android.os.Parcel;
import android.service.chooser.ChooserResult;
import android.service.quickaccesswallet.GetWalletCardsError;
import android.system.Os;
import android.system.OsConstants;
import android.system.SystemCleaner;
import android.system.VmSocketAddress;
import android.view.View;
import android.view.displayhash.DisplayHash;
import android.view.displayhash.DisplayHashManager;
import android.view.displayhash.DisplayHashResultCallback;
import android.view.displayhash.VerifiedDisplayHash;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * App links' domain verification, display hashes (generated and verified), the chooser's result senders, the
 * device lock manager, android.system's inet_pton, vsock addresses and cleaner, and a few parcelables.
 */
final class MiscApiChecks {
  private MiscApiChecks() {}
  static final String TITLE = "app links verification, display hashes, chooser results, device lock, inet_pton, parcelables";

  static <T> T parcel(android.os.Parcelable p, android.os.Parcelable.Creator<T> c) {
    Parcel parcel = Parcel.obtain();
    p.writeToParcel(parcel, 0);
    parcel.setDataPosition(0);
    T t = c.createFromParcel(parcel);
    parcel.recycle();
    return t;
  }

  static <T> OutcomeReceiver<T, Exception> receiver(List<String> log, String name) {
    return new OutcomeReceiver<T, Exception>() {
      @Override public void onResult(T r) { log.add(name + "=" + r); }
      @Override public void onError(Exception e) { log.add(name + "!" + e.getMessage()); }
    };
  }

  /** the page's host is verified, either 127.0.0.1 or localhost (the other one is not) */
  static boolean pageHost(java.util.Map<String, Integer> m) {
    Integer verified = DomainVerificationUserState.DOMAIN_STATE_VERIFIED, none = DomainVerificationUserState.DOMAIN_STATE_NONE;
    return (verified.equals(m.get("127.0.0.1")) && none.equals(m.get("localhost"))) || (verified.equals(m.get("localhost")) && none.equals(m.get("127.0.0.1")));
  }

  static final java.util.concurrent.CountDownLatch DONE = new java.util.concurrent.CountDownLatch(1);

  /** after the checks with activities and dialogs (its share target is an activity) */
  static void run(MainActivity t) {
    new Thread(() -> {
      try {
        SurfaceControlChecks.DONE.await(400, java.util.concurrent.TimeUnit.SECONDS);
      } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
      }
      t.runOnUiThread(() -> runChecks(t));
    }).start();
  }

  private static void done(MainActivity t, boolean ok, String detail) {
    t.check(TITLE, ok, detail);
    DONE.countDown();
  }

  static void runChecks(MainActivity t) {
    final StringBuilder b = new StringBuilder();
    final Handler main = new Handler(Looper.getMainLooper());
    final Executor exec = t.getMainExecutor();
    final List<String> log = new ArrayList<>();
    try {
      // ---- app links: the page's host (127.0.0.1, or localhost) is verified, a host not served here is not
      DomainVerificationManager dvm = t.getSystemService(DomainVerificationManager.class);
      DomainVerificationUserState st = dvm.getDomainVerificationUserState(t.getPackageName());
      String other;
      try { dvm.getDomainVerificationUserState("com.example.other"); other = "found"; } catch (PackageManager.NameNotFoundException e) { other = "not found"; }
      DomainVerificationUserState st2 = parcel(st, DomainVerificationUserState.CREATOR);
      boolean links = st.isLinkHandlingAllowed() && t.getPackageName().equals(st.getPackageName())
          && pageHost(st.getHostToStateMap())
          && Integer.valueOf(DomainVerificationUserState.DOMAIN_STATE_NONE).equals(st.getHostToStateMap().get("links.a2w.example"))
          && Integer.valueOf(DomainVerificationUserState.DOMAIN_STATE_NONE).equals(st.getHostToStateMap().get("other.a2w.example"))
          && "not found".equals(other) && st2.equals(st) && st.toString().contains("127.0.0.1");
      b.append(links ? " links" : " links?" + st.getHostToStateMap() + other + st2.equals(st));

      // ---- android.system
      InetAddress v4 = Os.inet_pton(OsConstants.AF_INET, "192.168.1.20");
      InetAddress v6 = Os.inet_pton(OsConstants.AF_INET6, "2001:db8::1");
      InetAddress mapped = Os.inet_pton(OsConstants.AF_INET6, "::ffff:1.2.3.4");
      boolean pton = v4 != null && "/192.168.1.20".equals(v4.toString()) && v6 != null && v6.getAddress().length == 16 && v6.getAddress()[15] == 1
          && mapped != null && mapped.getAddress().length == 16 && Os.inet_pton(OsConstants.AF_INET, "1.2.3") == null
          && Os.inet_pton(OsConstants.AF_INET, "256.1.1.1") == null && Os.inet_pton(OsConstants.AF_INET6, "1.2.3.4") == null
          && Os.inet_pton(OsConstants.AF_INET, "::1") == null;
      VmSocketAddress vm = new VmSocketAddress(5000, 3);
      final boolean[] cleaned = {false};
      Object o = new Object();
      SystemCleaner.cleaner().register(o, () -> cleaned[0] = true).clean();
      boolean system = pton && vm.getSvmPort() == 5000 && vm.getSvmCid() == 3 && cleaned[0];
      b.append(system ? " system" : " system?" + v4 + v6 + mapped + cleaned[0]);

      // ---- parcelables
      GetWalletCardsError err = parcel(new GetWalletCardsError(null, "no cards"), GetWalletCardsError.CREATOR);
      PromptContentItemPlainText item = parcel(new PromptContentItemPlainText("line"), PromptContentItemPlainText.CREATOR);
      ChooserResult cr = parcel(new ChooserResultBuilder().get(), ChooserResult.CREATOR);
      boolean parcels = "no cards".contentEquals(err.getMessage()) && item != null && cr != null && cr.getType() == ChooserResult.CHOOSER_RESULT_COPY;
      b.append(parcels ? " parcels" : " parcels?");

      // ---- device lock: locked and unlocked; no device id
      DeviceLockManager dlm = t.getSystemService(DeviceLockManager.class);
      dlm.lockDevice(exec, receiver(log, "lock"));
      dlm.isDeviceLocked(exec, receiver(log, "locked"));
      dlm.unlockDevice(exec, receiver(log, "unlock"));
      dlm.isDeviceLocked(exec, receiver(log, "locked"));
      dlm.getDeviceId(exec, receiver(log, "id"));
      dlm.getKioskApps(exec, receiver(log, "kiosk"));

      // ---- display hashes of the main activity's content
      DisplayHashManager dhm = t.getSystemService(DisplayHashManager.class);
      View content = t.getWindow().getDecorView();
      final DisplayHash[] hash = new DisplayHash[1];
      final int[] errors = {0, 0};
      content.generateDisplayHash("PHASH", new Rect(0, 0, 40, 40), exec, new DisplayHashResultCallback() {
        @Override public void onDisplayHashResult(DisplayHash h) { hash[0] = h; }
        @Override public void onDisplayHashError(int code) { log.add("hash error " + code); }
      });
      content.generateDisplayHash("MD5", new Rect(0, 0, 40, 40), exec, new DisplayHashResultCallback() {
        @Override public void onDisplayHashResult(DisplayHash h) { }
        @Override public void onDisplayHashError(int code) { errors[0] = code; }
      });
      content.generateDisplayHash("PHASH", new Rect(), exec, new DisplayHashResultCallback() {
        @Override public void onDisplayHashResult(DisplayHash h) { }
        @Override public void onDisplayHashError(int code) { errors[1] = code; }
      });

      // ---- the chooser: the target starts, and the sender hears the component and result
      final Intent[] chosen = new Intent[1];
      BroadcastReceiver r = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { chosen[0] = i; }
      };
      t.registerReceiver(r, new IntentFilter("com.a2w.jnitest.CHOSEN"), Context.RECEIVER_NOT_EXPORTED);
      PendingIntent pi = PendingIntent.getBroadcast(t, 7, new Intent("com.a2w.jnitest.CHOSEN").setPackage(t.getPackageName()), PendingIntent.FLAG_MUTABLE);
      ShareTargetActivity.started = null;
      t.startActivity(Intent.createChooser(new Intent("com.a2w.jnitest.SHARE").putExtra("x", "y"), "Share", pi.getIntentSender()));

      main.postDelayed(() -> {
        try {
          t.unregisterReceiver(r);
          ComponentName want = new ComponentName(t, ShareTargetActivity.class);
          ChooserResult res = chosen[0] == null ? null : chosen[0].getParcelableExtra(Intent.EXTRA_CHOOSER_RESULT, ChooserResult.class);
          boolean chooser = ShareTargetActivity.started != null && "y".equals(ShareTargetActivity.started.getStringExtra("x"))
              && chosen[0] != null && want.equals(chosen[0].getParcelableExtra(Intent.EXTRA_CHOSEN_COMPONENT, ComponentName.class))
              && res != null && res.getType() == ChooserResult.CHOOSER_RESULT_SELECTED_COMPONENT && want.equals(res.getSelectedComponent()) && !res.isShortcut();
          b.append(chooser ? " chooser" : " chooser?" + ShareTargetActivity.started + chosen[0]);
          boolean lock = log.contains("lock=null") && log.contains("locked=true") && log.contains("unlock=null") && log.contains("locked=false")
              && log.contains("id!Cannot get device id (empty)") && log.contains("kiosk={}");
          b.append(lock ? " lock" : " lock?" + log);
          VerifiedDisplayHash v = hash[0] == null ? null : dhm.verifyDisplayHash(hash[0]);
          boolean tamperedNull = false;
          if (hash[0] != null) {
            // a parcel copy verifies; one with its image hash changed does not
            boolean copyOk = dhm.verifyDisplayHash(parcel(hash[0], DisplayHash.CREATOR)) != null;
            Parcel p = Parcel.obtain();
            hash[0].writeToParcel(p, 0);
            p.setDataPosition(0);
            long time = p.readLong();
            Rect bounds = p.readTypedObject(Rect.CREATOR);
            String alg = p.readString();
            byte[] img = p.createByteArray();
            byte[] mac = p.createByteArray();
            p.recycle();
            img[0] ^= 1;
            Parcel f = Parcel.obtain();
            f.writeLong(time);
            f.writeTypedObject(bounds, 0);
            f.writeString(alg);
            f.writeByteArray(img);
            f.writeByteArray(mac);
            f.setDataPosition(0);
            DisplayHash forged = DisplayHash.CREATOR.createFromParcel(f);
            f.recycle();
            tamperedNull = copyOk && dhm.verifyDisplayHash(forged) == null;
          }
          boolean hashes = dhm.getSupportedHashAlgorithms().contains("PHASH") && v != null && v.getImageHash().length == 8
              && v.getBoundsInWindow().width() == 40 && "PHASH".equals(v.getHashAlgorithm()) && tamperedNull
              && errors[0] == DisplayHashResultCallback.DISPLAY_HASH_ERROR_INVALID_HASH_ALGORITHM
              && errors[1] == DisplayHashResultCallback.DISPLAY_HASH_ERROR_INVALID_BOUNDS;
          b.append(hashes ? " hashes" : " hashes?" + hash[0] + v + errors[0] + "," + errors[1] + log);
          done(t, links && system && parcels && chooser && lock && hashes, b.toString());
        } catch (Throwable e) {
          android.util.Log.e("JNITEST", "misc api", e);
          done(t, false, b + " " + e);
        }
      }, 800);
    } catch (Throwable e) {
      android.util.Log.e("JNITEST", "misc api", e);
      done(t, false, b + " " + e);
    }
  }

  /** a ChooserResult as the chooser sends it (its constructor is hidden): read from a parcel */
  static final class ChooserResultBuilder {
    ChooserResult get() {
      Parcel p = Parcel.obtain();
      p.writeInt(ChooserResult.CHOOSER_RESULT_COPY);
      ComponentName.writeToParcel(null, p);
      p.writeBoolean(false);
      p.setDataPosition(0);
      ChooserResult r = ChooserResult.CREATOR.createFromParcel(p);
      p.recycle();
      return r;
    }
  }
}
