package a2w.jdk.util;

/** java.util.TimerTask: a task a Timer runs once or repeatedly */
public abstract class TimerTask implements Runnable {
  static final int VIRGIN = 0, SCHEDULED = 1, EXECUTED = 2, CANCELLED = 3;
  final Object lock = new Object();
  int state = VIRGIN;
  /** the next run's time (System.currentTimeMillis()); during a run, the next one's */
  long nextTime;
  /** 0 once; above 0 at a fixed rate; below 0 with a fixed delay (-period) */
  long period;

  protected TimerTask() {}

  @Override public abstract void run();

  public boolean cancel() {
    synchronized (lock) {
      boolean prevented = state == SCHEDULED;
      state = CANCELLED;
      return prevented;
    }
  }

  public long scheduledExecutionTime() {
    synchronized (lock) {
      return period < 0 ? nextTime + period : nextTime - period;
    }
  }
}
