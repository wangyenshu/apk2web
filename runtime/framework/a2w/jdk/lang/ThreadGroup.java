package a2w.jdk.lang;

import java.util.ArrayList;
import java.util.List;

/**
 * java.lang.ThreadGroup: the groups made on this page, under the main group. A group's threads are those made in it
 * (new Thread(group, ...)) that run; the main group also has the page's other running threads.
 */
public class ThreadGroup implements Thread.UncaughtExceptionHandler {
  private static ThreadGroup system, main;
  private final ThreadGroup parent;
  private final String name;
  private int maxPriority = Thread.MAX_PRIORITY;
  private boolean daemon, destroyed;
  private final List<ThreadGroup> groups = new ArrayList<>();
  final List<java.lang.ref.WeakReference<Thread>> threads = new ArrayList<>();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ThreadGroup(a2w.Hidden hidden) { this(null, "system", true); }

  private ThreadGroup(ThreadGroup parent, String name, boolean root) {
    this.parent = parent;
    this.name = name;
    if (parent != null) {
      maxPriority = parent.maxPriority;
      daemon = parent.daemon;
      synchronized (parent.groups) { parent.groups.add(this); }
    }
  }

  public ThreadGroup(String name) { this(currentGroup(), name); }

  public ThreadGroup(ThreadGroup parent, String name) {
    this(checkParent(parent), name, false);
  }

  private static ThreadGroup checkParent(ThreadGroup parent) {
    if (parent == null) throw new NullPointerException("parent cannot be null");
    if (parent.destroyed) throw new IllegalThreadStateException();
    return parent;
  }

  /** the group of the page's threads ("main", under "system") */
  public static synchronized ThreadGroup main() {
    if (main == null) {
      system = new ThreadGroup(null, "system", true);
      main = new ThreadGroup(system, "main", false);
    }
    return main;
  }

  static ThreadGroup currentGroup() {
    ThreadGroup g = a2w.jdk.Compat.Thread_getThreadGroup(Thread.currentThread());
    return g != null ? g : main();
  }

  /** a thread made in this group (a2w.jdk.ctor.Thread) */
  public void add(Thread t) {
    synchronized (threads) { threads.add(new java.lang.ref.WeakReference<>(t)); }
  }

  public final String getName() { return name; }
  public final ThreadGroup getParent() { return parent; }
  public final int getMaxPriority() { return maxPriority; }
  public final boolean isDaemon() { return daemon; }
  public synchronized boolean isDestroyed() { return destroyed; }
  public final void setDaemon(boolean daemon) { this.daemon = daemon; }

  public final void setMaxPriority(int pri) {
    if (pri < Thread.MIN_PRIORITY || pri > Thread.MAX_PRIORITY) return;
    maxPriority = parent != null ? Math.min(pri, parent.maxPriority) : pri;
    for (ThreadGroup g : subgroups()) g.setMaxPriority(pri);
  }

  public final boolean parentOf(ThreadGroup g) {
    for (; g != null; g = g.parent) if (g == this) return true;
    return false;
  }

  public final void checkAccess() { }

  private List<ThreadGroup> subgroups() {
    synchronized (groups) { return new ArrayList<>(groups); }
  }

  /** this group's running threads */
  private List<Thread> ownThreads() {
    List<Thread> out = new ArrayList<>();
    synchronized (threads) {
      for (java.lang.ref.WeakReference<Thread> r : threads) {
        Thread t = r.get();
        if (t != null && t.isAlive()) out.add(t);
      }
    }
    if (this == main)
      for (Thread t : a2w.jdk.Compat.liveThreadsOutsideGroups()) if (!out.contains(t)) out.add(t);
    return out;
  }

  private void collect(List<Thread> out, boolean recurse) {
    out.addAll(ownThreads());
    if (recurse) for (ThreadGroup g : subgroups()) g.collect(out, true);
  }

  public int activeCount() {
    List<Thread> all = new ArrayList<>();
    collect(all, true);
    return all.size();
  }

  public int activeGroupCount() {
    int n = 0;
    for (ThreadGroup g : subgroups()) n += 1 + g.activeGroupCount();
    return n;
  }

  public int enumerate(Thread[] list) { return enumerate(list, true); }

  public int enumerate(Thread[] list, boolean recurse) {
    List<Thread> all = new ArrayList<>();
    collect(all, recurse);
    int n = Math.min(list.length, all.size());
    for (int i = 0; i < n; i++) list[i] = all.get(i);
    return n;
  }

  public int enumerate(ThreadGroup[] list) { return enumerate(list, true); }

  public int enumerate(ThreadGroup[] list, boolean recurse) {
    List<ThreadGroup> all = new ArrayList<>();
    collectGroups(all, recurse);
    int n = Math.min(list.length, all.size());
    for (int i = 0; i < n; i++) list[i] = all.get(i);
    return n;
  }

  private void collectGroups(List<ThreadGroup> out, boolean recurse) {
    for (ThreadGroup g : subgroups()) {
      out.add(g);
      if (recurse) g.collectGroups(out, true);
    }
  }

  public final void interrupt() {
    List<Thread> all = new ArrayList<>();
    collect(all, true);
    for (Thread t : all) t.interrupt();
  }

  /** Android: thread suspension and stopping are not supported */
  public final void stop() { throw new UnsupportedOperationException(); }
  public final void suspend() { throw new UnsupportedOperationException(); }
  public final void resume() { throw new UnsupportedOperationException(); }
  public boolean allowThreadSuspension(boolean b) { return true; }

  /** a group with no threads or groups left is removed from its parent */
  public final void destroy() {
    synchronized (this) {
      if (destroyed || activeCount() > 0) throw new IllegalThreadStateException();
      for (ThreadGroup g : subgroups()) g.destroy();
      destroyed = true;
    }
    if (parent != null) synchronized (parent.groups) { parent.groups.remove(this); }
  }

  public void list() { list(System.out, 0); }

  private void list(java.io.PrintStream out, int indent) {
    StringBuilder pad = new StringBuilder();
    for (int i = 0; i < indent; i++) pad.append(' ');
    out.println(pad + toString());
    for (Thread t : ownThreads()) out.println(pad + "    " + t);
    for (ThreadGroup g : subgroups()) g.list(out, indent + 4);
  }

  /** to the parent group's handler, else the default handler, else printed (ThreadDeath quietly) */
  public void uncaughtException(Thread t, Throwable e) {
    if (parent != null) {
      parent.uncaughtException(t, e);
      return;
    }
    Thread.UncaughtExceptionHandler ueh = Thread.getDefaultUncaughtExceptionHandler();
    if (ueh != null) {
      ueh.uncaughtException(t, e);
    } else if (!(e instanceof ThreadDeath)) {
      System.err.print("Exception in thread \"" + t.getName() + "\" ");
      e.printStackTrace(System.err);
    }
  }

  public String toString() { return getClass().getName() + "[name=" + name + ",maxpri=" + maxPriority + "]"; }
}
