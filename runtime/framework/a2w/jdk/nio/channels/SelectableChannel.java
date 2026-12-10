// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.nio.channels;

/** A channel that can be multiplexed via a Selector. */
public abstract class SelectableChannel extends a2w.jdk.nio.channels.spi.AbstractInterruptibleChannel implements java.nio.channels.Channel {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SelectableChannel(a2w.Hidden hidden) { super(); }
  protected SelectableChannel() { super(); }

  public abstract a2w.jdk.nio.channels.spi.SelectorProvider provider();
  public abstract int validOps();
  public abstract boolean isRegistered();
  public abstract SelectionKey keyFor(Selector sel);
  public abstract SelectionKey register(Selector sel, int ops, Object att) throws java.nio.channels.ClosedChannelException;
  /** registers with no attachment */
  public final SelectionKey register(Selector sel, int ops) throws java.nio.channels.ClosedChannelException { return register(sel, ops, null); }
  public abstract SelectableChannel configureBlocking(boolean block) throws java.io.IOException;
  public abstract boolean isBlocking();
  public abstract Object blockingLock();
}
