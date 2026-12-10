package com.a2w.jnitest;

import android.app.Instrumentation;
import android.app.PendingIntent;
import android.app.UiAutomation;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApkChecksum;
import android.content.pm.ApplicationInfo;
import android.content.pm.Checksum;
import android.content.pm.CrossProfileApps;
import android.content.pm.LabeledIntent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageItemInfo;
import android.content.pm.PackageManager;
import android.content.pm.PackageStats;
import android.content.pm.Signature;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcel;
import android.os.Process;
import android.os.UserHandle;
import android.view.accessibility.AccessibilityNodeInfo;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** APK archives (getPackageArchiveInfo, parseAndroidManifest), PackageInstaller sessions, and the pm odds. */
final class PackageChecks {
  private PackageChecks() {}

  static final String TITLE = "packages: getPackageArchiveInfo and parseAndroidManifest of another APK (v3 and JAR signed), PackageInstaller sessions, commit, uninstall, constraints, CrossProfileApps, LabeledIntent, PackageStats";

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok = true;
      try { ok &= archive(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "packages", e); b.append(" archive=").append(e); ok = false; }
      try { ok &= installer(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "packages", e); b.append(" installer=").append(e); ok = false; }
      try { ok &= odds(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "packages", e); b.append(" odds=").append(e); ok = false; }
      final boolean pass = ok;
      new Handler(Looper.getMainLooper()).post(() -> t.check(TITLE, pass, b.toString()));
    }).start();
  }

  static File copyAsset(Context t, String name) throws IOException {
    File f = new File(t.getCacheDir(), name);
    try (InputStream in = t.getAssets().open(name); OutputStream out = new FileOutputStream(f)) {
      byte[] buf = new byte[8192];
      for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
    }
    return f;
  }

  static String cn(byte[] der) throws Exception {
    X509Certificate c = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(der));
    return c.getSubjectX500Principal().getName();
  }

  static boolean archive(MainActivity t, StringBuilder b) throws Exception {
    PackageManager pm = t.getPackageManager();
    File apk = copyAsset(t, "other.apk"), v1 = copyAsset(t, "other-v1.apk");
    int flags = PackageManager.GET_ACTIVITIES | PackageManager.GET_SERVICES | PackageManager.GET_PROVIDERS | PackageManager.GET_PERMISSIONS
        | PackageManager.GET_CONFIGURATIONS | PackageManager.GET_SIGNING_CERTIFICATES | PackageManager.GET_SIGNATURES;
    PackageInfo p = pm.getPackageArchiveInfo(apk.getPath(), flags);
    if (p == null) { b.append(" archive?null"); return false; }
    ApplicationInfo a = p.applicationInfo;
    boolean manifest = "com.a2w.other".equals(p.packageName) && p.getLongVersionCode() == 42 && "4.2".equals(p.versionName)
        && p.installLocation == PackageInfo.INSTALL_LOCATION_PREFER_EXTERNAL && a.targetSdkVersion == 34 && a.minSdkVersion == 21
        && (a.flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0 && (a.flags & ApplicationInfo.FLAG_HAS_CODE) == 0;
    boolean components = p.activities != null && p.activities.length == 1 && "com.a2w.other.Main".equals(p.activities[0].name) && p.activities[0].exported
        && p.services != null && "com.a2w.other:sync".equals(p.services[0].processName) && !p.services[0].exported
        && p.providers != null && "com.a2w.other.data".equals(p.providers[0].authority);
    boolean perms = p.requestedPermissions != null && Arrays.asList(p.requestedPermissions).containsAll(Arrays.asList("android.permission.INTERNET", "android.permission.CAMERA"))
        && p.permissions != null && "com.a2w.other.permission.SYNC".equals(p.permissions[0].name)
        && p.reqFeatures != null && "android.hardware.camera".equals(p.reqFeatures[0].name) && p.reqFeatures[0].flags == 0;
    CharSequence label = a.loadLabel(pm);
    Drawable icon = a.loadIcon(pm);
    boolean res = "Other App".contentEquals(label) && icon instanceof BitmapDrawable && ((BitmapDrawable) icon).getBitmap().getWidth() == 8
        && "Other App".contentEquals(pm.getApplicationLabel(a)) && p.activities != null && "Other App".contentEquals(p.activities[0].loadLabel(pm));
    boolean signing = p.signingInfo != null && !p.signingInfo.hasMultipleSigners() && p.signingInfo.getApkContentsSigners().length == 1
        && cn(p.signingInfo.getApkContentsSigners()[0].toByteArray()).equals("CN=a2w other")
        && p.signatures != null && p.signatures.length == 1 && p.signatures[0].equals(p.signingInfo.getApkContentsSigners()[0]);
    PackageInfo p1 = pm.getPackageArchiveInfo(v1.getPath(), PackageManager.GET_SIGNATURES);
    boolean jar = p1 != null && p1.signatures != null && p1.signatures.length == 1 && p.signatures != null && p1.signatures[0].equals(p.signatures[0]);
    File junk = new File(t.getCacheDir(), "junk.apk");
    try (FileOutputStream o = new FileOutputStream(junk)) { o.write("not a zip".getBytes("UTF-8")); }
    boolean bad = pm.getPackageArchiveInfo(junk.getPath(), 0) == null;
    // the manifest through an XmlResourceParser
    final String[] parsed = new String[1];
    String root = pm.parseAndroidManifest(apk, parser -> {
      int activities = 0;
      String pkg = null, rootName = null;
      try {
        for (int e = parser.getEventType(); e != org.xmlpull.v1.XmlPullParser.END_DOCUMENT; e = parser.next()) {
          if (e != org.xmlpull.v1.XmlPullParser.START_TAG) continue;
          if (rootName == null) {
            rootName = parser.getName();
            pkg = parser.getAttributeValue(null, "package");
            parsed[0] = parser.getAttributeIntValue("http://schemas.android.com/apk/res/android", "versionCode", -1) + "";
          }
          if ("activity".equals(parser.getName())) activities++;
        }
      } catch (Exception x) {
        return "error " + x;
      }
      return rootName + "/" + pkg + "/" + activities;
    });
    boolean xml = "manifest/com.a2w.other/1".equals(root) && "42".equals(parsed[0]);
    boolean ok = manifest && components && perms && res && signing && jar && bad && xml;
    b.append(ok ? " archive" : " archive?" + manifest + components + perms + res + signing + jar + bad + xml + " " + label + "/" + icon + "/" + root);
    return ok;
  }

  /** a status receiver: the broadcast PackageInstaller sends through the IntentSender */
  static final class Status extends BroadcastReceiver {
    final List<Intent> got = Collections.synchronizedList(new ArrayList<>());
    @Override public void onReceive(Context context, Intent intent) { got.add(intent); }
    Intent last() { return got.isEmpty() ? null : got.get(got.size() - 1); }
  }

  static boolean clickOk(String text) throws Exception {
    UiAutomation ui = new Instrumentation().getUiAutomation();
    for (int i = 0; i < 150; i++) {
      Thread.sleep(30);
      AccessibilityNodeInfo root = ui.getRootInActiveWindow();
      if (root == null || root.findAccessibilityNodeInfosByText(text).isEmpty()) continue;
      List<AccessibilityNodeInfo> l = root.findAccessibilityNodeInfosByText("OK");
      if (!l.isEmpty()) return l.get(0).performAction(AccessibilityNodeInfo.ACTION_CLICK);
    }
    return false;
  }

  static boolean installer(MainActivity t, StringBuilder b) throws Exception {
    PackageManager pm = t.getPackageManager();
    PackageInstaller pi = pm.getPackageInstaller();
    final StringBuffer events = new StringBuffer();
    PackageInstaller.SessionCallback cb = new PackageInstaller.SessionCallback() {
      @Override public void onCreated(int sessionId) { events.append("c"); }
      @Override public void onBadgingChanged(int sessionId) { events.append("b"); }
      @Override public void onActiveChanged(int sessionId, boolean active) { events.append(active ? "A" : "a"); }
      @Override public void onProgressChanged(int sessionId, float progress) { events.append("p"); }
      @Override public void onFinished(int sessionId, boolean success) { events.append(success ? "F" : "f"); }
    };
    pi.registerSessionCallback(cb, new Handler(Looper.getMainLooper()));
    final String action = "com.a2w.jnitest.INSTALL_STATUS";
    Status status = new Status();
    t.registerReceiver(status, new IntentFilter(action));
    PendingIntent sender = PendingIntent.getBroadcast(t, 7, new Intent(action).setPackage(t.getPackageName()), 0);

    File apk = copyAsset(t, "other.apk");
    PackageInstaller.SessionParams params = new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
    params.setAppLabel("Other");
    params.setSize(apk.length());
    params.setInstallReason(PackageManager.INSTALL_REASON_USER);
    int id = pi.createSession(params);
    pi.updateSessionAppLabel(id, "Other app");
    PackageInstaller.Session s = pi.openSession(id);
    try (InputStream in = new java.io.FileInputStream(apk); OutputStream out = s.openWrite("base.apk", 0, apk.length())) {
      byte[] buf = new byte[8192];
      for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
      s.fsync(out);
    }
    s.setStagingProgress(0.5f);
    long read = 0;
    try (InputStream in = s.openRead("base.apk")) {
      byte[] buf = new byte[8192];
      for (int n; (n = in.read(buf)) > 0; ) read += n;
    }
    PackageInstaller.SessionInfo info = pi.getSessionInfo(id);
    boolean staged = Arrays.equals(s.getNames(), new String[] {"base.apk"}) && read == apk.length() && info != null && info.isActive()
        && "Other app".contentEquals(info.getAppLabel()) && info.getSize() == apk.length() && !info.isSealed()
        && info.getInstallReason() == PackageManager.INSTALL_REASON_USER && Math.abs(info.getProgress() - 0.4f) < 0.01f
        && t.getPackageName().equals(info.getInstallerPackageName());
    boolean mine = false;
    for (PackageInstaller.SessionInfo x : pi.getMySessions()) mine |= x.getSessionId() == id;
    // the checksums of what was staged
    final List<ApkChecksum>[] sums = new List[1];
    s.requestChecksums("base.apk", Checksum.TYPE_WHOLE_SHA256, PackageManager.TRUST_NONE, Runnable::run, l -> sums[0] = l);
    MessageDigest md = MessageDigest.getInstance("SHA-256");
    try (InputStream in = new java.io.FileInputStream(apk)) {
      byte[] buf = new byte[8192];
      for (int n; (n = in.read(buf)) > 0; ) md.update(buf, 0, n);
    }
    boolean checksums = sums[0] != null && sums[0].size() == 1 && sums[0].get(0).getType() == Checksum.TYPE_WHOLE_SHA256
        && Arrays.equals(sums[0].get(0).getValue(), md.digest());
    String transferred = null;
    try { s.transfer(t.getPackageName()); } catch (SecurityException e) { transferred = "security"; }
    try { s.transfer("com.example.nothing"); } catch (PackageManager.NameNotFoundException e) { transferred += "+missing"; }
    // commit: the user is asked, and the page can't install it
    s.commit(sender.getIntentSender());
    s.close();
    boolean pending = RoutingChecks.waitFor(() -> status.last() != null, 3000);
    Intent st = status.last();
    Intent confirm = st == null ? null : (Intent) st.getParcelableExtra(Intent.EXTRA_INTENT);
    pending &= st != null && st.getIntExtra(PackageInstaller.EXTRA_STATUS, 99) == PackageInstaller.STATUS_PENDING_USER_ACTION
        && st.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1) == id && "com.a2w.other".equals(st.getStringExtra(PackageInstaller.EXTRA_PACKAGE_NAME))
        && confirm != null && pi.getSessionInfo(id).isCommitted() && pi.getSessionInfo(id).isSealed();
    boolean clicked = false;
    if (confirm != null) {
      confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      DisplayChecks.main(() -> { t.startActivity(confirm); return null; });
      clicked = clickOk("can't be installed");
    }
    boolean blocked = RoutingChecks.waitFor(() -> status.got.size() >= 2, 3000)
        && status.last().getIntExtra(PackageInstaller.EXTRA_STATUS, 99) == PackageInstaller.STATUS_FAILURE_BLOCKED
        && pi.getSessionInfo(id) == null;

    // an invalid APK fails at commit; an abandoned session ends
    int bad = pi.createSession(new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL));
    PackageInstaller.Session sb = pi.openSession(bad);
    try (OutputStream out = sb.openWrite("broken.apk", 0, -1)) { out.write("not an apk".getBytes("UTF-8")); }
    status.got.clear();
    sb.commit(sender.getIntentSender());
    sb.close();
    boolean invalid = RoutingChecks.waitFor(() -> status.last() != null, 3000)
        && status.last().getIntExtra(PackageInstaller.EXTRA_STATUS, 99) == PackageInstaller.STATUS_FAILURE_INVALID;
    int gone = pi.createSession(new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL));
    pi.abandonSession(gone);
    boolean abandoned = pi.getSessionInfo(gone) == null;
    String noAccess = null;
    try { pi.openSession(gone); } catch (SecurityException e) { noAccess = e.getMessage(); }

    // uninstalling the app itself: the user is asked, and the page can't
    status.got.clear();
    pi.uninstall(t.getPackageName(), sender.getIntentSender());
    boolean uninstall = RoutingChecks.waitFor(() -> status.last() != null, 3000)
        && status.last().getIntExtra(PackageInstaller.EXTRA_STATUS, 99) == PackageInstaller.STATUS_PENDING_USER_ACTION;
    Intent un = uninstall ? (Intent) status.last().getParcelableExtra(Intent.EXTRA_INTENT) : null;
    if (un != null) {
      un.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
      DisplayChecks.main(() -> { t.startActivity(un); return null; });
      uninstall &= clickOk("can't be uninstalled") && RoutingChecks.waitFor(() -> status.got.size() >= 2, 3000)
          && status.last().getIntExtra(PackageInstaller.EXTRA_STATUS, 99) == PackageInstaller.STATUS_FAILURE_BLOCKED;
    } else {
      uninstall = false;
    }

    // install constraints: the app is in front
    final PackageInstaller.InstallConstraintsResult[] cr = new PackageInstaller.InstallConstraintsResult[2];
    pi.checkInstallConstraints(Collections.singletonList(t.getPackageName()), PackageInstaller.InstallConstraints.GENTLE_UPDATE, Runnable::run, r -> cr[0] = r);
    pi.checkInstallConstraints(Collections.singletonList("com.a2w.other"),
        new PackageInstaller.InstallConstraints.Builder().setNotInCallRequired().setAppNotForegroundRequired().build(), Runnable::run, r -> cr[1] = r);
    boolean constraints = RoutingChecks.waitFor(() -> cr[0] != null && cr[1] != null, 3000) && !cr[0].areAllConstraintsSatisfied() && cr[1].areAllConstraintsSatisfied()
        && PackageInstaller.InstallConstraints.GENTLE_UPDATE.isAppNotInteractingRequired()
        && new PackageInstaller.InstallConstraints.Builder().setDeviceIdleRequired().build().equals(new PackageInstaller.InstallConstraints.Builder().setDeviceIdleRequired().build());
    Parcel p = Parcel.obtain();
    params.writeToParcel(p, 0);
    p.setDataPosition(0);
    PackageInstaller.SessionParams back = PackageInstaller.SessionParams.CREATOR.createFromParcel(p);
    p.recycle();
    boolean parcel = back != null;

    pi.unregisterSessionCallback(cb);
    t.unregisterReceiver(status);
    String ev = events.toString();
    boolean callbacks = ev.startsWith("cbA") && ev.contains("p") && ev.contains("f");
    boolean ok = staged && mine && checksums && "security+missing".equals(transferred) && pending && clicked && blocked && invalid && abandoned
        && noAccess != null && uninstall && constraints && parcel && callbacks;
    b.append(ok ? " installer" : " installer?" + staged + mine + checksums + transferred + pending + clicked + blocked + invalid + abandoned
        + (noAccess != null) + uninstall + constraints + parcel + callbacks + " " + ev + " " + (st == null ? null : st.getExtras()));
    return ok;
  }

  static boolean odds(MainActivity t, StringBuilder b) throws Exception {
    PackageManager pm = t.getPackageManager();
    CrossProfileApps cpa = t.getSystemService(CrossProfileApps.class);
    String unrelated = null;
    try { cpa.startMainActivity(new android.content.ComponentName(t, MainActivity.class), UserHandle.getUserHandleForUid(Process.myUid() + 100000)); }
    catch (SecurityException e) { unrelated = e.getMessage(); }
    boolean cross = cpa.getTargetUserProfiles().isEmpty() && !cpa.canInteractAcrossProfiles() && !cpa.canRequestInteractAcrossProfiles()
        && !cpa.isProfile(Process.myUserHandle()) && !cpa.isManagedProfile(Process.myUserHandle()) && unrelated != null;
    LabeledIntent li = new LabeledIntent(new Intent(Intent.ACTION_SEND), "com.a2w.jnitest", "Share it", 0);
    Parcel p = Parcel.obtain();
    li.writeToParcel(p, 0);
    p.setDataPosition(0);
    LabeledIntent back = LabeledIntent.CREATOR.createFromParcel(p);
    p.recycle();
    boolean labeled = "Share it".contentEquals(li.loadLabel(pm)) && "Share it".contentEquals(back.getNonLocalizedLabel())
        && "com.a2w.jnitest".equals(back.getSourcePackage()) && Intent.ACTION_SEND.equals(back.getAction());
    PackageStats ps = new PackageStats("com.a2w.jnitest");
    ps.codeSize = 10;
    ps.dataSize = 20;
    PackageStats copy = new PackageStats(ps);
    boolean stats = copy.equals(ps) && copy.hashCode() == ps.hashCode() && copy.toString().contains("com.a2w.jnitest");
    ApplicationInfo x = new ApplicationInfo(), y = new ApplicationInfo();
    x.packageName = "x.one"; x.nonLocalizedLabel = "Zebra";
    y.packageName = "y.two"; y.nonLocalizedLabel = "apple";
    List<ApplicationInfo> apps = new ArrayList<>(Arrays.asList(x, y));
    Collections.sort(apps, new ApplicationInfo.DisplayNameComparator(pm));
    List<PackageItemInfo> items = new ArrayList<>(Arrays.asList((PackageItemInfo) x, y));
    Collections.sort(items, new PackageItemInfo.DisplayNameComparator(pm));
    boolean sorted = apps.get(0) == y && items.get(0) == y;
    boolean ok = cross && labeled && stats && sorted;
    b.append(ok ? " odds" : " odds?" + cross + labeled + stats + sorted);
    return ok;
  }
}
