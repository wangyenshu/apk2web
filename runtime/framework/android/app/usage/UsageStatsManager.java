package android.app.usage;

/** android.app.usage.UsageStatsManager: the app's own activity events; no usage access to other apps' */
public final class UsageStatsManager {
  public static final java.lang.String EXTRA_EVENT_ACTION = "android.app.usage.extra.EVENT_ACTION";
  public static final java.lang.String EXTRA_EVENT_CATEGORY = "android.app.usage.extra.EVENT_CATEGORY";
  public static final int INTERVAL_BEST = 4;
  public static final int INTERVAL_DAILY = 0;
  public static final int INTERVAL_MONTHLY = 2;
  public static final int INTERVAL_WEEKLY = 1;
  public static final int INTERVAL_YEARLY = 3;
  public static final int STANDBY_BUCKET_ACTIVE = 10;
  public static final int STANDBY_BUCKET_FREQUENT = 30;
  public static final int STANDBY_BUCKET_RARE = 40;
  public static final int STANDBY_BUCKET_RESTRICTED = 45;
  public static final int STANDBY_BUCKET_WORKING_SET = 20;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public UsageStatsManager(a2w.Hidden hidden) { }

  /** the app is in use */
  public int getAppStandbyBucket() { return STANDBY_BUCKET_ACTIVE; }

  public boolean isAppInactive(String packageName) { return false; }

  // Without the usage access the user grants in settings, the device-wide queries answer nothing, as on Android.
  public java.util.Map<String, UsageStats> queryAndAggregateUsageStats(long beginTime, long endTime) { return new android.util.ArrayMap<>(); }

  public java.util.List<ConfigurationStats> queryConfigurations(int intervalType, long beginTime, long endTime) { return java.util.Collections.emptyList(); }

  public java.util.List<EventStats> queryEventStats(int intervalType, long beginTime, long endTime) { return java.util.Collections.emptyList(); }

  public UsageEvents queryEvents(long beginTime, long endTime) { return new UsageEvents(); }

  public UsageEvents queryEvents(UsageEventsQuery query) {
    java.util.Objects.requireNonNull(query, "query cannot be null");
    return new UsageEvents();
  }

  public java.util.List<UsageStats> queryUsageStats(int intervalType, long beginTime, long endTime) { return java.util.Collections.emptyList(); }

  /** the app's own activity events */
  public UsageEvents queryEventsForSelf(long beginTime, long endTime) { return new UsageEvents(a2w.UsageLog.between(beginTime, endTime)); }
}
