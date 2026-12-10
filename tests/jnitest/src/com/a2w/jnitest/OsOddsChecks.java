package com.a2w.jnitest;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.Person;
import android.content.AttributionSource;
import android.content.ContentProviderOperation;
import android.content.ContentProviderResult;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.RestrictionEntry;
import android.content.RestrictionsManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Message;
import android.os.Messenger;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import android.os.PerformanceHintManager;
import android.os.ProxyFileDescriptorCallback;
import android.os.RecoverySystem;
import android.os.ResultReceiver;
import android.os.TestLooperManager;
import android.os.VibrationAttributes;
import android.os.storage.StorageManager;
import android.text.Editable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.DisplayMetrics;
import android.util.EventLogTags;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.StringReader;
import java.security.SignatureException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Messages and messengers in parcels, the battery, hints, held loopers, proxy descriptors, batch operations and more. */
final class OsOddsChecks {
  private OsOddsChecks() {}

  static final String TITLE = "os and content odds: parcels, battery, held loopers, proxy fds, batch operations, restrictions, text watchers";

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok;
    try {
      // a message and its reply messenger through a parcel; a result receiver too
      Handler main = new Handler(android.os.Looper.getMainLooper());
      Messenger reply = new Messenger(main);
      Message m = Message.obtain(null, 7, 1, 2);
      m.replyTo = reply;
      m.getData().putString("k", "v");
      Parcel p = Parcel.obtain();
      m.writeToParcel(p, 0);
      int[] got = {0};
      new ResultReceiver(main) { @Override protected void onReceiveResult(int code, Bundle data) { got[0] = code; } }.writeToParcel(p, 0);
      p.setDataPosition(0);
      Message back = Message.CREATOR.createFromParcel(p);
      ResultReceiver rr = ResultReceiver.CREATOR.createFromParcel(p);
      p.recycle();
      rr.send(42, null);
      Message copy = new Message();
      copy.copyFrom(back);
      boolean parcels = back.what == 7 && back.arg2 == 2 && "v".equals(back.getData().getString("k")) && reply.equals(back.replyTo)
          && new Messenger(reply.getBinder()).getBinder() == reply.getBinder() && copy.arg1 == 1;
      b.append(" parcels=").append(parcels);

      // device facts: serial number for an old target, partitions, the battery and its sticky broadcast
      Intent battery = t.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
      BatteryManager bm = (BatteryManager) t.getSystemService(Context.BATTERY_SERVICE);
      int capacity = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
      boolean device = Build.getSerial().equals(Build.UNKNOWN) && Build.getFingerprintedPartitions().get(0).getName().equals(Build.Partition.PARTITION_NAME_SYSTEM)
          && battery != null && battery.getIntExtra(BatteryManager.EXTRA_SCALE, 0) == 100 && capacity >= 0 && capacity <= 100
          && bm.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) == Long.MIN_VALUE && Build.VERSION.RELEASE_OR_CODENAME != null;
      b.append(" device=").append(device);

