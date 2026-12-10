package com.a2w.jnitest;

import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.app.usage.StorageStats;
import android.app.usage.StorageStatsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.os.StatFs;
import android.os.storage.StorageManager;
import java.io.File;
import java.io.FileOutputStream;

/** android.app.usage: the app's own usage events, storage and network statistics */
final class UsageChecks {
  private UsageChecks() {}

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok;
    try {
      UsageStatsManager usm = (UsageStatsManager) t.getSystemService(Context.USAGE_STATS_SERVICE);
      long now = System.currentTimeMillis();
      UsageEvents ev = usm.queryEventsForSelf(now - 3600_000, now + 1000);
      UsageEvents.Event e = new UsageEvents.Event();
      int resumed = 0;
      while (ev.getNextEvent(e)) {
        if (e.getEventType() == UsageEvents.Event.ACTIVITY_RESUMED && e.getClassName().equals(MainActivity.class.getName())
            && e.getPackageName().equals(t.getPackageName())) resumed++;
      }
      boolean usage = resumed >= 1 && usm.getAppStandbyBucket() == UsageStatsManager.STANDBY_BUCKET_ACTIVE
          && usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, 0, now).isEmpty() && !usm.queryEvents(0, now).hasNextEvent();
      b.append("usage=").append(usage).append(usage ? "" : "(" + resumed + ")");

      File f = new File(t.getCacheDir(), "usage-check.bin");
      FileOutputStream os = new FileOutputStream(f);
      os.write(new byte[5000]);
      os.close();
      StorageStatsManager ssm = (StorageStatsManager) t.getSystemService(Context.STORAGE_STATS_SERVICE);
      StorageStats st = ssm.queryStatsForPackage(StorageManager.UUID_DEFAULT, t.getPackageName(), android.os.Process.myUserHandle());
      String other;
      try {
        ssm.queryStatsForUid(StorageManager.UUID_DEFAULT, 1000);
        other = "answered";
      } catch (SecurityException x) {
        other = "denied";
      }
      boolean storage = st.getCacheBytes() >= 5000 && st.getDataBytes() >= st.getCacheBytes() && "denied".equals(other)
          && ssm.getTotalBytes(StorageManager.UUID_DEFAULT) == new StatFs(t.getFilesDir().getPath()).getTotalBytes()
          && ssm.getFreeBytes(StorageManager.UUID_DEFAULT) > 0;
      f.delete();
      b.append(" storage=").append(storage).append(storage ? "" : "(" + st.getCacheBytes() + "," + st.getDataBytes() + "," + other + ")");

      NetworkStatsManager nsm = (NetworkStatsManager) t.getSystemService(Context.NETWORK_STATS_SERVICE);
      NetworkStats.Bucket device = nsm.querySummaryForDevice(android.net.ConnectivityManager.TYPE_WIFI, null, 0, now + 1000);
      NetworkStats none = nsm.queryDetailsForUid(android.net.ConnectivityManager.TYPE_WIFI, null, 0, now, 1000);
      boolean network = device != null && device.getUid() == NetworkStats.Bucket.UID_ALL && device.getRxBytes() >= 0
          && device.getEndTimeStamp() == now + 1000 && !none.hasNextBucket();
      none.close();
      b.append(" network=").append(network);
      ok = usage && storage && network;
    } catch (Exception x) {
      android.util.Log.e("JNITEST", "usage", x);
      ok = false;
      b.append(' ').append(x);
    }
    t.check("android.app.usage: own usage events, storage and network statistics", ok, b.toString());
  }
}
