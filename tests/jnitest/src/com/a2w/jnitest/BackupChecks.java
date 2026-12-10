package com.a2w.jnitest;

import android.app.Instrumentation;
import android.app.UiAutomation;
import android.app.backup.BackupManager;
import android.app.backup.RestoreObserver;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/** Backup: the app's agent through bmgr (key/value backups, incremental state, restore into live preferences), Auto Backup's full backup and restore. */
final class BackupChecks {
  private BackupChecks() {}

  static void run(MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean pass;
      try {
        pass = checks(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "backup", e);
        b.append(' ').append(e);
        pass = false;
      }
      final boolean ok = pass;
      t.runOnUiThread(() -> t.check("Backup: agent, key/value backup and restore, full backup", ok, b.toString()));
    }).start();
  }

  static void write(File f, String s) throws Exception {
    try (FileOutputStream out = new FileOutputStream(f)) { out.write(s.getBytes(StandardCharsets.UTF_8)); }
  }
  static String read(File f) throws Exception {
    try (FileInputStream in = new FileInputStream(f)) {
      java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[256];
      for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n);
      return o.toString("UTF-8");
    }
  }

  static boolean checks(MainActivity t, StringBuilder b) throws Exception {
    UiAutomation ui = new Instrumentation().getUiAutomation();
    String pkg = t.getPackageName();
    String transport = "com.android.localtransport/.LocalTransport";
    DisplayChecks.shell(ui, "bmgr wipe " + transport + " " + pkg);

    // ---- the service: enabling, the transport
    String en = DisplayChecks.shell(ui, "bmgr enable true");
    String state = DisplayChecks.shell(ui, "bmgr enabled");
    String transports = DisplayChecks.shell(ui, "bmgr list transports");
    String noSets = DisplayChecks.shell(ui, "bmgr list sets");
    boolean service = en.contains("now enabled") && state.contains("currently enabled") && transports.contains(transport)
        && noSets.contains("No restore sets");
    b.append(service ? " service" : " service?[" + en + "|" + state + "|" + transports + "|" + noSets + "]");

    // ---- the public API: requestRestore no longer restores (Android P), no ancestral user
    BackupManager bm = new BackupManager(t);
    int rr = bm.requestRestore(new RestoreObserver() {});
    boolean api = rr != 0 && bm.getUserForAncestralSerialNumber(12345L) == null;
    b.append(api ? " api" : " api?" + rr);

    // ---- a key/value backup: the agent's helpers (preferences, a file, a counter of its own)
    SharedPreferences sp = t.getSharedPreferences(TestBackupAgent.PREFS, 0);
    sp.edit().putString("k", "v1").putInt("n", 7).commit();
    File f = new File(t.getFilesDir(), TestBackupAgent.FILE);
    write(f, "first");
    TestBackupAgent.counter = 5;
    bm.dataChanged();
    String out = DisplayChecks.shell(ui, "bmgr backupnow " + pkg);
    boolean kv = out.contains("Package " + pkg + " with result: Success") && out.contains("Backup finished with result: Success")
        && TestBackupAgent.created >= 1 && TestBackupAgent.backups == 1 && TestBackupAgent.wroteCounter == 1;
    b.append(kv ? " kv" : " kv?[" + out + "]" + TestBackupAgent.created + "/" + TestBackupAgent.backups + "/" + TestBackupAgent.wroteCounter);

    // ---- again with nothing changed: the old state keeps the counter from being sent
    String out2 = DisplayChecks.shell(ui, "bmgr backupnow " + pkg);
    boolean incremental = out2.contains("with result: Success") && TestBackupAgent.backups == 2 && TestBackupAgent.wroteCounter == 1;
    b.append(incremental ? " incremental" : " incremental?[" + out2 + "]" + TestBackupAgent.backups + "/" + TestBackupAgent.wroteCounter);

    // ---- a restore: the live preferences, the file and the counter come back
    sp.edit().putString("k", "v2").remove("n").commit();
    write(f, "second");
    TestBackupAgent.counter = 9;
    String sets = DisplayChecks.shell(ui, "bmgr list sets");
    String r = DisplayChecks.shell(ui, "bmgr restore " + pkg);
    boolean restore = sets.contains("1 : flash") && r.contains("restoreStarting: 1 packages") && r.contains("restoreFinished: 0")
        && TestBackupAgent.restores == 1 && TestBackupAgent.restoreFinished == 1 && "v1".equals(sp.getString("k", null))
        && sp.getInt("n", 0) == 7 && "first".equals(read(f)) && TestBackupAgent.restoredCounter == 5;
    b.append(restore ? " restore" : " restore?[" + sets + "|" + r + "]" + TestBackupAgent.restores + "/" + TestBackupAgent.restoreFinished
        + "/" + sp.getString("k", null) + "/" + sp.getInt("n", 0) + "/" + read(f) + "/" + TestBackupAgent.restoredCounter);

    // ---- Auto Backup (android:fullBackupOnly): the rules' files in a full backup, restored through onRestoreFile
    ApplicationInfo ai = t.getApplicationInfo();
    ai.flags |= ApplicationInfo.FLAG_FULL_BACKUP_ONLY;
    boolean full;
    try {
      sp.edit().putString("k", "full").commit();
      write(f, "full data");
      String fo = DisplayChecks.shell(ui, "bmgr backupnow " + pkg);
      sp.edit().putString("k", "changed").commit();
      write(f, "changed");
      String fr = DisplayChecks.shell(ui, "bmgr restore " + pkg);
      String names;
      synchronized (TestBackupAgent.keys) { names = TestBackupAgent.keys.toString(); }
      full = fo.contains("with result: Success") && TestBackupAgent.fullBackups == 2 /* measured, then written */ && fr.contains("restoreFinished: 0")
          && names.contains(TestBackupAgent.FILE) && names.contains(TestBackupAgent.PREFS + ".xml") && TestBackupAgent.restoreFinished == 2
          && "full".equals(sp.getString("k", null)) && "full data".equals(read(f));
      b.append(full ? " full" : " full?[" + fo + "|" + fr + "|" + names + "]" + TestBackupAgent.fullBackups + "/" + TestBackupAgent.restoreFinished
          + "/" + sp.getString("k", null) + "/" + read(f));
    } finally {
      ai.flags &= ~ApplicationInfo.FLAG_FULL_BACKUP_ONLY;
    }

    // ---- wiping the transport's data, disabling
    DisplayChecks.shell(ui, "bmgr wipe " + transport + " " + pkg);
    String after = DisplayChecks.shell(ui, "bmgr list sets");
    String off = DisplayChecks.shell(ui, "bmgr enable false");
    String refused = DisplayChecks.shell(ui, "bmgr backupnow " + pkg);
    boolean wipe = after.contains("No restore sets") && off.contains("now disabled") && refused.contains("Backup is not allowed");
    b.append(wipe ? " wipe" : " wipe?[" + after + "|" + off + "|" + refused + "]");
    return service && api && kv && incremental && restore && full && wipe;
  }
}
