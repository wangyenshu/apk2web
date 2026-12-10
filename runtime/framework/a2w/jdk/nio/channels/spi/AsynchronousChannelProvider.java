// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.nio.channels.spi;

import a2w.jdk.nio.channels.AsynchronousChannelGroup;
import a2w.jdk.nio.channels.AsynchronousServerSocketChannel;
import a2w.jdk.nio.channels.AsynchronousSocketChannel;
import java.io.IOException;

/** Service-provider class for asynchronous channels. */
public abstract class AsynchronousChannelProvider {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AsynchronousChannelProvider(a2w.Hidden hidden) { }
  protected AsynchronousChannelProvider() { }

  /** the system-wide default provider */
  public static AsynchronousChannelProvider provider() { return a2w.jdk.nio.channels.A2wAsyncChannels.PROVIDER; }

  public abstract AsynchronousChannelGroup openAsynchronousChannelGroup(int nThreads, a2w.jdk.util.concurrent.ThreadFactory threadFactory) throws IOException;
  public abstract AsynchronousChannelGroup openAsynchronousChannelGroup(a2w.jdk.util.concurrent.ExecutorService executor, int initialSize) throws IOException;
  public abstract AsynchronousServerSocketChannel openAsynchronousServerSocketChannel(AsynchronousChannelGroup group) throws IOException;
  public abstract AsynchronousSocketChannel openAsynchronousSocketChannel(AsynchronousChannelGroup group) throws IOException;
}
