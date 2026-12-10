package android.os;

import java.util.HashMap;
import java.util.Map;
import org.teavm.jso.JSBody;

/**
 * Debugging hooks as in a release build of an app: no debugger, method tracing or heap dumps; allocation counters at
 * zero (counting is ART's and not available); memory figures from the page's JavaScript heap where the browser
 * reports it (performance.memory), else typical figures.
 */
public final class Debug {
  public static final int SHOW_CLASSLOADER = 2;
  public static final int SHOW_FULL_DETAIL = 1;
  public static final int SHOW_INITIALIZED = 4;
  public static final int TRACE_COUNT_ALLOCS = 1;
  private Debug() {}

  @JSBody(params = "which", script = "return HW.memory(which);")
  private static native double jsHeap(int which);
  /** the JavaScript heap in use, in kB (-1: not reported) */
  static int heapUsedKb() { double d = jsHeap(0); return d < 0 ? -1 : (int) (d / 1024); }

  public static class MemoryInfo implements Parcelable {
    public int dalvikPss, dalvikPrivateDirty, dalvikSharedDirty, nativePss, nativePrivateDirty, nativeSharedDirty, otherPss, otherPrivateDirty,
        otherSharedDirty;
    public int dalvikSwappablePss, nativeSwappablePss, otherSwappablePss, dalvikPrivateClean, nativePrivateClean, otherPrivateClean,
        dalvikSharedClean, nativeSharedClean, otherSharedClean, dalvikSwappedOut, nativeSwappedOut, otherSwappedOut;
    private static final String[] OTHER_LABELS = {"Dalvik Other", "Stack", "Cursor", "Ashmem", "Gfx dev", "Other dev", ".so mmap", ".jar mmap",
        ".apk mmap", ".ttf mmap", ".dex mmap", ".oat mmap", ".art mmap", "Other mmap", "EGL mtrack", "GL mtrack", "Other mtrack"};
    public MemoryInfo() {}
    public int getTotalPss() { return dalvikPss + nativePss + otherPss; }
    public int getTotalPrivateDirty() { return dalvikPrivateDirty + nativePrivateDirty + otherPrivateDirty; }
    public int getTotalSharedDirty() { return dalvikSharedDirty + nativeSharedDirty + otherSharedDirty; }
    public int getTotalPrivateClean() { return dalvikPrivateClean + nativePrivateClean + otherPrivateClean; }
    public int getTotalSharedClean() { return dalvikSharedClean + nativeSharedClean + otherSharedClean; }
    public int getTotalSwappablePss() { return dalvikSwappablePss + nativeSwappablePss + otherSwappablePss; }
    /** (hidden) the breakdown of the "other" memory: nothing is attributed to it */
    public static String getOtherLabel(int which) { return which >= 0 && which < OTHER_LABELS.length ? OTHER_LABELS[which] : "????"; }
    public int getOtherPss(int which) { return 0; }
    public int getOtherPrivateDirty(int which) { return 0; }
    public int getOtherSharedDirty(int which) { return 0; }
    public Map<String, String> getMemoryStats() {
      HashMap<String, String> m = new HashMap<>();
      m.put("summary.java-heap", String.valueOf(dalvikPrivateDirty));
      m.put("summary.native-heap", String.valueOf(nativePrivateDirty));
      m.put("summary.code", "0");
      m.put("summary.stack", "0");
      m.put("summary.graphics", "0");
      m.put("summary.private-other", String.valueOf(otherPrivateDirty));
      m.put("summary.system", String.valueOf(getTotalPss() - dalvikPrivateDirty - nativePrivateDirty - otherPrivateDirty));
      m.put("summary.total-pss", String.valueOf(getTotalPss()));
      m.put("summary.total-swap", "0");
      return m;
    }
    public String getMemoryStat(String statName) { return getMemoryStats().get(statName); }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel dest, int flags) {
      int[] v = {dalvikPss, dalvikPrivateDirty, dalvikSharedDirty, nativePss, nativePrivateDirty, nativeSharedDirty, otherPss, otherPrivateDirty, otherSharedDirty};
      dest.writeIntArray(v);
    }
    public void readFromParcel(Parcel source) {
      int[] v = source.createIntArray();
      dalvikPss = v[0]; dalvikPrivateDirty = v[1]; dalvikSharedDirty = v[2]; nativePss = v[3]; nativePrivateDirty = v[4]; nativeSharedDirty = v[5];
      otherPss = v[6]; otherPrivateDirty = v[7]; otherSharedDirty = v[8];
    }
    public static final Creator<MemoryInfo> CREATOR = new Creator<MemoryInfo>() {
      @Override public MemoryInfo createFromParcel(Parcel source) { MemoryInfo m = new MemoryInfo(); m.readFromParcel(source); return m; }
      @Override public MemoryInfo[] newArray(int size) { return new MemoryInfo[size]; }
    };
  }
  /** kB: the Java heap from the page's JavaScript heap where reported */
  public static void getMemoryInfo(MemoryInfo m) {
    int heap = heapUsedKb();
    int dalvik = heap > 0 ? heap : 16384;
    m.dalvikPss = dalvik; m.dalvikPrivateDirty = dalvik; m.dalvikSharedDirty = 2048;
    m.nativePss = 16384; m.nativePrivateDirty = 16384; m.nativeSharedDirty = 1024;
    m.otherPss = 4096; m.otherPrivateDirty = 2048; m.otherSharedDirty = 1024;
  }
  public static long getPss() { MemoryInfo m = new MemoryInfo(); getMemoryInfo(m); return m.getTotalPss(); }
  /** bytes */
  public static long getRss() { return getPss() * 1024; }
  public static long getNativeHeapSize() { return 64L << 20; }
  public static long getNativeHeapAllocatedSize() { return 32L << 20; }
  public static long getNativeHeapFreeSize() { return 32L << 20; }

  // ---------------------------------------------------------------- debugger and tracing (a release build)
  public static boolean isDebuggerConnected() { return false; }
  public static boolean waitingForDebugger() { return false; }
  public static void waitForDebugger() {}
  @Deprecated public static void changeDebugPort(int port) {}
  public static void startMethodTracing() { traceUnavailable(); }
  public static void startMethodTracing(String tracePath) { traceUnavailable(); }
  public static void startMethodTracing(String tracePath, int bufferSize) { traceUnavailable(); }
  public static void startMethodTracing(String tracePath, int bufferSize, int flags) { traceUnavailable(); }
  public static void startMethodTracingSampling(String tracePath, int bufferSize, int intervalUs) { traceUnavailable(); }
  private static void traceUnavailable() { android.util.Log.w("Debug", "method tracing is not available on the page"); }
  public static void stopMethodTracing() {}
  public static void startNativeTracing() {}
  public static void stopNativeTracing() {}
  public static void enableEmulatorTraceOutput() {}
  public static long threadCpuTimeNanos() { return SystemClock.currentThreadTimeMillis() * 1000000L; }
  public static void dumpHprofData(String fileName) throws java.io.IOException {
    throw new UnsupportedOperationException("heap dumps are not available on the page");
  }
  public static boolean dumpService(String name, a2w.jdk.FileDescriptor fd, String[] args) { return false; }
  public static void attachJvmtiAgent(String library, String options, ClassLoader classLoader) throws java.io.IOException {
    throw new SecurityException("Can't attach agent, process is not debuggable.");
  }

  // ---------------------------------------------------------------- allocation counters (ART's; zero)
  @Deprecated public static void startAllocCounting() {}
  @Deprecated public static void stopAllocCounting() {}
  @Deprecated public static int getGlobalAllocCount() { return 0; }
  @Deprecated public static void resetGlobalAllocCount() {}
  @Deprecated public static int getGlobalAllocSize() { return 0; }
  @Deprecated public static void resetGlobalAllocSize() {}
  @Deprecated public static int getGlobalFreedCount() { return 0; }
  @Deprecated public static void resetGlobalFreedCount() {}
  @Deprecated public static int getGlobalFreedSize() { return 0; }
  @Deprecated public static void resetGlobalFreedSize() {}
  @Deprecated public static int getGlobalGcInvocationCount() { return 0; }
  @Deprecated public static void resetGlobalGcInvocationCount() {}
  @Deprecated public static int getGlobalClassInitCount() { return 0; }
  @Deprecated public static void resetGlobalClassInitCount() {}
  @Deprecated public static int getGlobalClassInitTime() { return 0; }
  @Deprecated public static void resetGlobalClassInitTime() {}
  @Deprecated public static int getGlobalExternalAllocCount() { return 0; }
  @Deprecated public static void resetGlobalExternalAllocCount() {}
  @Deprecated public static int getGlobalExternalAllocSize() { return 0; }
  @Deprecated public static void resetGlobalExternalAllocSize() {}
  @Deprecated public static int getGlobalExternalFreedCount() { return 0; }
  @Deprecated public static void resetGlobalExternalFreedCount() {}
  @Deprecated public static int getGlobalExternalFreedSize() { return 0; }
  @Deprecated public static void resetGlobalExternalFreedSize() {}
  @Deprecated public static int getThreadAllocCount() { return 0; }
  @Deprecated public static void resetThreadAllocCount() {}
  @Deprecated public static int getThreadAllocSize() { return 0; }
  @Deprecated public static void resetThreadAllocSize() {}
  @Deprecated public static int getThreadExternalAllocCount() { return 0; }
  @Deprecated public static void resetThreadExternalAllocCount() {}
  @Deprecated public static int getThreadExternalAllocSize() { return 0; }
  @Deprecated public static void resetThreadExternalAllocSize() {}
  @Deprecated public static int getThreadGcInvocationCount() { return 0; }
  @Deprecated public static void resetThreadGcInvocationCount() {}
  @Deprecated public static void resetAllCounts() {}
  @Deprecated public static int setAllocationLimit(int limit) { return -1; }
  @Deprecated public static int setGlobalAllocationLimit(int limit) { return -1; }
  public static int getLoadedClassCount() { return 0; }
  public static void printLoadedClasses(int flags) {}
  public static int getBinderSentTransactions() { return 0; }
  public static int getBinderReceivedTransactions() { return 0; }
  public static int getBinderLocalObjectCount() { return 0; }
  public static int getBinderProxyObjectCount() { return 0; }
  public static int getBinderDeathObjectCount() { return 0; }

  private static final String[] RUNTIME_STATS = {"art.gc.gc-count", "art.gc.gc-time", "art.gc.bytes-allocated", "art.gc.bytes-freed",
      "art.gc.blocking-gc-count", "art.gc.blocking-gc-time", "art.gc.gc-count-rate-histogram", "art.gc.blocking-gc-count-rate-histogram"};
  public static String getRuntimeStat(String statName) {
    if (statName == null) throw new NullPointerException("statName == null");
    for (String s : RUNTIME_STATS) if (s.equals(statName)) return s.endsWith("histogram") ? "" : "0";
    return null;
  }
  public static Map<String, String> getRuntimeStats() {
    HashMap<String, String> m = new HashMap<>();
    for (String s : RUNTIME_STATS) m.put(s, getRuntimeStat(s));
    return m;
  }

  /** instruction counting is not supported (as with ART) */
  @Deprecated public static class InstructionCount {
    public InstructionCount() {}
    public boolean resetAndStart() { return false; }
    public boolean collect() { return false; }
    public int globalTotal() { return 0; }
    public int globalMethodInvocations() { return 0; }
  }
  /** @hide the calling methods (depth of them), as "Class.method:line" separated by spaces */
  public static String getCallers(final int depth) {
    final StackTraceElement[] callStack = Thread.currentThread().getStackTrace();
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < depth; i++) {
      int at = 4 + i;
      if (at >= callStack.length) { sb.append("<bottom of call stack> "); continue; }
      StackTraceElement c = callStack[at];
      sb.append(c.getClassName()).append('.').append(c.getMethodName()).append(':').append(c.getLineNumber()).append(' ');
    }
    return sb.toString();
  }
}
