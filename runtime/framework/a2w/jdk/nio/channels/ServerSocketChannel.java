// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.nio.channels;

import a2w.jdk.net.SocketAddress;
import a2w.jdk.nio.channels.spi.SelectorProvider;
import java.io.IOException;

/** A selectable channel for stream-oriented listening sockets. */
public abstract class ServerSocketChannel extends a2w.jdk.nio.channels.spi.AbstractSelectableChannel implements NetworkChannel {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ServerSocketChannel(a2w.Hidden hidden) { super((a2w.Hidden) null); }
  protected ServerSocketChannel(SelectorProvider provider) { super(provider); }

  /** Opens a server-socket channel. */
  public static ServerSocketChannel open() throws IOException { return SelectorProvider.provider().openServerSocketChannel(); }
  public final int validOps() { return SelectionKey.OP_ACCEPT; }
  /** binds with the default backlog */
  public final ServerSocketChannel bind(SocketAddress local) throws IOException { return bind(local, 0); }
  public abstract ServerSocketChannel bind(SocketAddress local, int backlog) throws IOException;
  public abstract <T> ServerSocketChannel setOption(a2w.jdk.net.SocketOption<T> name, T value) throws IOException;
  public abstract a2w.jdk.net.ServerSocket socket();
  public abstract SocketChannel accept() throws IOException;
  public abstract SocketAddress getLocalAddress() throws IOException;
}
