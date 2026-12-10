package a2w.jdk.javax.net;

import a2w.jdk.net.InetAddress;
import a2w.jdk.net.ServerSocket;
import java.io.IOException;

/** javax.net.ServerSocketFactory: the default factory makes plain java.net server sockets. */
public abstract class ServerSocketFactory {
  private static ServerSocketFactory theFactory;
  protected ServerSocketFactory() {}
  public static synchronized ServerSocketFactory getDefault() {
    if (theFactory == null) theFactory = new Plain();
    return theFactory;
  }
  public ServerSocket createServerSocket() throws IOException { throw new a2w.jdk.net.SocketException("Unbound server sockets not implemented"); }
  public abstract ServerSocket createServerSocket(int port) throws IOException;
  public abstract ServerSocket createServerSocket(int port, int backlog) throws IOException;
  public abstract ServerSocket createServerSocket(int port, int backlog, InetAddress ifAddress) throws IOException;
  static final class Plain extends ServerSocketFactory {
    @Override public ServerSocket createServerSocket() throws IOException { return new ServerSocket(); }
    @Override public ServerSocket createServerSocket(int port) throws IOException { return new ServerSocket(port); }
    @Override public ServerSocket createServerSocket(int port, int backlog) throws IOException { return new ServerSocket(port, backlog); }
    @Override public ServerSocket createServerSocket(int port, int backlog, InetAddress ifAddress) throws IOException {
      return new ServerSocket(port, backlog, ifAddress);
    }
  }
}
