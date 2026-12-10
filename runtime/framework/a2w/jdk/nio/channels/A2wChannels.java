package a2w.jdk.nio.channels;

import a2w.jdk.net.A2wReadiness;
import a2w.jdk.net.DatagramPacket;
import a2w.jdk.net.InetAddress;
import a2w.jdk.net.InetSocketAddress;
import a2w.jdk.net.MulticastSocket;
import a2w.jdk.net.NetworkInterface;
import a2w.jdk.net.ProtocolFamily;
import a2w.jdk.net.ServerSocket;
import a2w.jdk.net.Socket;
import a2w.jdk.net.SocketAddress;
import a2w.jdk.net.SocketOption;
import a2w.jdk.net.StandardProtocolFamily;
import a2w.jdk.net.StandardSocketOptions;
import a2w.jdk.nio.channels.spi.AbstractSelectableChannel;
import a2w.jdk.nio.channels.spi.AbstractSelectionKey;
import a2w.jdk.nio.channels.spi.AbstractSelector;
import a2w.jdk.nio.channels.spi.SelectorProvider;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.ClosedChannelException;
import java.util.AbstractSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * (not API) The default selector provider's channels: the page's loopback sockets (a2w.jdk.net) behind the NIO channel
 * types, non-blocking modes answering from their pipes and queues, and selectors that wait for any socket's readiness
 * to change (A2wReadiness) and look again.
 */
public final class A2wChannels {
  private A2wChannels() {}

  public static final SelectorProvider PROVIDER = new Provider();

  static final class Provider extends SelectorProvider {
    @Override public DatagramChannel openDatagramChannel() throws IOException { return new DatagramImpl(this, null); }
    @Override public DatagramChannel openDatagramChannel(ProtocolFamily family) throws IOException {
      if (family == null) throw new NullPointerException("'family' is null");
      if (family != StandardProtocolFamily.INET && family != StandardProtocolFamily.INET6) throw new UnsupportedOperationException("Protocol family not supported");
      return new DatagramImpl(this, family);
    }
    @Override public Pipe openPipe() throws IOException { return new PipeImpl(this); }
    @Override public AbstractSelector openSelector() throws IOException { return new SelectorImpl(this); }
    @Override public ServerSocketChannel openServerSocketChannel() throws IOException { return new ServerImpl(this); }
    @Override public SocketChannel openSocketChannel() throws IOException { return new SocketImpl(this, new Socket()); }
  }

  /** the channels the selectors can ask: which of the ops would not block */
  interface Ready { int readyOps(); }

  static InetSocketAddress checkAddress(SocketAddress sa) {
    if (sa == null) throw new NullPointerException();
    if (!(sa instanceof InetSocketAddress)) throw new UnsupportedAddressTypeException();
    InetSocketAddress isa = (InetSocketAddress) sa;
    if (isa.isUnresolved()) throw new UnresolvedAddressException();
    return isa;
  }

  // ------------------------------------------------------------------ bytes between buffers and streams

  static int readStream(InputStream in, ByteBuffer dst, int max) throws IOException {
    int len = Math.min(dst.remaining(), max);
    if (len <= 0) return 0;
    byte[] b = new byte[len];
    int n = in.read(b, 0, len);
    if (n > 0) dst.put(b, 0, n);
    return n;
  }

  static int writeStream(OutputStream out, ByteBuffer src, int max) throws IOException {
    int len = Math.min(src.remaining(), max);
    if (len <= 0) return 0;
    byte[] b = new byte[len];
    src.get(b);
    out.write(b);
    out.flush();
    return len;
  }

  // ------------------------------------------------------------------ socket channels

  static final class SocketImpl extends SocketChannel implements Ready {
    private final Socket socket;
    private volatile boolean inputShut;

    SocketImpl(SelectorProvider p, Socket s) {
      super(p);
      socket = s;
      s.a2w$setChannel(this);
    }

    private void checkOpen() throws ClosedChannelException { if (!isOpen()) throw new ClosedChannelException(); }
    private void checkConnected() throws IOException {
      checkOpen();
      if (!socket.isConnected()) throw new NotYetConnectedException();
    }

