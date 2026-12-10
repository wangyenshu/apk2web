package a2w.jdk.net;

/** java.net.Authenticator: the default authenticator (none until set) answers credential requests. */
public abstract class Authenticator {
  public enum RequestorType { PROXY, SERVER }
  private static Authenticator theAuthenticator;
  private String requestingHost, requestingProtocol, requestingPrompt, requestingScheme;
  private InetAddress requestingSite;
  private int requestingPort;
  private java.net.URL requestingURL;
  private RequestorType requestingAuthType;
  public Authenticator() {}
  private void reset() {
    requestingHost = null; requestingSite = null; requestingPort = -1; requestingProtocol = null; requestingPrompt = null;
    requestingScheme = null; requestingURL = null; requestingAuthType = RequestorType.SERVER;
  }
  public static synchronized void setDefault(Authenticator a) { theAuthenticator = a; }
  /** the default authenticator (API 34) */
  public static Authenticator getDefault() { return theAuthenticator; }
  public static PasswordAuthentication requestPasswordAuthentication(InetAddress addr, int port, String protocol, String prompt, String scheme) {
    return requestPasswordAuthentication(null, addr, port, protocol, prompt, scheme, null, RequestorType.SERVER);
  }
  public static PasswordAuthentication requestPasswordAuthentication(String host, InetAddress addr, int port, String protocol, String prompt,
      String scheme) {
    return requestPasswordAuthentication(host, addr, port, protocol, prompt, scheme, null, RequestorType.SERVER);
  }
  public static PasswordAuthentication requestPasswordAuthentication(String host, InetAddress addr, int port, String protocol, String prompt,
      String scheme, java.net.URL url, RequestorType reqType) {
    return requestPasswordAuthentication(getDefault(), host, addr, port, protocol, prompt, scheme, url, reqType);
  }
  public static PasswordAuthentication requestPasswordAuthentication(Authenticator authenticator, String host, InetAddress addr, int port,
      String protocol, String prompt, String scheme, java.net.URL url, RequestorType reqType) {
    Authenticator a = authenticator == null ? getDefault() : authenticator;
    return a == null ? null : a.requestPasswordAuthenticationInstance(host, addr, port, protocol, prompt, scheme, url, reqType);
  }
  public PasswordAuthentication requestPasswordAuthenticationInstance(String host, InetAddress addr, int port, String protocol, String prompt,
      String scheme, java.net.URL url, RequestorType reqType) {
    synchronized (this) {
      reset();
      requestingHost = host; requestingSite = addr; requestingPort = port; requestingProtocol = protocol; requestingPrompt = prompt;
      requestingScheme = scheme; requestingURL = url; requestingAuthType = reqType;
      return getPasswordAuthentication();
    }
  }
  protected final String getRequestingHost() { return requestingHost; }
  protected final InetAddress getRequestingSite() { return requestingSite; }
  protected final int getRequestingPort() { return requestingPort; }
  protected final String getRequestingProtocol() { return requestingProtocol; }
  protected final String getRequestingPrompt() { return requestingPrompt; }
  protected final String getRequestingScheme() { return requestingScheme; }
  protected java.net.URL getRequestingURL() { return requestingURL; }
  protected RequestorType getRequestorType() { return requestingAuthType; }
  protected PasswordAuthentication getPasswordAuthentication() { return null; }
}
