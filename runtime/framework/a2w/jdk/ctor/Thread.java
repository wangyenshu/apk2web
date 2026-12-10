package a2w.jdk.ctor;

/** new Thread(group, ...): TeaVM's Thread has no thread groups, so the group is kept here (Compat.Thread_getThreadGroup) */
public class Thread extends java.lang.Thread {
  public final a2w.jdk.lang.ThreadGroup group;

  public Thread() { super(); group = join(null, this); }
  public Thread(String name) { super(checkName(name)); group = join(null, this); }
  public Thread(Runnable target) { super(target); group = join(null, this); }
  public Thread(Runnable target, String name) { super(target, checkName(name)); group = join(null, this); }
  public Thread(a2w.jdk.lang.ThreadGroup group, Runnable target) { super(target); this.group = join(group, this); }
  public Thread(a2w.jdk.lang.ThreadGroup group, String name) { super(checkName(name)); this.group = join(group, this); }
  public Thread(a2w.jdk.lang.ThreadGroup group, Runnable target, String name) { super(target, checkName(name)); this.group = join(group, this); }
  /** (the stack size is a hint the platform may ignore) */
  public Thread(a2w.jdk.lang.ThreadGroup group, Runnable target, String name, long stackSize) { this(group, target, name); }
  public Thread(a2w.jdk.lang.ThreadGroup group, Runnable target, String name, long stackSize, boolean inheritThreadLocals) { this(group, target, name); }

  private static String checkName(String name) {
    if (name == null) throw new NullPointerException("name cannot be null");
    return name;
  }

  /** group, or the current thread's; the thread is counted in it */
  private static a2w.jdk.lang.ThreadGroup join(a2w.jdk.lang.ThreadGroup group, Thread t) {
    if (group == null) group = a2w.jdk.Compat.Thread_getThreadGroup(java.lang.Thread.currentThread());
    if (group == null) group = a2w.jdk.lang.ThreadGroup.main();
    if (group.isDestroyed()) throw new IllegalThreadStateException();
    group.add(t);
    return group;
  }
}
