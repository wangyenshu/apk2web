package a2w.gms;

import android.app.PendingIntent;
import android.content.Intent;
import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Parcel;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;

/**
 * The Play Store's services that Google's Play libraries bind to (com.android.vending), as microG's Play Store
 * companion (vending-app, Apache License 2.0) answers them without a Google account; their protocols are microG's AIDL
 * files (tools/microg.py, pinned): in-app reviews (the review flow is a no-op, as when Play does not show it), in-app
 * updates (no update), the install referrer (an organic install, as microG reports it), Play Integrity (no account on
 * the device: PLAY_STORE_ACCOUNT_NOT_FOUND, so the app's server gets no verdict), and the split install and asset
 * module services: the app's modules and asset packs are fused into its APK (the manifest's
 * com.android.dynamic.apk.fused.modules, where the Play libraries find them installed), so asset packs' downloads
 * are complete at once; modules and packs not in the app are not available.
 *
 * Billing and licensing are not here: the billing library finds no billing service (BILLING_UNAVAILABLE) and the
 * licensing library's check fails to connect (its policy decides; nothing here says the app is licensed).
 */
final class Vending {
  private Vending() {}
  static final String REVIEW = "com.google.android.finsky.BIND_IN_APP_REVIEW_SERVICE",
      UPDATE = "com.google.android.play.core.install.BIND_UPDATE_SERVICE",
      REFERRER = "com.google.android.finsky.BIND_GET_INSTALL_REFERRER_SERVICE",
      INTEGRITY = "com.google.android.play.core.integrityservice.BIND_INTEGRITY_SERVICE",
      EXPRESS_INTEGRITY = "com.google.android.play.core.expressintegrityservice.BIND_EXPRESS_INTEGRITY_SERVICE",
      SPLIT_INSTALL = "com.google.android.play.core.splitinstall.BIND_SPLIT_INSTALL_SERVICE",
      ASSET_MODULE = "com.google.android.play.core.assetmoduleservice.BIND_ASSET_MODULE_SERVICE";
  /** the services' actions and their classes (microG vending-app's AndroidManifest.xml) */
  static final String[][] SERVICES = {
      {REVIEW, "com.google.android.finsky.inappreviewservice.InAppReviewService"},
      {UPDATE, "com.google.android.finsky.installservice.DevTriggeredUpdateService"},
      {REFERRER, "com.google.android.finsky.externalreferrer.GetInstallReferrerService"},
      {INTEGRITY, "com.google.android.finsky.integrityservice.IntegrityService"},
      {EXPRESS_INTEGRITY, "com.google.android.finsky.expressintegrityservice.ExpressIntegrityService"},
      {SPLIT_INSTALL, "com.google.android.finsky.splitinstallservice.SplitInstallService"},
      {ASSET_MODULE, "com.google.android.finsky.assetmoduleservice.AssetModuleService"}};
  /** IntegrityErrorCode.PLAY_STORE_ACCOUNT_NOT_FOUND; SplitInstallErrorCode.MODULE_UNAVAILABLE; AssetPackErrorCode.PACK_UNAVAILABLE */
  static final int INTEGRITY_NO_ACCOUNT = -4, MODULE_UNAVAILABLE = -2, PACK_UNAVAILABLE = -2;

  /** the class of the service an intent asks for (by action, or by its component's class), or null */
  static String serviceClass(Intent i) {
    String a = i.getAction();
    for (String[] s : SERVICES) if (s[0].equals(a)) return s[1];
    if (i.getComponent() != null) for (String[] s : SERVICES) if (s[1].equals(i.getComponent().getClassName())) return s[1];
    return null;
  }
  static IBinder binder(Intent i) {
    String c = serviceClass(i);
    if (c == null) return null;
    for (String[] s : SERVICES) {
      if (!s[1].equals(c)) continue;
      switch (s[0]) {
        case REVIEW: return new Review();
        case UPDATE: return new AppUpdate();
        case REFERRER: return new Referrer();
        case INTEGRITY: return new Integrity();
        case EXPRESS_INTEGRITY: return new ExpressIntegrity();
        case SPLIT_INSTALL: return new SplitInstall();
        case ASSET_MODULE: return new AssetModules();
        default: return null;
      }
    }
    return null;
  }

