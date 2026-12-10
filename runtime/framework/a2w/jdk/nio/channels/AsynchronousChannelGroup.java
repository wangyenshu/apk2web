// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package a2w.jdk.nio.channels;

import a2w.jdk.nio.channels.spi.AsynchronousChannelProvider;
import java.io.IOException;

/** A grouping of asynchronous channels for the purpose of resource sharing. */
public abstract class AsynchronousChannelGroup {
  private final AsynchronousChannelProvider provider;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AsynchronousChannelGroup(a2w.Hidden hidden) { provider = null; }
  protected AsynchronousChannelGroup(AsynchronousChannelProvider provider) { this.provider = provider; }

  public final AsynchronousChannelProvider provider() { return provider; }
  /** a group of a fixed number of threads made by the factory */
  public static AsynchronousChannelGroup withFixedThreadPool(int nThreads, a2w.jdk.util.concurrent.ThreadFactory threadFactory) throws IOException {
    return AsynchronousChannelProvider.provider().openAsynchronousChannelGroup(nThreads, threadFactory);
  }
  /** a group whose tasks the executor runs (initialSize: a hint) */
  public static AsynchronousChannelGroup withCachedThreadPool(a2w.jdk.util.concurrent.ExecutorService executor, int initialSize) throws IOException {
    return AsynchronousChannelProvider.provider().openAsynchronousChannelGroup(executor, initialSize);
  }
  /** a group whose tasks the executor runs */
  public static AsynchronousChannelGroup withThreadPool(a2w.jdk.util.concurrent.ExecutorService executor) throws IOException {
    return AsynchronousChannelProvider.provider().openAsynchronousChannelGroup(executor, 0);
  }
  public abstract boolean isShutdown();
  public abstract boolean isTerminated();
  public abstract void shutdown();
  public abstract void shutdownNow() throws IOException;
  public abstract boolean awaitTermination(long timeout, java.util.concurrent.TimeUnit unit) throws InterruptedException;
}
