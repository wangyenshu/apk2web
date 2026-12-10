// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.nio.channels;

import a2w.jdk.net.SocketAddress;
import a2w.jdk.nio.channels.spi.AsynchronousChannelProvider;
import a2w.jdk.util.concurrent.Future;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.concurrent.TimeUnit;

/** An asynchronous channel for stream-oriented connecting sockets. */
public abstract class AsynchronousSocketChannel implements AsynchronousByteChannel, NetworkChannel {
  private final AsynchronousChannelProvider provider;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AsynchronousSocketChannel(a2w.Hidden hidden) { provider = null; }
  protected AsynchronousSocketChannel(AsynchronousChannelProvider provider) { this.provider = provider; }

  public final AsynchronousChannelProvider provider() { return provider; }
  /** Opens a channel in the group (null: the default group). */
  public static AsynchronousSocketChannel open(AsynchronousChannelGroup group) throws IOException {
    AsynchronousChannelProvider p = group == null ? AsynchronousChannelProvider.provider() : group.provider();
    return p.openAsynchronousSocketChannel(group);
  }
  public static AsynchronousSocketChannel open() throws IOException { return open(null); }

  public abstract AsynchronousSocketChannel bind(SocketAddress local) throws IOException;
  public abstract <T> AsynchronousSocketChannel setOption(a2w.jdk.net.SocketOption<T> name, T value) throws IOException;
  public abstract AsynchronousSocketChannel shutdownInput() throws IOException;
  public abstract AsynchronousSocketChannel shutdownOutput() throws IOException;
  public abstract SocketAddress getRemoteAddress() throws IOException;
  public abstract <A> void connect(SocketAddress remote, A attachment, CompletionHandler<Void, ? super A> handler);
  public abstract Future<Void> connect(SocketAddress remote);
  public abstract <A> void read(ByteBuffer dst, long timeout, TimeUnit unit, A attachment, CompletionHandler<Integer, ? super A> handler);
  /** reads with no timeout */
  public final <A> void read(ByteBuffer dst, A attachment, CompletionHandler<Integer, ? super A> handler) {
    read(dst, 0L, TimeUnit.MILLISECONDS, attachment, handler);
  }
  public abstract Future<Integer> read(ByteBuffer dst);
  public abstract <A> void read(ByteBuffer[] dsts, int offset, int length, long timeout, TimeUnit unit, A attachment, CompletionHandler<Long, ? super A> handler);
  public abstract <A> void write(ByteBuffer src, long timeout, TimeUnit unit, A attachment, CompletionHandler<Integer, ? super A> handler);
  /** writes with no timeout */
  public final <A> void write(ByteBuffer src, A attachment, CompletionHandler<Integer, ? super A> handler) {
    write(src, 0L, TimeUnit.MILLISECONDS, attachment, handler);
  }
  public abstract Future<Integer> write(ByteBuffer src);
  public abstract <A> void write(ByteBuffer[] srcs, int offset, int length, long timeout, TimeUnit unit, A attachment, CompletionHandler<Long, ? super A> handler);
  public abstract SocketAddress getLocalAddress() throws IOException;
}
