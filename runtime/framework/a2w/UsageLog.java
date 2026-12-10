package a2w;

import android.app.usage.UsageEvents;
import java.util.ArrayList;
import java.util.List;

/** The app's own usage events (activities resumed, paused, stopped, destroyed), for UsageStatsManager. Not API. */
public final class UsageLog {
  private UsageLog() {}
  private static final ArrayList<UsageEvents.Event> EVENTS = new ArrayList<>();
  private static final int LIMIT = 10000;

  public static void activity(android.app.Activity a, int type) {
    UsageEvents.Event e = new UsageEvents.Event(type, System.currentTimeMillis());
    e.mPackage = a.getPackageName();
    e.mClass = a.getClass().getName();
    e.mInstanceId = System.identityHashCode(a);
    e.mBucketAndReason = 10 << 16;   // STANDBY_BUCKET_ACTIVE
    synchronized (EVENTS) {
      if (EVENTS.size() == LIMIT) EVENTS.remove(0);
      EVENTS.add(e);
    }
  }

  /** the events in [begin, end) */
  public static List<UsageEvents.Event> between(long begin, long end) {
    ArrayList<UsageEvents.Event> out = new ArrayList<>();
    synchronized (EVENTS) {
      for (UsageEvents.Event e : EVENTS) if (e.mTimeStamp >= begin && e.mTimeStamp < end) out.add(e);
    }
    return out;
  }
}
