package com.android.org.conscrypt;

import a2w.jdk.javax.net.ssl.SSLEngine;
import a2w.jdk.javax.net.ssl.SSLParameters;
import a2w.jdk.javax.net.ssl.SSLSession;
import a2w.jdk.javax.net.ssl.SSLSocket;
import a2w.jdk.javax.net.ssl.X509ExtendedTrustManager;
import a2w.jdk.net.Socket;
import a2w.jdk.security.KeyStore;
import a2w.jdk.security.KeyStoreException;
import a2w.jdk.security.cert.CertPathValidator;
import a2w.jdk.security.cert.CertPathValidatorException;
import a2w.jdk.security.cert.Certificate;
import a2w.jdk.security.cert.CertificateException;
import a2w.jdk.security.cert.CertificateFactory;
import a2w.jdk.security.cert.PKIXParameters;
import a2w.jdk.security.cert.TrustAnchor;
import a2w.jdk.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;

/**
 * Conscrypt's TrustManagerImpl: a chain is trusted when it leads to a trust anchor — a certificate of the KeyStore,
 * or one the ConscryptCertStore knows (the network security config's) — and the PKIX validation of the path to it
 * passes; the leaf must allow the TLS role its extended key usage names; with an endpoint identification algorithm
 * (or a host name given), the host name must match the leaf.
 */
public final class TrustManagerImpl extends X509ExtendedTrustManager {
  private static final String SERVER_AUTH = "1.3.6.1.5.5.7.3.1", CLIENT_AUTH = "1.3.6.1.5.5.7.3.2", ANY_EKU = "2.5.29.37.0";
  private final TrustedCertificateIndex trustedCertificateIndex = new TrustedCertificateIndex();
  private final List<X509Certificate> acceptedIssuers = new ArrayList<>();
  private final ConscryptCertStore trustedCertificateStore;
  private final CertPinManager pinManager;

  public TrustManagerImpl(KeyStore keyStore) { this(keyStore, null, null); }

  public TrustManagerImpl(KeyStore keyStore, CertPinManager manager) { this(keyStore, manager, null); }

  public TrustManagerImpl(KeyStore keyStore, CertPinManager manager, ConscryptCertStore certStore) {
    this.pinManager = manager;
    this.trustedCertificateStore = certStore;
    try {
      for (Enumeration<String> e = keyStore.aliases(); e.hasMoreElements(); ) {
        Certificate c = keyStore.getCertificate(e.nextElement());
        if (c instanceof X509Certificate) {
          acceptedIssuers.add((X509Certificate) c);
          trustedCertificateIndex.index((X509Certificate) c);
        }
      }
    } catch (KeyStoreException e) {
      // an unloaded store trusts nothing
    }
  }

  /** the system's CA store (AndroidCAStore: a page has no system CAs) */
  static KeyStore systemStore() {
    try {
      KeyStore ks = KeyStore.getInstance("AndroidCAStore");
      ks.load(null, null);
      return ks;
    } catch (Exception e) {
      try {
        KeyStore ks = KeyStore.getInstance("BKS");
        ks.load(null, null);
        return ks;
      } catch (Exception x) {
        throw new IllegalStateException(x);
      }
    }
  }

  // ------------------------------------------------------------------ X509TrustManager

