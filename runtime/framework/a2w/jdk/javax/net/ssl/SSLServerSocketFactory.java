package a2w.jdk.javax.net.ssl;

import a2w.jdk.net.InetAddress;
import a2w.jdk.net.ServerSocket;
import java.io.IOException;

/** javax.net.ssl.SSLServerSocketFactory: the default is the default SSLContext's. */
public abstract class SSLServerSocketFactory extends a2w.jdk.javax.net.ServerSocketFactory {
  private static SSLServerSocketFactory theFactory;

  protected SSLServerSocketFactory() {}

  public static synchronized a2w.jdk.javax.net.ServerSocketFactory getDefault() {
    if (theFactory == null) {
      try {
        theFactory = SSLContext.getDefault().getServerSocketFactory();
      } catch (a2w.jdk.NoSuchAlgorithmException | RuntimeException e) {
        theFactory = new Unavailable(e);
      }
    }
    return theFactory;
  }

  public abstract String[] getDefaultCipherSuites();
  public abstract String[] getSupportedCipherSuites();

  static final class Unavailable extends SSLServerSocketFactory {
    private final Exception reason;
    Unavailable(Exception reason) { this.reason = reason; }
    private IOException fail() { return new SSLSocketFactory.SocketExceptionWithCause(reason); }
    @Override public String[] getDefaultCipherSuites() { return new String[0]; }
    @Override public String[] getSupportedCipherSuites() { return new String[0]; }
    @Override public ServerSocket createServerSocket() throws IOException { throw fail(); }
    @Override public ServerSocket createServerSocket(int port) throws IOException { throw fail(); }
    @Override public ServerSocket createServerSocket(int port, int backlog) throws IOException { throw fail(); }
    @Override public ServerSocket createServerSocket(int port, int backlog, InetAddress ifAddress) throws IOException { throw fail(); }
  }
}
