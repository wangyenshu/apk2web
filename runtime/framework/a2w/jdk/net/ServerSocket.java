package a2w.jdk.net;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.ArrayDeque;
import java.util.Set;

/**
 * java.net.ServerSocket on the loopback interface (Loopback): it listens for the app's own sockets. accept blocks until
 * a connection, a timeout (SO_TIMEOUT) or close.
 */
public class ServerSocket implements java.io.Closeable {
  private static SocketImplFactory sFactory;
  private SocketImpl mImpl;
  private boolean bound, closed;
  private InetAddress bindAddr;
  private int port = -1, backlog = 50, soTimeout, rcvBuf = Loopback.BUFFER, trafficClass;
  private boolean reuseAddress = true;
  private final ArrayDeque<Socket> pending = new ArrayDeque<>();

  public ServerSocket() throws IOException { if (sFactory != null) mImpl = sFactory.createSocketImpl(); }
  public ServerSocket(SocketImpl impl) { mImpl = impl; }
  public ServerSocket(int port) throws IOException { this(port, 50, null); }
  public ServerSocket(int port, int backlog) throws IOException { this(port, backlog, null); }
  public ServerSocket(int port, int backlog, InetAddress bindAddr) throws IOException {
    this();
    if (port < 0 || port > 0xFFFF) throw new IllegalArgumentException("Port value out of range: " + port);
    try {
      bind(new InetSocketAddress(bindAddr, port), backlog);
    } catch (IOException | RuntimeException e) {
      close();
      throw e;
    }
  }
  public static synchronized void setSocketFactory(SocketImplFactory fac) throws IOException {
    if (sFactory != null) throw new SocketException("factory already defined");
    sFactory = fac;
  }
  InetAddress bindAddress() { return bindAddr; }

