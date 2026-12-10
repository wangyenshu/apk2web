package android.app;

import android.os.Handler;
import android.os.SystemClock;
import java.util.HashMap;

/** Alarms fire while the page is open (the device's AlarmManager keeps them across sleep; a browser tab can't). */
public class AlarmManager {
  public static final String ACTION_NEXT_ALARM_CLOCK_CHANGED = "android.app.action.NEXT_ALARM_CLOCK_CHANGED";
  public static final String ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED = "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED";
  public static final int RTC_WAKEUP = 0, RTC = 1, ELAPSED_REALTIME_WAKEUP = 2, ELAPSED_REALTIME = 3;
  public static final long INTERVAL_FIFTEEN_MINUTES = 900000L, INTERVAL_HALF_HOUR = 1800000L, INTERVAL_HOUR = 3600000L, INTERVAL_HALF_DAY = 43200000L, INTERVAL_DAY = 86400000L;
  public static final class AlarmClockInfo implements android.os.Parcelable {
    final long trigger; final PendingIntent show;
    public AlarmClockInfo(long triggerTime, PendingIntent showIntent) { trigger = triggerTime; show = showIntent; }
    public long getTriggerTime() { return trigger; }
    public PendingIntent getShowIntent() { return show; }
    public int describeContents() { return 0; }
    public void writeToParcel(android.os.Parcel p, int f) { p.writeLong(trigger); p.writeParcelable(show, f); }
    public static final android.os.Parcelable.Creator<AlarmClockInfo> CREATOR = new android.os.Parcelable.Creator<AlarmClockInfo>() {
      public AlarmClockInfo createFromParcel(android.os.Parcel in) { return new AlarmClockInfo(in.readLong(), in.readParcelable(PendingIntent.class.getClassLoader())); }
      public AlarmClockInfo[] newArray(int size) { return new AlarmClockInfo[size]; }
    };
  }
  public interface OnAlarmListener { void onAlarm(); }
  private static final HashMap<Object, Runnable> pending = new HashMap<>();
  private static Handler handler;
  private static Handler h() { if (handler == null) handler = new Handler(android.os.Looper.getMainLooper()); return handler; }

  private static long delay(int type, long at) {
    long now = type == RTC || type == RTC_WAKEUP ? System.currentTimeMillis() : SystemClock.elapsedRealtime();
    return Math.max(0, at - now);
  }
  private static void schedule(Object key, int type, long at, long interval, Runnable fire) {
    cancelKey(key);
    Runnable r = new Runnable() {
      long next = at;
      public void run() {
        if (interval > 0) { next += interval; h().postDelayed(this, delay(type, next)); } else pending.remove(key);
        try { fire.run(); } catch (Throwable t) { a2w.Host.uncaught(t); }
      }
    };
    pending.put(key, r);
    h().postDelayed(r, delay(type, at));
  }
  private static void cancelKey(Object key) { Runnable r = pending.remove(key); if (r != null) h().removeCallbacks(r); }
  private static Runnable sender(PendingIntent op) { return () -> { try { op.send(); } catch (PendingIntent.CanceledException e) { cancelKey(op); } }; }

  public void set(int type, long triggerAtMillis, PendingIntent op) { schedule(op, type, triggerAtMillis, 0, sender(op)); }
  /** a listener's alarm: it hears it on the target handler's thread (else the main one) */
  public void set(int type, long triggerAtMillis, String tag, OnAlarmListener l, Handler target) {
    java.util.Objects.requireNonNull(l);
    schedule(l, type, triggerAtMillis, 0, target == null ? l::onAlarm : () -> target.post(l::onAlarm));
  }
  public void setWindow(int type, long windowStartMillis, long windowLengthMillis, String tag, OnAlarmListener listener, Handler targetHandler) {
    set(type, windowStartMillis, tag, listener, targetHandler);
  }
  public void setWindow(int type, long windowStartMillis, long windowLengthMillis, String tag, java.util.concurrent.Executor executor, OnAlarmListener listener) {
    java.util.Objects.requireNonNull(executor);
    java.util.Objects.requireNonNull(listener);
    schedule(listener, type, windowStartMillis, 0, () -> executor.execute(listener::onAlarm));
  }
  /** every alarm the app set */
  public void cancelAll() {
    for (Object key : new java.util.ArrayList<>(pending.keySet())) cancelKey(key);
    sNextClock = null;
  }
  public void setExact(int type, long triggerAtMillis, PendingIntent op) { set(type, triggerAtMillis, op); }
  public void setExact(int type, long triggerAtMillis, String tag, OnAlarmListener l, Handler target) { set(type, triggerAtMillis, tag, l, target); }
  public void setAndAllowWhileIdle(int type, long triggerAtMillis, PendingIntent op) { set(type, triggerAtMillis, op); }
  public void setExactAndAllowWhileIdle(int type, long triggerAtMillis, PendingIntent op) { set(type, triggerAtMillis, op); }
  public void setWindow(int type, long start, long length, PendingIntent op) { set(type, start, op); }
  private static AlarmClockInfo sNextClock;
  private static PendingIntent sNextClockOp;
  public void setAlarmClock(AlarmClockInfo info, PendingIntent op) {
    sNextClock = info;
    sNextClockOp = op;
    schedule(op, RTC_WAKEUP, info.getTriggerTime(), 0, () -> { if (sNextClockOp == op) sNextClock = null; sender(op).run(); });
  }
  public void setRepeating(int type, long trigger, long interval, PendingIntent op) { schedule(op, type, trigger, Math.max(interval, 1000), sender(op)); }
  public void setInexactRepeating(int type, long trigger, long interval, PendingIntent op) { setRepeating(type, trigger, interval, op); }
  public void cancel(PendingIntent op) { cancelKey(op); if (op == sNextClockOp) { sNextClock = null; sNextClockOp = null; } }
  public void cancel(OnAlarmListener l) { cancelKey(l); }
  public boolean canScheduleExactAlarms() { return true; }
  /** the app's alarm clock set to go off next */
  public AlarmClockInfo getNextAlarmClock() { return sNextClock; }
  public void setTime(long m) {}
  public void setTimeZone(String tz) {}
}
