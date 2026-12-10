package a2w.jdk.net;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Set;

/**
 * java.net.Socket. The page cannot open network connections: connecting to another host fails with ENETUNREACH, while
 * connections to a ServerSocket of the app on the loopback interface work (Loopback). A socket made with a SocketImpl
 * (its own or a factory's) hands its operations to that implementation, as on a device.
 */
public class Socket implements java.io.Closeable {
  private static SocketImplFactory sFactory;
  private SocketImpl mImpl;
  private boolean mCreated;
  boolean bound, connected, closed, shutIn, shutOut;
  InetAddress localAddr, remoteAddr;
  int localPort = -1, remotePort;
  Loopback.Pipe in, out;
  private InputStream mIn;
  private OutputStream mOut;
  private int soTimeout, linger = -1, rcvBuf = Loopback.BUFFER, sndBuf = Loopback.BUFFER, trafficClass;
  private boolean tcpNoDelay, keepAlive, reuseAddress, oobInline;
  private final Object mLock = new Object();

  public Socket() { if (sFactory != null) mImpl = sFactory.createSocketImpl(); }
  public Socket(Proxy proxy) {
    if (proxy == null || proxy.type() == Proxy.Type.HTTP) throw new IllegalArgumentException("Invalid Proxy");
    if (sFactory != null) mImpl = sFactory.createSocketImpl();
  }
  protected Socket(SocketImpl impl) throws SocketException { mImpl = impl; }
  public Socket(String host, int port) throws IOException, UnknownHostException { this(InetAddress.getByName(host), port, null, 0); }
  public Socket(InetAddress address, int port) throws IOException { this(address, port, null, 0); }
  public Socket(String host, int port, InetAddress localAddr, int localPort) throws IOException {
    this(InetAddress.getByName(host), port, localAddr, localPort);
  }
  public Socket(InetAddress address, int port, InetAddress localAddr, int localPort) throws IOException {
    this();
    if (address == null) throw new NullPointerException();
    try {
      if (localAddr != null || localPort != 0) bind(new InetSocketAddress(localAddr, localPort));
      connect(new InetSocketAddress(address, port));
    } catch (IOException | RuntimeException e) {
      try { close(); } catch (IOException ignored) { /* closing after a failure */ }
      throw e;
    }
  }
  @Deprecated public Socket(String host, int port, boolean stream) throws IOException { this(InetAddress.getByName(host), port, stream); }
  @Deprecated public Socket(InetAddress host, int port, boolean stream) throws IOException {
    this();
    if (!stream) throw new SocketException("datagram sockets are DatagramSocket's");
    connect(new InetSocketAddress(host, port));
  }
  /** the server's side of a loopback connection */
  Socket(InetAddress local, int localPort, InetAddress remote, int remotePort, Loopback.Pipe in, Loopback.Pipe out) {
    this.localAddr = local; this.localPort = localPort; this.remoteAddr = remote; this.remotePort = remotePort;
    this.in = in; this.out = out;
    bound = connected = true;
  }
  void adopt(Socket from) {
    localAddr = from.localAddr; localPort = from.localPort; remoteAddr = from.remoteAddr; remotePort = from.remotePort;
    in = from.in; out = from.out;
    bound = connected = true;
  }
  public static synchronized void setSocketImplFactory(SocketImplFactory fac) throws IOException {
    if (sFactory != null) throw new SocketException("factory already defined");
    sFactory = fac;
  }
  private SocketImpl impl() throws SocketException {
    if (mImpl != null && !mCreated) {
      try { mImpl.create(true); } catch (IOException e) { throw new SocketException(e.getMessage()); }
      mCreated = true;
    }
    return mImpl;
  }
  private void checkOpen() throws SocketException { if (closed) throw new SocketException("Socket is closed"); }

