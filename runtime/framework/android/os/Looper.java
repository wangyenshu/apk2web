package android.os;

public final class Looper {
  private static final ThreadLocal<Looper> local = new ThreadLocal<>();
  private static Looper main;
  final MessageQueue queue = new MessageQueue();
  final Thread thread;

  private Looper() { thread = Thread.currentThread(); }

  public static void prepare() {
    if (local.get() != null) throw new RuntimeException("Only one Looper may be created per thread");
    local.set(new Looper());
  }
  public static void prepareMainLooper() { prepare(); main = local.get(); }
  public static Looper getMainLooper() { return main; }
  public static Looper myLooper() { return local.get(); }
  public static MessageQueue myQueue() { return local.get().queue; }
  public Thread getThread() { return thread; }
  public MessageQueue getQueue() { return queue; }
  public void quit() { queue.quit(false); }
  /** ends the loop once the messages already due have run */
  public void quitSafely() { queue.quit(true); }
  public boolean isCurrentThread() { return thread == Thread.currentThread(); }
  private android.util.Printer logging;
  /** the printer hears ">>>>> Dispatching to" and "<<<<< Finished to" around each message */
  public void setMessageLogging(android.util.Printer printer) { logging = printer; }
  public void dump(android.util.Printer pw, String prefix) {
    pw.println(prefix + toString());
    queue.dump(pw, prefix + "  ");
  }
  @Override public String toString() {
    return "Looper (" + thread.getName() + ", tid " + thread.getId() + ") {" + Integer.toHexString(System.identityHashCode(this)) + "}";
  }

  public static void loop() {
    Looper me = myLooper();
    while (true) {
      Message m = me.queue.next();
      if (m == null) return;
      if (me == main) dispatching = m;
      android.util.Printer log = me.logging;
      if (log != null) log.println(">>>>> Dispatching to " + m.target + " " + (m.callback != null ? m.callback : null) + ": " + m.what);
      try {
        m.target.dispatchMessage(m);
      } catch (Throwable t) {
        a2w.Host.uncaught(t);
      }
      if (log != null) log.println("<<<<< Finished to " + m.target + " " + (m.callback != null ? m.callback : null));
      if (me == main) dispatching = null;
    }
  }
  /** the message the main thread is handling (diagnostics: a main thread that waits for good) */
  public static Message dispatching;

  /** Runs everything already due, without blocking (used for nested loops). */
  public static boolean runPending() {
    Looper me = myLooper();
    Message m;
    synchronized (me.queue) {
      if (me.queue.head == null || me.queue.head.when > SystemClock.uptimeMillis()) return false;
      m = me.queue.head; me.queue.head = m.next; m.next = null;
    }
    try { m.target.dispatchMessage(m); } catch (Throwable t) { a2w.Host.uncaught(t); }
    return true;
  }
}
