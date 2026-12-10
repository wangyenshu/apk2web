package a2w.jdk.util.concurrent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

/**
 * java.util.concurrent.SubmissionPublisher: each subscriber has a buffer (the capacity rounded up to a power of two)
 * and a task on the executor that delivers onSubscribe, then items while there is demand, then onComplete or onError;
 * one task at a time per subscriber, so its signals are in order. submit() waits for space, offer() drops (asking the
 * onDrop predicate whether to retry once). A subscriber method that throws cancels its subscription and goes to the
 * handler.
 */
public class SubmissionPublisher<T> implements AutoCloseable, Flow.Publisher<T> {
  private static final int CAPACITY_LIMIT = 1 << 30;

  private final Executor executor;
  private final int maxBufferCapacity;
  private final BiConsumer<? super Flow.Subscriber<? super T>, ? super Throwable> handler;
  private final ArrayList<Sub> subs = new ArrayList<>();
  private boolean closed;
  private Throwable closedException;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SubmissionPublisher(a2w.Hidden hidden) { this(defaultExecutor(), Flow.defaultBufferSize(), null); }

  public SubmissionPublisher() { this(defaultExecutor(), Flow.defaultBufferSize(), null); }

  public SubmissionPublisher(Executor executor, int maxBufferCapacity) { this(executor, maxBufferCapacity, null); }

  public SubmissionPublisher(Executor executor, int maxBufferCapacity,
      BiConsumer<? super Flow.Subscriber<? super T>, ? super Throwable> handler) {
    Objects.requireNonNull(executor);
    if (maxBufferCapacity <= 0) throw new IllegalArgumentException("capacity must be positive");
    this.executor = executor;
    this.handler = handler;
    int c = 1;
    while (c < maxBufferCapacity && c < CAPACITY_LIMIT) c <<= 1;
    this.maxBufferCapacity = c;
  }

  private static Executor defaultExecutor() {
    if (ForkJoinPool.getCommonPoolParallelism() > 1) return ForkJoinPool.commonPool();
    return r -> new Thread(r).start();
  }

  private static final int SUBSCRIBE = 0, NEXT = 1, ERROR = 2, COMPLETE = 3;

  /** a subscriber's buffer and state; its monitor guards them, and submitters wait on it for space */
  private final class Sub implements Flow.Subscription, Runnable {
    final Flow.Subscriber<? super T> subscriber;
    final ArrayDeque<T> buffer = new ArrayDeque<>();
    long demand;
    boolean subscribed, scheduled, cancelled, done, closing;
    Throwable error;

    Sub(Flow.Subscriber<? super T> s) { subscriber = s; }

    @Override public void request(long n) {
      synchronized (this) {
        if (cancelled || done) return;
        if (n <= 0) {
          if (error == null) error = new IllegalArgumentException("non-positive subscription request");
          closing = true;
        } else {
          demand += n;
          if (demand < 0) demand = Long.MAX_VALUE;
        }
      }
      schedule();
    }

    @Override public void cancel() {
      synchronized (this) {
        cancelled = true;
        buffer.clear();
        notifyAll();
      }
      remove(this);
    }

    void schedule() {
      synchronized (this) {
        if (scheduled || done || cancelled) return;
        scheduled = true;
      }
      try {
        executor.execute(this);
      } catch (RuntimeException e) {   // rejected: the subscriber cannot be signalled
        synchronized (this) { scheduled = false; cancelled = true; buffer.clear(); notifyAll(); }
        remove(this);
        if (handler != null) {
          try { handler.accept(subscriber, e); } catch (Throwable ignored) { }
        }
      }
    }

    @Override public void run() {
      while (true) {
        int kind;
        T item = null;
        Throwable err = null;
        synchronized (this) {
          if (cancelled || done) { scheduled = false; return; }
          if (!subscribed) {
            subscribed = true;
            kind = SUBSCRIBE;
          } else if (error != null) {   // a bad request, closeExceptionally, a duplicate: at once, pending items dropped
            kind = ERROR;
            err = error;
            done = true;
            buffer.clear();
            notifyAll();
          } else if (demand > 0 && !buffer.isEmpty()) {
            item = buffer.poll();
            demand--;
            kind = NEXT;
            notifyAll();
          } else if (closing && buffer.isEmpty()) {
            kind = COMPLETE;
            done = true;
          } else {
            scheduled = false;
            return;
          }
        }
        try {
          switch (kind) {
            case SUBSCRIBE: subscriber.onSubscribe(this); break;
            case NEXT: subscriber.onNext(item); break;
            case ERROR: subscriber.onError(err); break;
            default: subscriber.onComplete(); break;
          }
        } catch (Throwable ex) {
          synchronized (this) { scheduled = false; }
          cancel();
          if (handler != null) {
            try { handler.accept(subscriber, ex); } catch (Throwable ignored) { }
          }
          return;
        }
        if (kind == ERROR || kind == COMPLETE) {
          synchronized (this) { scheduled = false; }
          remove(this);
          return;
        }
      }
    }

    /** room for item: put it and schedule delivery (true), or report a full buffer (false); waits up to nanos */
    boolean put(T item, long nanos) {
      long deadline = nanos > 0 && nanos != Long.MAX_VALUE ? System.nanoTime() + nanos : 0;
      boolean interrupted = false;
      try {
        synchronized (this) {
          while (!cancelled && !done && buffer.size() >= maxBufferCapacity) {
            if (nanos <= 0) return false;
            long ms;
            if (nanos == Long.MAX_VALUE) ms = 0;
            else {
              long left = deadline - System.nanoTime();
              if (left <= 0) return false;
              ms = Math.max(1, left / 1_000_000);
            }
            try {
              wait(ms);
            } catch (InterruptedException e) {
              interrupted = true;   // submit waits uninterruptibly
              if (nanos != Long.MAX_VALUE) return false;
            }
          }
          if (cancelled || done) return true;   // gone: nothing to deliver, nothing dropped
          buffer.add(item);
        }
      } finally {
        if (interrupted) Thread.currentThread().interrupt();
      }
      schedule();
      return true;
    }

