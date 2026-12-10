package a2w.jdk.util;

import java.util.Date;
import java.util.PriorityQueue;

/**
 * java.util.Timer: one thread runs the tasks in the order of their next execution times. A task that throws ends the
 * thread and cancels the timer, as on Android.
 */
public class Timer {
  private static int serial;
  private final PriorityQueue<TimerTask> queue = new PriorityQueue<>(11, (a, b) -> Long.compare(a.nextTime, b.nextTime));
  private boolean cancelled;

  private static synchronized int nextSerial() { return serial++; }

  public Timer() { this("Timer-" + nextSerial()); }
  public Timer(boolean isDaemon) { this("Timer-" + nextSerial(), isDaemon); }
  public Timer(String name) { this(name, false); }
  public Timer(String name, boolean isDaemon) {
    if (name == null) throw new NullPointerException("name == null");
    Thread t = new Thread(this::loop, name);
    t.setDaemon(isDaemon);
    t.start();
  }

  public void schedule(TimerTask task, long delay) {
    if (delay < 0) throw new IllegalArgumentException("Negative delay.");
    sched(task, System.currentTimeMillis() + delay, 0);
  }
  public void schedule(TimerTask task, Date time) { sched(task, time.getTime(), 0); }
  public void schedule(TimerTask task, long delay, long period) {
    if (delay < 0) throw new IllegalArgumentException("Negative delay.");
    if (period <= 0) throw new IllegalArgumentException("Non-positive period.");
    sched(task, System.currentTimeMillis() + delay, -period);
  }
  public void schedule(TimerTask task, Date firstTime, long period) {
    if (period <= 0) throw new IllegalArgumentException("Non-positive period.");
    sched(task, firstTime.getTime(), -period);
  }
  public void scheduleAtFixedRate(TimerTask task, long delay, long period) {
    if (delay < 0) throw new IllegalArgumentException("Negative delay.");
    if (period <= 0) throw new IllegalArgumentException("Non-positive period.");
    sched(task, System.currentTimeMillis() + delay, period);
  }
  public void scheduleAtFixedRate(TimerTask task, Date firstTime, long period) {
    if (period <= 0) throw new IllegalArgumentException("Non-positive period.");
    sched(task, firstTime.getTime(), period);
  }

  private void sched(TimerTask task, long time, long period) {
    if (time < 0) throw new IllegalArgumentException("Illegal execution time.");
    if (Math.abs(period) > (Long.MAX_VALUE >> 1)) period >>= 1;   // effectively infinite, without overflow
    synchronized (queue) {
      if (cancelled) throw new IllegalStateException("Timer already cancelled.");
      synchronized (task.lock) {
        if (task.state != TimerTask.VIRGIN) throw new IllegalStateException("Task already scheduled or cancelled");
        task.nextTime = time;
        task.period = period;
        task.state = TimerTask.SCHEDULED;
      }
      queue.add(task);
      if (queue.peek() == task) queue.notifyAll();
    }
  }

  public void cancel() {
    synchronized (queue) {
      cancelled = true;
      queue.clear();
      queue.notifyAll();
    }
  }

  public int purge() {
    int n = 0;
    synchronized (queue) {
      for (java.util.Iterator<TimerTask> it = queue.iterator(); it.hasNext(); ) {
        if (it.next().state == TimerTask.CANCELLED) { it.remove(); n++; }
      }
    }
    return n;
  }

  private void loop() {
    try {
      while (true) {
        TimerTask task;
        synchronized (queue) {
          while (queue.isEmpty() && !cancelled) queue.wait();
          if (queue.isEmpty()) return;
          task = queue.peek();
          long wait = 0;
          boolean drop = false;
          synchronized (task.lock) {
            long now = System.currentTimeMillis(), at = task.nextTime;
            if (task.state == TimerTask.CANCELLED) drop = true;
            else if (at > now) wait = at - now;
            else {
              queue.poll();
              if (task.period == 0) {
                task.state = TimerTask.EXECUTED;
              } else {
                task.nextTime = task.period < 0 ? now - task.period : at + task.period;
                queue.add(task);
              }
            }
          }
          if (drop) { queue.poll(); continue; }
          if (wait > 0) { queue.wait(wait); continue; }   // the queue's monitor only: a task's cancel() is not held up
        }
        task.run();
      }
    } catch (InterruptedException e) {
      // ends the timer
    } finally {
      synchronized (queue) {
        cancelled = true;
        queue.clear();
      }
    }
  }
}