    @Override public SocketChannel bind(SocketAddress local) throws IOException {
      checkOpen();
      if (socket.isConnected()) throw new AlreadyConnectedException();
      if (socket.isBound()) throw new AlreadyBoundException();
      socket.bind(local == null ? new InetSocketAddress(0) : checkAddress(local));
      return this;
    }
    @Override public <T> SocketChannel setOption(SocketOption<T> name, T value) throws IOException {
      checkOpen();
      if (name == StandardSocketOptions.SO_RCVBUF) socket.setReceiveBufferSize((Integer) value);
      else if (name == StandardSocketOptions.SO_SNDBUF) socket.setSendBufferSize((Integer) value);
      else if (name == StandardSocketOptions.SO_KEEPALIVE) socket.setKeepAlive((Boolean) value);
      else if (name == StandardSocketOptions.SO_REUSEADDR) socket.setReuseAddress((Boolean) value);
      else if (name == StandardSocketOptions.SO_LINGER) { int l = (Integer) value; socket.setSoLinger(l >= 0, Math.max(l, 0)); }
      else if (name == StandardSocketOptions.TCP_NODELAY) socket.setTcpNoDelay((Boolean) value);
      else if (name == StandardSocketOptions.IP_TOS) socket.setTrafficClass((Integer) value);
      else throw new UnsupportedOperationException("'" + name + "' not supported");
      return this;
    }
    @SuppressWarnings("unchecked")
    @Override public <T> T getOption(SocketOption<T> name) throws IOException {
      checkOpen();
      if (name == StandardSocketOptions.SO_RCVBUF) return (T) (Integer) socket.getReceiveBufferSize();
      if (name == StandardSocketOptions.SO_SNDBUF) return (T) (Integer) socket.getSendBufferSize();
      if (name == StandardSocketOptions.SO_KEEPALIVE) return (T) (Boolean) socket.getKeepAlive();
      if (name == StandardSocketOptions.SO_REUSEADDR) return (T) (Boolean) socket.getReuseAddress();
      if (name == StandardSocketOptions.SO_LINGER) return (T) (Integer) socket.getSoLinger();
      if (name == StandardSocketOptions.TCP_NODELAY) return (T) (Boolean) socket.getTcpNoDelay();
      if (name == StandardSocketOptions.IP_TOS) return (T) (Integer) socket.getTrafficClass();
      throw new UnsupportedOperationException("'" + name + "' not supported");
    }
    @Override public Set<SocketOption<?>> supportedOptions() {
      return Collections.unmodifiableSet(new LinkedHashSet<>(java.util.Arrays.<SocketOption<?>>asList(StandardSocketOptions.SO_SNDBUF,
          StandardSocketOptions.SO_RCVBUF, StandardSocketOptions.SO_KEEPALIVE, StandardSocketOptions.SO_REUSEADDR, StandardSocketOptions.SO_LINGER,
          StandardSocketOptions.TCP_NODELAY, StandardSocketOptions.IP_TOS)));
    }
    @Override public SocketChannel shutdownInput() throws IOException {
      checkConnected();
      if (!inputShut) { inputShut = true; socket.shutdownInput(); }
      return this;
    }
    @Override public SocketChannel shutdownOutput() throws IOException {
      checkConnected();
      if (!socket.isOutputShutdown()) socket.shutdownOutput();
      return this;
    }
    @Override public Socket socket() { return socket; }
    @Override public boolean isConnected() { return socket.isConnected(); }
    @Override public boolean isConnectionPending() { return false; }
    /** a loopback connection is made at once (in either mode) */
    @Override public boolean connect(SocketAddress remote) throws IOException {
      checkOpen();
      if (socket.isConnected()) throw new AlreadyConnectedException();
      InetSocketAddress isa = checkAddress(remote);
      try {
        socket.connect(isa);
      } catch (IOException e) {
        close();
        throw e;
      }
      return true;
    }
    @Override public boolean finishConnect() throws IOException {
      checkOpen();
      if (socket.isConnected()) return true;
      throw new NoConnectionPendingException();
    }
    @Override public SocketAddress getRemoteAddress() throws IOException {
      checkOpen();
      return socket.getRemoteSocketAddress();
    }
    @Override public SocketAddress getLocalAddress() throws IOException {
      checkOpen();
      return socket.getLocalSocketAddress();
    }