  public void bind(SocketAddress endpoint) throws IOException { bind(endpoint, 50); }
  public void bind(SocketAddress endpoint, int backlog) throws IOException {
    if (closed) throw new SocketException("Socket is closed");
    if (bound) throw new SocketException("Already bound");
    if (endpoint == null) endpoint = new InetSocketAddress(0);
    if (!(endpoint instanceof InetSocketAddress epoint)) throw new IllegalArgumentException("Unsupported address type");
    if (epoint.isUnresolved()) throw new SocketException("Unresolved address");
    if (backlog < 1) backlog = 50;
    InetAddress addr = epoint.getAddress();
    int p = epoint.getPort();
    if (mImpl != null) {
      mImpl.create(true);
      mImpl.bind(addr, p);
      mImpl.listen(backlog);
      bindAddr = addr;
      port = mImpl.getLocalPort();
      bound = true;
      return;
    }
    Loopback.checkLocal(addr);
    synchronized (Loopback.class) {
      if (p == 0) p = Loopback.ephemeral(true);
      else if (Loopback.listeners.containsKey(p) || Loopback.streams.containsKey(p)) {
        throw new BindException(Loopback.errnoText("bind", "EADDRINUSE", "Address already in use"));
      }
      Loopback.listeners.put(p, this);
    }
    bindAddr = addr;
    port = p;
    this.backlog = backlog;
    bound = true;
  }
  /** a client connects: its server side waits in the backlog */
  synchronized boolean offer(Socket client, InetAddress dest, int destPort) {
    if (closed || pending.size() >= backlog) return false;
    Loopback.Pipe toServer = new Loopback.Pipe(), toClient = new Loopback.Pipe();
    InetAddress local = dest.isAnyLocalAddress() ? client.localAddr : dest;
    Socket server = new Socket(local, destPort, client.localAddr, client.localPort, toServer, toClient);
    client.in = toClient;
    client.out = toServer;
    pending.add(server);
    notifyAll();
    Loopback.signal();
    return true;
  }
  /** (not API: ServerSocketChannel) a connection waits to be accepted, or the socket is closed */
  public synchronized boolean a2w$acceptable() { return !pending.isEmpty() || closed; }
  private a2w.jdk.nio.channels.ServerSocketChannel mChannel;
  /** (not API) the channel this socket belongs to */
  public void a2w$setChannel(a2w.jdk.nio.channels.ServerSocketChannel c) { mChannel = c; }
  public Socket accept() throws IOException {
    if (closed) throw new SocketException("Socket is closed");
    if (!bound) throw new SocketException("Socket is not bound yet");
    Socket s = new Socket((SocketImpl) null);
    implAccept(s);
    return s;
  }
  protected final void implAccept(Socket s) throws IOException {
    if (mImpl != null) throw new SocketException("accept is the SocketImpl's");
    Socket next;
    synchronized (this) {
      long deadline = soTimeout > 0 ? System.currentTimeMillis() + soTimeout : 0;
      while (pending.isEmpty()) {
        if (closed) throw new SocketException("Socket closed");
        long wait = 0;
        if (deadline != 0) {
          wait = deadline - System.currentTimeMillis();
          if (wait <= 0) throw new SocketTimeoutException("Poll timed out");
        }
        try { wait(wait); } catch (InterruptedException e) { throw new InterruptedIOException(); }
      }
      next = pending.poll();
    }
    s.adopt(next);
  }
  @Override public void close() throws IOException {
    Socket[] dropped;
    synchronized (this) {
      if (closed) return;
      closed = true;
      dropped = pending.toArray(new Socket[0]);
      pending.clear();
      notifyAll();
      Loopback.signal();
    }
    if (mImpl != null) { mImpl.close(); return; }
    for (Socket s : dropped) s.close();
    synchronized (Loopback.class) { if (Loopback.listeners.get(port) == this) Loopback.listeners.remove(port); }
  }
  public InetAddress getInetAddress() { return bound ? bindAddr : null; }
  public int getLocalPort() { return bound ? port : -1; }
  public SocketAddress getLocalSocketAddress() { return bound ? new InetSocketAddress(bindAddr, port) : null; }
  public boolean isBound() { return bound; }
  public boolean isClosed() { return closed; }
  public a2w.jdk.nio.channels.ServerSocketChannel getChannel() { return mChannel; }
  public synchronized void setSoTimeout(int timeout) throws SocketException {
    if (closed) throw new SocketException("Socket is closed");
    if (timeout < 0) throw new IllegalArgumentException("timeout < 0");
    soTimeout = timeout;
  }
  public synchronized int getSoTimeout() throws IOException {
    if (closed) throw new SocketException("Socket is closed");
    return soTimeout;
  }
  public void setReuseAddress(boolean on) throws SocketException {
    if (closed) throw new SocketException("Socket is closed");
    reuseAddress = on;
  }
  public boolean getReuseAddress() throws SocketException {
    if (closed) throw new SocketException("Socket is closed");
    return reuseAddress;
  }
  public synchronized void setReceiveBufferSize(int size) throws SocketException {
    if (size <= 0) throw new IllegalArgumentException("negative receive size");
    if (closed) throw new SocketException("Socket is closed");
    rcvBuf = size;
  }
  public synchronized int getReceiveBufferSize() throws SocketException {
    if (closed) throw new SocketException("Socket is closed");
    return rcvBuf;
  }
  public void setPerformancePreferences(int connectionTime, int latency, int bandwidth) {}
  @SuppressWarnings("unchecked")
  public <T> ServerSocket setOption(SocketOption<T> name, T value) throws IOException {
    java.util.Objects.requireNonNull(name);
    if (!supportedOptions().contains(name)) throw new UnsupportedOperationException("'" + name + "' not supported");
    if (closed) throw new SocketException("Socket is closed");
    if (name == StandardSocketOptions.SO_RCVBUF) setReceiveBufferSize((Integer) value);
    else if (name == StandardSocketOptions.SO_REUSEADDR) setReuseAddress((Boolean) value);
    else trafficClass = (Integer) value;
    return this;
  }
  @SuppressWarnings("unchecked")
  public <T> T getOption(SocketOption<T> name) throws IOException {
    java.util.Objects.requireNonNull(name);
    if (!supportedOptions().contains(name)) throw new UnsupportedOperationException("'" + name + "' not supported");
    if (closed) throw new SocketException("Socket is closed");
    Object v = name == StandardSocketOptions.SO_RCVBUF ? (Object) rcvBuf : name == StandardSocketOptions.SO_REUSEADDR ? (Object) reuseAddress : trafficClass;
    return (T) v;
  }
  public Set<SocketOption<?>> supportedOptions() {
    return Set.of(StandardSocketOptions.SO_RCVBUF, StandardSocketOptions.SO_REUSEADDR, StandardSocketOptions.IP_TOS);
  }
  @Override public String toString() {
    if (!bound) return "ServerSocket[unbound]";
    return "ServerSocket[addr=" + bindAddr + ",localport=" + port + "]";
  }
}
