package a2w.jdk.javax.net.ssl;

import a2w.jdk.security.KeyManagementException;
import java.security.SecureRandom;

/** javax.net.ssl.SSLContextSpi: the default and supported parameters are those of a new socket, as in the JDK. */
public abstract class SSLContextSpi {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SSLContextSpi(a2w.Hidden hidden) { }
  public SSLContextSpi() { }

  protected abstract void engineInit(KeyManager[] km, TrustManager[] tm, SecureRandom sr) throws KeyManagementException;
  protected abstract SSLSocketFactory engineGetSocketFactory();
  protected abstract SSLServerSocketFactory engineGetServerSocketFactory();
  protected abstract SSLEngine engineCreateSSLEngine();
  protected abstract SSLEngine engineCreateSSLEngine(String host, int port);
  protected abstract SSLSessionContext engineGetServerSessionContext();
  protected abstract SSLSessionContext engineGetClientSessionContext();

  private SSLSocket getDefaultSocket() {
    try {
      SSLSocketFactory factory = engineGetSocketFactory();
      return (SSLSocket) factory.createSocket();
    } catch (java.io.IOException e) {
      throw new UnsupportedOperationException("Could not obtain parameters", e);
    }
  }

  protected SSLParameters engineGetDefaultSSLParameters() {
    SSLSocket socket = getDefaultSocket();
    return socket.getSSLParameters();
  }

  protected SSLParameters engineGetSupportedSSLParameters() {
    SSLSocket socket = getDefaultSocket();
    SSLParameters params = socket.getSSLParameters();
    params.setCipherSuites(socket.getSupportedCipherSuites());
    params.setProtocols(socket.getSupportedProtocols());
    return params;
  }
}