    @Override public int read(ByteBuffer dst) throws IOException {
      if (dst == null) throw new NullPointerException();
      checkConnected();
      if (inputShut) return -1;
      if (!isBlocking()) {
        if (!socket.a2w$readable()) return 0;
        int avail = socket.a2w$available();
        if (avail == 0) return dst.hasRemaining() ? readStream(socket.getInputStream(), dst, 1) : 0;   // the end, or an error
        return readStream(socket.getInputStream(), dst, avail);
      }
      return readStream(socket.getInputStream(), dst, Integer.MAX_VALUE);
    }
    @Override public long read(ByteBuffer[] dsts, int offset, int length) throws IOException {
      if (offset < 0 || length < 0 || offset > dsts.length - length) throw new IndexOutOfBoundsException();
      long total = 0;
      for (int i = offset; i < offset + length; i++) {
        if (!dsts[i].hasRemaining()) continue;
        int n = read(dsts[i]);
        if (n < 0) return total == 0 ? -1 : total;
        total += n;
        if (dsts[i].hasRemaining()) break;   // (no more at once)
      }
      return total;
    }
    @Override public int write(ByteBuffer src) throws IOException {
      if (src == null) throw new NullPointerException();
      checkConnected();
      if (socket.isOutputShutdown()) throw new java.nio.channels.ClosedChannelException();
      if (!isBlocking()) {
        int space = socket.a2w$space();
        if (space == 0) return 0;
        if (space < 0) space = Integer.MAX_VALUE;   // (it fails)
        return writeStream(socket.getOutputStream(), src, space);
      }
      return writeStream(socket.getOutputStream(), src, Integer.MAX_VALUE);
    }
    @Override public long write(ByteBuffer[] srcs, int offset, int length) throws IOException {
      if (offset < 0 || length < 0 || offset > srcs.length - length) throw new IndexOutOfBoundsException();
      long total = 0;
      for (int i = offset; i < offset + length; i++) {
        int want = srcs[i].remaining();
        int n = write(srcs[i]);
        total += n;
        if (n < want) break;
      }
      return total;
    }
    @Override public int readyOps() {
      if (!isOpen()) return 0;
      int ops = 0;
      if (socket.isConnected()) {
        if (inputShut || socket.a2w$readable()) ops |= SelectionKey.OP_READ;
        if (socket.a2w$space() != 0) ops |= SelectionKey.OP_WRITE;
      }
      return ops;
    }
    @Override protected void implCloseSelectableChannel() throws IOException {
      socket.close();
      A2wReadiness.signal();
    }
    @Override protected void implConfigureBlocking(boolean block) { }
    @Override public String toString() {
      return getClass().getSuperclass().getName() + "[" + (isOpen() ? (socket.isConnected() ? "connected local=" + socket.getLocalSocketAddress()
          + " remote=" + socket.getRemoteSocketAddress() : "unconnected") : "closed") + "]";
    }
  }

  static final class ServerImpl extends ServerSocketChannel implements Ready {
    private final ServerSocket server;
    ServerImpl(SelectorProvider p) throws IOException {
      super(p);
      server = new ServerSocket();
      server.a2w$setChannel(this);
    }
    private void checkOpen() throws ClosedChannelException { if (!isOpen()) throw new ClosedChannelException(); }
    @Override public ServerSocketChannel bind(SocketAddress local, int backlog) throws IOException {
      checkOpen();
      if (server.isBound()) throw new AlreadyBoundException();
      server.bind(local == null ? new InetSocketAddress(0) : checkAddress(local), backlog < 1 ? 50 : backlog);
      return this;
    }
    @Override public <T> ServerSocketChannel setOption(SocketOption<T> name, T value) throws IOException {
      checkOpen();
      if (name == StandardSocketOptions.SO_RCVBUF) server.setReceiveBufferSize((Integer) value);
      else if (name == StandardSocketOptions.SO_REUSEADDR) server.setReuseAddress((Boolean) value);
      else throw new UnsupportedOperationException("'" + name + "' not supported");
      return this;
    }
    @SuppressWarnings("unchecked")
    @Override public <T> T getOption(SocketOption<T> name) throws IOException {
      checkOpen();
      if (name == StandardSocketOptions.SO_RCVBUF) return (T) (Integer) server.getReceiveBufferSize();
      if (name == StandardSocketOptions.SO_REUSEADDR) return (T) (Boolean) server.getReuseAddress();
      throw new UnsupportedOperationException("'" + name + "' not supported");
    }
    @Override public Set<SocketOption<?>> supportedOptions() {
      return Collections.unmodifiableSet(new LinkedHashSet<>(java.util.Arrays.<SocketOption<?>>asList(StandardSocketOptions.SO_RCVBUF,
          StandardSocketOptions.SO_REUSEADDR)));
    }
    @Override public ServerSocket socket() { return server; }
    @Override public SocketChannel accept() throws IOException {
      checkOpen();
      if (!server.isBound()) throw new NotYetBoundException();
      if (!isBlocking() && !server.a2w$acceptable()) return null;
      Socket s = server.accept();
      return new SocketImpl(provider(), s);
    }
    @Override public SocketAddress getLocalAddress() throws IOException {
      checkOpen();
      return server.getLocalSocketAddress();
    }
    @Override public int readyOps() { return isOpen() && server.isBound() && server.a2w$acceptable() ? SelectionKey.OP_ACCEPT : 0; }
    @Override protected void implCloseSelectableChannel() throws IOException {
      server.close();
      A2wReadiness.signal();
    }
    @Override protected void implConfigureBlocking(boolean block) { }
    @Override public String toString() {
      return getClass().getSuperclass().getName() + "[" + (isOpen() ? (server.isBound() ? String.valueOf(server.getLocalSocketAddress()) : "unbound") : "closed") + "]";
    }
  }

