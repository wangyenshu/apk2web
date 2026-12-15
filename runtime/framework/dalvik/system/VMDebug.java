// From the Android SDK's declaration (tools/genapi.sh), moved here: the old Dalvik debugging calls, as android.os.Debug answers them.
package dalvik.system;

public final class VMDebug {
  public static final java.lang.String DEFAULT_METHOD_TRACE_FILE_NAME = "/sdcard/dmtrace.trace";
  public static final int KIND_ALL_COUNTS = -1;
  public static final int KIND_GLOBAL_ALLOCATED_BYTES = 2;
  public static final int KIND_GLOBAL_ALLOCATED_OBJECTS = 1;
  public static final int KIND_GLOBAL_CLASS_INIT_COUNT = 32;
  public static final int KIND_GLOBAL_CLASS_INIT_TIME = 64;
  public static final int KIND_GLOBAL_EXT_ALLOCATED_BYTES = 8192;
  public static final int KIND_GLOBAL_EXT_ALLOCATED_OBJECTS = 4096;
  public static final int KIND_GLOBAL_EXT_FREED_BYTES = 32768;
  public static final int KIND_GLOBAL_EXT_FREED_OBJECTS = 16384;
  public static final int KIND_GLOBAL_FREED_BYTES = 8;
  public static final int KIND_GLOBAL_FREED_OBJECTS = 4;
  public static final int KIND_GLOBAL_GC_INVOCATIONS = 16;
  public static final int KIND_THREAD_ALLOCATED_BYTES = 131072;
  public static final int KIND_THREAD_ALLOCATED_OBJECTS = 65536;
  public static final int KIND_THREAD_CLASS_INIT_COUNT = 2097152;
  public static final int KIND_THREAD_CLASS_INIT_TIME = 4194304;
  public static final int KIND_THREAD_EXT_ALLOCATED_BYTES = 536870912;
  public static final int KIND_THREAD_EXT_ALLOCATED_OBJECTS = 268435456;
  public static final int KIND_THREAD_EXT_FREED_BYTES = -2147483648;
  public static final int KIND_THREAD_EXT_FREED_OBJECTS = 1073741824;
  public static final int KIND_THREAD_FREED_BYTES = 524288;
  public static final int KIND_THREAD_FREED_OBJECTS = 262144;
  public static final int KIND_THREAD_GC_INVOCATIONS = 1048576;
  public static final int TRACE_COUNT_ALLOCS = 1;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public VMDebug(a2w.Hidden hidden) { }
  public static void dumpHprofData(java.lang.String p0) throws java.io.IOException { android.os.Debug.dumpHprofData(p0); }
  public static int getAllocCount(int p0) { return 0; }   // allocation counting is not tracked (android.os.Debug's counts are 0)
  public static void getInstructionCount(int[] p0) { java.util.Arrays.fill(p0, 0); }
  public static int getLoadedClassCount() { return android.os.Debug.getLoadedClassCount(); }
  public static boolean isDebuggerConnected() { return android.os.Debug.isDebuggerConnected(); }
  public static boolean isDebuggingEnabled() { return false; }
  public static long lastDebuggerActivity() { return -1L; }   // no debugger is attached
  public static void printLoadedClasses(int p0) { android.os.Debug.printLoadedClasses(p0); }
  public static void resetAllocCount(int p0) {  }
  public static void resetInstructionCount() {  }
  public static int setAllocationLimit(int p0) { return -1; }
  public static int setGlobalAllocationLimit(int p0) { return -1; }
  public static void startAllocCounting() { android.os.Debug.startAllocCounting(); }
  public static void startEmulatorTracing() {  }
  public static void startInstructionCounting() {  }
  public static void startMethodTracing() { android.os.Debug.startMethodTracing(); }
  public static void startMethodTracing(java.lang.String traceFileName, int bufferSize, int flags) { android.os.Debug.startMethodTracing(traceFileName, bufferSize, flags); }
  public static void stopAllocCounting() { android.os.Debug.stopAllocCounting(); }
  public static void stopEmulatorTracing() {  }
  public static void stopInstructionCounting() {  }
  public static void stopMethodTracing() { android.os.Debug.stopMethodTracing(); }
  public static long threadCpuTimeNanos() { return android.os.Debug.threadCpuTimeNanos(); }
}
