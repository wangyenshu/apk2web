package a2w.jdk.net;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * java.net.DatagramSocket. Datagrams to another host fail with ENETUNREACH (the page has no network for them);
 * datagrams to the loopback interface reach the app's sockets bound to the port (Loopback). receive blocks until a
 * datagram, a timeout (SO_TIMEOUT) or close.
 */
public class DatagramSocket implements java.io.Closeable {
  private static DatagramSocketImplFactory sFactory;
  private DatagramSocketImpl mImpl;
  boolean bound, closed, connected;
  InetAddress localAddr, connAddr;
  int localPort = -1, connPort = -1;
  private final ArrayDeque<DatagramPacket> queue = new ArrayDeque<>();
  private int soTimeout, rcvBuf = Loopback.BUFFER * 2, sndBuf = Loopback.BUFFER * 2, trafficClass;
  private boolean broadcast = true;
  boolean reuseAddress;

  public DatagramSocket() throws SocketException { this(new InetSocketAddress(0)); }
  public DatagramSocket(int port) throws SocketException { this(port, null); }
  public DatagramSocket(int port, InetAddress laddr) throws SocketException { this(new InetSocketAddress(laddr, port)); }
  /** bindaddr null: an unbound socket */
  public DatagramSocket(SocketAddress bindaddr) throws SocketException {
    if (sFactory != null) mImpl = sFactory.createDatagramSocketImpl();
    if (bindaddr != null) {
      try {
        bind(bindaddr);
      } finally {
        if (!bound) close();
      }
    }
  }
  protected DatagramSocket(DatagramSocketImpl impl) {
    if (impl == null) throw new NullPointerException();
    mImpl = impl;
  }
  public static synchronized void setDatagramSocketImplFactory(DatagramSocketImplFactory fac) throws IOException {
    if (sFactory != null) throw new SocketException("factory already defined");
    sFactory = fac;
  }
  private void checkOpen() throws SocketException { if (closed) throw new SocketException("Socket is closed"); }
  InetAddress boundAddress() { return localAddr; }

  public synchronized void bind(SocketAddress addr) throws SocketException {
    checkOpen();
    if (bound) throw new SocketException("already bound");
    if (addr == null) addr = new InetSocketAddress(0);
    if (!(addr instanceof InetSocketAddress epoint)) throw new IllegalArgumentException("Unsupported address type!");
    if (epoint.isUnresolved()) throw new SocketException("Unresolved address");
    InetAddress iaddr = epoint.getAddress();
    int port = epoint.getPort();
    if (mImpl != null) {
      mImpl.create();
      mImpl.bind(port, iaddr);
      localAddr = iaddr;
      localPort = mImpl.getLocalPort();
      bound = true;
      return;
    }
    Loopback.checkLocal(iaddr);
    synchronized (Loopback.class) {
      if (port == 0) port = Loopback.ephemeral(false);
      List<DatagramSocket> on = Loopback.datagrams.get(port);
      if (on != null) {
        for (DatagramSocket s : on) {
          if (!(reuseAddress && s.reuseAddress)) throw new BindException(Loopback.errnoText("bind", "EADDRINUSE", "Address already in use"));
        }
      }
      Loopback.datagrams.computeIfAbsent(port, k -> new ArrayList<>()).add(this);
    }
    localAddr = iaddr;
    localPort = port;
    bound = true;
  }
  public void connect(InetAddress address, int port) {
    if (address == null) throw new IllegalArgumentException("Address can't be null");
    if (port < 0 || port > 0xFFFF) throw new IllegalArgumentException("connect: " + port);
    try {
      if (!bound) bind(null);
      if (mImpl != null) mImpl.connect(address, port);
    } catch (SocketException e) {
      throw new java.io.UncheckedIOException(e);
    }
    connAddr = address;
    connPort = port;
    connected = true;
  }
  public void connect(SocketAddress addr) throws SocketException {
    if (addr == null) throw new IllegalArgumentException("Address can't be null");
    if (!(addr instanceof InetSocketAddress epoint)) throw new IllegalArgumentException("Unsupported address type");
    if (epoint.isUnresolved()) throw new SocketException("Unresolved address");
    try { connect(epoint.getAddress(), epoint.getPort()); } catch (java.io.UncheckedIOException e) { throw (SocketException) e.getCause(); }
  }
  public void disconnect() {
    if (closed) return;
    if (mImpl != null) mImpl.disconnect();
    connAddr = null;
    connPort = -1;
    connected = false;
  }

