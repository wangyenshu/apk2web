// From the Android SDK's declaration (tools/genapi.sh), moved here so the runtime can create it as a system service;
// members marked @a2w.NotImplemented are stubs.
package android.os.health;

public class SystemHealthManager {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SystemHealthManager(a2w.Hidden hidden) { }
  public void getPowerMonitorReadings(java.util.List<android.os.PowerMonitor> powerMonitors, java.util.concurrent.Executor executor, android.os.OutcomeReceiver<android.os.PowerMonitorReadings, java.lang.RuntimeException> onResult) { android.os.PowerMonitor[] none = new android.os.PowerMonitor[0];
    android.os.PowerMonitorReadings r = new android.os.PowerMonitorReadings(none, new long[0], new long[0]);
    executor.execute(() -> onResult.onResult(r)); }
  public void getSupportedPowerMonitors(java.util.concurrent.Executor executor, java.util.function.Consumer<java.util.List<android.os.PowerMonitor>> onResult) { executor.execute(() -> onResult.accept(java.util.Collections.emptyList())); }
  public android.os.health.HealthStats takeMyUidSnapshot() { return takeUidSnapshot(android.os.Process.myUid()); }
  /**
   * BatteryStatsService's snapshot, through a parcel as from the service: the app's uid has its times since it started
   * (on battery: the page is never charging as far as the stats go), its CPU time and its process; another uid needs
   * BATTERY_STATS and has nothing recorded (no other app runs here).
   */
  public android.os.health.HealthStats takeUidSnapshot(int uid) {
    if (uid != android.os.Process.myUid()) {
      a2w.ActivityThread.baseContext().enforceCallingOrSelfPermission(android.Manifest.permission.BATTERY_STATS, null);
      return new HealthStatsParceler(new HealthStatsWriter(UidHealthStats.CONSTANTS)).getHealthStats();
    }
    long realtime = android.os.SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime();
    long uptime = android.os.SystemClock.uptimeMillis() - android.os.Process.getStartUptimeMillis();
    long cpu = android.os.Process.getElapsedCpuTime();
    HealthStatsWriter w = new HealthStatsWriter(UidHealthStats.CONSTANTS);
    w.addMeasurement(UidHealthStats.MEASUREMENT_REALTIME_BATTERY_MS, realtime);
    w.addMeasurement(UidHealthStats.MEASUREMENT_UPTIME_BATTERY_MS, uptime);
    w.addMeasurement(UidHealthStats.MEASUREMENT_REALTIME_SCREEN_OFF_BATTERY_MS, 0);
    w.addMeasurement(UidHealthStats.MEASUREMENT_UPTIME_SCREEN_OFF_BATTERY_MS, 0);
    w.addMeasurement(UidHealthStats.MEASUREMENT_USER_CPU_TIME_MS, cpu);
    w.addMeasurement(UidHealthStats.MEASUREMENT_SYSTEM_CPU_TIME_MS, 0);
    HealthStatsWriter proc = new HealthStatsWriter(ProcessHealthStats.CONSTANTS);
    proc.addMeasurement(ProcessHealthStats.MEASUREMENT_USER_TIME_MS, cpu);
    proc.addMeasurement(ProcessHealthStats.MEASUREMENT_SYSTEM_TIME_MS, 0);
    proc.addMeasurement(ProcessHealthStats.MEASUREMENT_STARTS_COUNT, 1);
    proc.addMeasurement(ProcessHealthStats.MEASUREMENT_CRASHES_COUNT, 0);
    proc.addMeasurement(ProcessHealthStats.MEASUREMENT_ANR_COUNT, 0);
    proc.addMeasurement(ProcessHealthStats.MEASUREMENT_FOREGROUND_MS, a2w.Power.visible() ? realtime : 0);
    w.addStats(UidHealthStats.STATS_PROCESSES, android.app.Application.getProcessName(), proc);
    HealthStatsWriter pkg = new HealthStatsWriter(PackageHealthStats.CONSTANTS);
    w.addStats(UidHealthStats.STATS_PACKAGES, a2w.ActivityThread.baseContext().getPackageName(), pkg);
    return new HealthStatsParceler(w).getHealthStats();
  }
  public android.os.health.HealthStats[] takeUidSnapshots(int[] uids) {
    android.os.health.HealthStats[] out = new android.os.health.HealthStats[uids.length];
    for (int i = 0; i < uids.length; i++) out[i] = takeUidSnapshot(uids[i]);
    return out;
  }
}