  // ------------------------------------------------------------------ datagram channels

  static final class DatagramImpl extends DatagramChannel implements Ready {
    private final MulticastSocket socket;
    private final List<Membership> memberships = new ArrayList<>();

    DatagramImpl(SelectorProvider p, ProtocolFamily family) throws IOException {
      super(p);
      socket = new MulticastSocket((SocketAddress) null);
      socket.a2w$setChannel(this);
    }
    private void checkOpen() throws ClosedChannelException { if (!isOpen()) throw new ClosedChannelException(); }
    private void ensureBound() throws IOException { if (!socket.isBound()) socket.bind(new InetSocketAddress(0)); }

    @Override public DatagramChannel bind(SocketAddress local) throws IOException {
      checkOpen();
      if (socket.isBound()) throw new AlreadyBoundException();
      socket.bind(local == null ? new InetSocketAddress(0) : checkAddress(local));
      return this;
    }
    @Override public <T> DatagramChannel setOption(SocketOption<T> name, T value) throws IOException {
      checkOpen();
      if (name == StandardSocketOptions.SO_RCVBUF) socket.setReceiveBufferSize((Integer) value);
      else if (name == StandardSocketOptions.SO_SNDBUF) socket.setSendBufferSize((Integer) value);
      else if (name == StandardSocketOptions.SO_REUSEADDR) socket.setReuseAddress((Boolean) value);
      else if (name == StandardSocketOptions.SO_BROADCAST) socket.setBroadcast((Boolean) value);
      else if (name == StandardSocketOptions.IP_TOS) socket.setTrafficClass((Integer) value);
      else if (name == StandardSocketOptions.IP_MULTICAST_TTL) socket.setTimeToLive((Integer) value);
      else if (name == StandardSocketOptions.IP_MULTICAST_LOOP) socket.setLoopbackMode(!(Boolean) value);
      else if (name == StandardSocketOptions.IP_MULTICAST_IF) socket.setNetworkInterface((NetworkInterface) value);
      else throw new UnsupportedOperationException("'" + name + "' not supported");
      return this;
    }
    @SuppressWarnings("unchecked")
    @Override public <T> T getOption(SocketOption<T> name) throws IOException {
      checkOpen();
      if (name == StandardSocketOptions.SO_RCVBUF) return (T) (Integer) socket.getReceiveBufferSize();
      if (name == StandardSocketOptions.SO_SNDBUF) return (T) (Integer) socket.getSendBufferSize();
      if (name == StandardSocketOptions.SO_REUSEADDR) return (T) (Boolean) socket.getReuseAddress();
      if (name == StandardSocketOptions.SO_BROADCAST) return (T) (Boolean) socket.getBroadcast();
      if (name == StandardSocketOptions.IP_TOS) return (T) (Integer) socket.getTrafficClass();
      if (name == StandardSocketOptions.IP_MULTICAST_TTL) return (T) (Integer) socket.getTimeToLive();
      if (name == StandardSocketOptions.IP_MULTICAST_LOOP) return (T) (Boolean) !socket.getLoopbackMode();
      if (name == StandardSocketOptions.IP_MULTICAST_IF) return (T) socket.getNetworkInterface();
      throw new UnsupportedOperationException("'" + name + "' not supported");
    }
    @Override public Set<SocketOption<?>> supportedOptions() {
      return Collections.unmodifiableSet(new LinkedHashSet<>(java.util.Arrays.<SocketOption<?>>asList(StandardSocketOptions.SO_SNDBUF,
          StandardSocketOptions.SO_RCVBUF, StandardSocketOptions.SO_REUSEADDR, StandardSocketOptions.SO_BROADCAST, StandardSocketOptions.IP_TOS,
          StandardSocketOptions.IP_MULTICAST_IF, StandardSocketOptions.IP_MULTICAST_TTL, StandardSocketOptions.IP_MULTICAST_LOOP)));
    }
    @Override public a2w.jdk.net.DatagramSocket socket() { return socket; }
    @Override public boolean isConnected() { return socket.isConnected(); }
    @Override public DatagramChannel connect(SocketAddress remote) throws IOException {
      checkOpen();
      if (socket.isConnected()) throw new AlreadyConnectedException();
      ensureBound();
      socket.connect(checkAddress(remote));
      return this;
    }
    @Override public DatagramChannel disconnect() throws IOException {
      if (isOpen()) socket.disconnect();
      return this;
    }
    @Override public SocketAddress getRemoteAddress() throws IOException {
      checkOpen();
      return socket.getRemoteSocketAddress();
    }
    @Override public SocketAddress getLocalAddress() throws IOException {
      checkOpen();
      return socket.isBound() ? socket.getLocalSocketAddress() : null;
    }
    @Override public SocketAddress receive(ByteBuffer dst) throws IOException {
      if (dst == null) throw new NullPointerException();
      checkOpen();
      ensureBound();
      if (!isBlocking() && !socket.a2w$readable()) return null;
      byte[] b = new byte[Math.max(dst.remaining(), 1)];
      DatagramPacket p = new DatagramPacket(b, b.length);
      socket.receive(p);
      dst.put(b, 0, Math.min(p.getLength(), dst.remaining()));   // (the rest of a longer datagram is discarded)
      return p.getSocketAddress();
    }
    @Override public int send(ByteBuffer src, SocketAddress target) throws IOException {
      if (src == null) throw new NullPointerException();
      checkOpen();
      InetSocketAddress isa = checkAddress(target);
      if (socket.isConnected() && !isa.equals(socket.getRemoteSocketAddress())) {
        throw new a2w.jdk.net.SocketException("Connected address not equal to target address");   // (AlreadyConnected on the JDK)
      }
      ensureBound();
      int n = src.remaining();
      byte[] b = new byte[n];
      src.get(b);
      socket.send(new DatagramPacket(b, n, isa));
      return n;
    }
    @Override public int read(ByteBuffer dst) throws IOException {
      if (!socket.isConnected()) throw new NotYetConnectedException();
      int before = dst.position();
      return receive(dst) == null ? 0 : dst.position() - before;
    }
    @Override public long read(ByteBuffer[] dsts, int offset, int length) throws IOException {
      if (offset < 0 || length < 0 || offset > dsts.length - length) throw new IndexOutOfBoundsException();
      if (!socket.isConnected()) throw new NotYetConnectedException();
      int total = 0;
      for (int i = offset; i < offset + length; i++) total += dsts[i].remaining();
      ByteBuffer one = ByteBuffer.allocate(total);
      if (receive(one) == null) return 0;
      one.flip();
      long n = one.remaining();
      for (int i = offset; i < offset + length && one.hasRemaining(); i++) {
        int k = Math.min(dsts[i].remaining(), one.remaining());
        ByteBuffer slice = one.duplicate();
        slice.limit(slice.position() + k);
        dsts[i].put(slice);
        one.position(one.position() + k);
      }
      return n;
    }
    @Override public int write(ByteBuffer src) throws IOException {
      if (!socket.isConnected()) throw new NotYetConnectedException();
      return send(src, socket.getRemoteSocketAddress());
    }
    @Override public long write(ByteBuffer[] srcs, int offset, int length) throws IOException {
      if (offset < 0 || length < 0 || offset > srcs.length - length) throw new IndexOutOfBoundsException();
      int total = 0;
      for (int i = offset; i < offset + length; i++) total += srcs[i].remaining();
      ByteBuffer one = ByteBuffer.allocate(total);
      for (int i = offset; i < offset + length; i++) one.put(srcs[i]);
      one.flip();
      return write(one);
    }
    @Override public MembershipKey join(InetAddress group, NetworkInterface interf) throws IOException {
      checkOpen();
      if (group == null || interf == null) throw new NullPointerException();
      if (!group.isMulticastAddress()) throw new IllegalArgumentException("Group not a multicast address");
      synchronized (memberships) {
        for (Membership m : memberships) if (m.isValid() && m.group.equals(group) && m.ni.equals(interf)) return m;
        ensureBound();
        socket.joinGroup(new InetSocketAddress(group, 0), interf);
        Membership m = new Membership(this, group, interf);
        memberships.add(m);
        return m;
      }
    }
    @Override public MembershipKey join(InetAddress group, NetworkInterface interf, InetAddress source) throws IOException {
      checkOpen();
      if (source == null) throw new NullPointerException();
      // (source-specific membership needs the kernel's IGMPv3 filters: the page has none)
      throw new UnsupportedOperationException("source-specific multicast not supported");
    }
    void drop(Membership m) {
      synchronized (memberships) {
        memberships.remove(m);
        try { socket.leaveGroup(new InetSocketAddress(m.group, 0), m.ni); } catch (IOException e) { /* already left */ }
      }
    }
    @Override public int readyOps() {
      if (!isOpen()) return 0;
      return (socket.a2w$readable() ? SelectionKey.OP_READ : 0) | SelectionKey.OP_WRITE;
    }
    @Override protected void implCloseSelectableChannel() throws IOException {
      List<Membership> l;
      synchronized (memberships) { l = new ArrayList<>(memberships); }
      for (Membership m : l) m.drop();
      socket.close();
      A2wReadiness.signal();
    }
    @Override protected void implConfigureBlocking(boolean block) { }
  }

