// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.nio.channels;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/** A multiplexor of SelectableChannel objects. */
public abstract class Selector implements java.io.Closeable {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Selector(a2w.Hidden hidden) { }
  protected Selector() { }

  /** Opens a selector of the default provider. */
  public static Selector open() throws IOException { return a2w.jdk.nio.channels.spi.SelectorProvider.provider().openSelector(); }

  public abstract boolean isOpen();
  public abstract a2w.jdk.nio.channels.spi.SelectorProvider provider();
  public abstract Set<SelectionKey> keys();
  public abstract Set<SelectionKey> selectedKeys();
  public abstract int selectNow() throws IOException;
  public abstract int select(long timeout) throws IOException;
  public abstract int select() throws IOException;

  /** selects (waiting at most timeout ms, 0: without limit) and gives each selected key to the action instead of the selected-key set */
  public int select(Consumer<SelectionKey> action, long timeout) throws IOException {
    if (timeout < 0) throw new IllegalArgumentException("Negative timeout");
    return doSelect(Objects.requireNonNull(action), timeout);
  }
  public int select(Consumer<SelectionKey> action) throws IOException { return select(action, 0); }
  public int selectNow(Consumer<SelectionKey> action) throws IOException { return doSelect(Objects.requireNonNull(action), -1); }

  private int doSelect(Consumer<SelectionKey> action, long timeout) throws IOException {
    synchronized (this) {
      Set<SelectionKey> selected = selectedKeys();
      synchronized (selected) {
        selected.clear();
        int n = timeout < 0 ? selectNow() : select(timeout);
        // (the action may cancel keys or select again: a copy)
        List<SelectionKey> keys = new ArrayList<>(selected);
        selected.clear();
        for (SelectionKey k : keys) {
          action.accept(k);
          if (!isOpen()) throw new ClosedSelectorException();
        }
        return n;
      }
    }
  }

  public abstract Selector wakeup();
  public abstract void close() throws IOException;
}
