// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.os;

public final class ProfilingManager {
  public static final int PROFILING_TYPE_HEAP_PROFILE = 2;
  public static final int PROFILING_TYPE_JAVA_HEAP_DUMP = 1;
  public static final int PROFILING_TYPE_STACK_SAMPLING = 3;
  public static final int PROFILING_TYPE_SYSTEM_TRACE = 4;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ProfilingManager(a2w.Hidden hidden) { }
  private final java.util.LinkedHashMap<java.util.function.Consumer<ProfilingResult>, java.util.concurrent.Executor> mGlobal = new java.util.LinkedHashMap<>();
  private void deliver(ProfilingResult r, java.util.concurrent.Executor executor, java.util.function.Consumer<ProfilingResult> listener) {
    if (executor != null && listener != null) executor.execute(() -> listener.accept(r));
    java.util.ArrayList<java.util.Map.Entry<java.util.function.Consumer<ProfilingResult>, java.util.concurrent.Executor>> all;
    synchronized (mGlobal) { all = new java.util.ArrayList<>(mGlobal.entrySet()); }
    for (java.util.Map.Entry<java.util.function.Consumer<ProfilingResult>, java.util.concurrent.Executor> e : all) {
      if (e.getKey() != listener) e.getValue().execute(() -> e.getKey().accept(r));
    }
  }
  public void registerForAllProfilingResults(java.util.concurrent.Executor executor, java.util.function.Consumer<android.os.ProfilingResult> listener) { java.util.Objects.requireNonNull(executor);
    java.util.Objects.requireNonNull(listener);
    synchronized (mGlobal) { mGlobal.put(listener, executor); } }
  public void requestProfiling(int profilingType, android.os.Bundle parameters, java.lang.String tag, android.os.CancellationSignal cancellationSignal, java.util.concurrent.Executor executor, java.util.function.Consumer<android.os.ProfilingResult> listener) { if (profilingType < PROFILING_TYPE_JAVA_HEAP_DUMP || profilingType > PROFILING_TYPE_SYSTEM_TRACE) {
      deliver(new ProfilingResult(ProfilingResult.ERROR_FAILED_INVALID_REQUEST, null, tag, "Invalid request profiling type: " + profilingType), executor, listener);
      return;
    }
    // the page has no profiler service (perfetto, heapprofd)
    deliver(new ProfilingResult(ProfilingResult.ERROR_FAILED_EXECUTING, null, tag, "Profiling is not available"), executor, listener); }
  public void unregisterForAllProfilingResults(java.util.function.Consumer<android.os.ProfilingResult> listener) { synchronized (mGlobal) { if (listener == null) mGlobal.clear(); else mGlobal.remove(listener); } }
}
