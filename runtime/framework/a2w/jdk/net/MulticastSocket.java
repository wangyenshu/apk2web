package a2w.jdk.net;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

/** java.net.MulticastSocket: group membership on the loopback interface (datagrams to a group reach its members in the app). */
public class MulticastSocket extends DatagramSocket {
  private final HashSet<InetAddress> groups = new HashSet<>();
  private int ttl = 1;
  private boolean loopbackDisabled;
  private InetAddress iface;
  private NetworkInterface netIf;

  public MulticastSocket() throws IOException { this(new InetSocketAddress(0)); }
  public MulticastSocket(int port) throws IOException { this(new InetSocketAddress(port)); }
  public MulticastSocket(SocketAddress bindaddr) throws IOException {
    super((SocketAddress) null);
    setReuseAddress(true);
    if (bindaddr != null) {
      try {
        bind(bindaddr);
      } finally {
        if (!isBound()) close();
      }
    }
  }
  synchronized boolean isMember(InetAddress group) { return groups.contains(group); }

  public void joinGroup(InetAddress mcastaddr) throws IOException { joinGroup(new InetSocketAddress(mcastaddr, 0), null); }
  public void leaveGroup(InetAddress mcastaddr) throws IOException { leaveGroup(new InetSocketAddress(mcastaddr, 0), null); }
  public void joinGroup(SocketAddress mcastaddr, NetworkInterface netIf) throws IOException {
    InetAddress group = group(mcastaddr);
    synchronized (this) {
      if (!groups.add(group)) throw new SocketException(Loopback.errnoText("setsockopt", "EADDRINUSE", "Address already in use"));
    }
  }
  public void leaveGroup(SocketAddress mcastaddr, NetworkInterface netIf) throws IOException {
    InetAddress group = group(mcastaddr);
    synchronized (this) {
      if (!groups.remove(group)) throw new SocketException(Loopback.errnoText("setsockopt", "EADDRNOTAVAIL", "Cannot assign requested address"));
    }
  }
  private InetAddress group(SocketAddress mcastaddr) throws SocketException {
    if (isClosed()) throw new SocketException("Socket is closed");
    if (!(mcastaddr instanceof InetSocketAddress a)) throw new IllegalArgumentException("Unsupported address type");
    if (a.getAddress() == null || !a.getAddress().isMulticastAddress()) throw new SocketException("Not a multicast address");
    return a.getAddress();
  }

  public void setTimeToLive(int ttl) throws IOException {
    if (ttl < 0 || ttl > 255) throw new IllegalArgumentException("ttl out of range");
    if (isClosed()) throw new SocketException("Socket is closed");
    this.ttl = ttl;
  }
  public int getTimeToLive() throws IOException {
    if (isClosed()) throw new SocketException("Socket is closed");
    return ttl;
  }
  @Deprecated public void setTTL(byte ttl) throws IOException { setTimeToLive(ttl & 0xff); }
  @Deprecated public byte getTTL() throws IOException { return (byte) getTimeToLive(); }
  public void setInterface(InetAddress inf) throws SocketException {
    if (isClosed()) throw new SocketException("Socket is closed");
    Loopback.checkLocal(inf);
    iface = inf;
  }
  public InetAddress getInterface() throws SocketException {
    if (isClosed()) throw new SocketException("Socket is closed");
    if (iface != null) return iface;
    if (netIf != null) return netIf.getInetAddresses().nextElement();
    return Inet4Address.ANY;
  }
  public void setNetworkInterface(NetworkInterface netIf) throws SocketException {
    if (isClosed()) throw new SocketException("Socket is closed");
    this.netIf = netIf;
  }
  public NetworkInterface getNetworkInterface() throws SocketException {
    if (isClosed()) throw new SocketException("Socket is closed");
    return netIf != null ? netIf : NetworkInterface.unset();
  }
  /** disable: true stops the socket's own group datagrams coming back to the app */
  @Deprecated public void setLoopbackMode(boolean disable) throws SocketException {
    if (isClosed()) throw new SocketException("Socket is closed");
    loopbackDisabled = disable;
  }
  @Deprecated public boolean getLoopbackMode() throws SocketException {
    if (isClosed()) throw new SocketException("Socket is closed");
    return loopbackDisabled;
  }
  @Deprecated public void send(DatagramPacket p, byte ttl) throws IOException {
    int old = this.ttl;
    this.ttl = ttl & 0xff;
    try { send(p); } finally { this.ttl = old; }
  }
  @Override <T> void setMulticastOption(SocketOption<T> name, T value) throws IOException {
    if (name == StandardSocketOptions.IP_MULTICAST_IF) setNetworkInterface((NetworkInterface) value);
    else if (name == StandardSocketOptions.IP_MULTICAST_TTL) setTimeToLive((Integer) value);
    else if (name == StandardSocketOptions.IP_MULTICAST_LOOP) loopbackDisabled = !(Boolean) value;
  }
  @Override Object getMulticastOption(SocketOption<?> name) throws IOException {
    if (name == StandardSocketOptions.IP_MULTICAST_IF) return netIf;
    if (name == StandardSocketOptions.IP_MULTICAST_TTL) return ttl;
    return !loopbackDisabled;
  }
  @Override public Set<SocketOption<?>> supportedOptions() {
    Set<SocketOption<?>> s = new HashSet<>(super.supportedOptions());
    s.add(StandardSocketOptions.IP_MULTICAST_IF);
    s.add(StandardSocketOptions.IP_MULTICAST_TTL);
    s.add(StandardSocketOptions.IP_MULTICAST_LOOP);
    return java.util.Collections.unmodifiableSet(s);
  }
}
