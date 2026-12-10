// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in: the page's network has no proxy
// the app is told of (the browser applies its own).
package android.net;

/** A convenience class for accessing the user and default proxy settings. */
public final class Proxy {
  public static final String EXTRA_PROXY_INFO = "android.intent.extra.PROXY_INFO";
  public static final String PROXY_CHANGE_ACTION = "android.intent.action.PROXY_CHANGE";
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Proxy(a2w.Hidden hidden) { }
  public Proxy() { }

  /** the proxy host of the default network: none */
  @Deprecated public static String getHost(android.content.Context ctx) {
    ProxyInfo p = ctx.getSystemService(ConnectivityManager.class).getDefaultProxy();
    return p == null || p.getHost() == null || p.getHost().isEmpty() ? null : p.getHost();
  }
  /** the proxy port of the default network: -1 without a proxy */
  @Deprecated public static int getPort(android.content.Context ctx) {
    ProxyInfo p = ctx.getSystemService(ConnectivityManager.class).getDefaultProxy();
    return p == null || p.getHost() == null || p.getHost().isEmpty() ? -1 : p.getPort();
  }
  /** the global proxy host (http.proxyHost): none */
  @Deprecated public static String getDefaultHost() {
    String host = System.getProperty("http.proxyHost");
    return host == null || host.isEmpty() ? null : host;
  }
  /** the global proxy port (http.proxyPort): -1 without one */
  @Deprecated public static int getDefaultPort() {
    if (getDefaultHost() == null) return -1;
    try { return Integer.parseInt(System.getProperty("http.proxyPort")); } catch (NumberFormatException e) { return -1; }
  }
}
