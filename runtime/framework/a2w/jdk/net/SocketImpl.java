package a2w.jdk.net;

import java.io.IOException;
import java.util.Set;

/** java.net.SocketImpl: the base of socket implementations an app provides (Socket hands its operations to one). */
public abstract class SocketImpl implements SocketOptions {
  protected a2w.jdk.FileDescriptor fd;
  protected InetAddress address;
  protected int port;
  protected int localport;
  public SocketImpl() {}
  protected abstract void create(boolean stream) throws IOException;
  protected abstract void connect(String host, int port) throws IOException;
  protected abstract void connect(InetAddress address, int port) throws IOException;
  protected abstract void connect(SocketAddress address, int timeout) throws IOException;
  protected abstract void bind(InetAddress host, int port) throws IOException;
  protected abstract void listen(int backlog) throws IOException;
  protected abstract void accept(SocketImpl s) throws IOException;
  protected abstract java.io.InputStream getInputStream() throws IOException;
  protected abstract java.io.OutputStream getOutputStream() throws IOException;
  protected abstract int available() throws IOException;
  protected abstract void close() throws IOException;
  protected abstract void sendUrgentData(int data) throws IOException;
  protected void shutdownInput() throws IOException { throw new IOException("Method not implemented!"); }
  protected void shutdownOutput() throws IOException { throw new IOException("Method not implemented!"); }
  protected a2w.jdk.FileDescriptor getFileDescriptor() { return fd; }
  protected InetAddress getInetAddress() { return address; }
  protected int getPort() { return port; }
  protected boolean supportsUrgentData() { return false; }
  protected int getLocalPort() { return localport; }
  protected void setPerformancePreferences(int connectionTime, int latency, int bandwidth) {}
  static int optionId(SocketOption<?> name) {
    if (name == StandardSocketOptions.SO_KEEPALIVE) return SO_KEEPALIVE;
    if (name == StandardSocketOptions.SO_SNDBUF) return SO_SNDBUF;
    if (name == StandardSocketOptions.SO_RCVBUF) return SO_RCVBUF;
    if (name == StandardSocketOptions.SO_REUSEADDR) return SO_REUSEADDR;
    if (name == StandardSocketOptions.SO_LINGER) return SO_LINGER;
    if (name == StandardSocketOptions.IP_TOS) return IP_TOS;
    if (name == StandardSocketOptions.TCP_NODELAY) return TCP_NODELAY;
    if (name == StandardSocketOptions.SO_BROADCAST) return SO_BROADCAST;
    if (name == StandardSocketOptions.IP_MULTICAST_IF) return IP_MULTICAST_IF2;
    if (name == StandardSocketOptions.IP_MULTICAST_LOOP) return IP_MULTICAST_LOOP;
    return -1;
  }
  protected <T> void setOption(SocketOption<T> name, T value) throws IOException {
    int id = optionId(name);
    if (id < 0 || name == StandardSocketOptions.SO_BROADCAST || name == StandardSocketOptions.IP_MULTICAST_IF
        || name == StandardSocketOptions.IP_MULTICAST_LOOP) throw new UnsupportedOperationException("'" + name + "' not supported");
    setOption(id, value);
  }
  @SuppressWarnings("unchecked")
  protected <T> T getOption(SocketOption<T> name) throws IOException {
    int id = optionId(name);
    if (id < 0 || name == StandardSocketOptions.SO_BROADCAST || name == StandardSocketOptions.IP_MULTICAST_IF
        || name == StandardSocketOptions.IP_MULTICAST_LOOP) throw new UnsupportedOperationException("'" + name + "' not supported");
    return (T) getOption(id);
  }
  protected Set<SocketOption<?>> supportedOptions() {
    return Set.of(StandardSocketOptions.SO_KEEPALIVE, StandardSocketOptions.SO_SNDBUF, StandardSocketOptions.SO_RCVBUF,
        StandardSocketOptions.SO_REUSEADDR, StandardSocketOptions.SO_LINGER, StandardSocketOptions.IP_TOS, StandardSocketOptions.TCP_NODELAY);
  }
  @Override public String toString() { return "Socket[addr=" + getInetAddress() + ",port=" + getPort() + ",localport=" + getLocalPort() + "]"; }
}
