// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.nio.channels.spi;

/** Base implementation class for selection keys: validity and cancellation. */
public abstract class AbstractSelectionKey extends a2w.jdk.nio.channels.SelectionKey {
  private volatile boolean valid = true;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AbstractSelectionKey(a2w.Hidden hidden) { super((a2w.Hidden) null); }
  protected AbstractSelectionKey() { super(); }

  public final boolean isValid() { return valid; }
  void invalidate() { valid = false; }

  /** cancels the key: invalid now, deregistered at the selector's next selection */
  public final void cancel() {
    synchronized (this) {
      if (!valid) return;
      valid = false;
    }
    ((AbstractSelector) selector()).cancel(this);
  }
}
