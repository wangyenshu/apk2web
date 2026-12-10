package com.a2w.jnitest;

import android.app.admin.ConnectEvent;
import android.app.admin.DeviceAdminInfo;
import android.app.admin.DevicePolicyIdentifiers;
import android.app.admin.DevicePolicyManager;
import android.app.admin.DevicePolicyResourcesManager;
import android.app.admin.DnsEvent;
import android.app.admin.FreezePeriod;
import android.app.admin.NetworkEvent;
import android.app.admin.PreferentialNetworkServiceConfig;
import android.app.admin.SecurityLog;
import android.app.admin.SystemUpdateInfo;
import android.app.admin.SystemUpdatePolicy;
import android.app.admin.TargetUser;
import android.app.admin.UnsafeStateException;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.ColorDrawable;
import android.os.Parcel;
import android.os.Parcelable;
import android.os.UserManager;
import android.util.StringBuilderPrinter;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.time.MonthDay;
import java.util.Arrays;
import java.util.List;

/** Device admin data: DeviceAdminInfo from a receiver's metadata, update policies, security and network log events, resources. */
final class AdminChecks {
  private AdminChecks() {}

  static <T extends Parcelable> T roundTrip(T in, Parcelable.Creator<T> creator) {
    Parcel p = Parcel.obtain();
    try {
      in.writeToParcel(p, 0);
      p.setDataPosition(0);
      return creator.createFromParcel(p);
    } finally {
      p.recycle();
    }
  }

