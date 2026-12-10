package android.os;

/** Time-ordered message queue. Producers may be other Java threads or JS callbacks. */
public final class MessageQueue {
  public interface IdleHandler { boolean queueIdle(); }
  Message head;
  boolean quitting;
  /** quitSafely: the messages already due still run, then the loop ends */
  boolean quitSafely;
  /** like ViewRootImpl's sync barrier: while a traversal is pending only asynchronous messages run */
  boolean barrier;
  long barrierWhen;
  public void setBarrier(boolean b) {
    synchronized (this) {
      if (barrier == b) return;
      barrier = b;
      if (b) barrierWhen = SystemClock.uptimeMillis(); else notifyAll();
    }
  }
  private final java.util.ArrayList<IdleHandler> idle = new java.util.ArrayList<>();

  public void addIdleHandler(IdleHandler h) { synchronized (this) { idle.add(h); } }
  public void removeIdleHandler(IdleHandler h) { synchronized (this) { idle.remove(h); } }

  boolean enqueue(Message m, long when) {
    synchronized (this) {
      if (quitting) return false;
      m.when = when;
      if (head == null || when < head.when) { m.next = head; head = m; }
      else {
        Message p = head;
        while (p.next != null && p.next.when <= when) p = p.next;
        m.next = p.next; p.next = m;
      }
      notifyAll();
      return true;
    }
  }

  Message next() {
    boolean ranIdle = false;
    while (true) {
      IdleHandler[] toRun = null;
      synchronized (this) {
        if (quitting && (!quitSafely || head == null)) return null;
        if (!fdListeners.isEmpty()) pollFileDescriptors();   // as nativePollOnce: the descriptors each turn
        long now = SystemClock.uptimeMillis();
        Message prev = null, m = head;
        // messages queued before the barrier still run; later synchronous ones wait for the traversal
        if (barrier) while (m != null && !m.async && m.when >= barrierWhen) { prev = m; m = m.next; }
        if (m != null && m.when <= now) {
          if (prev == null) head = m.next; else prev.next = m.next;
          m.next = null;
          return m;
        }
        if (!ranIdle && !idle.isEmpty() && (m == null || m.when > now)) toRun = idle.toArray(new IdleHandler[0]);
        else {
          try {
            // with descriptor listeners, look at the descriptors again soon (their writers do not wake the queue)
            long wait = m == null ? (fdListeners.isEmpty() ? 0 : 16) : Math.max(1, m.when - now);
            if (!fdListeners.isEmpty()) wait = Math.min(wait, 16);
            if (wait == 0) wait(); else wait(wait);
          } catch (InterruptedException e) { return null; }
          ranIdle = false;
          continue;
        }
      }
      ranIdle = true;
      for (IdleHandler h : toRun) {
        boolean keep = false;
        try { keep = h.queueIdle(); } catch (Throwable t) { t.printStackTrace(); }
        if (!keep) removeIdleHandler(h);
      }
    }
  }

  boolean hasAny(Handler h) {
    synchronized (this) {
      for (Message p = head; p != null; p = p.next) if (p.target == h) return true;
      return false;
    }
  }
  boolean has(Handler h, int what, Object obj, Runnable r) {
    synchronized (this) {
      for (Message p = head; p != null; p = p.next)
        if (p.target == h && (r != null ? p.callback == r : (p.callback == null && p.what == what)) && (obj == null || p.obj == obj)) return true;
      return false;
    }
  }

  void remove(Handler h, int what, Object obj, Runnable r, boolean all) {
    synchronized (this) {
      Message prev = null, p = head;
      while (p != null) {
        Message n = p.next;
        boolean match = p.target == h && (all || (r != null ? p.callback == r : (p.callback == null && p.what == what)))
            && (obj == null || p.obj == obj);
        if (match) { if (prev == null) head = n; else prev.next = n; }
        else prev = p;
        p = n;
      }
    }
  }

  public String debugString() {
    synchronized (this) {
      StringBuilder b = new StringBuilder();
      long now = SystemClock.uptimeMillis();
      int n = 0;
      for (Message p = head; p != null && n < 12; p = p.next, n++)
        b.append("[").append(p.when - now).append("ms ").append(p.target == null ? "-" : p.target.getClass().getName()).append(" what=").append(p.what)
            .append(p.callback != null ? " cb=" + p.callback.getClass().getName() : "").append("] ");
      return b.toString();
    }
  }
  void quit() { quit(false); }

  /** ends the loop: everything pending is dropped, or (safe) only what is not yet due */
  void quit(boolean safe) {
    synchronized (this) {
      if (quitting) return;
      quitting = true;
      quitSafely = safe;
      if (safe) {
        long now = SystemClock.uptimeMillis();
        Message prev = null, p = head;
        while (p != null && p.when <= now) { prev = p; p = p.next; }
        if (prev == null) head = null; else prev.next = null;
      } else {
        head = null;
      }
      notifyAll();
    }
  }

