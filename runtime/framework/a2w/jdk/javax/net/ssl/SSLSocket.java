package a2w.jdk.javax.net.ssl;

import a2w.jdk.net.InetAddress;
import java.io.IOException;
import java.util.List;
import java.util.function.BiFunction;

/** javax.net.ssl.SSLSocket: the base class's conveniences (AndroidOpenSSL's socket is a2w.crypto.jca.SslSocketImpl). */
public abstract class SSLSocket extends a2w.jdk.net.Socket {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SSLSocket(a2w.Hidden hidden) { super(); }
  protected SSLSocket() { super(); }
  protected SSLSocket(String host, int port) throws IOException, a2w.jdk.net.UnknownHostException { super(host, port); }
  protected SSLSocket(InetAddress address, int port) throws IOException { super(address, port); }
  protected SSLSocket(String host, int port, InetAddress clientAddress, int clientPort) throws IOException, a2w.jdk.net.UnknownHostException {
    super(host, port, clientAddress, clientPort);
  }
  protected SSLSocket(InetAddress address, int port, InetAddress clientAddress, int clientPort) throws IOException {
    super(address, port, clientAddress, clientPort);
  }

  public abstract String[] getSupportedCipherSuites();
  public abstract String[] getEnabledCipherSuites();
  public abstract void setEnabledCipherSuites(String[] suites);
  public abstract String[] getSupportedProtocols();
  public abstract String[] getEnabledProtocols();
  public abstract void setEnabledProtocols(String[] protocols);
  public abstract SSLSession getSession();
  public SSLSession getHandshakeSession() { throw new UnsupportedOperationException(); }
  public abstract void addHandshakeCompletedListener(HandshakeCompletedListener listener);
  public abstract void removeHandshakeCompletedListener(HandshakeCompletedListener listener);
  public abstract void startHandshake() throws IOException;
  public abstract void setUseClientMode(boolean mode);
  public abstract boolean getUseClientMode();
  public abstract void setNeedClientAuth(boolean need);
  public abstract boolean getNeedClientAuth();
  public abstract void setWantClientAuth(boolean want);
  public abstract boolean getWantClientAuth();
  public abstract void setEnableSessionCreation(boolean flag);
  public abstract boolean getEnableSessionCreation();

  public SSLParameters getSSLParameters() {
    SSLParameters params = new SSLParameters();
    params.setCipherSuites(getEnabledCipherSuites());
    params.setProtocols(getEnabledProtocols());
    if (getNeedClientAuth()) params.setNeedClientAuth(true);
    else if (getWantClientAuth()) params.setWantClientAuth(true);
    return params;
  }

  public void setSSLParameters(SSLParameters params) {
    String[] s = params.getCipherSuites();
    if (s != null) setEnabledCipherSuites(s);
    s = params.getProtocols();
    if (s != null) setEnabledProtocols(s);
    if (params.getNeedClientAuth()) setNeedClientAuth(true);
    else if (params.getWantClientAuth()) setWantClientAuth(true);
    else setWantClientAuth(false);
  }

  public String getApplicationProtocol() { throw new UnsupportedOperationException(); }
  public String getHandshakeApplicationProtocol() { throw new UnsupportedOperationException(); }
  public void setHandshakeApplicationProtocolSelector(BiFunction<SSLSocket, List<String>, String> selector) { throw new UnsupportedOperationException(); }
  public BiFunction<SSLSocket, List<String>, String> getHandshakeApplicationProtocolSelector() { throw new UnsupportedOperationException(); }

  @Override public String toString() { return "SSL" + super.toString(); }
}
