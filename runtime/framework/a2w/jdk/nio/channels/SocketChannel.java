// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.nio.channels;

import a2w.jdk.net.SocketAddress;
import a2w.jdk.nio.channels.spi.SelectorProvider;
import java.io.IOException;
import java.nio.ByteBuffer;

/** A selectable channel for stream-oriented connecting sockets. */
public abstract class SocketChannel extends a2w.jdk.nio.channels.spi.AbstractSelectableChannel
    implements java.nio.channels.ByteChannel, ScatteringByteChannel, GatheringByteChannel, NetworkChannel {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SocketChannel(a2w.Hidden hidden) { super((a2w.Hidden) null); }
  protected SocketChannel(SelectorProvider provider) { super(provider); }

  /** Opens a socket channel. */
  public static SocketChannel open() throws IOException { return SelectorProvider.provider().openSocketChannel(); }
  /** Opens a socket channel and connects it to a remote address. */
  public static SocketChannel open(SocketAddress remote) throws IOException {
    SocketChannel sc = open();
    try {
      sc.connect(remote);
    } catch (Throwable x) {
      try { sc.close(); } catch (Throwable suppressed) { x.addSuppressed(suppressed); }
      throw x;
    }
    return sc;
  }
  public final int validOps() { return SelectionKey.OP_READ | SelectionKey.OP_WRITE | SelectionKey.OP_CONNECT; }

  public abstract SocketChannel bind(SocketAddress local) throws IOException;
  public abstract <T> SocketChannel setOption(a2w.jdk.net.SocketOption<T> name, T value) throws IOException;
  public abstract SocketChannel shutdownInput() throws IOException;
  public abstract SocketChannel shutdownOutput() throws IOException;
  public abstract a2w.jdk.net.Socket socket();
  public abstract boolean isConnected();
  public abstract boolean isConnectionPending();
  public abstract boolean connect(SocketAddress remote) throws IOException;
  public abstract boolean finishConnect() throws IOException;
  public abstract SocketAddress getRemoteAddress() throws IOException;
  public abstract int read(ByteBuffer dst) throws IOException;
  public abstract long read(ByteBuffer[] dsts, int offset, int length) throws IOException;
  public final long read(ByteBuffer[] dsts) throws IOException { return read(dsts, 0, dsts.length); }
  public abstract int write(ByteBuffer src) throws IOException;
  public abstract long write(ByteBuffer[] srcs, int offset, int length) throws IOException;
  public final long write(ByteBuffer[] srcs) throws IOException { return write(srcs, 0, srcs.length); }
  public abstract SocketAddress getLocalAddress() throws IOException;
}