  public void send(DatagramPacket p) throws IOException {
    synchronized (p) {
      checkOpen();
      InetAddress dest = p.getAddress();
      int port = p.getPort();
      if (connected) {
        if (dest == null) { dest = connAddr; port = connPort; }
        else if (!dest.equals(connAddr) || port != connPort) throw new IllegalArgumentException("connected address and packet address differ");
      } else if (dest == null) {
        throw new IllegalArgumentException("Address not set");
      }
      if (port < 0 || port > 0xFFFF) throw new IllegalArgumentException("port out of range:" + port);
      if (!bound) bind(null);
      if (mImpl != null) { mImpl.send(p); return; }
      if (p.getLength() > 65507) throw new SocketException(Loopback.errnoText("sendto", "EMSGSIZE", "Message too long"));
      Loopback.send(this, p, dest, port);
    }
  }
  /** a datagram arrives (a copy of the sender's data) */
  void deliver(DatagramPacket p, DatagramSocket from) {
    byte[] data = new byte[p.getLength()];
    System.arraycopy(p.getData(), p.getOffset(), data, 0, data.length);
    InetAddress src = from.localAddr == null || from.localAddr.isAnyLocalAddress()
        ? (p.getAddress() instanceof Inet6Address ? Inet6Address.LOOPBACK : Inet4Address.LOOPBACK) : from.localAddr;
    DatagramPacket copy = new DatagramPacket(data, data.length, src, from.localPort);
    synchronized (queue) {
      if (closed) return;
      if (connected && (!connAddr.equals(src) || connPort != from.localPort)) return;
      int queued = 0;
      for (DatagramPacket q : queue) queued += q.getLength();
      if (queued + data.length > rcvBuf) return;   // the receive buffer is full: dropped, as UDP does
      queue.add(copy);
      queue.notifyAll();
    }
    Loopback.signal();
  }
  /** (not API: DatagramChannel) a datagram waits to be received, or the socket is closed */
  public boolean a2w$readable() { synchronized (queue) { return !queue.isEmpty() || closed; } }
  private a2w.jdk.nio.channels.DatagramChannel mChannel;
  /** (not API) the channel this socket belongs to */
  public void a2w$setChannel(a2w.jdk.nio.channels.DatagramChannel c) { mChannel = c; }
  public synchronized void receive(DatagramPacket p) throws IOException {
    synchronized (p) {
      checkOpen();
      if (!bound) bind(null);
      if (mImpl != null) { mImpl.receive(p); return; }
      DatagramPacket got;
      synchronized (queue) {
        long deadline = soTimeout > 0 ? System.currentTimeMillis() + soTimeout : 0;
        while (queue.isEmpty()) {
          if (closed) throw new SocketException("Socket closed");
          long wait = 0;
          if (deadline != 0) {
            wait = deadline - System.currentTimeMillis();
            if (wait <= 0) throw new SocketTimeoutException("Poll timed out");
          }
          try { queue.wait(wait); } catch (InterruptedException e) { throw new InterruptedIOException(); }
        }
        got = queue.poll();
      }
      int n = Math.min(got.getLength(), p.bufLength);
      System.arraycopy(got.getData(), 0, p.buf, p.offset, n);
      p.length = n;
      p.address = got.getAddress();
      p.port = got.getPort();
    }
  }
  @Override public void close() {
    synchronized (queue) {
      if (closed) return;
      closed = true;
      queue.clear();
      queue.notifyAll();
    }
    Loopback.signal();
    if (mImpl != null) { mImpl.close(); return; }
    synchronized (Loopback.class) {
      List<DatagramSocket> on = Loopback.datagrams.get(localPort);
      if (on != null) {
        on.remove(this);
        if (on.isEmpty()) Loopback.datagrams.remove(localPort);
      }
    }
  }

