package a2w.crypto.jca;

import a2w.jdk.javax.net.ssl.ExtendedSSLSession;
import a2w.jdk.javax.net.ssl.SNIHostName;
import a2w.jdk.javax.net.ssl.SNIServerName;
import a2w.jdk.javax.net.ssl.SSLPeerUnverifiedException;
import a2w.jdk.javax.net.ssl.SSLSessionBindingEvent;
import a2w.jdk.javax.net.ssl.SSLSessionBindingListener;
import a2w.jdk.javax.net.ssl.SSLSessionContext;
import a2w.jdk.security.Principal;
import a2w.jdk.security.cert.Certificate;
import a2w.jdk.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A TLS session, made when a handshake starts (the handshake session the trust and key managers see) and complete
 * when it ends: what the connection negotiated, the certificates both ways, the values bound to it.
 */
final class SslSessionImpl extends ExtendedSSLSession {
  static final int PACKET_BUFFER_SIZE = TlsConnection.MAX_RECORD, APPLICATION_BUFFER_SIZE = TlsConnection.MAX_PLAINTEXT;

  private final TlsConnection conn;
  private final String peerHost;
  private final int peerPort;
  private final boolean client;
  private final String sentServerName;
  private SslSessionContextImpl context;
  private final long creationTime = System.currentTimeMillis();
  private long lastAccessedTime = creationTime;
  private boolean valid = true;
  private final Map<String, Object> values = new HashMap<>();

  SslSessionImpl(TlsConnection conn, String peerHost, int peerPort, boolean client, String sentServerName) {
    this.conn = conn;
    this.peerHost = peerHost;
    this.peerPort = peerPort;
    this.client = client;
    this.sentServerName = sentServerName;
  }

  /** a session that never was: getSession() before or after a failed handshake */
  static SslSessionImpl nullSession(String peerHost, int peerPort) {
    SslSessionImpl s = new SslSessionImpl(null, peerHost, peerPort, true, null);
    s.valid = false;
    return s;
  }

  void setContext(SslSessionContextImpl context) {
    this.context = context;
    if (context != null) context.add(this);
  }
  void touch() { lastAccessedTime = System.currentTimeMillis(); }

  @Override public byte[] getId() { return conn == null ? new byte[0] : conn.sessionId(); }
  @Override public SSLSessionContext getSessionContext() { return context; }
  @Override public long getCreationTime() { return creationTime; }
  @Override public long getLastAccessedTime() { return lastAccessedTime; }
  @Override public void invalidate() {
    valid = false;
    if (context != null) context.remove(this);
  }
  @Override public boolean isValid() {
    if (!valid || conn == null) return false;
    if (context != null && context.getSessionTimeout() > 0 && System.currentTimeMillis() - creationTime > context.getSessionTimeout() * 1000L) return false;
    return true;
  }

  @Override public void putValue(String name, Object value) {
    if (name == null || value == null) throw new IllegalArgumentException("name == null || value == null");
    Object old;
    synchronized (values) {
      old = values.put(name, value);
    }
    if (value instanceof SSLSessionBindingListener) ((SSLSessionBindingListener) value).valueBound(new SSLSessionBindingEvent(this, name));
    if (old instanceof SSLSessionBindingListener) ((SSLSessionBindingListener) old).valueUnbound(new SSLSessionBindingEvent(this, name));
  }
  @Override public Object getValue(String name) {
    if (name == null) throw new IllegalArgumentException("name == null");
    synchronized (values) {
      return values.get(name);
    }
  }
  @Override public void removeValue(String name) {
    if (name == null) throw new IllegalArgumentException("name == null");
    Object old;
    synchronized (values) {
      old = values.remove(name);
    }
    if (old instanceof SSLSessionBindingListener) ((SSLSessionBindingListener) old).valueUnbound(new SSLSessionBindingEvent(this, name));
  }
  @Override public String[] getValueNames() {
    synchronized (values) {
      return values.keySet().toArray(new String[0]);
    }
  }

  @Override public Certificate[] getPeerCertificates() throws SSLPeerUnverifiedException {
    X509Certificate[] c = conn == null ? null : conn.peerCertificates;
    if (c == null || c.length == 0) throw new SSLPeerUnverifiedException("peer not authenticated");
    return c.clone();
  }
  @Override public Certificate[] getLocalCertificates() {
    X509Certificate[] c = conn == null ? null : conn.localCertificates;
    return c == null || c.length == 0 ? null : c.clone();
  }
  @Override public a2w.jdk.javax.security.cert.X509Certificate[] getPeerCertificateChain() throws SSLPeerUnverifiedException {
    Certificate[] certs = getPeerCertificates();
    a2w.jdk.javax.security.cert.X509Certificate[] r = new a2w.jdk.javax.security.cert.X509Certificate[certs.length];
    try {
      for (int i = 0; i < certs.length; i++) r[i] = a2w.jdk.javax.security.cert.X509Certificate.getInstance(certs[i].getEncoded());
    } catch (Exception e) {
      SSLPeerUnverifiedException x = new SSLPeerUnverifiedException("Unable to convert the peer's certificates");
      x.initCause(e);
      throw x;
    }
    return r;
  }
  @Override public Principal getPeerPrincipal() throws SSLPeerUnverifiedException {
    return ((X509Certificate) getPeerCertificates()[0]).getSubjectX500Principal();
  }
  @Override public Principal getLocalPrincipal() {
    Certificate[] c = getLocalCertificates();
    return c == null ? null : ((X509Certificate) c[0]).getSubjectX500Principal();
  }

  @Override public String getCipherSuite() { return conn == null ? "SSL_NULL_WITH_NULL_NULL" : conn.suiteName(); }
  @Override public String getProtocol() { return conn == null ? "NONE" : conn.version(); }
  @Override public String getPeerHost() { return peerHost; }
  @Override public int getPeerPort() { return peerPort; }
  @Override public int getPacketBufferSize() { return PACKET_BUFFER_SIZE; }
  @Override public int getApplicationBufferSize() { return APPLICATION_BUFFER_SIZE; }

  @Override public String[] getLocalSupportedSignatureAlgorithms() {
    int[] codes = new int[TlsConnection.SCHEMES.length];
    for (int i = 0; i < codes.length; i++) codes[i] = TlsConnection.SCHEMES[i].code;
    return TlsConnection.schemeNames(codes);
  }
  @Override public String[] getPeerSupportedSignatureAlgorithms() {
    if (conn == null) return new String[0];
    int[] codes = client ? conn.peerCertSchemes : conn.peerSchemes;
    return codes == null ? new String[0] : TlsConnection.schemeNames(codes);
  }
  @Override public List<SNIServerName> getRequestedServerNames() {
    String name = client ? sentServerName : conn == null ? null : conn.requestedServerName;
    if (name == null) return Collections.emptyList();
    List<SNIServerName> l = new ArrayList<>();
    try {
      l.add(new SNIHostName(name));
    } catch (RuntimeException e) {
      // not a valid host name
    }
    return Collections.unmodifiableList(l);
  }
  @Override public List<byte[]> getStatusResponses() { return Collections.emptyList(); }

  @Override public String toString() {
    return "SSLSession[" + getProtocol() + ", " + getCipherSuite() + ", " + peerHost + ":" + peerPort + "]";
  }
}