  static final class Membership extends MembershipKey {
    final DatagramImpl channel;
    final InetAddress group;
    final NetworkInterface ni;
    private volatile boolean valid = true;
    Membership(DatagramImpl channel, InetAddress group, NetworkInterface ni) {
      this.channel = channel;
      this.group = group;
      this.ni = ni;
    }
    @Override public boolean isValid() { return valid; }
    @Override public void drop() {
      if (!valid) return;
      valid = false;
      channel.drop(this);
    }
    @Override public MembershipKey block(InetAddress source) throws IOException {
      if (!valid) throw new IllegalStateException("key is no longer valid");
      throw new UnsupportedOperationException("source filtering not supported");
    }
    @Override public MembershipKey unblock(InetAddress source) {
      if (!valid) throw new IllegalStateException("key is no longer valid");
      throw new IllegalStateException("not blocked");
    }
    @Override public MulticastChannel channel() { return channel; }
    @Override public InetAddress group() { return group; }
    @Override public NetworkInterface networkInterface() { return ni; }
    @Override public InetAddress sourceAddress() { return null; }
    @Override public String toString() { return "<" + group.getHostAddress() + "," + ni.getName() + ">" + (valid ? "" : " invalid"); }
  }

  // ------------------------------------------------------------------ pipes

  /** the pipe's bytes: what the sink wrote and the source has not read */
  static final class PipeBuffer {
    private final java.util.ArrayDeque<byte[]> chunks = new java.util.ArrayDeque<>();
    private int pos, size;
    private boolean sinkClosed, sourceClosed;
    static final int CAPACITY = 65536;

