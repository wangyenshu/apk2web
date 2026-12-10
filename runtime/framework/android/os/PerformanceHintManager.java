// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.os;

public final class PerformanceHintManager {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PerformanceHintManager(a2w.Hidden hidden) { }
  public android.os.PerformanceHintManager.Session createHintSession(int[] tids, long initialTargetWorkDurationNanos) { java.util.Objects.requireNonNull(tids, "tids cannot be null");
    if (tids.length == 0) throw new IllegalArgumentException("thread id list can't be empty.");
    if (initialTargetWorkDurationNanos <= 0) throw new IllegalArgumentException("the hint target duration should be positive.");
    Session s = new Session((a2w.Hidden) null);
    s.mTids = tids.clone();
    s.mTarget = initialTargetWorkDurationNanos;
    return s; }
  public long getPreferredUpdateRateNanos() { return 16_666_667L; }

    public static class Session implements java.io.Closeable {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Session(a2w.Hidden hidden) { }
    int[] mTids;
    long mTarget;
    boolean mClosed, mPowerEfficient;
    private void live() { if (mClosed) throw new IllegalStateException("This session is closed"); }
    public void close() { mClosed = true; }
    @Override protected void finalize() throws Throwable { try { close(); } finally { super.finalize(); } }
    public void reportActualWorkDuration(long actualDurationNanos) { if (actualDurationNanos <= 0) throw new IllegalArgumentException("the actual duration should be positive."); live(); }
    public void reportActualWorkDuration(android.os.WorkDuration workDuration) { java.util.Objects.requireNonNull(workDuration); live(); }
    public void setPreferPowerEfficiency(boolean enabled) { live(); mPowerEfficient = enabled; }
    public void setThreads(int[] tids) { live(); if (tids == null || tids.length == 0) throw new IllegalArgumentException("Thread id list must not be empty."); mTids = tids.clone(); }
    public void updateTargetWorkDuration(long targetDurationNanos) { if (targetDurationNanos <= 0) throw new IllegalArgumentException("the hint target duration should be positive."); live(); mTarget = targetDurationNanos; }
  }
}
