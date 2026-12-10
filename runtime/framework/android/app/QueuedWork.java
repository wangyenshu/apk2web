package android.app;

import java.util.ArrayList;

/**
 * (hidden) Work queued to finish before a component is stopped (SharedPreferences' apply). The runtime's preferences
 * are written when applied, so only work queued here waits: waitToFinish runs it.
 */
public class QueuedWork {
  private static final ArrayList<Runnable> sWork = new ArrayList<>();
  private static final ArrayList<Runnable> sFinishers = new ArrayList<>();
  private QueuedWork() {}

  public static void addFinisher(Runnable finisher) { synchronized (sFinishers) { sFinishers.add(finisher); } }
  public static void removeFinisher(Runnable finisher) { synchronized (sFinishers) { sFinishers.remove(finisher); } }
  public static void queue(Runnable work, boolean shouldDelay) { synchronized (sWork) { sWork.add(work); } }
  public static boolean hasPendingWork() { synchronized (sWork) { return !sWork.isEmpty(); } }
  /** runs the queued work, then the finishers */
  public static void waitToFinish() {
    ArrayList<Runnable> work;
    synchronized (sWork) { work = new ArrayList<>(sWork); sWork.clear(); }
    for (Runnable r : work) r.run();
    ArrayList<Runnable> finishers;
    synchronized (sFinishers) { finishers = new ArrayList<>(sFinishers); }
    for (Runnable r : finishers) r.run();
  }
}
