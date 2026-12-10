package a2w.jdk.javax.net.ssl;

import java.util.List;

/** javax.net.ssl.ExtendedSSLSession. */
public abstract class ExtendedSSLSession implements SSLSession {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ExtendedSSLSession(a2w.Hidden hidden) { }
  public ExtendedSSLSession() { }
  public abstract String[] getLocalSupportedSignatureAlgorithms();
  public abstract String[] getPeerSupportedSignatureAlgorithms();
  public List<SNIServerName> getRequestedServerNames() { throw new UnsupportedOperationException(); }
  public List<byte[]> getStatusResponses() { throw new UnsupportedOperationException(); }
}
