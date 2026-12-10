package a2w.jdk.javax.net.ssl;

import a2w.crypto.jca.Providers;
import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.security.KeyManagementException;
import a2w.jdk.security.NoSuchProviderException;
import a2w.jdk.security.Provider;
import java.security.SecureRandom;

/** javax.net.ssl.SSLContext: an SSLContextSpi from the providers (AndroidOpenSSL's TLS, TLSv1.x, SSL and Default). */
public class SSLContext {
  private static SSLContext defaultContext;
  private final SSLContextSpi contextSpi;
  private final Provider provider;
  private final String protocol;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SSLContext(a2w.Hidden hidden) { this(null, null, null); }

  protected SSLContext(SSLContextSpi contextSpi, Provider provider, String protocol) {
    this.contextSpi = contextSpi;
    this.provider = provider;
    this.protocol = protocol;
  }

  public static synchronized SSLContext getDefault() throws NoSuchAlgorithmException {
    if (defaultContext == null) defaultContext = getInstance("Default");
    return defaultContext;
  }

  public static synchronized void setDefault(SSLContext context) {
    if (context == null) throw new NullPointerException();
    defaultContext = context;
  }

  public static SSLContext getInstance(String protocol) throws NoSuchAlgorithmException {
    if (protocol == null) throw new NullPointerException("null protocol name");
    Providers.Found f = Providers.find("SSLContext", protocol);
    return new SSLContext((SSLContextSpi) f.spi, f.provider, protocol);
  }

  public static SSLContext getInstance(String protocol, String provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    if (protocol == null) throw new NullPointerException("null protocol name");
    Providers.Found f = Providers.find("SSLContext", protocol, provider);
    return new SSLContext((SSLContextSpi) f.spi, f.provider, protocol);
  }

  public static SSLContext getInstance(String protocol, Provider provider) throws NoSuchAlgorithmException {
    if (protocol == null) throw new NullPointerException("null protocol name");
    Providers.Found f = Providers.find("SSLContext", protocol, provider);
    return new SSLContext((SSLContextSpi) f.spi, f.provider, protocol);
  }

  public final String getProtocol() { return protocol; }
  public final Provider getProvider() { return provider; }

  public final void init(KeyManager[] km, TrustManager[] tm, SecureRandom random) throws KeyManagementException {
    contextSpi.engineInit(km, tm, random);
  }

  public final SSLSocketFactory getSocketFactory() { return contextSpi.engineGetSocketFactory(); }
  public final SSLServerSocketFactory getServerSocketFactory() { return contextSpi.engineGetServerSocketFactory(); }

  public final SSLEngine createSSLEngine() {
    try {
      return contextSpi.engineCreateSSLEngine();
    } catch (AbstractMethodError e) {
      UnsupportedOperationException u = new UnsupportedOperationException("Provider: " + getProvider() + " doesn't support this operation");
      u.initCause(e);
      throw u;
    }
  }

  public final SSLEngine createSSLEngine(String peerHost, int peerPort) {
    try {
      return contextSpi.engineCreateSSLEngine(peerHost, peerPort);
    } catch (AbstractMethodError e) {
      UnsupportedOperationException u = new UnsupportedOperationException("Provider: " + getProvider() + " does not support this operation");
      u.initCause(e);
      throw u;
    }
  }

  public final SSLSessionContext getServerSessionContext() { return contextSpi.engineGetServerSessionContext(); }
  public final SSLSessionContext getClientSessionContext() { return contextSpi.engineGetClientSessionContext(); }
  public final SSLParameters getDefaultSSLParameters() { return contextSpi.engineGetDefaultSSLParameters(); }
  public final SSLParameters getSupportedSSLParameters() { return contextSpi.engineGetSupportedSSLParameters(); }
}
