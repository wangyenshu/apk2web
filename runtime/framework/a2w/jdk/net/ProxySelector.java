package a2w.jdk.net;

import java.io.IOException;
import java.util.List;

/** java.net.ProxySelector: the default one picks no proxy (the browser applies its own proxy settings). */
public abstract class ProxySelector {
  private static ProxySelector theProxySelector = new ProxySelector() {
    @Override public List<Proxy> select(java.net.URI uri) {
      if (uri == null) throw new IllegalArgumentException("URI can't be null.");
      return List.of(Proxy.NO_PROXY);
    }
    @Override public void connectFailed(java.net.URI uri, SocketAddress sa, IOException ioe) {
      if (uri == null || sa == null || ioe == null) throw new IllegalArgumentException("Arguments can't be null.");
    }
  };
  public ProxySelector() {}
  public static synchronized ProxySelector getDefault() { return theProxySelector; }
  public static synchronized void setDefault(ProxySelector ps) { theProxySelector = ps; }
  /** a selector that always picks the proxy at the address */
  public static ProxySelector of(InetSocketAddress proxyAddress) {
    final Proxy proxy = proxyAddress == null ? Proxy.NO_PROXY : new Proxy(Proxy.Type.HTTP, proxyAddress);
    return new ProxySelector() {
      @Override public List<Proxy> select(java.net.URI uri) {
        if (uri == null) throw new IllegalArgumentException("URI can't be null");
        return List.of(proxy);
      }
      @Override public void connectFailed(java.net.URI uri, SocketAddress sa, IOException ioe) {
        if (uri == null || sa == null || ioe == null) throw new IllegalArgumentException("Arguments can't be null.");
      }
    };
  }
  public abstract List<Proxy> select(java.net.URI uri);
  public abstract void connectFailed(java.net.URI uri, SocketAddress sa, IOException ioe);
}
