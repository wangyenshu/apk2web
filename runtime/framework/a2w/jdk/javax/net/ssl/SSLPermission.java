package a2w.jdk.javax.net.ssl;

/** javax.net.ssl.SSLPermission: Android's legacy security model, where permission objects grant everything. */
public final class SSLPermission extends a2w.jdk.security.BasicPermission {
  public SSLPermission(java.lang.String name) { super(""); }
  public SSLPermission(java.lang.String name, java.lang.String actions) { super("", ""); }
}
