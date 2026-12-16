package a2w;

/**
 * Call tracing for debugging a port: apk2web --trace PREFIX makes the linker call enter/exit around every method of
 * the app's classes whose names start with PREFIX, and the page logs each call with its thread (the last entry with
 * no exit is where a thread waits or loops).
 */
public final class Trace {
  private Trace() {}

  public static void enter(String method) { log("> ", method); }
  public static void exit(String method) { log("< ", method); }

  private static void log(String dir, String method) {
    Thread t = Thread.currentThread();
    android.util.Log.i("a2w.Trace", dir + (t == null ? "?" : t.getName()) + " " + method);
  }
}