    synchronized int write(ByteBuffer src, boolean block) throws IOException {
      while (size >= CAPACITY && !sourceClosed) {
        if (!block) return 0;
        try { wait(); } catch (InterruptedException e) { throw new ClosedByInterruptException(); }
      }
      if (sourceClosed) throw new IOException("Broken pipe");
      int n = Math.min(src.remaining(), Math.max(CAPACITY - size, 0));
      if (n == 0) return 0;
      byte[] b = new byte[n];
      src.get(b);
      chunks.add(b);
      size += n;
      notifyAll();
      A2wReadiness.signal();
      return n;
    }
    synchronized int read(ByteBuffer dst, boolean block) throws IOException {
      while (size == 0) {
        if (sinkClosed) return -1;
        if (!block) return 0;
        try { wait(); } catch (InterruptedException e) { throw new ClosedByInterruptException(); }
      }
      int total = 0;
      while (dst.hasRemaining() && size > 0) {
        byte[] c = chunks.peek();
        int n = Math.min(dst.remaining(), c.length - pos);
        dst.put(c, pos, n);
        pos += n;
        size -= n;
        total += n;
        if (pos == c.length) { chunks.poll(); pos = 0; }
      }
      notifyAll();
      A2wReadiness.signal();
      return total;
    }
    synchronized boolean readable() { return size > 0 || sinkClosed || sourceClosed; }
    synchronized boolean writable() { return size < CAPACITY || sourceClosed; }
    synchronized void closeSink() { sinkClosed = true; notifyAll(); A2wReadiness.signal(); }
    synchronized void closeSource() { sourceClosed = true; chunks.clear(); size = 0; notifyAll(); A2wReadiness.signal(); }
  }