  /** a security log entry as the logger delivers it: a v4 header, the tag and a list of an int, a string and an int */
  static byte[] entry(int tag, long timeNanos, int first, String s, int n) {
    byte[] str = s.getBytes(StandardCharsets.UTF_8);
    int payload = 4 + 1 + 1 + (1 + 4) + (1 + 4 + str.length) + (1 + 4);
    ByteBuffer b = ByteBuffer.allocate(28 + payload).order(ByteOrder.nativeOrder());
    b.putShort((short) payload).putShort((short) 28).putInt(1234).putInt(1235).putInt((int) (timeNanos / 1_000_000_000L))
        .putInt((int) (timeNanos % 1_000_000_000L)).putInt(0).putInt(1000);
    b.putInt(tag).put((byte) 3).put((byte) 3).put((byte) 0).putInt(first).put((byte) 2).putInt(str.length).put(str).put((byte) 0).putInt(n);
    return b.array();
  }

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean pass;
    try {
      pass = checks(t, b);
    } catch (Throwable e) {
      android.util.Log.e("JNITEST", "admin", e);
      b.append(' ').append(e);
      pass = false;
    }
    t.check("Device admin info, update policies, security and network log events, policy resources", pass, b.toString());
  }

  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    // DeviceAdminInfo from the receiver's android.app.device_admin metadata
    PackageManager pm = t.getPackageManager();
    List<ResolveInfo> rs = pm.queryBroadcastReceivers(new Intent(android.app.admin.DeviceAdminReceiver.ACTION_DEVICE_ADMIN_ENABLED)
        .setPackage(t.getPackageName()), PackageManager.GET_META_DATA);
    DeviceAdminInfo info = new DeviceAdminInfo(t, rs.get(0));
    StringBuilder dump = new StringBuilder();
    info.dump(new StringBuilderPrinter(dump), "");
    boolean infoOk = info.usesPolicy(DeviceAdminInfo.USES_POLICY_FORCE_LOCK) && info.usesPolicy(DeviceAdminInfo.USES_POLICY_WIPE_DATA)
        && !info.usesPolicy(DeviceAdminInfo.USES_POLICY_DISABLE_CAMERA) && !info.isVisible() && info.supportsTransferOwnership()
        && "force-lock".equals(info.getTagForPolicy(DeviceAdminInfo.USES_POLICY_FORCE_LOCK))
        && info.getComponent().equals(new ComponentName(t, TestAdminReceiver.class)) && t.getPackageName().equals(info.getPackageName())
        && TestAdminReceiver.class.getName().equals(info.getReceiverName()) && "Test admin".contentEquals(info.loadLabel(pm))
        && info.getHeadlessDeviceOwnerMode() == DeviceAdminInfo.HEADLESS_DEVICE_OWNER_MODE_AFFILIATED
        && info.getActivityInfo().name.equals(TestAdminReceiver.class.getName()) && dump.toString().contains("Receiver:");
    DeviceAdminInfo info2 = roundTrip(info, DeviceAdminInfo.CREATOR);
    infoOk &= info2.usesPolicy(DeviceAdminInfo.USES_POLICY_LIMIT_PASSWORD) && info2.getComponent().equals(info.getComponent());
    b.append("info:").append(infoOk);

    // system update policies: windows, freeze periods and their validation
    SystemUpdatePolicy w = SystemUpdatePolicy.createWindowedInstallPolicy(60, 120);
    SystemUpdatePolicy w2 = roundTrip(w, SystemUpdatePolicy.CREATOR);
    boolean policyOk = w.getPolicyType() == SystemUpdatePolicy.TYPE_INSTALL_WINDOWED && w2.getInstallWindowStart() == 60 && w2.getInstallWindowEnd() == 120
        && SystemUpdatePolicy.createAutomaticInstallPolicy().getPolicyType() == SystemUpdatePolicy.TYPE_INSTALL_AUTOMATIC
        && SystemUpdatePolicy.createPostponeInstallPolicy().getPolicyType() == SystemUpdatePolicy.TYPE_POSTPONE
        && w.toString().contains("60");
    int code = -1;
    try {
      w.setFreezePeriods(Arrays.asList(new FreezePeriod(MonthDay.of(1, 1), MonthDay.of(1, 20)), new FreezePeriod(MonthDay.of(1, 10), MonthDay.of(1, 30))));
    } catch (SystemUpdatePolicy.ValidationFailedException e) {
      code = e.getErrorCode();
      policyOk &= roundTrip(e, SystemUpdatePolicy.ValidationFailedException.CREATOR).getErrorCode() == code;
    }
    w.setFreezePeriods(Arrays.asList(new FreezePeriod(MonthDay.of(12, 20), MonthDay.of(1, 5))));
    policyOk &= code == SystemUpdatePolicy.ValidationFailedException.ERROR_DUPLICATE_OR_OVERLAP && w.getFreezePeriods().size() == 1
        && roundTrip(w, SystemUpdatePolicy.CREATOR).getFreezePeriods().get(0).getStart().equals(MonthDay.of(12, 20));
    Parcel up = Parcel.obtain();
    up.writeLong(1000L);
    up.writeInt(SystemUpdateInfo.SECURITY_PATCH_STATE_TRUE);
    up.setDataPosition(0);
    SystemUpdateInfo sui = SystemUpdateInfo.CREATOR.createFromParcel(up);
    up.recycle();
    SystemUpdateInfo sui2 = roundTrip(sui, SystemUpdateInfo.CREATOR);
    policyOk &= sui.equals(sui2) && sui2.getReceivedTime() == 1000L && sui2.getSecurityPatchState() == SystemUpdateInfo.SECURITY_PATCH_STATE_TRUE
        && sui.hashCode() == sui2.hashCode() && sui.toString().contains("1000");
    b.append(" policy:").append(policyOk).append(code);

    // a security event from the logger's bytes
    long time = 1_700_000_000_123_456_789L;
    Parcel p = Parcel.obtain();
    p.writeLong(42);
    p.writeByteArray(entry(SecurityLog.TAG_KEY_GENERATED, time, 1, "alias", 7));
    p.setDataPosition(0);
    SecurityLog.SecurityEvent ev = SecurityLog.SecurityEvent.CREATOR.createFromParcel(p);
    p.recycle();
    Object[] data = (Object[]) ev.getData();
    SecurityLog.SecurityEvent ev2 = roundTrip(ev, SecurityLog.SecurityEvent.CREATOR);
    boolean secOk = ev.getId() == 42 && ev.getTag() == SecurityLog.TAG_KEY_GENERATED && ev.getTimeNanos() == time
        && Integer.valueOf(1).equals(data[0]) && "alias".equals(data[1]) && Integer.valueOf(7).equals(data[2]) && ev.getLogLevel() == SecurityLog.LEVEL_INFO
        && ev.equals(ev2) && ev.hashCode() == ev2.hashCode();
    b.append(" security:").append(secOk).append(ev.getId()).append(',').append(ev.getTag()).append(',').append(ev.getTimeNanos()).append(',')
        .append(Arrays.deepToString(data)).append(',').append(ev.getLogLevel()).append(',').append(ev.equals(ev2));

    // network log events from their parcels
    Parcel d = Parcel.obtain();
    d.writeInt(1);
    d.writeString("example.com");
    d.writeStringArray(new String[] {"192.0.2.1", "2001:db8::1"});
    d.writeInt(3);
    d.writeString("com.example");
    d.writeLong(5000);
    d.writeLong(9);
    d.setDataPosition(0);
    NetworkEvent ne = NetworkEvent.CREATOR.createFromParcel(d);
    d.recycle();
    DnsEvent dns = (DnsEvent) ne;
    Parcel c = Parcel.obtain();
    c.writeInt(2);
    c.writeString("198.51.100.7");
    c.writeInt(443);
    c.writeString("com.example");
    c.writeLong(6000);
    c.writeLong(10);
    c.setDataPosition(0);
    ConnectEvent conn = (ConnectEvent) NetworkEvent.CREATOR.createFromParcel(c);
    c.recycle();
    boolean netOk = "example.com".equals(dns.getHostname()) && dns.getInetAddresses().size() == 2 && dns.getTotalResolvedAddressCount() == 3
        && dns.getInetAddresses().get(1).getHostAddress().equals("2001:db8::1") && dns.getId() == 9 && dns.getTimestamp() == 5000
        && "com.example".equals(dns.getPackageName()) && dns.toString().contains("example.com")
        && conn.getPort() == 443 && conn.getInetAddress().getHostAddress().equals("198.51.100.7") && conn.getId() == 10
        && roundTrip(conn, ConnectEvent.CREATOR).getPort() == 443 && roundTrip(dns, DnsEvent.CREATOR).getHostname().equals("example.com");
    b.append(" network:").append(netOk);

    // small classes: target users, unsafe states, identifiers, network service configs
    boolean small = TargetUser.LOCAL_USER.equals(TargetUser.LOCAL_USER) && !TargetUser.LOCAL_USER.equals(TargetUser.GLOBAL)
        && TargetUser.PARENT_USER.hashCode() != TargetUser.UNKNOWN_USER.hashCode()
        && ("userRestriction_" + UserManager.DISALLOW_CONFIG_WIFI).equals(DevicePolicyIdentifiers.getIdentifierForUserRestriction(UserManager.DISALLOW_CONFIG_WIFI));
    Parcel us = Parcel.obtain();
    us.writeInt(1);  // OPERATION_LOCK_NOW
    us.writeInt(DevicePolicyManager.OPERATION_SAFETY_REASON_DRIVING_DISTRACTION);
    us.setDataPosition(0);
    UnsafeStateException u = UnsafeStateException.CREATOR.createFromParcel(us);
    us.recycle();
    small &= u.getReasons().equals(Arrays.asList(DevicePolicyManager.OPERATION_SAFETY_REASON_DRIVING_DISTRACTION))
        && "DRIVING_DISTRACTION".equals(u.getMessage()) && roundTrip(u, UnsafeStateException.CREATOR).getReasons().equals(u.getReasons());
    PreferentialNetworkServiceConfig cfg = new PreferentialNetworkServiceConfig.Builder().setEnabled(true).setFallbackToDefaultConnectionAllowed(false)
        .setShouldBlockNonMatchingNetworks(true).build();
    small &= cfg.shouldBlockNonMatchingNetworks() && roundTrip(cfg, PreferentialNetworkServiceConfig.CREATOR).equals(cfg)
        && !new PreferentialNetworkServiceConfig.Builder().build().shouldBlockNonMatchingNetworks();
    b.append(" small:").append(small);

    // policy resources: nothing updated, so the defaults
    DevicePolicyManager dpm = t.getSystemService(DevicePolicyManager.class);
    DevicePolicyResourcesManager res = dpm.getResources();
    ColorDrawable red = new ColorDrawable(0xffff0000);
    boolean resOk = res.getDrawable("WORK_PROFILE_ICON", "SOLID_COLORED", () -> red) == red
        && res.getDrawable("WORK_PROFILE_ICON", "SOLID_COLORED", "LAUNCHER", () -> red) == red
        && "Work".equals(res.getString("Core.WORK_PROFILE_BADGE", () -> "Work"))
        && "Work 3".equals(res.getString("Core.X", () -> "Work 3", 3)) && dpm.getResources() == res;
    android.graphics.drawable.Icon icon = android.graphics.drawable.Icon.createWithResource(t, android.R.drawable.ic_lock_lock);
    resOk &= res.getDrawableAsIcon("WORK_PROFILE_ICON", "SOLID_COLORED", icon) == icon;
    b.append(" resources:").append(resOk);
    return infoOk && policyOk && secOk && netOk && small && resOk;
  }
}
