// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.nio.channels.spi;

import a2w.jdk.nio.channels.IllegalBlockingModeException;
import a2w.jdk.nio.channels.IllegalSelectorException;
import a2w.jdk.nio.channels.SelectableChannel;
import a2w.jdk.nio.channels.SelectionKey;
import a2w.jdk.nio.channels.Selector;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Base implementation class for selectable channels: the keys, registration and blocking mode. */
public abstract class AbstractSelectableChannel extends SelectableChannel {
  private final SelectorProvider provider;
  private final List<SelectionKey> keys = new ArrayList<>();
  private final Object regLock = new Object(), blockLock = new Object();
  private volatile boolean blocking = true;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AbstractSelectableChannel(a2w.Hidden hidden) { super((a2w.Hidden) null); provider = null; }
  protected AbstractSelectableChannel(SelectorProvider provider) {
    super();
    this.provider = provider;
  }

  public final SelectorProvider provider() { return provider; }

  public final boolean isRegistered() {
    synchronized (regLock) {
      for (SelectionKey k : keys) if (k.isValid()) return true;
      return false;
    }
  }

  public final SelectionKey keyFor(Selector sel) {
    synchronized (regLock) {
      for (SelectionKey k : keys) if (k.selector() == sel && k.isValid()) return k;
      return null;
    }
  }

  public final SelectionKey register(Selector sel, int ops, Object att) throws java.nio.channels.ClosedChannelException {
    if (!isOpen()) throw new java.nio.channels.ClosedChannelException();
    if ((ops & ~validOps()) != 0) throw new IllegalArgumentException();
    if (!(sel instanceof AbstractSelector) || ((AbstractSelector) sel).provider() != provider) throw new IllegalSelectorException();
    if (!sel.isOpen()) throw new a2w.jdk.nio.channels.ClosedSelectorException();
    synchronized (blockLock) {
      if (blocking) throw new IllegalBlockingModeException();
      SelectionKey k = keyFor(sel);
      if (k != null) {
        k.interestOps(ops);
        k.attach(att);
        return k;
      }
      synchronized (regLock) {
        if (!isOpen()) throw new java.nio.channels.ClosedChannelException();
        k = ((AbstractSelector) sel).register(this, ops, att);
        keys.add(k);
        return k;
      }
    }
  }

  void removeKey(SelectionKey k) {
    synchronized (regLock) { keys.remove(k); }
  }

  /** closes the channel (implCloseSelectableChannel) and cancels its keys */
  protected final void implCloseChannel() throws IOException {
    implCloseSelectableChannel();
    List<SelectionKey> copy;
    synchronized (regLock) { copy = new ArrayList<>(keys); }
    for (SelectionKey k : copy) k.cancel();
  }
  protected abstract void implCloseSelectableChannel() throws IOException;

  public final boolean isBlocking() { return blocking; }
  public final Object blockingLock() { return blockLock; }

  public final SelectableChannel configureBlocking(boolean block) throws IOException {
    synchronized (blockLock) {
      if (!isOpen()) throw new java.nio.channels.ClosedChannelException();
      if (blocking == block) return this;
      if (block && isRegistered()) throw new IllegalBlockingModeException();
      implConfigureBlocking(block);
      blocking = block;
    }
    return this;
  }
  protected abstract void implConfigureBlocking(boolean block) throws IOException;
}
