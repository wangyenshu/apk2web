package a2w.jdk.net;

import java.io.IOException;
import java.util.Set;

/** java.net.DatagramSocketImpl: the base of datagram socket implementations an app provides. */
public abstract class DatagramSocketImpl implements SocketOptions {
  protected int localPort;
  protected a2w.jdk.FileDescriptor fd;
  public DatagramSocketImpl() {}
  protected abstract void create() throws SocketException;
  protected abstract void bind(int lport, InetAddress laddr) throws SocketException;
  protected abstract void send(DatagramPacket p) throws IOException;
  protected void connect(InetAddress address, int port) throws SocketException {}
  protected void disconnect() {}
  protected abstract int peek(InetAddress i) throws IOException;
  protected abstract int peekData(DatagramPacket p) throws IOException;
  protected abstract void receive(DatagramPacket p) throws IOException;
  @Deprecated protected abstract void setTTL(byte ttl) throws IOException;
  @Deprecated protected abstract byte getTTL() throws IOException;
  protected abstract void setTimeToLive(int ttl) throws IOException;
  protected abstract int getTimeToLive() throws IOException;
  protected abstract void join(InetAddress inetaddr) throws IOException;
  protected abstract void leave(InetAddress inetaddr) throws IOException;
  protected abstract void joinGroup(SocketAddress mcastaddr, NetworkInterface netIf) throws IOException;
  protected abstract void leaveGroup(SocketAddress mcastaddr, NetworkInterface netIf) throws IOException;
  protected abstract void close();
  protected int getLocalPort() { return localPort; }
  protected a2w.jdk.FileDescriptor getFileDescriptor() { return fd; }
  protected <T> void setOption(SocketOption<T> name, T value) throws IOException {
    int id = SocketImpl.optionId(name);
    if (id < 0 || name == StandardSocketOptions.SO_KEEPALIVE || name == StandardSocketOptions.SO_LINGER
        || name == StandardSocketOptions.TCP_NODELAY) throw new UnsupportedOperationException("'" + name + "' not supported");
    if (name == StandardSocketOptions.IP_MULTICAST_IF) id = IP_MULTICAST_IF2;
    setOption(id, value);
  }
  @SuppressWarnings("unchecked")
  protected <T> T getOption(SocketOption<T> name) throws IOException {
    int id = SocketImpl.optionId(name);
    if (id < 0 || name == StandardSocketOptions.SO_KEEPALIVE || name == StandardSocketOptions.SO_LINGER
        || name == StandardSocketOptions.TCP_NODELAY) throw new UnsupportedOperationException("'" + name + "' not supported");
    return (T) getOption(id);
  }
  protected Set<SocketOption<?>> supportedOptions() {
    return Set.of(StandardSocketOptions.SO_SNDBUF, StandardSocketOptions.SO_RCVBUF, StandardSocketOptions.SO_REUSEADDR,
        StandardSocketOptions.SO_BROADCAST, StandardSocketOptions.IP_TOS, StandardSocketOptions.IP_MULTICAST_IF,
        StandardSocketOptions.IP_MULTICAST_TTL, StandardSocketOptions.IP_MULTICAST_LOOP);
  }
}
