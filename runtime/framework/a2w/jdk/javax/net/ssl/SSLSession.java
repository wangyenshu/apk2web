package a2w.jdk.javax.net.ssl;

/** javax.net.ssl.SSLSession. */
public interface SSLSession {
  byte[] getId();
  SSLSessionContext getSessionContext();
  long getCreationTime();
  long getLastAccessedTime();
  void invalidate();
  boolean isValid();
  void putValue(String name, Object value);
  Object getValue(String name);
  void removeValue(String name);
  String[] getValueNames();
  a2w.jdk.security.cert.Certificate[] getPeerCertificates() throws SSLPeerUnverifiedException;
  a2w.jdk.security.cert.Certificate[] getLocalCertificates();
  /** the JDK's default: the javax.security.cert chain is no more */
  default a2w.jdk.javax.security.cert.X509Certificate[] getPeerCertificateChain() throws SSLPeerUnverifiedException {
    throw new UnsupportedOperationException("This method is deprecated and marked for removal. Use the getPeerCertificates() method instead.");
  }
  a2w.jdk.security.Principal getPeerPrincipal() throws SSLPeerUnverifiedException;
  a2w.jdk.security.Principal getLocalPrincipal();
  String getCipherSuite();
  String getProtocol();
  String getPeerHost();
  int getPeerPort();
  int getPacketBufferSize();
  int getApplicationBufferSize();
}