    synchronized int lag() { return buffer.size(); }
  }

  private void remove(Sub s) {
    synchronized (this) { subs.remove(s); }
  }

  @Override public void subscribe(Flow.Subscriber<? super T> subscriber) {
    Objects.requireNonNull(subscriber);
    Sub s = new Sub(subscriber);
    boolean duplicate = false;
    synchronized (this) {
      for (Sub x : subs) if (x.subscriber.equals(subscriber)) { duplicate = true; break; }
      if (duplicate) {
        s.error = new IllegalStateException("Duplicate subscribe");
        s.closing = true;
      } else if (closed) {
        s.closing = true;
        s.error = closedException;
      } else {
        subs.add(s);
      }
    }
    s.schedule();
  }

  private int publish(T item, long nanos, BiPredicate<Flow.Subscriber<? super T>, ? super T> onDrop) {
    Objects.requireNonNull(item);
    List<Sub> targets;
    synchronized (this) {
      if (closed) throw new IllegalStateException("Closed");
      targets = new ArrayList<>(subs);
    }
    int drops = 0, lag = 0;
    for (Sub s : targets) {
      if (!s.put(item, nanos)) {
        boolean retry = false;
        if (onDrop != null) {
          try {
            retry = onDrop.test(s.subscriber, item);
          } catch (Throwable ignored) {
            // the item is dropped
          }
        }
        if (!retry || !s.put(item, 0)) drops++;
      }
      lag = Math.max(lag, s.lag());
    }
    return drops > 0 ? -drops : lag;
  }

  public int submit(T item) { return publish(item, Long.MAX_VALUE, null); }

  public int offer(T item, BiPredicate<Flow.Subscriber<? super T>, ? super T> onDrop) { return publish(item, 0, onDrop); }

  public int offer(T item, long timeout, TimeUnit unit, BiPredicate<Flow.Subscriber<? super T>, ? super T> onDrop) {
    long nanos = unit.toNanos(timeout);
    return publish(item, nanos <= 0 ? 0 : nanos == Long.MAX_VALUE ? Long.MAX_VALUE - 1 : nanos, onDrop);
  }

  @Override public void close() {
    List<Sub> targets;
    synchronized (this) {
      if (closed) return;
      closed = true;
      targets = new ArrayList<>(subs);
      subs.clear();   // (as the JDK's: a closed publisher has no subscribers)
    }
    for (Sub s : targets) {
      synchronized (s) { s.closing = true; }
      s.schedule();
    }
  }

  public void closeExceptionally(Throwable error) {
    Objects.requireNonNull(error);
    List<Sub> targets;
    synchronized (this) {
      if (closed) return;
      closed = true;
      closedException = error;
      targets = new ArrayList<>(subs);
      subs.clear();
    }
    for (Sub s : targets) {
      synchronized (s) {
        s.closing = true;
        if (s.error == null) s.error = error;
      }
      s.schedule();
    }
  }

  public synchronized boolean isClosed() { return closed; }

  public synchronized Throwable getClosedException() { return closedException; }

  public synchronized boolean hasSubscribers() { return !subs.isEmpty(); }

  public synchronized int getNumberOfSubscribers() { return subs.size(); }

  public Executor getExecutor() { return executor; }

  public int getMaxBufferCapacity() { return maxBufferCapacity; }

  public synchronized List<Flow.Subscriber<? super T>> getSubscribers() {
    ArrayList<Flow.Subscriber<? super T>> l = new ArrayList<>(subs.size());
    for (Sub s : subs) l.add(s.subscriber);
    return l;
  }

  public synchronized boolean isSubscribed(Flow.Subscriber<? super T> subscriber) {
    Objects.requireNonNull(subscriber);
    for (Sub s : subs) if (s.subscriber.equals(subscriber)) return true;
    return false;
  }

  public long estimateMinimumDemand() {
    List<Sub> targets;
    synchronized (this) { targets = new ArrayList<>(subs); }
    long min = 0;
    boolean any = false;
    for (Sub s : targets) {
      long d;
      synchronized (s) { d = s.demand - s.buffer.size(); }
      if (!any || d < min) min = d;
      any = true;
    }
    return min;
  }

  public int estimateMaximumLag() {
    List<Sub> targets;
    synchronized (this) { targets = new ArrayList<>(subs); }
    int max = 0;
    for (Sub s : targets) max = Math.max(max, s.lag());
    return max;
  }

  /** every item to consumer; the future completes when the publisher does (cancelling it cancels the subscription) */
  public CompletableFuture<Void> consume(Consumer<? super T> consumer) {
    Objects.requireNonNull(consumer);
    final CompletableFuture<Void> status = new CompletableFuture<>();
    subscribe(new Flow.Subscriber<T>() {
      Flow.Subscription subscription;
      @Override public void onSubscribe(Flow.Subscription s) {
        subscription = s;
        status.whenComplete((v, e) -> s.cancel());
        if (!status.isDone()) s.request(Long.MAX_VALUE);
      }
      @Override public void onNext(T item) {
        try {
          consumer.accept(item);
        } catch (Throwable ex) {
          subscription.cancel();
          status.completeExceptionally(ex);
        }
      }
      @Override public void onError(Throwable ex) { status.completeExceptionally(ex); }
      @Override public void onComplete() { status.complete(null); }
    });
    return status;
  }
}