  // ---------------------------------------------------------------- connecting
  public void bind(SocketAddress bindpoint) throws IOException {
    checkOpen();
    if (bound) throw new SocketException("Already bound");
    if (bindpoint != null && !(bindpoint instanceof InetSocketAddress)) throw new IllegalArgumentException("Unsupported address type");
    InetSocketAddress epoint = (InetSocketAddress) bindpoint;
    if (epoint != null && epoint.isUnresolved()) throw new SocketException("Unresolved address");
    InetAddress addr = epoint == null ? InetAddress.anyLocalAddress() : epoint.getAddress();
    int port = epoint == null ? 0 : epoint.getPort();
    if (impl() != null) {
      mImpl.bind(addr, port);
      localAddr = addr;
      localPort = mImpl.getLocalPort();
      bound = true;
      return;
    }
    Loopback.checkLocal(addr);
    synchronized (Loopback.class) {
      if (port == 0) port = Loopback.ephemeral(true);
      else if (Loopback.listeners.containsKey(port) || (Loopback.streams.containsKey(port) && !reuseAddress)) {
        throw new BindException(Loopback.errnoText("bind", "EADDRINUSE", "Address already in use"));
      }
      Loopback.streams.put(port, this);
    }
    localAddr = addr;
    localPort = port;
    bound = true;
  }
  public void connect(SocketAddress endpoint) throws IOException { connect(endpoint, 0); }
  public void connect(SocketAddress endpoint, int timeout) throws IOException {
    if (endpoint == null) throw new IllegalArgumentException("connect: The address can't be null");
    if (timeout < 0) throw new IllegalArgumentException("connect: timeout can't be negative");
    checkOpen();
    if (connected) throw new SocketException("already connected");
    if (!(endpoint instanceof InetSocketAddress epoint)) throw new IllegalArgumentException("Unsupported address type");
    if (epoint.isUnresolved()) throw new UnknownHostException(epoint.getHostName());
    InetAddress addr = epoint.getAddress();
    int port = epoint.getPort();
    if (impl() != null) {
      mImpl.connect(epoint, timeout);
      remoteAddr = addr; remotePort = port;
      localPort = mImpl.getLocalPort();
      bound = connected = true;
      return;
    }
    if (!bound) bind(new InetSocketAddress(addr instanceof Inet6Address ? Inet6Address.LOOPBACK : Inet4Address.LOOPBACK, 0));
    if (localAddr.isAnyLocalAddress()) localAddr = addr instanceof Inet6Address ? Inet6Address.LOOPBACK : Inet4Address.LOOPBACK;
    Loopback.connect(this, addr, port, timeout);
    remoteAddr = addr;
    remotePort = port;
    connected = true;
  }

  // ---------------------------------------------------------------- streams
  public InputStream getInputStream() throws IOException {
    checkOpen();
    if (!connected) throw new SocketException("Socket is not connected");
    if (shutIn) throw new SocketException("Socket input is shutdown");
    if (mImpl != null) return mImpl.getInputStream();
    synchronized (mLock) {
      if (mIn == null) mIn = new InputStream() {
        @Override public int read() throws IOException {
          byte[] b = new byte[1];
          return read(b, 0, 1) < 0 ? -1 : b[0] & 0xff;
        }
        @Override public int read(byte[] b, int off, int len) throws IOException {
          java.util.Objects.checkFromIndexSize(off, len, b.length);
          if (closed) throw new SocketException("Socket closed");
          if (shutIn) return -1;
          return in.read(b, off, len, soTimeout);
        }
        @Override public int available() throws IOException {
          if (closed) throw new SocketException("Socket closed");
          return shutIn ? 0 : in.available();
        }
        @Override public void close() throws IOException { Socket.this.close(); }
      };
      return mIn;
    }
  }
  public OutputStream getOutputStream() throws IOException {
    checkOpen();
    if (!connected) throw new SocketException("Socket is not connected");
    if (shutOut) throw new SocketException("Socket output is shutdown");
    if (mImpl != null) return mImpl.getOutputStream();
    synchronized (mLock) {
      if (mOut == null) mOut = new OutputStream() {
        @Override public void write(int b) throws IOException { write(new byte[] {(byte) b}, 0, 1); }
        @Override public void write(byte[] b, int off, int len) throws IOException {
          java.util.Objects.checkFromIndexSize(off, len, b.length);
          if (closed) throw new SocketException("Socket closed");
          if (shutOut) throw new SocketException(Loopback.errnoText("sendto", "EPIPE", "Broken pipe"));
          out.write(b, off, len);
        }
        @Override public void close() throws IOException { Socket.this.close(); }
      };
      return mOut;
    }
  }
  public void sendUrgentData(int data) throws IOException {
    checkOpen();
    if (!connected) throw new SocketException("Socket is not connected");
    if (mImpl != null) { mImpl.sendUrgentData(data); return; }
    if (oobInline) out.write(new byte[] {(byte) data}, 0, 1);   // else the peer drops it, as SO_OOBINLINE is off
  }
  public void shutdownInput() throws IOException {
    checkOpen();
    if (!connected) throw new SocketException("Socket is not connected");
    if (shutIn) throw new SocketException("Socket input is already shutdown");
    if (mImpl != null) mImpl.shutdownInput(); else in.discard();
    shutIn = true;
  }
  public void shutdownOutput() throws IOException {
    checkOpen();
    if (!connected) throw new SocketException("Socket is not connected");
    if (shutOut) throw new SocketException("Socket output is already shutdown");
    if (mImpl != null) mImpl.shutdownOutput(); else out.finish();
    shutOut = true;
  }
  @Override public void close() throws IOException {
    synchronized (mLock) {
      if (closed) return;
      closed = true;
    }
    if (mImpl != null) { if (mCreated) mImpl.close(); return; }
    if (out != null) out.finish();
    if (in != null) in.closeReader();
    synchronized (Loopback.class) { if (Loopback.streams.get(localPort) == this) Loopback.streams.remove(localPort); }
  }

