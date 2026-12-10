package android.os;

public final class SystemClock {
  private static final long start = System.currentTimeMillis();
  private SystemClock() {}
  public static long uptimeMillis() { return (long) a2w.Host.now(); }
  public static long elapsedRealtime() { return (long) a2w.Host.now(); }
  /** the same clock in nanoseconds (sensor event and location timestamps use it) */
  public static long elapsedRealtimeNanos() { return (long) (a2w.Host.now() * 1e6); }
  public static long uptimeNanos() { return (long) (a2w.Host.now() * 1e6); }
  public static long currentThreadTimeMillis() { return (long) a2w.Host.now(); }
  public static void sleep(long ms) { try { Thread.sleep(ms); } catch (InterruptedException e) {} }
  public static boolean setCurrentTimeMillis(long m) { return false; }
  /** a clock of network time: the page's wall clock, which the browser keeps synchronized */
  public static java.time.Clock currentNetworkTimeClock() { return java.time.Clock.systemUTC(); }
  /** no satellite fix reaches the page: there is no GNSS time */
  public static java.time.Clock currentGnssTimeClock() { throw new java.time.DateTimeException("Gnss based time is not available."); }
}