  static final class PipeImpl extends Pipe {
    private final SourceImpl source;
    private final SinkImpl sink;
    PipeImpl(SelectorProvider p) {
      PipeBuffer b = new PipeBuffer();
      source = new SourceImpl(p, b);
      sink = new SinkImpl(p, b);
    }
    @Override public SourceChannel source() { return source; }
    @Override public SinkChannel sink() { return sink; }
  }

  static final class SourceImpl extends Pipe.SourceChannel implements Ready {
    private final PipeBuffer buf;
    SourceImpl(SelectorProvider p, PipeBuffer b) { super(p); buf = b; }
    @Override public int read(ByteBuffer dst) throws IOException {
      if (dst == null) throw new NullPointerException();
      if (!isOpen()) throw new ClosedChannelException();
      if (!dst.hasRemaining()) return 0;
      return buf.read(dst, isBlocking());
    }
    @Override public long read(ByteBuffer[] dsts, int offset, int length) throws IOException {
      if (offset < 0 || length < 0 || offset > dsts.length - length) throw new IndexOutOfBoundsException();
      long total = 0;
      for (int i = offset; i < offset + length; i++) {
        if (!dsts[i].hasRemaining()) continue;
        int n = read(dsts[i]);
        if (n < 0) return total == 0 ? -1 : total;
        total += n;
        if (dsts[i].hasRemaining()) break;
      }
      return total;
    }
    @Override public long read(ByteBuffer[] dsts) throws IOException { return read(dsts, 0, dsts.length); }
    @Override public int readyOps() { return isOpen() && buf.readable() ? SelectionKey.OP_READ : 0; }
    @Override protected void implCloseSelectableChannel() { buf.closeSource(); }
    @Override protected void implConfigureBlocking(boolean block) { }
  }

  static final class SinkImpl extends Pipe.SinkChannel implements Ready {
    private final PipeBuffer buf;
    SinkImpl(SelectorProvider p, PipeBuffer b) { super(p); buf = b; }
    @Override public int write(ByteBuffer src) throws IOException {
      if (src == null) throw new NullPointerException();
      if (!isOpen()) throw new ClosedChannelException();
      int total = 0;
      do {
        int n = buf.write(src, isBlocking());
        total += n;
        if (n == 0) break;
      } while (src.hasRemaining() && isBlocking());
      return total;
    }
    @Override public long write(ByteBuffer[] srcs, int offset, int length) throws IOException {
      if (offset < 0 || length < 0 || offset > srcs.length - length) throw new IndexOutOfBoundsException();
      long total = 0;
      for (int i = offset; i < offset + length; i++) {
        int want = srcs[i].remaining();
        int n = write(srcs[i]);
        total += n;
        if (n < want) break;
      }
      return total;
    }
    @Override public long write(ByteBuffer[] srcs) throws IOException { return write(srcs, 0, srcs.length); }
    @Override public int readyOps() { return isOpen() && buf.writable() ? SelectionKey.OP_WRITE : 0; }
    @Override protected void implCloseSelectableChannel() { buf.closeSink(); }
    @Override protected void implConfigureBlocking(boolean block) { }
  }

  // ------------------------------------------------------------------ selectors

  static final class KeyImpl extends AbstractSelectionKey {
    final AbstractSelectableChannel channel;
    final SelectorImpl selector;
    private volatile int interest, ready;
    KeyImpl(AbstractSelectableChannel channel, SelectorImpl selector) {
      this.channel = channel;
      this.selector = selector;
    }
    @Override public SelectableChannel channel() { return channel; }
    @Override public Selector selector() { return selector; }
    @Override public int interestOps() {
      if (!isValid()) throw new CancelledKeyException();
      return interest;
    }
    @Override public SelectionKey interestOps(int ops) {
      if (!isValid()) throw new CancelledKeyException();
      if ((ops & ~channel.validOps()) != 0) throw new IllegalArgumentException("Invalid interest ops: " + ops);
      interest = ops;
      A2wReadiness.signal();   // (a waiting selection looks again: not a wakeup)
      return this;
    }
    @Override public int readyOps() {
      if (!isValid()) throw new CancelledKeyException();
      return ready;
    }
    void setReady(int ops) { ready = ops; }
    int currentInterest() { return interest; }
  }

