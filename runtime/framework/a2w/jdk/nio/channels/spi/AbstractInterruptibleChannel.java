package a2w.jdk.nio.channels.spi;

import java.io.IOException;

/**
 * java.nio.channels.spi.AbstractInterruptibleChannel: closes once (implCloseChannel), and an operation's end after the
 * channel was closed under it throws AsynchronousCloseException (the page's one thread is never interrupted).
 */
public abstract class AbstractInterruptibleChannel implements java.nio.channels.Channel, a2w.jdk.nio.channels.InterruptibleChannel {
  private final Object closeLock = new Object();
  private volatile boolean closed;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AbstractInterruptibleChannel(a2w.Hidden hidden) { }
  protected AbstractInterruptibleChannel() { }

  public final void close() throws IOException {
    synchronized (closeLock) {
      if (closed) return;
      closed = true;
      implCloseChannel();
    }
  }

  protected abstract void implCloseChannel() throws IOException;

  public final boolean isOpen() { return !closed; }

  /** an I/O operation that may block begins */
  protected final void begin() { }

  /** the operation ended: one that did not complete because the channel closed throws */
  protected final void end(boolean completed) throws a2w.jdk.nio.channels.AsynchronousCloseException {
    if (!completed && closed) throw new a2w.jdk.nio.channels.AsynchronousCloseException();
  }
}
