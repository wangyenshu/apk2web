package a2w.jdk.security.cert;

/** java.security.cert.LDAPCertStoreParameters */
public class LDAPCertStoreParameters implements CertStoreParameters {
  private static final int LDAP_DEFAULT_PORT = 389;
  private final int port;
  private final String serverName;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public LDAPCertStoreParameters(a2w.Hidden hidden) { this(); }
  public LDAPCertStoreParameters(String serverName, int port) {
    if (serverName == null) throw new NullPointerException();
    this.serverName = serverName;
    this.port = port;
  }
  public LDAPCertStoreParameters(String serverName) { this(serverName, LDAP_DEFAULT_PORT); }
  public LDAPCertStoreParameters() { this("localhost", LDAP_DEFAULT_PORT); }
  public String getServerName() { return serverName; }
  public int getPort() { return port; }
  public Object clone() {
    try {
      return super.clone();
    } catch (CloneNotSupportedException e) {
      throw new InternalError(e.toString(), e);
    }
  }
  public String toString() { return "LDAPCertStoreParameters: [\n  serverName: " + serverName + "\n  port: " + port + "\n]"; }
}