  /** the selected-key set: keys may be removed, never added */
  static final class UngrowableSet extends AbstractSet<SelectionKey> {
    final Set<SelectionKey> set = new HashSet<>();
    @Override public Iterator<SelectionKey> iterator() { return set.iterator(); }
    @Override public int size() { return set.size(); }
    @Override public boolean contains(Object o) { return set.contains(o); }
    @Override public boolean remove(Object o) { return set.remove(o); }
    @Override public void clear() { set.clear(); }
    @Override public boolean add(SelectionKey k) { throw new UnsupportedOperationException(); }
  }

  static final class SelectorImpl extends AbstractSelector {
    private final Set<SelectionKey> keys = new HashSet<>();
    private final Set<SelectionKey> publicKeys = Collections.unmodifiableSet(keys);
    private final UngrowableSet selected = new UngrowableSet();
    private volatile boolean woken;

    SelectorImpl(SelectorProvider p) { super(p); }

    private void checkOpen() { if (!isOpen()) throw new ClosedSelectorException(); }
    @Override public Set<SelectionKey> keys() { checkOpen(); return publicKeys; }
    @Override public Set<SelectionKey> selectedKeys() { checkOpen(); return selected; }

    @Override protected SelectionKey register(AbstractSelectableChannel ch, int ops, Object att) {
      checkOpen();
      KeyImpl k = new KeyImpl(ch, this);
      k.attach(att);
      synchronized (keys) { keys.add(k); }
      k.interestOps(ops);
      return k;
    }

    private void processCancelled() {
      Set<SelectionKey> cancelled = cancelledKeys();
      List<SelectionKey> l;
      synchronized (cancelled) {
        l = new ArrayList<>(cancelled);
        cancelled.clear();
      }
      for (SelectionKey k : l) {
        synchronized (keys) { keys.remove(k); }
        selected.remove(k);
        deregister((AbstractSelectionKey) k);
      }
    }

    /** the keys whose channels are ready for what they are interested in: added to the selected set */
    private int update() {
      List<SelectionKey> l;
      synchronized (keys) { l = new ArrayList<>(keys); }
      int n = 0;
      for (SelectionKey sk : l) {
        KeyImpl k = (KeyImpl) sk;
        if (!k.isValid()) continue;
        int interest = k.currentInterest();
        int readyNow = k.channel instanceof Ready ? ((Ready) k.channel).readyOps() & interest : 0;
        if (readyNow == 0) continue;
        if (selected.set.contains(k)) {
          int old = k.readyOps();
          if ((old | readyNow) != old) { k.setReady(old | readyNow); n++; }
        } else {
          k.setReady(readyNow);
          selected.set.add(k);
          n++;
        }
      }
      return n;
    }

    private int doSelect(long timeout) throws IOException {
      checkOpen();
      synchronized (this) {
        synchronized (selected) {
          processCancelled();
          long deadline = timeout > 0 ? System.currentTimeMillis() + timeout : 0;
          while (true) {
            int n = update();
            if (n > 0 || timeout < 0 || woken || !isOpen()) {
              woken = false;
              processCancelled();
              return n;
            }
            long wait = 200;
            if (deadline != 0) {
              long left = deadline - System.currentTimeMillis();
              if (left <= 0) { processCancelled(); return 0; }
              wait = Math.min(wait, left);
            }
            try {
              begin();
              A2wReadiness.await(wait);
            } catch (InterruptedException e) {
              Thread.currentThread().interrupt();
              woken = false;
              return 0;
            } finally {
              end();
            }
            if (Thread.currentThread().isInterrupted()) { woken = false; return 0; }
          }
        }
      }
    }
    @Override public int selectNow() throws IOException { return doSelect(-1); }
    @Override public int select(long timeout) throws IOException {
      if (timeout < 0) throw new IllegalArgumentException("Negative timeout");
      return doSelect(timeout);
    }
    @Override public int select() throws IOException { return doSelect(0); }
    @Override public Selector wakeup() {
      woken = true;
      A2wReadiness.signal();
      return this;
    }
    @Override protected void implCloseSelector() throws IOException {
      wakeup();
      List<SelectionKey> l;
      synchronized (keys) { l = new ArrayList<>(keys); }
      for (SelectionKey k : l) {
        k.cancel();
      }
      synchronized (this) {
        processCancelled();
        synchronized (keys) { keys.clear(); }
        selected.clear();
      }
    }
  }
}
