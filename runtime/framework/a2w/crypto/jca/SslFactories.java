package a2w.crypto.jca;

import a2w.jdk.javax.net.ssl.SSLServerSocketFactory;
import a2w.jdk.javax.net.ssl.SSLSocketFactory;
import a2w.jdk.net.InetAddress;
import a2w.jdk.net.ServerSocket;
import a2w.jdk.net.Socket;
import java.io.IOException;
import java.io.InputStream;

/** AndroidOpenSSL's socket factories: sockets with a copy of the SSLContext's parameters. */
final class SslFactories {
  private SslFactories() {}

  static SslParams clientParams(SslParams base) {
    SslParams p = base.copy();
    p.client = true;
    p.clientModeSet = true;
    return p;
  }

  static final class SocketFactory extends SSLSocketFactory {
    private final SslParams base;
    SocketFactory(SslParams base) { this.base = base; }
    @Override public String[] getDefaultCipherSuites() { return base.getEnabledSuites(); }
    @Override public String[] getSupportedCipherSuites() { return SslParams.supportedSuites(); }
    @Override public Socket createSocket() throws IOException { return new SslSocketImpl(clientParams(base)); }
    @Override public Socket createSocket(String host, int port) throws IOException { return new SslSocketImpl(clientParams(base), host, port); }
    @Override public Socket createSocket(String host, int port, InetAddress localHost, int localPort) throws IOException {
      return new SslSocketImpl(clientParams(base), host, port, localHost, localPort);
    }
    @Override public Socket createSocket(InetAddress host, int port) throws IOException { return new SslSocketImpl(clientParams(base), host, port); }
    @Override public Socket createSocket(InetAddress address, int port, InetAddress localAddress, int localPort) throws IOException {
      return new SslSocketImpl(clientParams(base), address, port, localAddress, localPort);
    }
    @Override public Socket createSocket(Socket s, String host, int port, boolean autoClose) throws IOException {
      return new SslSocketImpl(clientParams(base), s, host, port, autoClose, null);
    }
    @Override public Socket createSocket(Socket s, InputStream consumed, boolean autoClose) throws IOException {
      SslParams p = base.copy();
      p.client = false;
      p.clientModeSet = true;
      return new SslSocketImpl(p, s, null, s.getPort(), autoClose, consumed);
    }
  }

  static final class ServerSocketFactory extends SSLServerSocketFactory {
    private final SslParams base;
    ServerSocketFactory(SslParams base) { this.base = base; }
    private SslParams params() {
      SslParams p = base.copy();
      p.client = false;
      p.clientModeSet = false;
      return p;
    }
    @Override public String[] getDefaultCipherSuites() { return base.getEnabledSuites(); }
    @Override public String[] getSupportedCipherSuites() { return SslParams.supportedSuites(); }
    @Override public ServerSocket createServerSocket() throws IOException { return new SslServerSocketImpl(params()); }
    @Override public ServerSocket createServerSocket(int port) throws IOException { return new SslServerSocketImpl(params(), port); }
    @Override public ServerSocket createServerSocket(int port, int backlog) throws IOException { return new SslServerSocketImpl(params(), port, backlog); }
    @Override public ServerSocket createServerSocket(int port, int backlog, InetAddress ifAddress) throws IOException {
      return new SslServerSocketImpl(params(), port, backlog, ifAddress);
    }
  }
}
