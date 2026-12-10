package a2w.crypto.jca;

import a2w.jdk.javax.net.ssl.SSLEngine;
import a2w.jdk.javax.net.ssl.SSLHandshakeException;
import a2w.jdk.javax.net.ssl.SSLSocket;
import a2w.jdk.javax.net.ssl.X509ExtendedKeyManager;
import a2w.jdk.javax.net.ssl.X509ExtendedTrustManager;
import a2w.jdk.security.Principal;
import a2w.jdk.security.PrivateKey;
import a2w.jdk.security.cert.CertificateException;
import a2w.jdk.security.cert.X509Certificate;
import java.util.List;
import java.util.function.BiFunction;

/**
 * The TLS connection's calls into the socket's or engine's key manager, trust manager and ALPN selector, with the
 * socket or engine passed on to the X509Extended managers (and the endpoint identification a plain trust manager
 * doesn't do, as the JDK wraps those).
 */
final class SslCallbacks implements TlsConnection.Callbacks {
  private final SslParams params;
  private final SSLSocket socket;
  private final SSLEngine engine;
  private final String peerHost;
  BiFunction<SSLSocket, List<String>, String> socketSelector;
  BiFunction<SSLEngine, List<String>, String> engineSelector;

  SslCallbacks(SslParams params, SSLSocket socket, SSLEngine engine, String peerHost) {
    this.params = params;
    this.socket = socket;
    this.engine = engine;
    this.peerHost = peerHost;
  }

  @Override public String chooseClientAlias(String[] keyTypes, Principal[] issuers) {
    if (params.keyManager == null) return null;
    if (engine != null) {
      return params.keyManager instanceof X509ExtendedKeyManager
          ? ((X509ExtendedKeyManager) params.keyManager).chooseEngineClientAlias(keyTypes, issuers, engine) : null;
    }
    return params.keyManager.chooseClientAlias(keyTypes, issuers, socket);
  }

  @Override public String chooseServerAlias(String keyType, Principal[] issuers) {
    if (params.keyManager == null) return null;
    if (engine != null) {
      return params.keyManager instanceof X509ExtendedKeyManager
          ? ((X509ExtendedKeyManager) params.keyManager).chooseEngineServerAlias(keyType, issuers, engine) : null;
    }
    return params.keyManager.chooseServerAlias(keyType, issuers, socket);
  }

  @Override public X509Certificate[] certificateChain(String alias) { return params.keyManager == null ? null : params.keyManager.getCertificateChain(alias); }
  @Override public PrivateKey privateKey(String alias) { return params.keyManager == null ? null : params.keyManager.getPrivateKey(alias); }

  @Override public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException {
    if (params.trustManager == null) throw new CertificateException("No X509TrustManager implementation available");
    if (params.trustManager instanceof X509ExtendedTrustManager) {
      X509ExtendedTrustManager t = (X509ExtendedTrustManager) params.trustManager;
      if (engine != null) t.checkServerTrusted(chain, authType, engine);
      else t.checkServerTrusted(chain, authType, socket);
      return;
    }
    params.trustManager.checkServerTrusted(chain, authType);
    String alg = params.endpointIdentificationAlgorithm;
    if (alg != null && !alg.isEmpty()) com.android.org.conscrypt.TrustManagerImpl.checkIdentity(peerHost, chain[0], alg);
  }

  @Override public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException {
    if (params.trustManager == null) throw new CertificateException("No X509TrustManager implementation available");
    if (params.trustManager instanceof X509ExtendedTrustManager) {
      X509ExtendedTrustManager t = (X509ExtendedTrustManager) params.trustManager;
      if (engine != null) t.checkClientTrusted(chain, authType, engine);
      else t.checkClientTrusted(chain, authType, socket);
      return;
    }
    params.trustManager.checkClientTrusted(chain, authType);
  }

  @Override public String selectApplicationProtocol(List<String> offered) throws SSLHandshakeException {
    if (engineSelector != null) return engineSelector.apply(engine, offered);
    if (socketSelector != null) return socketSelector.apply(socket, offered);
    if (params.applicationProtocols.length == 0) return "";
    for (String p : params.applicationProtocols) if (offered.contains(p)) return p;
    return null;
  }
}
