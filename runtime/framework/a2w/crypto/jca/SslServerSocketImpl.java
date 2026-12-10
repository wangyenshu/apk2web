package a2w.crypto.jca;

import a2w.jdk.javax.net.ssl.SSLParameters;
import a2w.jdk.javax.net.ssl.SSLServerSocket;
import a2w.jdk.net.InetAddress;
import a2w.jdk.net.Socket;
import java.io.IOException;

/** AndroidOpenSSL's SSLServerSocket: accepted connections are server-mode SslSocketImpls with this socket's parameters. */
public final class SslServerSocketImpl extends SSLServerSocket {
  private final SslParams params;

  SslServerSocketImpl(SslParams params) throws IOException {
    super();
    this.params = params;
  }
  SslServerSocketImpl(SslParams params, int port) throws IOException {
    super(port);
    this.params = params;
  }
  SslServerSocketImpl(SslParams params, int port, int backlog) throws IOException {
    super(port, backlog);
    this.params = params;
  }
  SslServerSocketImpl(SslParams params, int port, int backlog, InetAddress address) throws IOException {
    super(port, backlog, address);
    this.params = params;
  }

  @Override public Socket accept() throws IOException {
    SslParams p;
    synchronized (this) {
      p = params.copy();
    }
    if (!p.clientModeSet) p.client = false;
    p.clientModeSet = true;
    SslSocketImpl s = new SslSocketImpl(p);
    implAccept(s);
    return s;
  }

  @Override public String[] getSupportedCipherSuites() { return SslParams.supportedSuites(); }
  @Override public synchronized String[] getEnabledCipherSuites() { return params.getEnabledSuites(); }
  @Override public synchronized void setEnabledCipherSuites(String[] suites) { params.setEnabledSuites(suites); }
  @Override public String[] getSupportedProtocols() { return SslParams.SUPPORTED_PROTOCOLS.clone(); }
  @Override public synchronized String[] getEnabledProtocols() { return params.enabledProtocols.clone(); }
  @Override public synchronized void setEnabledProtocols(String[] protocols) { params.setEnabledProtocols(protocols); }
  @Override public synchronized void setNeedClientAuth(boolean need) { params.setNeedClientAuth(need); }
  @Override public synchronized boolean getNeedClientAuth() { return params.needClientAuth; }
  @Override public synchronized void setWantClientAuth(boolean want) { params.setWantClientAuth(want); }
  @Override public synchronized boolean getWantClientAuth() { return params.wantClientAuth; }
  @Override public synchronized void setUseClientMode(boolean mode) {
    params.client = mode;
    params.clientModeSet = true;
  }
  @Override public synchronized boolean getUseClientMode() { return params.clientModeSet && params.client; }
  @Override public synchronized void setEnableSessionCreation(boolean flag) { params.sessionCreation = flag; }
  @Override public synchronized boolean getEnableSessionCreation() { return params.sessionCreation; }
  @Override public synchronized SSLParameters getSSLParameters() { return params.toParameters(); }
  @Override public synchronized void setSSLParameters(SSLParameters p) { params.apply(p); }
}
