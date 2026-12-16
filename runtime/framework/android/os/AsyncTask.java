package android.os;

import java.util.ArrayDeque;
import java.util.concurrent.Executor;

public abstract class AsyncTask<Params, Progress, Result> {
  public enum Status { PENDING, RUNNING, FINISHED }

  /** Every task gets its own (cooperative) thread. */
  public static final Executor THREAD_POOL_EXECUTOR = r -> new Thread(r, "AsyncTask").start();

  /** One task at a time, in order. */
  public static final Executor SERIAL_EXECUTOR = new Executor() {
    final ArrayDeque<Runnable> tasks = new ArrayDeque<>();
    Runnable active;
    public synchronized void execute(final Runnable r) {
      tasks.offer(() -> { try { r.run(); } finally { scheduleNext(); } });
      if (active == null) scheduleNext();
    }
    synchronized void scheduleNext() {
      if ((active = tasks.poll()) != null) THREAD_POOL_EXECUTOR.execute(active);
    }
  };

  private static volatile Executor defaultExecutor = THREAD_POOL_EXECUTOR;
  private static final Handler handler = new Handler(Looper.getMainLooper());

  private volatile Status status = Status.PENDING;
  private volatile boolean cancelled;
  // the outcome of doInBackground, set by the worker (get() must not wait for the main thread: apps call it there)
  private Result result;
  private Throwable failure;
  private boolean done;
  /** cancelled before doInBackground finished (as FutureTask): get() throws CancellationException */
  private boolean futureCancelled;

  public static void setDefaultExecutor(Executor e) { defaultExecutor = e; }
  public static void execute(Runnable r) { defaultExecutor.execute(r); }

  public AsyncTask() {}
  protected abstract Result doInBackground(Params... params);
  protected void onPreExecute() {}
  protected void onPostExecute(Result r) {}
  protected void onProgressUpdate(Progress... values) {}
  protected void onCancelled(Result r) { onCancelled(); }
  protected void onCancelled() {}

  public final Status getStatus() { return status; }
  public final boolean isCancelled() { return cancelled; }
  /** marks the task cancelled (onCancelled then runs instead of onPostExecute); as FutureTask.cancel, false when
   *  doInBackground already finished or the task was cancelled before, else get() throws CancellationException */
  public final boolean cancel(boolean interrupt) {
    synchronized (this) {
      cancelled = true;
      if (done || futureCancelled) return false;
      futureCancelled = true;
      notifyAll();
      return true;
    }
  }

  @SafeVarargs public final AsyncTask<Params, Progress, Result> execute(Params... params) { return executeOnExecutor(defaultExecutor, params); }

  @SafeVarargs
  public final AsyncTask<Params, Progress, Result> executeOnExecutor(Executor exec, final Params... params) {
    if (status != Status.PENDING) throw new IllegalStateException("Cannot execute task: already " + status);
    status = Status.RUNNING;
    onPreExecute();
    exec.execute(() -> {
      Result r = null;
      Throwable err = null;
      synchronized (AsyncTask.this) {
        if (futureCancelled) { done = true; notifyAll(); handler.post(() -> finish(null)); return; }   // never ran
      }
      try {
        r = doInBackground(params);
      } catch (Throwable t) {
        err = t;
      }
      boolean report;
      synchronized (AsyncTask.this) {
        report = !futureCancelled;
        if (report) { result = r; failure = err; }
        done = true;
        notifyAll();
      }
      if (err != null && report) { a2w.Host.uncaught(err); return; }   // as on a device: the worker dies, no callback
      final Result fr = r;
      handler.post(() -> finish(fr));
    });
    return this;
  }

  private void finish(Result r) {
    if (cancelled) onCancelled(r); else onPostExecute(r);
    status = Status.FINISHED;
  }

  @SafeVarargs protected final void publishProgress(final Progress... values) {
    if (!cancelled) handler.post(() -> onProgressUpdate(values));
  }

  /** waits for doInBackground (not for onPostExecute: get() is often called on the main thread) */
  public final Result get() throws InterruptedException, java.util.concurrent.ExecutionException {
    synchronized (this) { while (!done && !futureCancelled) wait(); }
    return outcome();
  }
  public final Result get(long timeout, java.util.concurrent.TimeUnit unit)
      throws InterruptedException, java.util.concurrent.ExecutionException, java.util.concurrent.TimeoutException {
    long end = System.currentTimeMillis() + unit.toMillis(timeout);
    synchronized (this) {
      while (!done && !futureCancelled) {
        long left = end - System.currentTimeMillis();
        if (left <= 0) throw new java.util.concurrent.TimeoutException();
        wait(left);
      }
    }
    return outcome();
  }
  private synchronized Result outcome() throws java.util.concurrent.ExecutionException {
    if (futureCancelled) throw new java.util.concurrent.CancellationException();
    if (failure != null) throw new java.util.concurrent.ExecutionException(failure);
    return result;
  }
}
