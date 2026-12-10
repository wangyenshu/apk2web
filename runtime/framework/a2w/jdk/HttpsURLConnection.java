package a2w.jdk;

import a2w.jdk.javax.net.ssl.HostnameVerifier;
import a2w.jdk.javax.net.ssl.SSLPeerUnverifiedException;
import a2w.jdk.javax.net.ssl.SSLSocketFactory;

/**
 * javax.net.ssl.HttpsURLConnection (the linker maps it here): an https connection over XMLHttpRequest, where the
 * browser does TLS and checks the server's certificate and name. Verifiers and socket factories are kept but have
 * nothing to do; the browser does not show the server's certificates to the page.
 */
public class HttpsURLConnection extends a2w.XhrConnection {
  /** OkHostnameVerifier's check where the session has the server's certificate (a TLS socket's): the names in it;
   *  the page's XHR sessions have none, and are the browser's, verified (their peer host is the request's) */
  private static HostnameVerifier defaultHostnameVerifier = (hostname, session) -> {
    if (session == null || hostname == null) return false;
    a2w.jdk.security.cert.Certificate[] certs = null;
    try {
      certs = session.getPeerCertificates();
    } catch (a2w.jdk.javax.net.ssl.SSLPeerUnverifiedException e) {
      // none
    }
    if (certs != null && certs.length > 0 && certs[0] instanceof a2w.jdk.security.cert.X509Certificate) {
      try {
        com.android.org.conscrypt.TrustManagerImpl.checkIdentity(hostname, (a2w.jdk.security.cert.X509Certificate) certs[0], "HTTPS");
        return true;
      } catch (a2w.jdk.security.cert.CertificateException e) {
        return false;
      }
    }
    return hostname.equalsIgnoreCase(session.getPeerHost());
  };
  private static SSLSocketFactory defaultSSLSocketFactory;
  protected HostnameVerifier hostnameVerifier = defaultHostnameVerifier;
  private SSLSocketFactory sslSocketFactory = getDefaultSSLSocketFactory();

  public HttpsURLConnection(java.net.URL u) { super(u); }
  /** the browser's usual suite for TLS 1.3 */
  public String getCipherSuite() {
    if (!connected) throw new IllegalStateException("connection not yet open");
    return "TLS_AES_128_GCM_SHA256";
  }
  /** no client certificates are sent */
  public a2w.jdk.security.cert.Certificate[] getLocalCertificates() {
    if (!connected) throw new IllegalStateException("connection not yet open");
    return null;
  }
  public a2w.jdk.security.cert.Certificate[] getServerCertificates() throws SSLPeerUnverifiedException {
    if (!connected) throw new IllegalStateException("connection not yet open");
    throw new SSLPeerUnverifiedException("the browser does not show the server's certificates to the page");
  }
  public a2w.jdk.security.Principal getPeerPrincipal() throws SSLPeerUnverifiedException {
    if (!connected) throw new IllegalStateException("connection not yet open");
    throw new SSLPeerUnverifiedException("the browser does not show the server's certificates to the page");
  }
  public a2w.jdk.security.Principal getLocalPrincipal() {
    if (!connected) throw new IllegalStateException("connection not yet open");
    return null;
  }
  public java.util.Optional<a2w.jdk.javax.net.ssl.SSLSession> getSSLSession() {
    if (!connected) throw new IllegalStateException("connection not yet open");
    return java.util.Optional.empty();
  }
  public static void setDefaultHostnameVerifier(HostnameVerifier v) {
    if (v == null) throw new IllegalArgumentException("no default HostnameVerifier specified");
    defaultHostnameVerifier = v;
  }
  public static HostnameVerifier getDefaultHostnameVerifier() { return defaultHostnameVerifier; }
  public void setHostnameVerifier(HostnameVerifier v) {
    if (v == null) throw new IllegalArgumentException("no HostnameVerifier specified");
    hostnameVerifier = v;
  }
  public HostnameVerifier getHostnameVerifier() { return hostnameVerifier; }
  public static void setDefaultSSLSocketFactory(SSLSocketFactory sf) {
    if (sf == null) throw new IllegalArgumentException("no default SSLSocketFactory specified");
    defaultSSLSocketFactory = sf;
  }
  public static SSLSocketFactory getDefaultSSLSocketFactory() {
    if (defaultSSLSocketFactory == null) defaultSSLSocketFactory = (SSLSocketFactory) SSLSocketFactory.getDefault();
    return defaultSSLSocketFactory;
  }
  public void setSSLSocketFactory(SSLSocketFactory sf) {
    if (sf == null) throw new IllegalArgumentException("no SSLSocketFactory specified");
    sslSocketFactory = sf;
  }
  public SSLSocketFactory getSSLSocketFactory() { return sslSocketFactory; }
}