      // hints, vibration attributes, a held looper
      PerformanceHintManager phm = (PerformanceHintManager) t.getSystemService(Context.PERFORMANCE_HINT_SERVICE);
      PerformanceHintManager.Session session = phm.createHintSession(new int[] {android.os.Process.myTid()}, 16_000_000L);
      session.reportActualWorkDuration(12_000_000L);
      session.close();
      String afterClose;
      try { session.updateTargetWorkDuration(10); afterClose = "taken"; } catch (IllegalStateException e) { afterClose = "refused"; }
      VibrationAttributes va = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM);
      HandlerThread ht = new HandlerThread("held");
      ht.start();
      TestLooperManager tlm = new android.app.Instrumentation().acquireLooperManager(ht.getLooper());
      boolean[] ran = {false};
      new Handler(ht.getLooper()).post(() -> ran[0] = true);
      Message next = tlm.next();
      boolean notYet = !ran[0];
      tlm.execute(next);
      tlm.release();
      ht.quitSafely();
      boolean hints = afterClose.equals("refused") && phm.getPreferredUpdateRateNanos() > 0 && va.getUsageClass() == VibrationAttributes.USAGE_CLASS_ALARM
          && !va.isFlagSet(VibrationAttributes.FLAG_BYPASS_INTERRUPTION_POLICY) && notYet && ran[0];
      b.append(" hints=").append(hints);

      // a proxy descriptor read through its callback; an unsigned OTA package
      byte[] content = "proxied bytes".getBytes("UTF-8");
      boolean[] released = {false};
      StorageManager sm = (StorageManager) t.getSystemService(Context.STORAGE_SERVICE);
      ParcelFileDescriptor pfd = sm.openProxyFileDescriptor(ParcelFileDescriptor.MODE_READ_ONLY, new ProxyFileDescriptorCallback() {
        @Override public long onGetSize() { return content.length; }
        @Override public int onRead(long offset, int size, byte[] data) { int n = Math.min(size, content.length - (int) offset); System.arraycopy(content, (int) offset, data, 0, n); return n; }
        @Override public void onRelease() { released[0] = true; }
      }, main);
      byte[] read = new byte[64];
      int n;
      try (FileInputStream in = new FileInputStream(pfd.getFileDescriptor())) { n = in.read(read); }
      pfd.close();
      File ota = new File(t.getCacheDir(), "ota.zip");
      try (FileOutputStream o = new FileOutputStream(ota)) { o.write(new byte[64]); }
      String verified;
      try { RecoverySystem.verifyPackage(ota, null, null); verified = "trusted"; } catch (SignatureException e) { verified = "unsigned"; }
      boolean files = n == content.length && new String(read, 0, n, "UTF-8").equals("proxied bytes") && verified.equals("unsigned");
      b.append(" files=").append(files);

      // batch operations: a call with extras, a back reference, a parcel
      ContentProviderOperation call = ContentProviderOperation.newCall(Uri.parse("content://x"), "method", "arg").withExtra("e", 1).build();
      ContentProviderOperation insert = ContentProviderOperation.newInsert(Uri.parse("content://x/items")).withValue("a", 1)
          .withValueBackReference("parent", 0).withExceptionAllowed(true).build();
      Parcel q = Parcel.obtain();
      insert.writeToParcel(q, 0);
      q.setDataPosition(0);
      ContentProviderOperation insert2 = ContentProviderOperation.CREATOR.createFromParcel(q);
      q.recycle();
      ContentProviderResult[] prior = {new ContentProviderResult(Uri.parse("content://x/items/9"))};
      boolean batch = call.isCall() && insert2.isInsert() && insert2.isExceptionAllowed()
          && insert2.resolveValueBackReferences(prior, 1).getAsLong("parent") == 9L
          && "Image".contentEquals(t.getContentResolver().getTypeInfo("image/png").getLabel());
      b.append(" batch=").append(batch);

      // restrictions, attribution, alarms, people, tags
      List<RestrictionEntry> entries = new ArrayList<>();
      entries.add(new RestrictionEntry("flag", true));
      entries.add(new RestrictionEntry("count", 3));
      Bundle restrictions = RestrictionsManager.convertRestrictionsToBundle(entries);
      AlarmManager am = (AlarmManager) t.getSystemService(Context.ALARM_SERVICE);
      PendingIntent pi = PendingIntent.getBroadcast(t, 0, new Intent("a2w.ALARM_CHECK"), PendingIntent.FLAG_IMMUTABLE);
      am.setAlarmClock(new AlarmManager.AlarmClockInfo(System.currentTimeMillis() + 3_600_000L, null), pi);
      AlarmManager.AlarmClockInfo nextClock = am.getNextAlarmClock();
      am.cancel(pi);
      Person person = new Person.Builder().setName("Ann").setKey("k1").build().toBuilder().setBot(true).build();
      EventLogTags tags = new EventLogTags(new BufferedReader(new StringReader("# comment\n42 answer (value|1)\n")));
      boolean misc = restrictions.getBoolean("flag") && restrictions.getInt("count") == 3
          && AttributionSource.myAttributionSource().getUid() == android.os.Process.myUid() && nextClock != null && am.getNextAlarmClock() == null
          && "Ann".contentEquals(person.getName()) && person.isBot() && tags.get(42).mName.equals("answer") && tags.get("answer").mTag == 42;
      b.append(" misc=").append(misc);

      // text: watchers hear edits (and the depth while they do), indexOf over a range, metrics
      SpannableStringBuilder ssb = new SpannableStringBuilder("hello");
      List<String> heard = new ArrayList<>();
      ssb.setSpan(new TextWatcher() {
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { heard.add("before " + start + " " + count + " " + after); }
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) { heard.add("on " + start + " " + before + " " + count + " depth " + ssb.getTextWatcherDepth()); }
        @Override public void afterTextChanged(Editable s) { heard.add("after " + s); }
      }, 0, ssb.length(), Spanned.SPAN_INCLUSIVE_INCLUSIVE);
      ssb.append(" world");
      DisplayMetrics dm = t.getResources().getDisplayMetrics(), dm2 = new DisplayMetrics();
      dm2.setTo(dm);
      boolean text = heard.size() == 3 && heard.get(0).equals("before 5 0 6") && heard.get(1).startsWith("on 5 0 6 depth 1") && heard.get(2).equals("after hello world")
          && TextUtils.indexOf("abcabc", "bc", 2, 6) == 4 && TextUtils.indexOf("abcabc", "bc", 2, 4) == -1 && TextUtils.lastIndexOf("abcabc", 'a', 1, 5) == 3
          && dm.equals(dm2) && DisplayMetrics.DENSITY_DEVICE_STABLE > 0;
      b.append(" text=").append(text);
      if (!text) b.append(' ').append(heard);
      ok = parcels && device && hints && files && batch && misc && text;
    } catch (Exception e) {
      android.util.Log.e("JNITEST", "os odds", e);
      ok = false;
      b.append(' ').append(e);
    }
    t.check(TITLE, ok, b.toString());
  }
}
