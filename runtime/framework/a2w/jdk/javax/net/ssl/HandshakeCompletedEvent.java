package a2w.jdk.javax.net.ssl;

import a2w.jdk.security.Principal;
import a2w.jdk.security.cert.Certificate;
import a2w.jdk.security.cert.X509Certificate;

/** javax.net.ssl.HandshakeCompletedEvent: a socket's completed handshake, and its session. */
public class HandshakeCompletedEvent extends java.util.EventObject {
  private static final long serialVersionUID = 7914963744257769778L;
  private final transient SSLSession session;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public HandshakeCompletedEvent(a2w.Hidden hidden) { super(""); session = null; }

  public HandshakeCompletedEvent(SSLSocket sock, SSLSession s) {
    super(sock);
    session = s;
  }
  public SSLSession getSession() { return session; }
  public String getCipherSuite() { return session.getCipherSuite(); }
  public Certificate[] getLocalCertificates() { return session.getLocalCertificates(); }
  public Certificate[] getPeerCertificates() throws SSLPeerUnverifiedException { return session.getPeerCertificates(); }
  @Deprecated
  public a2w.jdk.javax.security.cert.X509Certificate[] getPeerCertificateChain() throws SSLPeerUnverifiedException { return session.getPeerCertificateChain(); }
  public Principal getPeerPrincipal() throws SSLPeerUnverifiedException {
    try {
      return session.getPeerPrincipal();
    } catch (AbstractMethodError e) {
      Certificate[] certs = getPeerCertificates();
      return ((X509Certificate) certs[0]).getSubjectX500Principal();
    }
  }
  public Principal getLocalPrincipal() {
    try {
      return session.getLocalPrincipal();
    } catch (AbstractMethodError e) {
      Certificate[] certs = getLocalCertificates();
      return certs == null ? null : ((X509Certificate) certs[0]).getSubjectX500Principal();
    }
  }
  public SSLSocket getSocket() { return (SSLSocket) getSource(); }
}