  public InetAddress getInetAddress() { return connAddr; }
  public int getPort() { return connPort; }
  public SocketAddress getRemoteSocketAddress() { return connected ? new InetSocketAddress(connAddr, connPort) : null; }
  public InetAddress getLocalAddress() {
    if (closed) return null;
    return bound ? localAddr : InetAddress.anyLocalAddress();
  }
  public int getLocalPort() {
    if (closed) return -1;
    return bound ? localPort : 0;
  }
  public SocketAddress getLocalSocketAddress() {
    if (closed || !bound) return null;
    return new InetSocketAddress(localAddr, localPort);
  }
  public boolean isBound() { return bound; }
  public boolean isConnected() { return connected; }
  public boolean isClosed() { return closed; }
  public a2w.jdk.nio.channels.DatagramChannel getChannel() { return mChannel; }

  public synchronized void setSoTimeout(int timeout) throws SocketException {
    checkOpen();
    if (timeout < 0) throw new IllegalArgumentException("timeout < 0");
    soTimeout = timeout;
  }
  public synchronized int getSoTimeout() throws SocketException { checkOpen(); return soTimeout; }
  public synchronized void setSendBufferSize(int size) throws SocketException {
    if (size <= 0) throw new IllegalArgumentException("negative send size");
    checkOpen();
    sndBuf = size;
  }
  public synchronized int getSendBufferSize() throws SocketException { checkOpen(); return sndBuf; }
  public synchronized void setReceiveBufferSize(int size) throws SocketException {
    if (size <= 0) throw new IllegalArgumentException("invalid receive size");
    checkOpen();
    rcvBuf = size;
  }
  public synchronized int getReceiveBufferSize() throws SocketException { checkOpen(); return rcvBuf; }
  public synchronized void setReuseAddress(boolean on) throws SocketException { checkOpen(); reuseAddress = on; }
  public synchronized boolean getReuseAddress() throws SocketException { checkOpen(); return reuseAddress; }
  public synchronized void setBroadcast(boolean on) throws SocketException { checkOpen(); broadcast = on; }
  public synchronized boolean getBroadcast() throws SocketException { checkOpen(); return broadcast; }
  public synchronized void setTrafficClass(int tc) throws SocketException {
    if (tc < 0 || tc > 255) throw new IllegalArgumentException("tc is not in range 0 -- 255");
    checkOpen();
    trafficClass = tc;
  }
  public synchronized int getTrafficClass() throws SocketException { checkOpen(); return trafficClass; }
  @SuppressWarnings("unchecked")
  public <T> DatagramSocket setOption(SocketOption<T> name, T value) throws IOException {
    java.util.Objects.requireNonNull(name);
    if (!supportedOptions().contains(name)) throw new UnsupportedOperationException("'" + name + "' not supported");
    checkOpen();
    if (name == StandardSocketOptions.SO_SNDBUF) setSendBufferSize((Integer) value);
    else if (name == StandardSocketOptions.SO_RCVBUF) setReceiveBufferSize((Integer) value);
    else if (name == StandardSocketOptions.SO_REUSEADDR) setReuseAddress((Boolean) value);
    else if (name == StandardSocketOptions.SO_BROADCAST) setBroadcast((Boolean) value);
    else if (name == StandardSocketOptions.IP_TOS) setTrafficClass((Integer) value);
    else setMulticastOption(name, value);
    return this;
  }
  @SuppressWarnings("unchecked")
  public <T> T getOption(SocketOption<T> name) throws IOException {
    java.util.Objects.requireNonNull(name);
    if (!supportedOptions().contains(name)) throw new UnsupportedOperationException("'" + name + "' not supported");
    checkOpen();
    Object v;
    if (name == StandardSocketOptions.SO_SNDBUF) v = getSendBufferSize();
    else if (name == StandardSocketOptions.SO_RCVBUF) v = getReceiveBufferSize();
    else if (name == StandardSocketOptions.SO_REUSEADDR) v = getReuseAddress();
    else if (name == StandardSocketOptions.SO_BROADCAST) v = getBroadcast();
    else if (name == StandardSocketOptions.IP_TOS) v = getTrafficClass();
    else v = getMulticastOption(name);
    return (T) v;
  }
  <T> void setMulticastOption(SocketOption<T> name, T value) throws IOException {}
  Object getMulticastOption(SocketOption<?> name) throws IOException { return null; }
  public Set<SocketOption<?>> supportedOptions() {
    return Set.of(StandardSocketOptions.SO_SNDBUF, StandardSocketOptions.SO_RCVBUF, StandardSocketOptions.SO_REUSEADDR,
        StandardSocketOptions.SO_BROADCAST, StandardSocketOptions.IP_TOS);
  }
}