  @Override public void checkClientTrusted(X509Certificate[] chain, String authType) throws CertificateException { check(chain, authType, false, null, null, null); }
  @Override public void checkClientTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
    check(chain, authType, false, params(socket), handshakeSession(socket), null);
  }
  @Override public void checkClientTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
    check(chain, authType, false, engine == null ? null : engine.getSSLParameters(), engine == null ? null : engine.getHandshakeSession(), null);
  }
  @Override public void checkServerTrusted(X509Certificate[] chain, String authType) throws CertificateException { check(chain, authType, true, null, null, null); }
  @Override public void checkServerTrusted(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
    getTrustedChainForServer(chain, authType, socket);
  }
  @Override public void checkServerTrusted(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
    getTrustedChainForServer(chain, authType, engine);
  }

  /** the trusted chain for a server's certificates (the network security config's trust managers check its pins) */
  public List<X509Certificate> getTrustedChainForServer(X509Certificate[] chain, String authType, Socket socket) throws CertificateException {
    return check(chain, authType, true, params(socket), handshakeSession(socket), null);
  }
  public List<X509Certificate> getTrustedChainForServer(X509Certificate[] chain, String authType, SSLEngine engine) throws CertificateException {
    return check(chain, authType, true, engine == null ? null : engine.getSSLParameters(), engine == null ? null : engine.getHandshakeSession(), null);
  }

  /** with a host name (X509TrustManagerExtensions, the network security config): the trusted chain */
  public List<X509Certificate> checkServerTrusted(X509Certificate[] chain, String authType, String hostname) throws CertificateException {
    return check(chain, authType, true, null, null, hostname);
  }

  /** a certificate the user added (no user CAs reach the page, except through the store's notion of overriding pins) */
  public boolean isUserAddedCertificate(X509Certificate cert) {
    return trustedCertificateStore instanceof TrustedCertificateStore && ((TrustedCertificateStore) trustedCertificateStore).isUserAddedCertificate(cert);
  }

  /** the trust store changed (a user CA was added or removed): nothing is cached here */
  public void handleTrustStorageUpdate() {}

  @Override public X509Certificate[] getAcceptedIssuers() { return acceptedIssuers.toArray(new X509Certificate[0]); }

  private static SSLParameters params(Socket s) { return s instanceof SSLSocket ? ((SSLSocket) s).getSSLParameters() : null; }
  private static SSLSession handshakeSession(Socket s) { return s instanceof SSLSocket ? ((SSLSocket) s).getHandshakeSession() : null; }

  // ------------------------------------------------------------------ trust anchors

  /** the trust anchor that is c itself (same subject and public key) */
  private X509Certificate anchorFor(X509Certificate c) {
    TrustAnchor a = trustedCertificateIndex.findBySubjectAndPublicKey(c);
    if (a != null) return a.getTrustedCert();
    return trustedCertificateStore == null ? null : trustedCertificateStore.getTrustAnchor(c);
  }

  /** a trust anchor that issued c */
  private X509Certificate issuerAnchorFor(X509Certificate c) {
    TrustAnchor a = trustedCertificateIndex.findByIssuerAndSignature(c);
    if (a != null) return a.getTrustedCert();
    if (trustedCertificateStore != null) {
      for (X509Certificate x : trustedCertificateStore.findAllIssuers(c)) {
        if (signedBy(c, x)) return x;
      }
    }
    return null;
  }

  /** the trusted chain: the leaf, its issuers, and the trust anchor */
  private List<X509Certificate> check(X509Certificate[] chain, String authType, boolean server, SSLParameters p, SSLSession session, String hostname)
      throws CertificateException {
    if (chain == null || chain.length == 0) throw new IllegalArgumentException("null or zero-length certificate chain");
    if (authType == null || authType.isEmpty()) throw new IllegalArgumentException("null or zero-length authentication type");
    List<X509Certificate> path = new ArrayList<>();
    X509Certificate anchor = null;
    X509Certificate cur = chain[0];
    path.add(cur);
    while (true) {
      X509Certificate a = anchorFor(cur);
      if (a != null) {
        anchor = a;
        path.remove(path.size() - 1);
        break;
      }
      a = issuerAnchorFor(cur);
      if (a != null) {
        anchor = a;
        break;
      }
      X509Certificate next = null;
      for (X509Certificate c : chain) {
        if (!path.contains(c) && c.getSubjectX500Principal().equals(cur.getIssuerX500Principal()) && signedBy(cur, c)) {
          next = c;
          break;
        }
      }
      if (next == null) break;
      path.add(next);
      cur = next;
    }
    if (anchor == null) {
      throw new CertificateException(new CertPathValidatorException("Trust anchor for certification path not found."));
    }
    if (!path.isEmpty()) {
      try {
        PKIXParameters params = new PKIXParameters(Collections.singleton(new TrustAnchor(anchor, null)));
        params.setRevocationEnabled(false);
        CertPathValidator.getInstance("PKIX").validate(CertificateFactory.getInstance("X.509").generateCertPath(new ArrayList<Certificate>(path)), params);
      } catch (CertPathValidatorException e) {
        throw new CertificateException("Chain validation failed", e);
      } catch (Exception e) {
        throw new CertificateException(e);
      }
    } else {
      anchor.checkValidity();
    }
    checkExtendedKeyUsage(chain[0], server);
    String alg = p == null ? null : p.getEndpointIdentificationAlgorithm();
    if (alg != null && !alg.isEmpty()) {
      checkIdentity(session != null ? session.getPeerHost() : null, chain[0], alg);
    } else if (hostname != null) {
      checkIdentity(hostname, chain[0], "HTTPS");
    }
    List<X509Certificate> trusted = new ArrayList<>(path);
    trusted.add(anchor);
    String host = hostname != null ? hostname : session != null ? session.getPeerHost() : null;
    if (pinManager != null && host != null) pinManager.checkChainPinning(host, trusted);
    return trusted;
  }

  private static boolean signedBy(X509Certificate c, X509Certificate issuer) {
    try {
      c.verify(issuer.getPublicKey());
      return true;
    } catch (Exception e) {
      return false;
    }
  }

  private static void checkExtendedKeyUsage(X509Certificate leaf, boolean server) throws CertificateException {
    List<String> eku = leaf.getExtendedKeyUsage();
    if (eku == null) return;
    if (eku.contains(ANY_EKU) || eku.contains(server ? SERVER_AUTH : CLIENT_AUTH)) return;
    throw new CertificateException("End-entity certificate does not have a valid extendedKeyUsage.");
  }

  // ------------------------------------------------------------------ endpoint identification (RFC 2818, RFC 6125)

  public static void checkIdentity(String host, X509Certificate cert, String algorithm) throws CertificateException {
    if (!algorithm.equalsIgnoreCase("HTTPS") && !algorithm.equalsIgnoreCase("LDAPS")) {
      throw new CertificateException("Unknown identification algorithm: " + algorithm);
    }
    if (host == null) throw new CertificateException("No peer host name to verify");
    if (host.startsWith("[") && host.endsWith("]")) host = host.substring(1, host.length() - 1);
    Collection<List<?>> sans = cert.getSubjectAlternativeNames();
    if (isIpLiteral(host)) {
      if (sans != null) {
        for (List<?> san : sans) {
          if (((Integer) san.get(0)) == 7 && sameIp(host, (String) san.get(1))) return;
        }
      }
      throw new CertificateException("No subject alternative names matching IP address " + host + " found");
    }
    List<String> dns = new ArrayList<>();
    if (sans != null) for (List<?> san : sans) if (((Integer) san.get(0)) == 2) dns.add((String) san.get(1));
    if (!dns.isEmpty()) {
      for (String name : dns) if (matches(host, name)) return;
      throw new CertificateException("No subject alternative DNS name matching " + host + " found.");
    }
    String cn = commonName(cert);
    if (cn != null && matches(host, cn)) return;
    throw new CertificateException("No name matching " + host + " found");
  }

  static boolean isIpLiteral(String h) {
    if (h.indexOf(':') >= 0) return true;
    for (int i = 0; i < h.length(); i++) {
      char c = h.charAt(i);
      if (c != '.' && (c < '0' || c > '9')) return false;
    }
    return true;
  }

  private static boolean sameIp(String a, String b) {
    try {
      return a2w.jdk.net.InetAddress.getByName(a).equals(a2w.jdk.net.InetAddress.getByName(b));
    } catch (Exception e) {
      return a.equalsIgnoreCase(b);
    }
  }

  private static String commonName(X509Certificate cert) {
    String dn = cert.getSubjectX500Principal().getName("RFC2253");
    String cn = null;
    for (String part : dn.split("(?<!\\\\),")) {
      if (part.regionMatches(true, 0, "CN=", 0, 3)) cn = part.substring(3).replace("\\", "");
    }
    return cn;
  }

  /** a host name against a pattern: a wildcard stands for the whole leftmost label only */
  static boolean matches(String host, String pattern) {
    if (host == null || pattern == null || host.isEmpty() || pattern.isEmpty()) return false;
    host = host.toLowerCase(Locale.US);
    pattern = pattern.toLowerCase(Locale.US);
    if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
    if (pattern.endsWith(".")) pattern = pattern.substring(0, pattern.length() - 1);
    if (!pattern.contains("*")) return host.equals(pattern);
    if (!pattern.startsWith("*.") || pattern.indexOf('*', 1) != -1) return false;
    String suffix = pattern.substring(1);
    if (suffix.indexOf('.', 1) < 0) return false;   // no *.com
    if (!host.endsWith(suffix)) return false;
    String label = host.substring(0, host.length() - suffix.length());
    return !label.isEmpty() && label.indexOf('.') < 0;
  }
}
