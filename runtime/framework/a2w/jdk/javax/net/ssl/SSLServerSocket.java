package a2w.jdk.javax.net.ssl;

import a2w.jdk.net.InetAddress;
import java.io.IOException;

/** javax.net.ssl.SSLServerSocket (AndroidOpenSSL's is a2w.crypto.jca.SslServerSocketImpl). */
public abstract class SSLServerSocket extends a2w.jdk.net.ServerSocket {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SSLServerSocket(a2w.Hidden hidden) throws IOException { super(); }
  protected SSLServerSocket() throws IOException { super(); }
  protected SSLServerSocket(int port) throws IOException { super(port); }
  protected SSLServerSocket(int port, int backlog) throws IOException { super(port, backlog); }
  protected SSLServerSocket(int port, int backlog, InetAddress address) throws IOException { super(port, backlog, address); }

  public abstract String[] getEnabledCipherSuites();
  public abstract void setEnabledCipherSuites(String[] suites);
  public abstract String[] getSupportedCipherSuites();
  public abstract String[] getSupportedProtocols();
  public abstract String[] getEnabledProtocols();
  public abstract void setEnabledProtocols(String[] protocols);
  public abstract void setNeedClientAuth(boolean need);
  public abstract boolean getNeedClientAuth();
  public abstract void setWantClientAuth(boolean want);
  public abstract boolean getWantClientAuth();
  public abstract void setUseClientMode(boolean mode);
  public abstract boolean getUseClientMode();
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

  @Override public String toString() { return "SSL" + super.toString(); }
}
