package a2w.jdk.javax.net;

import a2w.jdk.net.InetAddress;
import a2w.jdk.net.Socket;
import java.io.IOException;

/** javax.net.SocketFactory: the default factory makes plain java.net sockets. */
public abstract class SocketFactory {
  private static SocketFactory theFactory;
  protected SocketFactory() {}
  public static synchronized SocketFactory getDefault() {
    if (theFactory == null) theFactory = new Plain();
    return theFactory;
  }
  public Socket createSocket() throws IOException { throw new a2w.jdk.net.SocketException("Unconnected sockets not implemented"); }
  public abstract Socket createSocket(String host, int port) throws IOException, a2w.jdk.net.UnknownHostException;
  public abstract Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException, a2w.jdk.net.UnknownHostException;
  public abstract Socket createSocket(InetAddress host, int port) throws IOException;
  public abstract Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) throws IOException;
  static final class Plain extends SocketFactory {
    @Override public Socket createSocket() { return new Socket(); }
    @Override public Socket createSocket(String host, int port) throws IOException { return new Socket(host, port); }
    @Override public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException {
      return new Socket(host, port, localHost, localPort);
    }
    @Override public Socket createSocket(InetAddress host, int port) throws IOException { return new Socket(host, port); }
    @Override public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) throws IOException {
      return new Socket(address, port, localAddress, localPort);
    }
  }
}