  /** a binder of one AIDL interface; callbacks go to the app on its main thread, as Play's process would call */
  abstract static class Stub extends Binder {
    final String descriptor;
    Stub(String descriptor) { this.descriptor = descriptor; attachInterface(null, descriptor); }
    @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
      if (code == INTERFACE_TRANSACTION) { if (reply != null) reply.writeString(descriptor); return true; }
      data.enforceInterface(descriptor);
      if (!call(code, data, reply)) return false;
      if (reply != null && reply.dataSize() == 0) reply.writeNoException();
      return true;
    }
    abstract boolean call(int code, Parcel data, Parcel reply);
  }
  static Bundle readBundle(Parcel p) { return p.readInt() != 0 ? Bundle.CREATOR.createFromParcel(p) : null; }
  static List<Bundle> readBundles(Parcel p) { return p.createTypedArrayList(Bundle.CREATOR); }
  static void writeBundle(Parcel p, Bundle b) {
    if (b == null) { p.writeInt(0); return; }
    p.writeInt(1);
    b.writeToParcel(p, 0);
  }
  /** a callback with one Bundle argument, later on the main thread as Play Store's process would call */
  static void reply(IBinder cb, String descriptor, int code, Bundle b) { Gms.post(() -> Gms.call(cb, descriptor, code, p -> writeBundle(p, b))); }

  /** IInAppReviewService: requestInAppReview(packageName, bundle, callback) */
  static final class Review extends Stub {
    static final String CALLBACK = "com.google.android.play.core.inappreview.protocol.IInAppReviewServiceCallback";
    Review() { super("com.google.android.play.core.inappreview.protocol.IInAppReviewService"); }
    @Override boolean call(int code, Parcel data, Parcel reply) {
      if (code != 2) return false;
      String pkg = data.readString();
      readBundle(data);
      IBinder cb = data.readStrongBinder();
      Bundle b = new Bundle();
      // the flow is a no-op (ReviewManager.launchReviewFlow completes at once), as when Play does not show it; the
      // intent is the app's own launch, never started
      b.putBoolean("is_review_no_op", true);
      Intent i = new Intent(Intent.ACTION_MAIN).setPackage(pkg);
      b.putParcelable("confirmation_intent", PendingIntent.getBroadcast(Gms.context(), 0, i, PendingIntent.FLAG_IMMUTABLE));
      Log.i(Gms.TAG, "In-app review for " + pkg + ": a no-op review flow");
      reply(cb, CALLBACK, 2, b);
      return true;
    }
  }

  /** IAppUpdateService: requestUpdateInfo, completeUpdate, updateProgress */
  static final class AppUpdate extends Stub {
    static final String CALLBACK = "com.google.android.play.core.appupdate.protocol.IAppUpdateServiceCallback";
    AppUpdate() { super("com.google.android.play.core.appupdate.protocol.IAppUpdateService"); }
    @Override boolean call(int code, Parcel data, Parcel reply) {
      if (code == 4) { readBundle(data); return true; }   // updateProgress
      if (code != 2 && code != 3) return false;
      data.readString();
      readBundle(data);
      IBinder cb = data.readStrongBinder();
      Bundle b = new Bundle();
      b.putInt("error.code", 0);
      if (code == 2) b.putInt("update.availability", 1);   // UpdateAvailability.UPDATE_NOT_AVAILABLE
      reply(cb, CALLBACK, code, b);   // onUpdateResult (2), onCompleteResult (3)
      return true;
    }
  }

  /** IGetInstallReferrerService: getInstallReferrer(request): an organic install from Play, at the app's install time */
  static final class Referrer extends Stub {
    Referrer() { super("com.google.android.finsky.externalreferrer.IGetInstallReferrerService"); }
    @Override boolean call(int code, Parcel data, Parcel reply) {
      if (code != 1) return false;
      readBundle(data);
      long installed = 0;
      try { installed = Gms.context().getPackageManager().getPackageInfo(Gms.context().getPackageName(), 0).firstInstallTime / 1000; } catch (Exception e) { /* none */ }
      Bundle b = new Bundle();
      b.putString("install_referrer", "utm_source=google-play&utm_medium=organic");
      b.putLong("referrer_click_timestamp_seconds", 0);
      b.putLong("referrer_click_timestamp_server_seconds", 0);
      b.putLong("install_begin_timestamp_seconds", installed);
      b.putLong("install_begin_timestamp_server_seconds", installed);
      b.putString("install_version", null);
      b.putBoolean("google_play_instant", false);
      if (reply != null) { reply.writeNoException(); writeBundle(reply, b); }
      return true;
    }
  }

  /** IIntegrityService: requestDialog (1), requestIntegrityToken (2), requestAndShowDialog (3) */
  static final class Integrity extends Stub {
    static final String CALLBACK = "com.google.android.play.core.integrity.protocol.IIntegrityServiceCallback",
        DIALOG = "com.google.android.play.core.integrity.protocol.IRequestDialogCallback";
    Integrity() { super("com.google.android.play.core.integrity.protocol.IIntegrityService"); }
    @Override boolean call(int code, Parcel data, Parcel reply) {
      if (code < 1 || code > 3) return false;
      readBundle(data);
      IBinder cb = data.readStrongBinder();
      Bundle b = new Bundle();
      b.putInt("error", INTEGRITY_NO_ACCOUNT);
      Log.i(Gms.TAG, "Play Integrity: no Google account on this device");
      reply(cb, code == 2 ? CALLBACK : DIALOG, 2, b);   // onRequestIntegrityToken, onRequestDialog
      return true;
    }
  }

  /** IExpressIntegrityService: warmUpIntegrityToken (2), requestExpressIntegrityToken (3), requestAndShowDialog (6) */
  static final class ExpressIntegrity extends Stub {
    static final String CALLBACK = "com.google.android.play.core.integrity.protocol.IExpressIntegrityServiceCallback";
    ExpressIntegrity() { super("com.google.android.play.core.integrity.protocol.IExpressIntegrityService"); }
    @Override boolean call(int code, Parcel data, Parcel reply) {
      if (code != 2 && code != 3 && code != 6) return false;
      readBundle(data);
      IBinder cb = data.readStrongBinder();
      Bundle b = new Bundle();
      b.putInt("error", INTEGRITY_NO_ACCOUNT);
      // onWarmUpExpressIntegrityToken (2), onRequestExpressIntegrityToken (3), the dialog's onRequestDialog (2)
      reply(cb, code == 6 ? Integrity.DIALOG : CALLBACK, code == 3 ? 3 : 2, b);
      return true;
    }
  }

  /**
   * ISplitInstallService: modules the app does not have are not available (the ones it has are fused into its APK,
   * which the library knows without asking); no install sessions
   */
  static final class SplitInstall extends Stub {
    static final String CALLBACK = "com.google.android.play.core.splitinstall.protocol.ISplitInstallServiceCallback";
    SplitInstall() { super("com.google.android.play.core.splitinstall.protocol.ISplitInstallService"); }
    @Override boolean call(int code, Parcel data, Parcel reply) {
      data.readString();
      switch (code) {
        case 2: case 13: {   // startInstall, languageSplitInstall: (splits, bundle, callback)
          readBundles(data);
          readBundle(data);
          IBinder cb = data.readStrongBinder();
          Bundle e = new Bundle();
          e.putInt("error_code", MODULE_UNAVAILABLE);
          reply(cb, CALLBACK, 6, e);   // onError
          return true;
        }
        case 8: {   // splitDeferred(splits, bundle, callback): accepted (it may never come)
          readBundles(data);
          readBundle(data);
          reply(data.readStrongBinder(), CALLBACK, 9, new Bundle());   // onDeferredInstall
          return true;
        }
        case 6: case 10: {   // getSessionStates(2): none
          IBinder cb = data.readStrongBinder();
          Gms.post(() -> Gms.call(cb, CALLBACK, 7, p -> p.writeTypedList(new ArrayList<Bundle>())));   // onGetSessionStates
          return true;
        }
        case 11: case 12:   // getSplitsAppUpdate, completeInstallAppUpdate: (no app update)
          data.readStrongBinder();
          return true;
        case 14: {   // languageSplitUninstall(splits, callback)
          readBundles(data);
          reply(data.readStrongBinder(), CALLBACK, 13, new Bundle());   // onDeferredLanguageUninstall
          return true;
        }
        case 7: {   // splitRemoval(splits, callback)
          readBundles(data);
          IBinder cb = data.readStrongBinder();
          reply(cb, CALLBACK, 8, new Bundle());   // onDeferredUninstall
          return true;
        }
        case 3: case 4: case 5: case 9: {   // completeInstalls, cancelInstall, getSessionState(2): no such session
          int session = data.readInt();
          if (code == 3) readBundle(data);
          IBinder cb = data.readStrongBinder();
          Bundle e = new Bundle();
          e.putInt("error_code", -4);   // SplitInstallErrorCode.INVALID_REQUEST
          e.putInt("session_id", session);
          reply(cb, CALLBACK, 6, e);
          return true;
        }
        default: return false;
      }
    }
  }

  /** the modules and asset packs fused into the app's APK (its com.android.dynamic.apk.fused.modules) */
  static java.util.Set<String> fused() {
    java.util.HashSet<String> l = new java.util.HashSet<>();
    try {
      android.content.Context c = Gms.context();
      Bundle m = c.getPackageManager().getApplicationInfo(c.getPackageName(), android.content.pm.PackageManager.GET_META_DATA).metaData;
      String f = m == null ? null : m.getString("com.android.dynamic.apk.fused.modules");
      if (f != null) for (String n : f.split(",")) if (!n.trim().isEmpty()) l.add(n.trim());
    } catch (Exception e) { /* none */ }
    return l;
  }

  /**
   * IAssetModuleService: the app's packs are fused into its APK (asset delivery reads them from its assets): their
   * download info and downloads are complete at once, as for packs already on the device; others are not available
   */
  static final class AssetModules extends Stub {
    static final String CALLBACK = "com.google.android.play.core.assetpacks.protocol.IAssetModuleServiceCallback";
    static final int COMPLETED = 4, FAILED = 6;
    AssetModules() { super("com.google.android.play.core.assetpacks.protocol.IAssetModuleService"); }
    @Override boolean call(int code, Parcel data, Parcel reply) {
      data.readString();
      IBinder cb;
      switch (code) {
        case 5: {   // getSessionStates(bundle, callback): no sessions (the fused packs never needed one)
          readBundle(data);
          cb = data.readStrongBinder();
          IBinder c = cb;
          Gms.post(() -> Gms.call(c, CALLBACK, 5, p -> p.writeTypedList(new ArrayList<Bundle>())));
          return true;
        }
        case 10: {   // keepAlive(bundle, callback)
          readBundle(data);
          cb = data.readStrongBinder();
          IBinder c = cb;
          Gms.post(() -> Gms.call(c, CALLBACK, 11, p -> { writeBundle(p, new Bundle()); writeBundle(p, new Bundle()); }));
          return true;
        }
        case 2: case 12: {   // startDownload, requestDownloadInfo: (packs, bundle, callback)
          List<Bundle> packs = readBundles(data);
          readBundle(data);
          cb = data.readStrongBinder();
          Bundle b = states(packs);
          IBinder c = cb;
          if (b == null) break;
          if (code == 2) Gms.post(() -> Gms.call(c, CALLBACK, 2, p -> { p.writeInt(-1); writeBundle(p, b); }));   // onStartDownload
          else Gms.post(() -> Gms.call(c, CALLBACK, 13, p -> { writeBundle(p, b); writeBundle(p, b); }));   // onRequestDownloadInfo
          return true;
        }
        case 14:   // cancelDownloads(packs, bundle, callback)
          readBundles(data);
          readBundle(data);
          cb = data.readStrongBinder();
          break;
        case 6: case 7: case 9: case 11: case 13:   // notifyChunkTransferred, notifyModuleCompleted, notifySessionFailed, getChunkFileDescriptor, removeModule
          readBundle(data);
          readBundle(data);
          cb = data.readStrongBinder();
          break;
        default: return false;
      }
      Bundle e = new Bundle();
      e.putInt("error_code", PACK_UNAVAILABLE);
      reply(cb, CALLBACK, 7, e);   // onError
      return true;
    }
    /** the packs' states (microG's buildDownloadBundle: root and "key:pack" entries), or null when none is the app's */
    static Bundle states(List<Bundle> packs) {
      java.util.Set<String> fused = fused();
      ArrayList<String> names = new ArrayList<>();
      boolean any = false;
      Bundle b = new Bundle();
      long version = 0;
      try { android.content.Context c = Gms.context(); version = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode(); } catch (Exception e) { /* 0 */ }
      for (Bundle p : packs == null ? new ArrayList<Bundle>() : packs) {
        String n = p.getString("module_name");
        if (n == null || n.isEmpty()) continue;
        boolean have = fused.contains(n);
        any |= have;
        names.add(n);
        b.putInt("status", have ? COMPLETED : FAILED);
        b.putString("pack_version_tag:" + n, null);
        b.putInt("status:" + n, have ? COMPLETED : FAILED);
        b.putInt("error_code:" + n, have ? 0 : PACK_UNAVAILABLE);
        b.putLong("pack_version:" + n, version);
        b.putLong("pack_base_version:" + n, 0);
        b.putLong("bytes_downloaded:" + n, 0);
        b.putLong("total_bytes_to_download:" + n, 0);
      }
      if (!any) return null;
      b.putInt("error_code", 0);
      b.putStringArrayList("pack_names", names);
      b.putLong("total_bytes_to_download", 0);
      b.putLong("bytes_downloaded", 0);
      try { android.content.Context c = Gms.context(); b.putInt("app_version_code", (int) c.getPackageManager().getPackageInfo(c.getPackageName(), 0).getLongVersionCode()); } catch (Exception e) { /* none */ }
      return b;
    }
  }
}
