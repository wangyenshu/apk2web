package a2w.crypto.jca;

import a2w.jdk.javax.net.ssl.KeyManager;
import a2w.jdk.javax.net.ssl.SNIHostName;
import a2w.jdk.javax.net.ssl.SNIMatcher;
import a2w.jdk.javax.net.ssl.SNIServerName;
import a2w.jdk.javax.net.ssl.SSLParameters;
import a2w.jdk.javax.net.ssl.TrustManager;
import a2w.jdk.javax.net.ssl.X509KeyManager;
import a2w.jdk.javax.net.ssl.X509TrustManager;
import a2w.jdk.security.AlgorithmConstraints;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

/**
 * Conscrypt's SSLParametersImpl: what an SSLContext gives its sockets and engines (each gets its own copy) — the
 * enabled protocols and suites, client mode and authentication, SNI, ALPN, the managers.
 */
final class SslParams implements Cloneable {
  static final String[] SUPPORTED_PROTOCOLS = {"TLSv1", "TLSv1.1", "TLSv1.2", "TLSv1.3"};
  static final String[] TLS13_SUITES = {"TLS_AES_128_GCM_SHA256", "TLS_AES_256_GCM_SHA384", "TLS_CHACHA20_POLY1305_SHA256"};
  /** Conscrypt's DEFAULT_X509_CIPHER_SUITES (the ones this TLS implements) */
  static final String[] DEFAULT_SUITES = {
      "TLS_ECDHE_ECDSA_WITH_AES_128_GCM_SHA256", "TLS_ECDHE_RSA_WITH_AES_128_GCM_SHA256", "TLS_ECDHE_ECDSA_WITH_AES_256_GCM_SHA384",
      "TLS_ECDHE_RSA_WITH_AES_256_GCM_SHA384", "TLS_ECDHE_ECDSA_WITH_CHACHA20_POLY1305_SHA256", "TLS_ECDHE_RSA_WITH_CHACHA20_POLY1305_SHA256",
      "TLS_ECDHE_ECDSA_WITH_AES_128_CBC_SHA", "TLS_ECDHE_ECDSA_WITH_AES_256_CBC_SHA", "TLS_ECDHE_RSA_WITH_AES_128_CBC_SHA",
      "TLS_ECDHE_RSA_WITH_AES_256_CBC_SHA", "TLS_RSA_WITH_AES_128_GCM_SHA256", "TLS_RSA_WITH_AES_256_GCM_SHA384",
      "TLS_RSA_WITH_AES_128_CBC_SHA", "TLS_RSA_WITH_AES_256_CBC_SHA", TlsConnection.SCSV};
  static final String FALLBACK_SCSV = "TLS_FALLBACK_SCSV";

  static String[] supportedSuites() {
    List<String> l = new ArrayList<>(Arrays.asList(TLS13_SUITES));
    for (String s : DEFAULT_SUITES) if (!l.contains(s)) l.add(s);
    l.add(FALLBACK_SCSV);
    return l.toArray(new String[0]);
  }

  String[] enabledProtocols;
  /** the TLS 1.2 suites (and signalling values) enabled; TLS 1.3's are always on, as in Conscrypt */
  String[] enabledSuites = DEFAULT_SUITES.clone();
  boolean client = true, clientModeSet, needClientAuth, wantClientAuth, sessionCreation = true, useCipherSuitesOrder;
  String endpointIdentificationAlgorithm;
  List<SNIServerName> serverNames;
  Collection<SNIMatcher> sniMatchers;
  String[] applicationProtocols = new String[0];
  AlgorithmConstraints algorithmConstraints;
  X509KeyManager keyManager;
  X509TrustManager trustManager;
  SecureRandom random;
  SslSessionContextImpl clientSessions, serverSessions;
  boolean useSessionTickets;

  SslParams(KeyManager[] km, TrustManager[] tm, SecureRandom random, String[] protocols, SslSessionContextImpl clientSessions,
      SslSessionContextImpl serverSessions) {
    for (KeyManager k : km == null ? new KeyManager[0] : km) {
      if (k instanceof X509KeyManager) {
        keyManager = (X509KeyManager) k;
        break;
      }
    }
    for (TrustManager t : tm == null ? new TrustManager[0] : tm) {
      if (t instanceof X509TrustManager) {
        trustManager = (X509TrustManager) t;
        break;
      }
    }
    if (tm == null) trustManager = defaultTrustManager();
    this.random = random;
    this.enabledProtocols = protocols.clone();
    this.clientSessions = clientSessions;
    this.serverSessions = serverSessions;
  }

  /** the default TrustManagerFactory's (the network security config's, when an app runs), as Conscrypt takes it */
  static X509TrustManager defaultTrustManager() {
    try {
      a2w.jdk.javax.net.ssl.TrustManagerFactory f = a2w.jdk.javax.net.ssl.TrustManagerFactory.getInstance(
          a2w.jdk.javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());
      f.init((a2w.jdk.security.KeyStore) null);
      for (TrustManager t : f.getTrustManagers()) if (t instanceof X509TrustManager) return (X509TrustManager) t;
    } catch (Exception e) {
      // the system store's
    }
    return new com.android.org.conscrypt.TrustManagerImpl(com.android.org.conscrypt.TrustManagerFactoryImpl.systemStoreForDefault());
  }

  SslParams copy() {
    try {
      SslParams p = (SslParams) super.clone();
      p.enabledProtocols = enabledProtocols.clone();
      p.enabledSuites = enabledSuites.clone();
      p.applicationProtocols = applicationProtocols.clone();
      return p;
    } catch (CloneNotSupportedException e) {
      throw new AssertionError(e);
    }
  }

