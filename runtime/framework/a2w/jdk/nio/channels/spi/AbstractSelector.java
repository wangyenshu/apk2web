// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.nio.channels.spi;

import a2w.jdk.nio.channels.SelectionKey;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

/** Base implementation class for selectors: closing, cancelled keys and deregistration. */
public abstract class AbstractSelector extends a2w.jdk.nio.channels.Selector {
  private final SelectorProvider provider;
  private volatile boolean open = true;
  private final Set<SelectionKey> cancelledKeys = new HashSet<>();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AbstractSelector(a2w.Hidden hidden) { super((a2w.Hidden) null); provider = null; }
  protected AbstractSelector(SelectorProvider provider) {
    super();
    this.provider = provider;
  }

  void cancel(SelectionKey k) {
    synchronized (cancelledKeys) { cancelledKeys.add(k); }
  }

  public final void close() throws IOException {
    synchronized (this) {
      if (!open) return;
      open = false;
    }
    implCloseSelector();
  }
  protected abstract void implCloseSelector() throws IOException;
  public final boolean isOpen() { return open; }
  public final SelectorProvider provider() { return provider; }
  /** the keys cancelled and not yet deregistered (synchronize on the set to use it) */
  protected final Set<SelectionKey> cancelledKeys() { return cancelledKeys; }
  protected abstract SelectionKey register(AbstractSelectableChannel ch, int ops, Object att);
  /** removes the key from its channel's key set */
  protected final void deregister(AbstractSelectionKey key) {
    key.invalidate();
    ((AbstractSelectableChannel) key.channel()).removeKey(key);
  }
  /** (marks an I/O operation that may block: the page's selectors are woken by wakeup and close) */
  protected final void begin() { }
  protected final void end() { }
}
