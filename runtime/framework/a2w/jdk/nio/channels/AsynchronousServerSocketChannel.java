// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.nio.channels;

import a2w.jdk.net.SocketAddress;
import a2w.jdk.nio.channels.spi.AsynchronousChannelProvider;
import a2w.jdk.util.concurrent.Future;
import java.io.IOException;

/** An asynchronous channel for stream-oriented listening sockets. */
public abstract class AsynchronousServerSocketChannel implements AsynchronousChannel, NetworkChannel {
  private final AsynchronousChannelProvider provider;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AsynchronousServerSocketChannel(a2w.Hidden hidden) { provider = null; }
  protected AsynchronousServerSocketChannel(AsynchronousChannelProvider provider) { this.provider = provider; }

  public final AsynchronousChannelProvider provider() { return provider; }
  /** Opens a channel in the group (null: the default group). */
  public static AsynchronousServerSocketChannel open(AsynchronousChannelGroup group) throws IOException {
    AsynchronousChannelProvider p = group == null ? AsynchronousChannelProvider.provider() : group.provider();
    return p.openAsynchronousServerSocketChannel(group);
  }
  public static AsynchronousServerSocketChannel open() throws IOException { return open(null); }
  /** binds with the default backlog */
  public final AsynchronousServerSocketChannel bind(SocketAddress local) throws IOException { return bind(local, 0); }
  public abstract AsynchronousServerSocketChannel bind(SocketAddress local, int backlog) throws IOException;
  public abstract <T> AsynchronousServerSocketChannel setOption(a2w.jdk.net.SocketOption<T> name, T value) throws IOException;
  public abstract <A> void accept(A attachment, CompletionHandler<AsynchronousSocketChannel, ? super A> handler);
  public abstract Future<AsynchronousSocketChannel> accept();
  public abstract SocketAddress getLocalAddress() throws IOException;
}
