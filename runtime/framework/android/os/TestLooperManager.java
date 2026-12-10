// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in (AOSP's design).
package android.os;

/**
 * Holds a looper for a test: a message posted to it blocks its thread, which then runs only the messages the test
 * takes with next() and hands back with execute(), until release().
 */
public class TestLooperManager {
  private static final java.util.HashSet<Looper> sHeldLoopers = new java.util.HashSet<>();
  private final MessageQueue mQueue;
  private final Looper mLooper;
  /** the executions handed to the held looper's thread */
  private final java.util.ArrayDeque<MessageExecution> mExecuteQueue = new java.util.ArrayDeque<>();
  private void hand(MessageExecution e) { synchronized (mExecuteQueue) { mExecuteQueue.add(e); mExecuteQueue.notifyAll(); } }
  private MessageExecution take() throws InterruptedException {
    synchronized (mExecuteQueue) {
      while (mExecuteQueue.isEmpty()) mExecuteQueue.wait();
      return mExecuteQueue.poll();
    }
  }
  private volatile boolean mReleased;
  private boolean mLooperBlocked;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public TestLooperManager(a2w.Hidden hidden) { mQueue = null; mLooper = null; }
  /** (hidden API) holds the looper */
  public TestLooperManager(Looper looper) {
    synchronized (sHeldLoopers) {
      if (sHeldLoopers.contains(looper)) throw new RuntimeException("TestLooperManager already held for this looper");
      sHeldLoopers.add(looper);
    }
    mLooper = looper;
    mQueue = looper.getQueue();
    new Handler(looper).post(new LooperHolder());
  }

  public MessageQueue getMessageQueue() { checkReleased(); return mQueue; }

  /** the next message due (waiting for one), taken off the queue */
  public Message next() {
    synchronized (this) {
      while (!mLooperBlocked) { try { wait(); } catch (InterruptedException e) { } }
    }
    checkReleased();
    return mQueue.next();
  }

  public void release() {
    synchronized (sHeldLoopers) { sHeldLoopers.remove(mLooper); }
    checkReleased();
    mReleased = true;
    hand(new MessageExecution());
  }

  /** runs a message on the looper's thread (here when called there), rethrowing what it threw */
  public void execute(Message message) {
    checkReleased();
    if (Looper.myLooper() == mLooper) {
      message.getTarget().dispatchMessage(message);
    } else {
      MessageExecution execution = new MessageExecution();
      execution.m = message;
      synchronized (execution) {
        hand(execution);
        while (!execution.done) { try { execution.wait(); } catch (InterruptedException e) { } }
        if (execution.response != null) throw new RuntimeException(execution.response);
      }
    }
  }

  public void recycle(Message msg) { checkReleased(); msg.recycle(); }
  public boolean hasMessages(Handler h, Object object, int what) { checkReleased(); return mQueue.has(h, what, object, null); }
  public boolean hasMessages(Handler h, Object object, Runnable r) { checkReleased(); return mQueue.has(h, 0, object, r); }

  private void checkReleased() { if (mReleased) throw new RuntimeException("release() has already be called"); }

  private class LooperHolder implements Runnable {
    @Override public void run() {
      synchronized (TestLooperManager.this) { mLooperBlocked = true; TestLooperManager.this.notifyAll(); }
      while (!mReleased) {
        try {
          MessageExecution take = take();
          if (take.m != null) processMessage(take);
        } catch (InterruptedException e) { }
      }
      synchronized (TestLooperManager.this) { mLooperBlocked = false; }
    }
    private void processMessage(MessageExecution mex) {
      synchronized (mex) {
        try { mex.m.getTarget().dispatchMessage(mex.m); mex.response = null; } catch (Throwable t) { mex.response = t; }
        mex.done = true;
        mex.notifyAll();
      }
    }
  }

  private static class MessageExecution {
    private Message m;
    private Throwable response;
    private boolean done;
  }
}
