package com.a2w.jnitest;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationChannelGroup;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.RemoteInput;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PermissionInfo;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.pm.Signature;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.os.Bundle;
import android.os.Parcel;
import android.os.Parcelable;
import android.service.notification.StatusBarNotification;
import java.util.List;

/** Notifications, the package manager and audio attributes: the platform's answers for the converted app. */
final class ServiceChecks {
  private ServiceChecks() {}

  static void run(MainActivity t) {
    notifications(t);
    packageManager(t);
    packageInfoParcels(t);
    audioAttributes(t);
    telephony(t);
    devicePolicy(t);
    connectivity(t);
    renderNode(t);
    audioManager(t);
    // views are attached to the window after onResume
    new android.os.Handler().postDelayed(() -> accessibility(t), 500);
  }

  static <T extends Parcelable> T roundTrip(T in, Parcelable.Creator<T> creator) {
    Parcel p = Parcel.obtain();
    in.writeToParcel(p, 0);
    p.setDataPosition(0);
    T out = creator.createFromParcel(p);
    p.recycle();
    return out;
  }

  static void notifications(MainActivity t) {
    try {
      NotificationManager nm = (NotificationManager) t.getSystemService(Context.NOTIFICATION_SERVICE);
      StringBuilder b = new StringBuilder();
      nm.createNotificationChannelGroup(new NotificationChannelGroup("g", "Group"));
      NotificationChannel ch = new NotificationChannel("news", "News", NotificationManager.IMPORTANCE_HIGH);
      ch.setDescription("Breaking news");
      ch.setGroup("g");
      ch.enableVibration(true);
      nm.createNotificationChannel(ch);
      NotificationChannel got = nm.getNotificationChannel("news");
      boolean channels = got != null && "Breaking news".equals(got.getDescription()) && got.getImportance() == NotificationManager.IMPORTANCE_HIGH
          && nm.getNotificationChannels().size() == 1 && nm.getNotificationChannelGroups().size() == 1
          && nm.getNotificationChannelGroups().get(0).getChannels().size() == 1;
      b.append(channels).append(' ');
      PendingIntent pi = PendingIntent.getActivity(t, 0, new Intent(t, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
      RemoteInput ri = new RemoteInput.Builder("reply").setLabel("Reply").build();
      Notification n = new Notification.Builder(t, "news")
          .setSmallIcon(android.R.drawable.stat_notify_chat)
          .setContentTitle("Title")
          .setContentText("Text")
          .setStyle(new Notification.BigTextStyle().bigText("A longer text"))
          .addAction(new Notification.Action.Builder(null, "Reply", pi).addRemoteInput(ri).build())
          .setContentIntent(pi)
          .setAutoCancel(true)
          .setGroup("grp")
          .setNumber(3)
          .build();
      Bundle ex = n.extras;
      boolean built = "Title".equals(String.valueOf(ex.getCharSequence(Notification.EXTRA_TITLE)))
          && "A longer text".equals(String.valueOf(ex.getCharSequence(Notification.EXTRA_BIG_TEXT)))
          && "android.app.Notification$BigTextStyle".equals(ex.getString(Notification.EXTRA_TEMPLATE))
          && n.actions.length == 1 && n.actions[0].getRemoteInputs().length == 1 && "news".equals(n.getChannelId())
          && "grp".equals(n.getGroup()) && (n.flags & Notification.FLAG_AUTO_CANCEL) != 0 && n.number == 3;
      b.append(built).append(' ');
      Notification back = roundTrip(n, Notification.CREATOR);
      boolean parcel = "Title".equals(String.valueOf(back.extras.getCharSequence(Notification.EXTRA_TITLE))) && "news".equals(back.getChannelId())
          && back.actions.length == 1 && "Reply".equals(String.valueOf(back.actions[0].title));
      b.append(parcel).append(' ');
      Notification.Builder rb = Notification.Builder.recoverBuilder(t, n);
      Notification.Style st = rb.getStyle();
      boolean recover = st instanceof Notification.BigTextStyle && "Text".equals(String.valueOf(rb.build().extras.getCharSequence(Notification.EXTRA_TEXT)));
      b.append(recover).append(' ');
      Notification.MessagingStyle ms = new Notification.MessagingStyle(new android.app.Person.Builder().setName("Me").build())
          .addMessage("Hi", 1000, new android.app.Person.Builder().setName("Ann").build()).addMessage("Hello", 2000, (android.app.Person) null);
      Notification mn = new Notification.Builder(t, "news").setSmallIcon(android.R.drawable.stat_notify_chat).setStyle(ms).build();
      Notification.MessagingStyle ms2 = (Notification.MessagingStyle) Notification.Builder.recoverBuilder(t, mn).getStyle();
      boolean messaging = ms2 != null && ms2.getMessages().size() == 2 && "Ann".equals(String.valueOf(ms2.getMessages().get(0).getSenderPerson().getName()));
      b.append(messaging).append(' ');
      nm.notify("tag", 7, n);
      StatusBarNotification[] active = nm.getActiveNotifications();
      boolean posted = active.length == 1 && active[0].getId() == 7 && "tag".equals(active[0].getTag()) && t.getPackageName().equals(active[0].getPackageName());
      nm.cancel("tag", 7);
      boolean cancelled = nm.getActiveNotifications().length == 0;
      b.append(posted).append(cancelled).append(' ');
      boolean policy = false;
      try { nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE); } catch (SecurityException e) { policy = true; }
      policy = policy && !nm.isNotificationPolicyAccessGranted() && nm.getCurrentInterruptionFilter() == NotificationManager.INTERRUPTION_FILTER_ALL;
      b.append(policy);
      nm.deleteNotificationChannel("news");
      boolean deleted = nm.getNotificationChannel("news") == null;
      t.check("NotificationManager and Notification.Builder: channels, styles, actions, parcel, recoverBuilder, post and cancel",
          channels && built && parcel && recover && messaging && posted && cancelled && policy && deleted, b.toString());
    } catch (Throwable e) { t.check("notifications", false, String.valueOf(e)); }
  }

  static void packageManager(MainActivity t) {
    try {
      PackageManager pm = t.getPackageManager();
      String pkg = t.getPackageName();
      StringBuilder b = new StringBuilder();
      PackageInfo pi = pm.getPackageInfo(pkg, PackageManager.GET_PERMISSIONS | PackageManager.GET_SIGNATURES);
      boolean perms = pi.requestedPermissions != null && java.util.Arrays.asList(pi.requestedPermissions).contains("android.permission.VIBRATE")
          && pi.requestedPermissionsFlags.length == pi.requestedPermissions.length && pi.getLongVersionCode() == 1;
      b.append(perms).append(' ');
      boolean features = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN) && !pm.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
          && pm.hasSystemFeature("android.hardware.sensor.accelerometer") && pm.getSystemAvailableFeatures().length > 3;
      b.append(features).append(' ');
      boolean uid = pkg.equals(pm.getNameForUid(android.os.Process.myUid())) && pm.getPackagesForUid(android.os.Process.myUid()).length == 1
          && pm.getPackageUid(pkg, 0) == android.os.Process.myUid() && pm.checkSignatures(pkg, pkg) == PackageManager.SIGNATURE_MATCH
          && pm.checkSignatures(pkg, "com.example.other") == PackageManager.SIGNATURE_UNKNOWN_PACKAGE;
      b.append(uid).append(' ');
      boolean cert = pm.hasSigningCertificate(pkg, pi.signatures[0].toByteArray(), PackageManager.CERT_INPUT_RAW_X509)
          && !pm.hasSigningCertificate(pkg, new byte[] {1, 2}, PackageManager.CERT_INPUT_RAW_X509);
      b.append(cert).append(' ');
      PermissionInfo cam = pm.getPermissionInfo("android.permission.CAMERA", 0);
      boolean permInfo = cam.getProtection() == PermissionInfo.PROTECTION_DANGEROUS && "android.permission-group.CAMERA".equals(cam.group)
          && pm.getPermissionInfo("android.permission.INTERNET", 0).getProtection() == PermissionInfo.PROTECTION_NORMAL;
      boolean unknown = false;
      try { pm.getPermissionInfo("com.example.NOPE", 0); } catch (PackageManager.NameNotFoundException e) { unknown = true; }
      b.append(permInfo).append(unknown).append(' ');
      ComponentName gl = new ComponentName(t, GLActivity.class);
      Intent probe = new Intent(t, GLActivity.class);
      boolean before = pm.queryIntentActivities(probe, 0).size() == 1;
      pm.setComponentEnabledSetting(gl, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP);
      boolean disabled = pm.getComponentEnabledSetting(gl) == PackageManager.COMPONENT_ENABLED_STATE_DISABLED
          && pm.queryIntentActivities(probe, 0).isEmpty();
      pm.setComponentEnabledSetting(gl, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP);
      boolean restored = pm.queryIntentActivities(probe, 0).size() == 1;
      b.append(before).append(disabled).append(restored).append(' ');
      ResolveInfo launcher = pm.resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg),
          PackageManager.ResolveInfoFlags.of(0));
      boolean flagsApi = launcher != null && MainActivity.class.getName().equals(launcher.activityInfo.name)
          && pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0)).packageName.equals(pkg);
      b.append(flagsApi).append(' ');
      pm.updateInstantAppCookie(new byte[] {4, 5, 6});
      boolean cookie = pm.getInstantAppCookie().length == 3 && pm.getInstantAppCookie()[2] == 6;
      pm.clearInstantAppCookie();
      cookie = cookie && pm.getInstantAppCookie().length == 0;
      b.append(cookie).append(' ');
      boolean security = false;
      try { pm.removePermission("com.example.P"); } catch (SecurityException e) { security = true; }
      b.append(security);
      t.check("PackageManager: permissions, features, uid, signatures, component states, flag objects, instant cookie",
          perms && features && uid && cert && permInfo && unknown && before && disabled && restored && flagsApi && cookie && security, b.toString());
    } catch (Throwable e) { t.check("PackageManager", false, String.valueOf(e)); }
  }

  static void packageInfoParcels(MainActivity t) {
    try {
      PackageManager pm = t.getPackageManager();
      ActivityInfo a = pm.getActivityInfo(new ComponentName(t, MainActivity.class), PackageManager.GET_META_DATA);
      a.windowLayout = new ActivityInfo.WindowLayout(100, 0f, 200, 0.5f, 17, 10, 20);
      ActivityInfo a2 = roundTrip(a, ActivityInfo.CREATOR);
      ApplicationInfo ai = new ApplicationInfo(t.getApplicationInfo());
      ApplicationInfo ai2 = roundTrip(ai, ApplicationInfo.CREATOR);
      ServiceInfo s = pm.getServiceInfo(new ComponentName(t, TestJobService.class), 0);
      ServiceInfo s2 = roundTrip(new ServiceInfo(s), ServiceInfo.CREATOR);
      Signature sig = new Signature("0a1B");
      boolean ok = a2.name.equals(a.name) && a2.screenOrientation == a.screenOrientation && a2.windowLayout.heightFraction == 0.5f
          && a2.windowLayout.gravity == 17 && ai2.packageName.equals(ai.packageName) && ai2.targetSdkVersion == ai.targetSdkVersion
          && ai2.sourceDir.equals(ai.sourceDir) && s2.name.equals(s.name) && "android.permission.BIND_JOB_SERVICE".equals(s2.permission)
          && roundTrip(sig, Signature.CREATOR).equals(sig) && new String(sig.toChars()).equals("0a1b")
          && a.getThemeResource() == (a.theme != 0 ? a.theme : t.getApplicationInfo().theme) && a.isEnabled();
      t.check("ActivityInfo, ApplicationInfo, ServiceInfo and Signature: copies and parcels", ok,
          a2.name + " " + a2.windowLayout.gravity + " " + ai2.packageName + " " + s2.permission + " " + new String(sig.toChars()));
    } catch (Throwable e) { t.check("package info parcels", false, String.valueOf(e)); }
  }

  static void audioAttributes(MainActivity t) {
    try {
      AudioAttributes aa = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .setFlags(AudioAttributes.FLAG_AUDIBILITY_ENFORCED).build();
      AudioAttributes back = roundTrip(aa, AudioAttributes.CREATOR);
      AudioAttributes legacy = new AudioAttributes.Builder().setLegacyStreamType(AudioManager.STREAM_NOTIFICATION).build();
      AudioAttributes alarm = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build();
      boolean ok = back.equals(aa) && aa.getVolumeControlStream() == AudioManager.STREAM_SYSTEM && alarm.getVolumeControlStream() == AudioManager.STREAM_ALARM
          && legacy.getUsage() == AudioAttributes.USAGE_NOTIFICATION && legacy.getContentType() == AudioAttributes.CONTENT_TYPE_SONIFICATION
          && (aa.getFlags() & AudioAttributes.FLAG_AUDIBILITY_ENFORCED) != 0;
      t.check("AudioAttributes: builder, legacy stream types, parcel", ok, aa + " " + legacy.getUsage() + " " + aa.getVolumeControlStream());
    } catch (Throwable e) { t.check("AudioAttributes", false, String.valueOf(e)); }
  }

  static void telephony(MainActivity t) {
    try {
      android.telephony.TelephonyManager tm = (android.telephony.TelephonyManager) t.getSystemService(Context.TELEPHONY_SERVICE);
      final List<?>[] cells = {null};
      tm.requestCellInfoUpdate(Runnable::run, new android.telephony.TelephonyManager.CellInfoCallback() {
        @Override public void onCellInfo(List<android.telephony.CellInfo> cellInfo) { cells[0] = cellInfo; }
      });
      boolean ok = tm.getPhoneType() == android.telephony.TelephonyManager.PHONE_TYPE_NONE
          && tm.getSimState() == android.telephony.TelephonyManager.SIM_STATE_ABSENT && tm.getDeviceId() != null && tm.getActiveModemCount() == 0
          && tm.isEmergencyNumber("112") && tm.isEmergencyNumber("9-1-1") && !tm.isEmergencyNumber("12345") && "".equals(tm.getNetworkOperator())
          && tm.createForSubscriptionId(3).getSubscriptionId() == 3 && cells[0] != null && cells[0].isEmpty() && !tm.isDataEnabled()
          && new android.telephony.TelephonyManager.CallComposerException(2, null).getErrorCode() == 2;
      boolean privileged = false;
      try { tm.setDataEnabled(true); } catch (SecurityException e) { privileged = true; }
      t.check("TelephonyManager: a device without telephony (no SIM, no radio, emergency numbers, privileged calls refused)", ok && privileged,
          tm.getPhoneType() + " " + tm.getSimState() + " " + cells[0] + " " + privileged);
    } catch (Throwable e) { t.check("TelephonyManager", false, String.valueOf(e)); }
  }

  static final class Admin extends android.app.admin.DeviceAdminReceiver {
    final StringBuilder log = new StringBuilder();
    @Override public void onEnabled(Context context, Intent intent) { log.append("enabled "); }
    @Override public CharSequence onDisableRequested(Context context, Intent intent) { log.append("disable? "); return "sure?"; }
    @Override public void onPasswordChanged(Context context, Intent intent, android.os.UserHandle user) { log.append("password "); }
  }
  static void devicePolicy(MainActivity t) {
    try {
      android.app.admin.DevicePolicyManager dpm = (android.app.admin.DevicePolicyManager) t.getSystemService(Context.DEVICE_POLICY_SERVICE);
      ComponentName who = new ComponentName(t, MainActivity.class);
      boolean state = !dpm.isAdminActive(who) && dpm.getActiveAdmins() == null && !dpm.isDeviceOwnerApp(t.getPackageName())
          && dpm.getPasswordQuality(null) == android.app.admin.DevicePolicyManager.PASSWORD_QUALITY_UNSPECIFIED
          && !dpm.getCameraDisabled(null) && dpm.getStorageEncryptionStatus() == android.app.admin.DevicePolicyManager.ENCRYPTION_STATUS_UNSUPPORTED;
      int refused = 0;
      try { dpm.lockNow(); } catch (SecurityException e) { refused++; }
      try { dpm.setCameraDisabled(who, true); } catch (SecurityException e) { refused++; }
      try { dpm.addUserRestrictionGlobally("no_sms"); } catch (SecurityException e) { refused++; }
      Admin a = new Admin();
      a.onReceive(t, new Intent(android.app.admin.DeviceAdminReceiver.ACTION_DEVICE_ADMIN_ENABLED));
      a.onReceive(t, new Intent(android.app.admin.DeviceAdminReceiver.ACTION_PASSWORD_CHANGED));
      boolean receiver = "enabled password ".equals(a.log.toString()) && a.getWho(t).getClassName().equals(Admin.class.getName()) && a.getManager(t) != null;
      t.check("DevicePolicyManager and DeviceAdminReceiver: not an admin (defaults, SecurityException), broadcast dispatch", state && refused == 3 && receiver,
          state + " " + refused + " " + a.log);
    } catch (Throwable e) { t.check("DevicePolicyManager", false, String.valueOf(e)); }
  }

  static void connectivity(MainActivity t) {
    try {
      android.net.ConnectivityManager cm = (android.net.ConnectivityManager) t.getSystemService(Context.CONNECTIVITY_SERVICE);
      android.net.Network n = cm.getActiveNetwork();
      android.net.NetworkCapabilities nc = cm.getNetworkCapabilities(n);
      StringBuilder b = new StringBuilder();
      boolean network = n != null && nc != null && nc.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
          && nc.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED) && nc.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI)
          && cm.getActiveNetworkInfo() != null && cm.getActiveNetworkInfo().isConnected()
          && cm.getActiveNetworkInfo().getType() == android.net.ConnectivityManager.TYPE_WIFI && cm.getAllNetworks().length == 1
          && cm.getLinkProperties(n) != null && "wlan0".equals(cm.getLinkProperties(n).getInterfaceName());
      b.append(network).append(' ').append(nc).append(' ');
      android.net.NetworkRequest def = new android.net.NetworkRequest.Builder().build();
      android.net.NetworkRequest cell = new android.net.NetworkRequest.Builder().addTransportType(android.net.NetworkCapabilities.TRANSPORT_CELLULAR).build();
      boolean requests = def.canBeSatisfiedBy(nc) && !cell.canBeSatisfiedBy(nc) && def.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
          && cell.getTransportTypes().length == 1;
      android.net.Network back = roundTrip(n, android.net.Network.CREATOR);
      boolean ids = back.equals(n) && android.net.Network.fromNetworkHandle(n.getNetworkHandle()).equals(n)
          && roundTrip(nc, android.net.NetworkCapabilities.CREATOR).equals(nc);
      b.append(requests).append(ids).append(' ');
      android.net.wifi.WifiManager wm = (android.net.wifi.WifiManager) t.getSystemService(Context.WIFI_SERVICE);
      android.net.wifi.WifiManager.WifiLock lock = wm.createWifiLock(android.net.wifi.WifiManager.WIFI_MODE_FULL_HIGH_PERF, "t");
      lock.acquire(); lock.acquire(); lock.release();
      boolean held = lock.isHeld();
      lock.release();
      boolean wifi = wm.isWifiEnabled() && android.net.wifi.WifiManager.calculateSignalLevel(-60, 5) == 3 && wm.calculateSignalLevel(-70) == 2
          && wm.getConnectionInfo().getSupplicantState() == android.net.wifi.SupplicantState.COMPLETED
          && "<unknown ssid>".equals(wm.getConnectionInfo().getSSID()) && wm.getScanResults().isEmpty() && !wm.setWifiEnabled(false)
          && held && !lock.isHeld();
      b.append(wifi).append(' ');
      boolean traffic = android.net.TrafficStats.getTotalRxBytes() > 0 && android.net.TrafficStats.getUidTcpRxBytes(0) == android.net.TrafficStats.UNSUPPORTED;
      android.net.TrafficStats.setThreadStatsTag(7);
      traffic = traffic && android.net.TrafficStats.getAndSetThreadStatsTag(9) == 7 && android.net.TrafficStats.getThreadStatsTag() == 9;
      b.append(traffic).append(' ').append(android.net.TrafficStats.getTotalRxBytes());
      final String[] seen = {null};
      android.net.ConnectivityManager.NetworkCallback cell2 = new android.net.ConnectivityManager.NetworkCallback() {
        @Override public void onUnavailable() { seen[0] = "unavailable"; }
      };
      cm.requestNetwork(cell, cell2, 300);
      t.check("ConnectivityManager, NetworkCapabilities, NetworkRequest, WifiManager and TrafficStats: the page's network",
          network && requests && ids && wifi && traffic, b.toString());
      new android.os.Handler().postDelayed(() -> {
        boolean registered = false;
        try { cm.unregisterNetworkCallback(cell2); } catch (IllegalArgumentException e) { registered = true; }   // released after onUnavailable
        t.check("ConnectivityManager.requestNetwork: an unsatisfiable request times out (onUnavailable)", "unavailable".equals(seen[0]) && registered,
            seen[0] + " " + registered);
      }, 1000);
    } catch (Throwable e) { t.check("connectivity", false, String.valueOf(e)); }
  }

  /** a default network callback, through the page going offline and back (run.mjs --net-cycle "NETWORK READY") */
  static void networkEvents(MainActivity t) {
    android.net.ConnectivityManager cm = (android.net.ConnectivityManager) t.getSystemService(Context.CONNECTIVITY_SERVICE);
    StringBuilder log = new StringBuilder();
    final android.net.Network[] first = {null};
    final boolean[] reported = {false};
    android.content.BroadcastReceiver legacy = new android.content.BroadcastReceiver() {
      @Override public void onReceive(Context c, Intent i) { log.append(i.getBooleanExtra(android.net.ConnectivityManager.EXTRA_NO_CONNECTIVITY, false) ? "[down]" : "[up]"); }
    };
    t.registerReceiver(legacy, new android.content.IntentFilter(android.net.ConnectivityManager.CONNECTIVITY_ACTION));
    android.net.ConnectivityManager.NetworkCallback cb = new android.net.ConnectivityManager.NetworkCallback() {
      @Override public void onAvailable(android.net.Network network) {
        log.append("available ");
        if (first[0] == null) { first[0] = network; android.util.Log.i("JNITEST", "NETWORK READY"); }
        else if (!network.equals(first[0]) && !reported[0]) {
          reported[0] = true;
          cm.unregisterNetworkCallback(this);
          t.unregisterReceiver(legacy);
          t.check("network events: default network lost offline, a new one available online, CONNECTIVITY_ACTION",
              log.toString().equals("available caps link lost [down]available "), log.toString());
        }
      }
      @Override public void onCapabilitiesChanged(android.net.Network network, android.net.NetworkCapabilities nc) { if (!log.toString().endsWith("caps ")) log.append("caps "); }
      @Override public void onLinkPropertiesChanged(android.net.Network network, android.net.LinkProperties lp) { log.append("link "); }
      @Override public void onLost(android.net.Network network) { log.append("lost "); }
    };
    cm.registerDefaultNetworkCallback(cb);
    new android.os.Handler().postDelayed(() -> {
      if (reported[0]) return;
      reported[0] = true;
      try { cm.unregisterNetworkCallback(cb); } catch (IllegalArgumentException e) {}
      android.util.Log.i("JNITEST", "network events skipped: the page did not go offline (" + log + ")");
    }, 12000);
  }

  static void renderNode(MainActivity t) {
    try {
      android.graphics.RenderNode node = new android.graphics.RenderNode("box");
      boolean changed = node.setPosition(0, 0, 10, 10) && !node.setPosition(0, 0, 10, 10) && node.setAlpha(1f) == false && node.setTranslationX(5);
      android.graphics.RecordingCanvas rc = node.beginRecording();
      rc.drawColor(0xffff0000);
      node.endRecording();
      android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(20, 20, android.graphics.Bitmap.Config.ARGB_8888);
      android.graphics.Canvas c = new android.graphics.Canvas(bm);
      c.drawRenderNode(node);
      int in = bm.getPixel(7, 5), out = bm.getPixel(2, 5), right = bm.getPixel(16, 5);
      android.graphics.Matrix m = new android.graphics.Matrix();
      node.setScaleX(2);
      node.getMatrix(m);
      float[] p = {10, 0};
      m.mapPoints(p);
      boolean ok = changed && node.hasDisplayList() && rc.isHardwareAccelerated() && in == 0xffff0000 && out == 0 && right == 0
          && p[0] == 20f && node.getPivotX() == 5f && !node.isPivotExplicitlySet() && node.computeApproximateMemoryUsage() > 0;
      node.discardDisplayList();
      t.check("RenderNode and RecordingCanvas: record, position, translation, matrix, draw", ok && !node.hasDisplayList(),
          Integer.toHexString(in) + " " + Integer.toHexString(out) + " " + Integer.toHexString(right) + " " + p[0] + " " + changed);
    } catch (Throwable e) { t.check("RenderNode", false, String.valueOf(e)); }
  }

  static void audioManager(MainActivity t) {
    try {
      AudioManager am = (AudioManager) t.getSystemService(Context.AUDIO_SERVICE);
      StringBuilder b = new StringBuilder();
      int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
      am.setStreamVolume(AudioManager.STREAM_MUSIC, 7, 0);
      boolean volume = max == 15 && am.getStreamVolume(AudioManager.STREAM_MUSIC) == 7 && am.getStreamMinVolume(AudioManager.STREAM_ALARM) == 1;
      am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0);
      boolean muted = am.isStreamMute(AudioManager.STREAM_MUSIC) && am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0;
      am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0);
      am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, 0);
      final boolean vol = volume && muted && am.getStreamVolume(AudioManager.STREAM_MUSIC) == 8
          && am.getStreamVolumeDb(AudioManager.STREAM_MUSIC, 15, 0) == 0f && am.getStreamVolumeDb(AudioManager.STREAM_MUSIC, 3, 0) == -40f;
      am.setStreamVolume(AudioManager.STREAM_MUSIC, max, 0);
      b.append(vol).append(' ');
      // focus: a transient request makes the holder lose focus for a while, and it gets it back
      final StringBuilder focus = new StringBuilder();
      AudioManager.OnAudioFocusChangeListener a = c -> focus.append("a").append(c).append(' ');
      AudioFocusRequestHolder.run(am, a, focus);
      boolean devices = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).length == 1
          && am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)[0].getType() == android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
          && am.getDevices(AudioManager.GET_DEVICES_INPUTS).length == (t.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_MICROPHONE) ? 1 : 0)
          && am.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE) != null;
      int s1 = am.generateAudioSessionId(), s2 = am.generateAudioSessionId();
      am.setParameters("a2w_test=1;other=x");
      boolean params = s2 > s1 && "a2w_test=1".equals(am.getParameters("a2w_test")) && "".equals(am.getParameters("unknown"));
      b.append(devices).append(params);
      new android.os.Handler().postDelayed(() -> t.check("AudioManager: stream volumes, mute, volume curve, audio focus, devices, parameters",
          vol && devices && params && "a-2 a1 ".equals(focus.toString()), b + " " + focus), 300);
    } catch (Throwable e) { t.check("AudioManager", false, String.valueOf(e)); }
  }
  /** (a second focus owner) */
  static final class AudioFocusRequestHolder {
    static void run(AudioManager am, AudioManager.OnAudioFocusChangeListener a, StringBuilder focus) {
      am.requestAudioFocus(a, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN);
      android.media.AudioFocusRequest r = new android.media.AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
          .setOnAudioFocusChangeListener(c -> focus.append("b").append(c).append(' ')).build();
      am.requestAudioFocus(r);
      am.abandonAudioFocusRequest(r);
      am.abandonAudioFocus(a);
    }
  }

  /** a short silent WAV, played with MediaPlayer: prepareAsync, duration, start, completion */
  static void mediaPlayer(MainActivity t) {
    try {
      int rate = 8000, n = 800;
      java.nio.ByteBuffer w = java.nio.ByteBuffer.allocate(44 + n * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
      w.put("RIFF".getBytes()).putInt(36 + n * 2).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 1).putShort((short) 1).putInt(rate)
          .putInt(rate * 2).putShort((short) 2).putShort((short) 16).put("data".getBytes()).putInt(n * 2);
      java.io.File f = new java.io.File(t.getCacheDir(), "silence.wav");
      java.io.FileOutputStream out = new java.io.FileOutputStream(f);
      out.write(w.array());
      out.close();
      android.media.MediaPlayer mp = new android.media.MediaPlayer();
      StringBuilder log = new StringBuilder();
      boolean twice = false;
      mp.setDataSource(f.getPath());
      try { mp.setDataSource(f.getPath()); } catch (IllegalStateException e) { twice = true; }
      final boolean stateCheck = twice;
      mp.setOnPreparedListener(p -> { log.append("prepared:").append(p.getDuration()).append(' '); p.start(); log.append(p.isPlaying() ? "playing " : "idle "); });
      mp.setOnCompletionListener(p -> {
        log.append("completed");
        boolean ok = stateCheck && log.toString().startsWith("prepared:100 playing") && p.getTrackInfo().length == 1
            && p.getPlaybackParams().getSpeed() == 1f && p.getMetrics().getLong(android.media.MediaPlayer.MetricsConstants.DURATION) == 100;
        p.release();
        t.check("MediaPlayer: prepareAsync, duration, start, completion, track info, metrics", ok, log.toString());
      });
      mp.prepareAsync();
      new android.os.Handler().postDelayed(() -> { if (!log.toString().contains("completed")) t.check("MediaPlayer", false, "no completion: " + log); }, 8000);
    } catch (Throwable e) { t.check("MediaPlayer", false, String.valueOf(e)); }
  }

  /** node infos of attached views, the app's direct connection (children, text search, actions), parcels, events */
  static void accessibility(MainActivity t) {
    android.view.ViewGroup content = (android.view.ViewGroup) t.findViewById(android.R.id.content);
    android.widget.LinearLayout box = new android.widget.LinearLayout(t);
    try {
      StringBuilder b = new StringBuilder();
      android.widget.TextView label = new android.widget.TextView(t);
      label.setText("Hello Accessibility");
      final int[] clicks = {0};
      android.widget.Button button = new android.widget.Button(t);
      button.setText("Press");
      button.setOnClickListener(v -> clicks[0]++);
      android.widget.CheckBox check = new android.widget.CheckBox(t);
      check.setChecked(true);
      android.view.View plain = new android.view.View(t);   // not important: no node
      android.widget.ImageView image = new android.widget.ImageView(t);
      image.setContentDescription("Logo picture");
      box.addView(label); box.addView(button); box.addView(check); box.addView(plain); box.addView(image);
      content.addView(box, new android.widget.FrameLayout.LayoutParams(400, 300));
      android.view.accessibility.AccessibilityNodeInfo root = box.createAccessibilityNodeInfo();
      boolean unsealed = false;
      try { root.getChild(0); } catch (IllegalStateException e) { unsealed = true; }
      b.append(root.getChildCount()).append(unsealed).append(' ');
      root.setQueryFromAppProcessEnabled(box, true);
      android.view.accessibility.AccessibilityNodeInfo c0 = root.getChild(0), c1 = root.getChild(1), c2 = root.getChild(2);
      boolean nodes = c0 != null && "Hello Accessibility".contentEquals(c0.getText()) && c0.getClassName().equals("android.widget.TextView")
          && c1.isClickable() && c1.getActionList().contains(android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
          && c2.isCheckable() && c2.isChecked() && root.getChild(3).getContentDescription().toString().equals("Logo picture");
      b.append(nodes).append(' ');
      java.util.List<android.view.accessibility.AccessibilityNodeInfo> found = root.findAccessibilityNodeInfosByText("hello");
      java.util.List<android.view.accessibility.AccessibilityNodeInfo> logo = root.findAccessibilityNodeInfosByText("LOGO");
      boolean search = found.size() == 1 && found.get(0).getText().toString().startsWith("Hello") && logo.size() == 1;
      b.append(search).append(' ');
      boolean action = c1.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK) && clicks[0] == 1;
      android.view.accessibility.AccessibilityNodeInfo parent = c1.getParent();
      action = action && parent != null && parent.getChildCount() == 4;
      b.append(action).append(' ');
      // parcel round trip
      android.view.accessibility.AccessibilityNodeInfo n = new android.view.accessibility.AccessibilityNodeInfo();
      n.setText("parcel"); n.setClassName("x.Y"); n.setCheckable(true); n.setChecked(true); n.setHeading(true);
      n.addAction(new android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction(0x7f010001, "custom"));
      n.setRangeInfo(android.view.accessibility.AccessibilityNodeInfo.RangeInfo.obtain(android.view.accessibility.AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_FLOAT, 0, 1, 0.5f));
      android.os.Parcel p = android.os.Parcel.obtain();
      n.writeToParcel(p, 0);
      p.setDataPosition(0);
      android.view.accessibility.AccessibilityNodeInfo back = android.view.accessibility.AccessibilityNodeInfo.CREATOR.createFromParcel(p);
      p.recycle();
      boolean parcel = back.equals(n) && "parcel".contentEquals(back.getText()) && back.isChecked() && back.isHeading()
          && back.getActionList().get(0).getLabel().toString().equals("custom") && back.getRangeInfo().getCurrent() == 0.5f;
      b.append(parcel).append(' ');
      // events and the manager
      android.view.accessibility.AccessibilityEvent e = android.view.accessibility.AccessibilityEvent.obtain(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_CLICKED);
      button.onInitializeAccessibilityEvent(e);
      e.getText().add("Press");
      android.view.accessibility.AccessibilityRecord r = android.view.accessibility.AccessibilityRecord.obtain();
      r.setItemCount(3);
      e.appendRecord(r);
      boolean events = e.getRecordCount() == 1 && e.getRecord(0).getItemCount() == 3 && "android.widget.Button".contentEquals(e.getClassName())
          && android.view.accessibility.AccessibilityEvent.eventTypeToString(e.getEventType()).equals("TYPE_VIEW_CLICKED");
      android.view.accessibility.AccessibilityManager am = (android.view.accessibility.AccessibilityManager) t.getSystemService(Context.ACCESSIBILITY_SERVICE);
      boolean off = false;
      try { am.sendAccessibilityEvent(e); } catch (IllegalStateException x) { off = true; }
      android.view.accessibility.CaptioningManager cm = (android.view.accessibility.CaptioningManager) t.getSystemService(Context.CAPTIONING_SERVICE);
      boolean manager = !am.isEnabled() && off && am.getRecommendedTimeoutMillis(5000, android.view.accessibility.AccessibilityManager.FLAG_CONTENT_TEXT) == 5000
          && !cm.isEnabled() && cm.getFontScale() == 1f && cm.getUserStyle().foregroundColor == android.graphics.Color.WHITE && cm.getUserStyle().hasWindowColor();
      b.append(events).append(manager);
      t.check("accessibility: node infos of views, direct connection queries and actions, parcels, events, manager", nodes && unsealed
          && root.getChildCount() == 4 && search && action && parcel && events && manager, b.toString());
    } catch (Throwable e) {
      t.check("accessibility", false, String.valueOf(e));
      android.util.Log.e("JNITEST", "accessibility", e);
    } finally {
      content.removeView(box);
    }
  }
}