  /** whether nothing is due now */
  public boolean isIdle() {
    synchronized (this) {
      long now = SystemClock.uptimeMillis();
      return head == null || now < head.when;
    }
  }

  // ---------------------------------------------------------------- descriptor events

  /** what a descriptor's listener hears: it can read, write, or the descriptor failed */
  public interface OnFileDescriptorEventListener {
    int EVENT_INPUT = 1 << 0;
    int EVENT_OUTPUT = 1 << 1;
    int EVENT_ERROR = 1 << 2;
    /** returns the events it still wants (0: no more) */
    int onFileDescriptorEvents(a2w.jdk.FileDescriptor fd, int events);
  }

  private static final class FdRecord {
    final a2w.jdk.FileDescriptor fd;
    int events;
    OnFileDescriptorEventListener listener;
    FdRecord(a2w.jdk.FileDescriptor fd, int events, OnFileDescriptorEventListener listener) { this.fd = fd; this.events = events; this.listener = listener; }
  }
  private final java.util.ArrayList<FdRecord> fdListeners = new java.util.ArrayList<>();

  /** the listener hears (on this queue's thread) when the descriptor is ready for the events; 0 events removes it */
  public void addOnFileDescriptorEventListener(a2w.jdk.FileDescriptor fd, int events, OnFileDescriptorEventListener listener) {
    if (fd == null) throw new IllegalArgumentException("fd must not be null");
    if (listener == null) throw new IllegalArgumentException("listener must not be null");
    synchronized (this) {
      updateOnFileDescriptorEventListenerLocked(fd, events, listener);
      notifyAll();
    }
  }

  public void removeOnFileDescriptorEventListener(a2w.jdk.FileDescriptor fd) {
    if (fd == null) throw new IllegalArgumentException("fd must not be null");
    synchronized (this) { updateOnFileDescriptorEventListenerLocked(fd, 0, null); }
  }

  private void updateOnFileDescriptorEventListenerLocked(a2w.jdk.FileDescriptor fd, int events, OnFileDescriptorEventListener listener) {
    for (int i = 0; i < fdListeners.size(); i++) {
      if (fdListeners.get(i).fd == fd) {
        if (events == 0) fdListeners.remove(i);
        else { fdListeners.get(i).events = events; fdListeners.get(i).listener = listener; }
        return;
      }
    }
    if (events != 0) fdListeners.add(new FdRecord(fd, events, listener));
  }

  /** polls the descriptors without waiting and calls the listeners of those ready (called with the queue locked) */
  private boolean pollFileDescriptors() {
    FdRecord[] records = fdListeners.toArray(new FdRecord[0]);
    android.system.StructPollfd[] fds = new android.system.StructPollfd[records.length];
    for (int i = 0; i < records.length; i++) {
      fds[i] = new android.system.StructPollfd();
      fds[i].fd = records[i].fd;
      int ev = 0;
      if ((records[i].events & OnFileDescriptorEventListener.EVENT_INPUT) != 0) ev |= android.system.OsConstants.POLLIN;
      if ((records[i].events & OnFileDescriptorEventListener.EVENT_OUTPUT) != 0) ev |= android.system.OsConstants.POLLOUT;
      fds[i].events = (short) ev;
    }
    try {
      if (android.system.Os.poll(fds, 0) <= 0) return false;
    } catch (android.system.ErrnoException e) {
      return false;
    }
    boolean ran = false;
    for (int i = 0; i < records.length; i++) {
      int re = fds[i].revents, events = 0;
      if ((re & (android.system.OsConstants.POLLIN | android.system.OsConstants.POLLHUP)) != 0) events |= OnFileDescriptorEventListener.EVENT_INPUT;
      if ((re & android.system.OsConstants.POLLOUT) != 0) events |= OnFileDescriptorEventListener.EVENT_OUTPUT;
      if ((re & (android.system.OsConstants.POLLERR | android.system.OsConstants.POLLNVAL)) != 0) events |= OnFileDescriptorEventListener.EVENT_ERROR;
      events &= records[i].events | OnFileDescriptorEventListener.EVENT_ERROR;
      if (events == 0) continue;
      ran = true;
      int next;
      try {
        next = records[i].listener.onFileDescriptorEvents(records[i].fd, events);
        if (next != 0) next |= OnFileDescriptorEventListener.EVENT_ERROR;
      } catch (Throwable t) {
        a2w.Host.uncaught(t);
        next = 0;
      }
      if (next != records[i].events) updateOnFileDescriptorEventListenerLocked(records[i].fd, next, records[i].listener);
    }
    return ran;
  }

  /** Looper.dump */
  void dump(android.util.Printer pw, String prefix) {
    synchronized (this) {
      long now = SystemClock.uptimeMillis();
      int n = 0;
      for (Message p = head; p != null; p = p.next, n++) pw.println(prefix + "Message " + n + ": " + p.toString(now));
      pw.println(prefix + "(Total messages: " + n + ", polling=false, quitting=" + quitting + ")");
    }
  }
}