  // ---------------------------------------------------------------- state
  public InetAddress getInetAddress() { return connected ? remoteAddr : null; }
  public int getPort() { return connected ? remotePort : 0; }
  public InetAddress getLocalAddress() { return bound ? localAddr : InetAddress.anyLocalAddress(); }
  public int getLocalPort() { return bound ? localPort : -1; }
  public SocketAddress getRemoteSocketAddress() { return connected ? new InetSocketAddress(remoteAddr, remotePort) : null; }
  public SocketAddress getLocalSocketAddress() { return bound ? new InetSocketAddress(localAddr, localPort) : null; }
  public boolean isConnected() { return connected; }
  public boolean isBound() { return bound; }
  public boolean isClosed() { return closed; }
  public boolean isInputShutdown() { return shutIn; }
  public boolean isOutputShutdown() { return shutOut; }
  /** sockets are not made from channels */
  public a2w.jdk.nio.channels.SocketChannel getChannel() { return mChannel; }
  private a2w.jdk.nio.channels.SocketChannel mChannel;
  /** (not API) the channel this socket belongs to */
  public void a2w$setChannel(a2w.jdk.nio.channels.SocketChannel c) { mChannel = c; }
  /** (not API: SocketChannel) a read would not wait */
  public boolean a2w$readable() { Loopback.Pipe p = in; return closed || p == null || p.readable(); }
  /** (not API: SocketChannel) the bytes a read gets at once */
  public int a2w$available() { Loopback.Pipe p = in; return p == null ? 0 : p.available(); }
  /** (not API: SocketChannel) what a write can add without waiting (-1: it would fail) */
  public int a2w$space() { Loopback.Pipe p = out; return p == null || p.broken() ? -1 : p.space(); }