  String[] getEnabledSuites() {
    List<String> l = new ArrayList<>();
    boolean tls13 = Arrays.asList(enabledProtocols).contains("TLSv1.3");
    if (tls13) l.addAll(Arrays.asList(TLS13_SUITES));
    for (String s : enabledSuites) if (!l.contains(s)) l.add(s);
    return l.toArray(new String[0]);
  }

  void setEnabledSuites(String[] suites) {
    if (suites == null) throw new IllegalArgumentException("cipherSuites == null");
    List<String> supported = Arrays.asList(supportedSuites()), l = new ArrayList<>();
    for (String s : suites) {
      if (s == null) throw new IllegalArgumentException("cipherSuites[i] == null");
      if (!supported.contains(s)) throw new IllegalArgumentException("cipherSuite " + s + " is not supported.");
      if (Arrays.asList(TLS13_SUITES).contains(s)) continue;   // TLS 1.3's can't be turned off
      if (!l.contains(s)) l.add(s);
    }
    enabledSuites = l.toArray(new String[0]);
  }

  void setEnabledProtocols(String[] protocols) {
    if (protocols == null) throw new IllegalArgumentException("protocols == null");
    List<String> l = new ArrayList<>();
    for (String p : protocols) {
      if (p == null) throw new IllegalArgumentException("protocols contains null");
      if (p.equals("SSLv3")) continue;   // no longer supported: ignored, as Conscrypt does
      if (!Arrays.asList(SUPPORTED_PROTOCOLS).contains(p)) throw new IllegalArgumentException("protocol " + p + " is not supported");
      if (!l.contains(p)) l.add(p);
    }
    enabledProtocols = l.toArray(new String[0]);
  }

  void setNeedClientAuth(boolean need) {
    needClientAuth = need;
    wantClientAuth = false;
  }
  void setWantClientAuth(boolean want) {
    wantClientAuth = want;
    needClientAuth = false;
  }

  SSLParameters toParameters() {
    SSLParameters p = new SSLParameters(getEnabledSuites(), enabledProtocols.clone());
    if (needClientAuth) p.setNeedClientAuth(true);
    else if (wantClientAuth) p.setWantClientAuth(true);
    p.setEndpointIdentificationAlgorithm(endpointIdentificationAlgorithm);
    if (serverNames != null) p.setServerNames(serverNames);
    if (sniMatchers != null) p.setSNIMatchers(sniMatchers);
    p.setUseCipherSuitesOrder(useCipherSuitesOrder);
    p.setApplicationProtocols(applicationProtocols);
    p.setAlgorithmConstraints(algorithmConstraints);
    return p;
  }

  void apply(SSLParameters p) {
    if (p.getCipherSuites() != null) setEnabledSuites(p.getCipherSuites());
    if (p.getProtocols() != null) setEnabledProtocols(p.getProtocols());
    if (p.getNeedClientAuth()) setNeedClientAuth(true);
    else if (p.getWantClientAuth()) setWantClientAuth(true);
    else setWantClientAuth(false);
    endpointIdentificationAlgorithm = p.getEndpointIdentificationAlgorithm();
    if (p.getServerNames() != null) serverNames = p.getServerNames();
    if (p.getSNIMatchers() != null) sniMatchers = p.getSNIMatchers();
    useCipherSuitesOrder = p.getUseCipherSuitesOrder();
    applicationProtocols = p.getApplicationProtocols();
    algorithmConstraints = p.getAlgorithmConstraints();
  }

  /** the host name a client sends (SNI): the parameters' SNIHostName, else the peer's name when it is a host name */
  String sniHost(String peerHost) {
    if (serverNames != null) {
      for (SNIServerName n : serverNames) if (n instanceof SNIHostName) return ((SNIHostName) n).getAsciiName();
      return null;
    }
    if (peerHost == null || peerHost.isEmpty() || peerHost.indexOf('.') < 0 || peerHost.endsWith(".")) return null;
    if (isIpLiteral(peerHost)) return null;
    try {
      return new SNIHostName(peerHost).getAsciiName();
    } catch (IllegalArgumentException e) {
      return null;
    }
  }

  static boolean isIpLiteral(String h) {
    if (h.indexOf(':') >= 0) return true;
    for (int i = 0; i < h.length(); i++) {
      char c = h.charAt(i);
      if (c != '.' && (c < '0' || c > '9')) return false;
    }
    return true;
  }

  TlsConnection.Config config(boolean clientMode, String peerHost, TlsConnection.Callbacks callbacks) {
    TlsConnection.Config c = new TlsConnection.Config();
    c.client = clientMode;
    c.protocols.addAll(Arrays.asList(enabledProtocols));
    c.suites.addAll(Arrays.asList(getEnabledSuites()));
    c.needClientAuth = needClientAuth;
    c.wantClientAuth = wantClientAuth;
    c.useCipherSuitesOrder = useCipherSuitesOrder;
    if (clientMode) c.serverName = sniHost(peerHost);
    c.applicationProtocols.addAll(Arrays.asList(applicationProtocols));
    c.random = random;
    c.callbacks = callbacks;
    if (!clientMode && sniMatchers != null && !sniMatchers.isEmpty()) {
      final Collection<SNIMatcher> matchers = sniMatchers;
      c.serverNameMatcher = name -> {
        SNIHostName n;
        try {
          n = new SNIHostName(name);
        } catch (RuntimeException e) {
          return false;
        }
        for (SNIMatcher m : matchers) if (m.getType() == n.getType()) return m.matches(n);
        return true;
      };
    }
    return c;
  }
}
