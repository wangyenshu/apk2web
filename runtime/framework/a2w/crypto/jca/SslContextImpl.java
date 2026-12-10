package a2w.crypto.jca;

import a2w.jdk.javax.net.ssl.KeyManager;
import a2w.jdk.javax.net.ssl.SSLContextSpi;
import a2w.jdk.javax.net.ssl.SSLEngine;
import a2w.jdk.javax.net.ssl.SSLServerSocketFactory;
import a2w.jdk.javax.net.ssl.SSLSessionContext;
import a2w.jdk.javax.net.ssl.SSLSocketFactory;
import a2w.jdk.javax.net.ssl.TrustManager;
import a2w.jdk.security.KeyManagementException;
import java.security.SecureRandom;

/**
 * AndroidOpenSSL's SSLContext (Conscrypt's OpenSSLContextImpl): the protocols a context enables by default follow
 * its name (TLS, SSL and Default: TLSv1.2 and TLSv1.3).
 */
public class SslContextImpl extends SSLContextSpi {
  private final String[] protocols;
  private final SslSessionContextImpl clientSessions = new SslSessionContextImpl(10), serverSessions = new SslSessionContextImpl(100);
  private SslParams params;

  SslContextImpl(String protocol) { this.protocols = protocolsFor(protocol); }

  static String[] protocolsFor(String protocol) {
    switch (protocol) {
      case "TLSv1": return new String[] {"TLSv1"};
      case "TLSv1.1": return new String[] {"TLSv1", "TLSv1.1"};
      case "TLSv1.2": return new String[] {"TLSv1.2"};
      default: return new String[] {"TLSv1.2", "TLSv1.3"};
    }
  }

  @Override protected void engineInit(KeyManager[] km, TrustManager[] tm, SecureRandom sr) throws KeyManagementException {
    params = new SslParams(km, tm, sr, protocols, clientSessions, serverSessions);
  }

  private SslParams params() {
    if (params == null) throw new IllegalStateException("SSLContext is not initialized.");
    return params;
  }

  @Override protected SSLSocketFactory engineGetSocketFactory() { return new SslFactories.SocketFactory(params()); }
  @Override protected SSLServerSocketFactory engineGetServerSocketFactory() { return new SslFactories.ServerSocketFactory(params()); }
  @Override protected SSLEngine engineCreateSSLEngine() { return new SslEngineImpl(params().copy(), null, -1); }
  @Override protected SSLEngine engineCreateSSLEngine(String host, int port) { return new SslEngineImpl(params().copy(), host, port); }
  @Override protected SSLSessionContext engineGetServerSessionContext() { return serverSessions; }
  @Override protected SSLSessionContext engineGetClientSessionContext() { return clientSessions; }

  /** the "Default" context: the default trust manager, no key manager, and no init */
  static final class Default extends SslContextImpl {
    Default() {
      super("Default");
      try {
        super.engineInit(null, null, null);
      } catch (KeyManagementException e) {
        throw new IllegalStateException(e);
      }
    }
    @Override protected void engineInit(KeyManager[] km, TrustManager[] tm, SecureRandom sr) throws KeyManagementException {
      throw new KeyManagementException("Do not init() the default SSLContext ");
    }
  }
}