  // ---------------------------------------------------------------- options
  private void setImplOption(int id, Object value) throws SocketException { if (mImpl != null) impl().setOption(id, value); }
  public void setTcpNoDelay(boolean on) throws SocketException { checkOpen(); setImplOption(SocketOptions.TCP_NODELAY, on); tcpNoDelay = on; }
  public boolean getTcpNoDelay() throws SocketException { checkOpen(); return tcpNoDelay; }
  public void setSoLinger(boolean on, int linger) throws SocketException {
    checkOpen();
    if (on && linger < 0) throw new IllegalArgumentException("invalid value for SO_LINGER");
    this.linger = on ? Math.min(linger, 65535) : -1;
    setImplOption(SocketOptions.SO_LINGER, on ? (Object) this.linger : Boolean.FALSE);
  }
  public int getSoLinger() throws SocketException { checkOpen(); return linger; }
  public void setOOBInline(boolean on) throws SocketException { checkOpen(); setImplOption(SocketOptions.SO_OOBINLINE, on); oobInline = on; }
  public boolean getOOBInline() throws SocketException { checkOpen(); return oobInline; }
  public void setSoTimeout(int timeout) throws SocketException {
    checkOpen();
    if (timeout < 0) throw new IllegalArgumentException("timeout can't be negative");
    setImplOption(SocketOptions.SO_TIMEOUT, timeout);
    soTimeout = timeout;
  }
  public int getSoTimeout() throws SocketException { checkOpen(); return soTimeout; }
  public void setSendBufferSize(int size) throws SocketException {
    if (size <= 0) throw new IllegalArgumentException("negative send size");
    checkOpen();
    setImplOption(SocketOptions.SO_SNDBUF, size);
    sndBuf = size;
  }
  public int getSendBufferSize() throws SocketException { checkOpen(); return sndBuf; }
  public void setReceiveBufferSize(int size) throws SocketException {
    if (size <= 0) throw new IllegalArgumentException("invalid receive size");
    checkOpen();
    setImplOption(SocketOptions.SO_RCVBUF, size);
    rcvBuf = size;
  }
  public int getReceiveBufferSize() throws SocketException { checkOpen(); return rcvBuf; }
  public void setKeepAlive(boolean on) throws SocketException { checkOpen(); setImplOption(SocketOptions.SO_KEEPALIVE, on); keepAlive = on; }
  public boolean getKeepAlive() throws SocketException { checkOpen(); return keepAlive; }
  public void setTrafficClass(int tc) throws SocketException {
    if (tc < 0 || tc > 255) throw new IllegalArgumentException("tc is not in range 0 -- 255");
    checkOpen();
    setImplOption(SocketOptions.IP_TOS, tc);
    trafficClass = tc;
  }
  public int getTrafficClass() throws SocketException { checkOpen(); return trafficClass; }
  public void setReuseAddress(boolean on) throws SocketException { checkOpen(); setImplOption(SocketOptions.SO_REUSEADDR, on); reuseAddress = on; }
  public boolean getReuseAddress() throws SocketException { checkOpen(); return reuseAddress; }
  public void setPerformancePreferences(int connectionTime, int latency, int bandwidth) {}
  @SuppressWarnings("unchecked")
  public <T> Socket setOption(SocketOption<T> name, T value) throws IOException {
    java.util.Objects.requireNonNull(name);
    if (!supportedOptions().contains(name)) throw new UnsupportedOperationException("'" + name + "' not supported");
    if (name == StandardSocketOptions.SO_KEEPALIVE) setKeepAlive((Boolean) value);
    else if (name == StandardSocketOptions.SO_SNDBUF) setSendBufferSize((Integer) value);
    else if (name == StandardSocketOptions.SO_RCVBUF) setReceiveBufferSize((Integer) value);
    else if (name == StandardSocketOptions.SO_REUSEADDR) setReuseAddress((Boolean) value);
    else if (name == StandardSocketOptions.SO_LINGER) { int v = (Integer) value; setSoLinger(v >= 0, Math.max(v, 0)); }
    else if (name == StandardSocketOptions.IP_TOS) setTrafficClass((Integer) value);
    else if (name == StandardSocketOptions.TCP_NODELAY) setTcpNoDelay((Boolean) value);
    return this;
  }
  @SuppressWarnings("unchecked")
  public <T> T getOption(SocketOption<T> name) throws IOException {
    java.util.Objects.requireNonNull(name);
    if (!supportedOptions().contains(name)) throw new UnsupportedOperationException("'" + name + "' not supported");
    Object v;
    if (name == StandardSocketOptions.SO_KEEPALIVE) v = getKeepAlive();
    else if (name == StandardSocketOptions.SO_SNDBUF) v = getSendBufferSize();
    else if (name == StandardSocketOptions.SO_RCVBUF) v = getReceiveBufferSize();
    else if (name == StandardSocketOptions.SO_REUSEADDR) v = getReuseAddress();
    else if (name == StandardSocketOptions.SO_LINGER) v = getSoLinger();
    else if (name == StandardSocketOptions.IP_TOS) v = getTrafficClass();
    else v = getTcpNoDelay();
    return (T) v;
  }
  public Set<SocketOption<?>> supportedOptions() {
    return Set.of(StandardSocketOptions.SO_KEEPALIVE, StandardSocketOptions.SO_SNDBUF, StandardSocketOptions.SO_RCVBUF,
        StandardSocketOptions.SO_REUSEADDR, StandardSocketOptions.SO_LINGER, StandardSocketOptions.IP_TOS, StandardSocketOptions.TCP_NODELAY);
  }
  @Override public String toString() {
    if (connected) return "Socket[address=" + remoteAddr + ",port=" + remotePort + ",localPort=" + localPort + "]";
    return "Socket[unconnected]";
  }
}
