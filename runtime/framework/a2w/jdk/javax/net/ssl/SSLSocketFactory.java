package a2w.jdk.javax.net.ssl;

import a2w.jdk.net.InetAddress;
import a2w.jdk.net.Socket;
import java.io.IOException;

/** javax.net.ssl.SSLSocketFactory: the default is the default SSLContext's (AndroidOpenSSL's TLS over the app's sockets). */
public abstract class SSLSocketFactory extends a2w.jdk.javax.net.SocketFactory {
  private static SSLSocketFactory theFactory;

  public SSLSocketFactory() {}

  public static synchronized a2w.jdk.javax.net.SocketFactory getDefault() {
    if (theFactory == null) {
      try {
        theFactory = SSLContext.getDefault().getSocketFactory();
      } catch (a2w.jdk.NoSuchAlgorithmException | RuntimeException e) {
        theFactory = new Unavailable(e);
      }
    }
    return theFactory;
  }

  public abstract String[] getDefaultCipherSuites();
  public abstract String[] getSupportedCipherSuites();
  public abstract Socket createSocket(Socket s, String host, int port, boolean autoClose) throws IOException;
  /** (API 24) a server socket over an accepted socket whose first bytes were already read */
  public Socket createSocket(Socket s, java.io.InputStream consumed, boolean autoClose) throws IOException {
    throw new UnsupportedOperationException();
  }

  /** the factory when no SSLContext could be made: every socket fails, as the JDK's DefaultSSLSocketFactory does */
  static final class Unavailable extends SSLSocketFactory {
    private final Exception reason;
    Unavailable(Exception reason) { this.reason = reason; }
    private SocketExceptionWithCause fail() { return new SocketExceptionWithCause(reason); }
    @Override public String[] getDefaultCipherSuites() { return new String[0]; }
    @Override public String[] getSupportedCipherSuites() { return new String[0]; }
    @Override public Socket createSocket() throws IOException { throw fail(); }
    @Override public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws IOException { throw fail(); }
    @Override public Socket createSocket(String host, int port) throws IOException { throw fail(); }
    @Override public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException { throw fail(); }
    @Override public Socket createSocket(InetAddress host, int port) throws IOException { throw fail(); }
    @Override public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) throws IOException { throw fail(); }
  }

  static final class SocketExceptionWithCause extends a2w.jdk.net.SocketException {
    SocketExceptionWithCause(Exception cause) {
      super(cause.toString());
      initCause(cause);
    }
  }
}
