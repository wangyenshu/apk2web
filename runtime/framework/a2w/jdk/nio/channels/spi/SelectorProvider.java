// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in: the default provider's channels
// are the page's loopback sockets (a2w.jdk.nio.channels.A2wChannels).
package a2w.jdk.nio.channels.spi;

import a2w.jdk.nio.channels.DatagramChannel;
import a2w.jdk.nio.channels.Pipe;
import a2w.jdk.nio.channels.ServerSocketChannel;
import a2w.jdk.nio.channels.SocketChannel;
import java.io.IOException;

/** Service-provider class for selectors and selectable channels. */
public abstract class SelectorProvider {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SelectorProvider(a2w.Hidden hidden) { }
  protected SelectorProvider() { }

  /** the system-wide default provider */
  public static SelectorProvider provider() { return a2w.jdk.nio.channels.A2wChannels.PROVIDER; }

  public abstract DatagramChannel openDatagramChannel() throws IOException;
  public abstract DatagramChannel openDatagramChannel(a2w.jdk.net.ProtocolFamily family) throws IOException;
  public abstract Pipe openPipe() throws IOException;
  public abstract AbstractSelector openSelector() throws IOException;
  public abstract ServerSocketChannel openServerSocketChannel() throws IOException;
  public abstract SocketChannel openSocketChannel() throws IOException;
  /** the channel inherited from the entity that created this process: none */
  public java.nio.channels.Channel inheritedChannel() throws IOException { return null; }
}
