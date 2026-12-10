// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.nio.channels;

import a2w.jdk.net.SocketAddress;
import a2w.jdk.nio.channels.spi.SelectorProvider;
import java.io.IOException;
import java.nio.ByteBuffer;

/** A selectable channel for datagram-oriented sockets. */
public abstract class DatagramChannel extends a2w.jdk.nio.channels.spi.AbstractSelectableChannel
    implements java.nio.channels.ByteChannel, ScatteringByteChannel, GatheringByteChannel, MulticastChannel {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DatagramChannel(a2w.Hidden hidden) { super((a2w.Hidden) null); }
  protected DatagramChannel(SelectorProvider provider) { super(provider); }

  /** Opens a datagram channel. */
  public static DatagramChannel open() throws IOException { return SelectorProvider.provider().openDatagramChannel(); }
  /** Opens a datagram channel of the protocol family. */
  public static DatagramChannel open(a2w.jdk.net.ProtocolFamily family) throws IOException { return SelectorProvider.provider().openDatagramChannel(family); }
  public final int validOps() { return SelectionKey.OP_READ | SelectionKey.OP_WRITE; }

  public abstract DatagramChannel bind(SocketAddress local) throws IOException;
  public abstract <T> DatagramChannel setOption(a2w.jdk.net.SocketOption<T> name, T value) throws IOException;
  public abstract a2w.jdk.net.DatagramSocket socket();
  public abstract boolean isConnected();
  public abstract DatagramChannel connect(SocketAddress remote) throws IOException;
  public abstract DatagramChannel disconnect() throws IOException;
  public abstract SocketAddress getRemoteAddress() throws IOException;
  public abstract SocketAddress receive(ByteBuffer dst) throws IOException;
  public abstract int send(ByteBuffer src, SocketAddress target) throws IOException;
  public abstract int read(ByteBuffer dst) throws IOException;
  public abstract long read(ByteBuffer[] dsts, int offset, int length) throws IOException;
  public final long read(ByteBuffer[] dsts) throws IOException { return read(dsts, 0, dsts.length); }
  public abstract int write(ByteBuffer src) throws IOException;
  public abstract long write(ByteBuffer[] srcs, int offset, int length) throws IOException;
  public final long write(ByteBuffer[] srcs) throws IOException { return write(srcs, 0, srcs.length); }
  public abstract SocketAddress getLocalAddress() throws IOException;
}
