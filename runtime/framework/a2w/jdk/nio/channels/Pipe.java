// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.nio.channels;

import a2w.jdk.nio.channels.spi.SelectorProvider;
import java.io.IOException;

/** A pair of channels that implements a unidirectional pipe. */
public abstract class Pipe {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Pipe(a2w.Hidden hidden) { }
  protected Pipe() { }

  /** Opens a pipe. */
  public static Pipe open() throws IOException { return SelectorProvider.provider().openPipe(); }
  public abstract SourceChannel source();
  public abstract SinkChannel sink();

  /** A channel representing the readable end of a Pipe. */
  public static abstract class SourceChannel extends a2w.jdk.nio.channels.spi.AbstractSelectableChannel
      implements java.nio.channels.ReadableByteChannel, ScatteringByteChannel {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public SourceChannel(a2w.Hidden hidden) { super((a2w.Hidden) null); }
    protected SourceChannel(SelectorProvider provider) { super(provider); }
    public final int validOps() { return SelectionKey.OP_READ; }
  }

  /** A channel representing the writable end of a Pipe. */
  public static abstract class SinkChannel extends a2w.jdk.nio.channels.spi.AbstractSelectableChannel
      implements java.nio.channels.WritableByteChannel, GatheringByteChannel {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public SinkChannel(a2w.Hidden hidden) { super((a2w.Hidden) null); }
    protected SinkChannel(SelectorProvider provider) { super(provider); }
    public final int validOps() { return SelectionKey.OP_WRITE; }
  }
}
