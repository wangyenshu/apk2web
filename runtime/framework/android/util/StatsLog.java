// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.util;

public final class StatsLog {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public StatsLog(a2w.Hidden hidden) { }
  public static boolean logBinaryPushStateChanged(java.lang.String trainName, long trainVersionCode, int options, int state, long[] experimentIds) { return false;   /* no statsd: nothing logged */ }
  public static boolean logEvent(int label) { return false; }
  public static boolean logStart(int label) { return false; }
  public static boolean logStop(int label) { return false; }
}
