package a2w.jdk.net;

/** java.net.InetSocketAddress: a host name is resolved when the address is made (unresolved when that fails). */
public class InetSocketAddress extends SocketAddress {
  private final String hostname;
  private final InetAddress addr;
  private final int port;
  private InetSocketAddress(int port, InetAddress addr, String hostname) { this.port = port; this.addr = addr; this.hostname = hostname; }
  public InetSocketAddress(int port) { this(InetAddress.anyLocalAddress(), port); }
  public InetSocketAddress(InetAddress addr, int port) { this(checkPort(port), addr == null ? InetAddress.anyLocalAddress() : addr, null); }
  public InetSocketAddress(String hostname, int port) {
    checkPort(port);
    if (hostname == null) throw new IllegalArgumentException("hostname can't be null");
    InetAddress a = null;
    try { a = InetAddress.getByName(hostname); } catch (UnknownHostException e) { /* unresolved */ }
    this.hostname = hostname;
    this.addr = a;
    this.port = port;
  }
  private static int checkPort(int port) {
    if (port < 0 || port > 0xFFFF) throw new IllegalArgumentException("port out of range:" + port);
    return port;
  }
  public static InetSocketAddress createUnresolved(String host, int port) {
    if (host == null) throw new IllegalArgumentException("hostname can't be null");
    return new InetSocketAddress(checkPort(port), null, host);
  }
  public final int getPort() { return port; }
  public final InetAddress getAddress() { return addr; }
  public final String getHostName() { return hostname != null ? hostname : addr.getHostName(); }
  public final String getHostString() {
    if (hostname != null) return hostname;
    return addr.hostName != null ? addr.hostName : addr.getHostAddress();
  }
  public final boolean isUnresolved() { return addr == null; }
  @Override public String toString() {
    String formatted;
    if (isUnresolved()) {
      formatted = hostname + "/<unresolved>";
    } else {
      formatted = addr.toString();
      if (addr instanceof Inet6Address) {
        int i = formatted.lastIndexOf('/');
        formatted = formatted.substring(0, i + 1) + "[" + formatted.substring(i + 1) + "]";
      }
    }
    return formatted + ":" + port;
  }
  @Override public final boolean equals(Object obj) {
    if (!(obj instanceof InetSocketAddress that)) return false;
    boolean sameIP;
    if (addr != null) sameIP = addr.equals(that.addr);
    else if (hostname != null) sameIP = that.addr == null && hostname.equalsIgnoreCase(that.hostname);
    else sameIP = that.addr == null && that.hostname == null;
    return sameIP && port == that.port;
  }
  @Override public final int hashCode() {
    if (addr != null) return addr.hashCode() + port;
    if (hostname != null) return hostname.toLowerCase(java.util.Locale.ROOT).hashCode() + port;
    return port;
  }
}
