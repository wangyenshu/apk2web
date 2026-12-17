package a2w.crypto.jca;

import a2w.jdk.javax.net.ssl.HandshakeCompletedEvent;
import a2w.jdk.javax.net.ssl.HandshakeCompletedListener;
import a2w.jdk.javax.net.ssl.SSLException;
import a2w.jdk.javax.net.ssl.SSLHandshakeException;
import a2w.jdk.javax.net.ssl.SSLParameters;
import a2w.jdk.javax.net.ssl.SSLSession;
import a2w.jdk.javax.net.ssl.SSLSocket;
import a2w.jdk.net.InetAddress;
import a2w.jdk.net.Socket;
import a2w.jdk.net.SocketAddress;
import a2w.jdk.net.SocketException;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;

/**
 * AndroidOpenSSL's SSLSocket (Conscrypt's ConscryptEngineSocket): TlsConnection over the socket's own connection, or
 * layered over another socket (SSLSocketFactory.createSocket(Socket, ...)). The handshake runs on the first read,
 * write or startHandshake; reads, writes and the handshake each have their lock, so one thread may read while
 * another writes.
 */
public final class SslSocketImpl extends SSLSocket {
  private final SslParams params;
  private final Socket delegate;
  private final boolean autoClose;
  private final InputStream consumed;
  private String peerHostname;
  private TlsConnection conn;
  private SslSessionImpl session;
  private SslCallbacks callbacks;
  private BiFunction<SSLSocket, List<String>, String> selector;
  private final List<HandshakeCompletedListener> listeners = new ArrayList<>();
  private final Object handshakeLock = new Object(), readLock = new Object(), writeLock = new Object();
  private InputStream rawIn;
  private OutputStream rawOut;
  private AppInput appIn;
  private AppOutput appOut;
  private volatile boolean sslClosed;
  private boolean listenersNotified, sessionRegistered;

  SslSocketImpl(SslParams params) {
    super();
    this.params = params;
    this.delegate = null;
    this.autoClose = true;
    this.consumed = null;
  }
  SslSocketImpl(SslParams params, String host, int port) throws IOException {
    super(host, port);
    this.params = params;
    this.delegate = null;
    this.autoClose = true;
    this.consumed = null;
    this.peerHostname = host;
  }
  SslSocketImpl(SslParams params, InetAddress address, int port) throws IOException {
    super(address, port);
    this.params = params;
    this.delegate = null;
    this.autoClose = true;
    this.consumed = null;
  }
  SslSocketImpl(SslParams params, String host, int port, InetAddress localAddress, int localPort) throws IOException {
    super(host, port, localAddress, localPort);
    this.params = params;
    this.delegate = null;
    this.autoClose = true;
    this.consumed = null;
    this.peerHostname = host;
  }
  SslSocketImpl(SslParams params, InetAddress address, int port, InetAddress localAddress, int localPort) throws IOException {
    super(address, port, localAddress, localPort);
    this.params = params;
    this.delegate = null;
    this.autoClose = true;
    this.consumed = null;
  }
  /** layered over a connected socket (consumed: bytes a server already read from it) */
  SslSocketImpl(SslParams params, Socket socket, String host, int port, boolean autoClose, InputStream consumed) throws IOException {
    super();
    if (socket == null) throw new NullPointerException("socket == null");
    if (!socket.isConnected()) throw new SocketException("Socket is not connected.");
    this.params = params;
    this.delegate = socket;
    this.autoClose = autoClose;
    this.consumed = consumed;
    this.peerHostname = host;
  }

  // ------------------------------------------------------------------ the peer

  private String peerHost() {
    if (peerHostname != null) return peerHostname;
    InetAddress a = getInetAddress();
    return a == null ? null : a.getHostAddress();
  }

  /** Conscrypt's setHostname (OkHttp calls it): the name for SNI and endpoint identification */
  public void setHostname(String hostname) { peerHostname = hostname; }
  public String getHostname() { return peerHostname; }
  public void setUseSessionTickets(boolean useSessionTickets) { params.useSessionTickets = useSessionTickets; }
  /** Conscrypt's ALPN as the wire's protocol list (OkHttp's older calls) */
  public void setAlpnProtocols(byte[] protocols) {
    List<String> l = new ArrayList<>();
    for (int i = 0; protocols != null && i < protocols.length; ) {
      int n = protocols[i++] & 0xff;
      l.add(new String(protocols, i, n, StandardCharsets.US_ASCII));
      i += n;
    }
    params.applicationProtocols = l.toArray(new String[0]);
  }
  public byte[] getAlpnSelectedProtocol() {
    String p = getApplicationProtocol();
    return p == null || p.isEmpty() ? null : p.getBytes(StandardCharsets.US_ASCII);
  }
  /** Conscrypt's NPN (no longer negotiated: the list is kept and nothing is ever selected) */
  public void setNpnProtocols(byte[] protocols) { npnProtocols = protocols; }
  public byte[] getNpnSelectedProtocol() { return null; }
  /** Conscrypt's handshake timeout: the read timeout while the handshake runs (0: the socket's own) */
  public void setHandshakeTimeout(int handshakeTimeoutMilliseconds) throws SocketException { handshakeTimeout = handshakeTimeoutMilliseconds; }
  /** Conscrypt's write timeout (writes to the page's connections never block, so it is only kept) */
  public void setSoWriteTimeout(int writeTimeoutMilliseconds) throws SocketException { writeTimeout = writeTimeoutMilliseconds; }
  public int getSoWriteTimeout() throws SocketException { return writeTimeout; }
  /** Conscrypt's TLS Channel ID key (an extension of Chrome's no server here asks for: kept) */
  public void setChannelIdPrivateKey(a2w.jdk.security.PrivateKey privateKey) { channelIdKey = privateKey; }
  private byte[] npnProtocols;
  private int handshakeTimeout, writeTimeout;
  private a2w.jdk.security.PrivateKey channelIdKey;

  // ------------------------------------------------------------------ the raw connection

  private void openRaw() throws IOException {
    if (rawIn != null) return;
    if (delegate != null) {
      // the framework's own SequenceInputStream: framework code is not renamed by the linker, and TeaVM has no
      // java.io.SequenceInputStream (without an android.jar the linker would make a shapeless stub of it)
      InputStream in = delegate.getInputStream();
      rawIn = consumed != null ? new a2w.jdk.io.SequenceInputStream(consumed, in) : in;
      rawOut = delegate.getOutputStream();
    } else {
      rawIn = super.getInputStream();
      rawOut = super.getOutputStream();
    }
  }

  private void readFully(byte[] b, int off, int len, boolean atStart) throws IOException {
    while (len > 0) {
      int n = rawIn.read(b, off, len);
      if (n < 0) {
        if (atStart) throw new EOFException();
        throw new SSLException("Connection closed by peer in the middle of a record");
      }
      off += n;
      len -= n;
      atStart = false;
    }
  }

  /** one whole record, or null at the end of the stream */
  private byte[] readRecord() throws IOException {
    byte[] h = new byte[5];
    try {
      readFully(h, 0, 5, true);
    } catch (EOFException e) {
      return null;
    }
    int len = TlsConnection.recordLength(h, 0);
    if (len < 0) return h;   // the connection fails on it
    byte[] rec = new byte[len];
    System.arraycopy(h, 0, rec, 0, 5);
    readFully(rec, 5, len - 5, false);
    return rec;
  }

  private void flush() throws IOException {
    synchronized (writeLock) {
      if (conn == null) return;
      byte[] out = conn.takeOutput();
      if (out.length > 0) {
        rawOut.write(out);
        rawOut.flush();
      }
    }
  }

  // ------------------------------------------------------------------ the handshake

  @Override public void startHandshake() throws IOException {
    checkOpen();
    synchronized (handshakeLock) {
      if (conn != null && conn.isHandshakeComplete()) return;
      if (conn == null) {
        if (!isConnected()) throw new SocketException("Socket is not connected");
        openRaw();
        callbacks = new SslCallbacks(params, this, null, peerHost());
        callbacks.socketSelector = selector;
        TlsConnection.Config cfg = params.config(params.client, peerHost(), callbacks);
        conn = new TlsConnection(cfg);
        session = new SslSessionImpl(conn, peerHost(), getPort(), params.client, cfg.serverName);
        try {
          conn.beginHandshake();
        } finally {
          flush();
        }
      }
      if (conn.isFailed()) throw conn.failure();
      int soTimeout = handshakeTimeout > 0 ? getSoTimeout() : 0;
      if (handshakeTimeout > 0) setSoTimeout(handshakeTimeout);
      try {
      while (!conn.isHandshakeComplete()) {
        byte[] rec = readRecord();
        if (rec == null) {
          SSLHandshakeException e = new SSLHandshakeException("Connection closed by peer");
          throw conn.isFailed() ? conn.failure() : e;
        }
        try {
          conn.receiveRecord(rec);
        } finally {
          flush();
        }
      }
      } finally {
        if (handshakeTimeout > 0 && !isClosed()) setSoTimeout(soTimeout);
      }
      if (!sessionRegistered) {
        sessionRegistered = true;
        session.setContext(params.client ? params.clientSessions : params.serverSessions);
      }
    }
    notifyListeners();
  }

  private void notifyListeners() {
    List<HandshakeCompletedListener> l;
    synchronized (listeners) {
      if (listenersNotified || listeners.isEmpty()) {
        listenersNotified = true;
        return;
      }
      listenersNotified = true;
      l = new ArrayList<>(listeners);
    }
    HandshakeCompletedEvent event = new HandshakeCompletedEvent(this, session);
    for (HandshakeCompletedListener x : l) {
      try {
        x.handshakeCompleted(event);
      } catch (RuntimeException e) {
        android.util.Log.w("SSLSocket", "HandshakeCompletedListener failed", e);
      }
    }
  }

  @Override public void addHandshakeCompletedListener(HandshakeCompletedListener listener) {
    if (listener == null) throw new IllegalArgumentException("Provided listener is null");
    synchronized (listeners) {
      listeners.add(listener);
    }
  }
  @Override public void removeHandshakeCompletedListener(HandshakeCompletedListener listener) {
    if (listener == null) throw new IllegalArgumentException("Provided listener is null");
    synchronized (listeners) {
      if (!listeners.remove(listener)) throw new IllegalArgumentException("Provided listener is not registered");
    }
  }

  private void checkOpen() throws SocketException {
    if (sslClosed || isClosed()) throw new SocketException("Socket is closed");
  }

  // ------------------------------------------------------------------ the application's streams

  private final class AppInput extends InputStream {
    @Override public int read() throws IOException {
      byte[] b = new byte[1];
      int n = read(b, 0, 1);
      return n < 0 ? -1 : b[0] & 0xff;
    }
    @Override public int read(byte[] b, int off, int len) throws IOException {
      java.util.Objects.checkFromIndexSize(off, len, b.length);
      checkOpen();
      startHandshake();
      if (len == 0) return 0;
      synchronized (readLock) {
        while (true) {
          int n = conn.readAppData(b, off, len);
          if (n > 0) return n;
          if (conn.isInboundClosed()) return -1;
          if (conn.isFailed()) throw conn.failure();
          byte[] rec = readRecord();
          if (rec == null) return -1;
          try {
            conn.receiveRecord(rec);
          } finally {
            flush();
          }
        }
      }
    }
    @Override public int available() throws IOException {
      checkOpen();
      return conn == null ? 0 : conn.availableAppData();
    }
    @Override public void close() throws IOException { SslSocketImpl.this.close(); }
  }

  private final class AppOutput extends OutputStream {
    @Override public void write(int b) throws IOException { write(new byte[] {(byte) b}, 0, 1); }
    @Override public void write(byte[] b, int off, int len) throws IOException {
      java.util.Objects.checkFromIndexSize(off, len, b.length);
      checkOpen();
      startHandshake();
      if (len == 0) return;
      synchronized (writeLock) {
        conn.writeApplicationData(b, off, len);
        byte[] out = conn.takeOutput();
        rawOut.write(out);
        rawOut.flush();
      }
    }
    @Override public void flush() throws IOException { checkOpen(); }
    @Override public void close() throws IOException { SslSocketImpl.this.close(); }
  }

  @Override public InputStream getInputStream() throws IOException {
    checkOpen();
    if (!isConnected()) throw new SocketException("Socket is not connected");
    synchronized (this) {
      if (appIn == null) appIn = new AppInput();
      return appIn;
    }
  }
  @Override public OutputStream getOutputStream() throws IOException {
    checkOpen();
    if (!isConnected()) throw new SocketException("Socket is not connected");
    synchronized (this) {
      if (appOut == null) appOut = new AppOutput();
      return appOut;
    }
  }

  @Override public void shutdownInput() throws IOException { throw new UnsupportedOperationException("shutdownInput() not supported on SSL Sockets"); }
  @Override public void shutdownOutput() throws IOException { throw new UnsupportedOperationException("shutdownOutput() not supported on SSL Sockets"); }
  @Override public void sendUrgentData(int data) throws IOException { throw new SocketException("Method sendUrgentData() is not supported."); }
  @Override public void setOOBInline(boolean on) throws SocketException { throw new SocketException("Method setOOBInline() is not supported."); }

  @Override public void close() throws IOException {
    synchronized (this) {
      if (sslClosed) return;
      sslClosed = true;
    }
    if (conn != null && conn.isStarted() && !conn.isFailed()) {
      conn.closeOutbound();
      try {
        flush();
      } catch (IOException e) {
        // the peer is gone
      }
    }
    if (delegate != null) {
      if (autoClose) delegate.close();
    } else {
      super.close();
    }
  }

  // ------------------------------------------------------------------ a layered socket's connection is its delegate's

  @Override public boolean isClosed() { return sslClosed || (delegate != null ? delegate.isClosed() : super.isClosed()); }
  @Override public boolean isConnected() { return delegate != null ? delegate.isConnected() : super.isConnected(); }
  @Override public boolean isBound() { return delegate != null ? delegate.isBound() : super.isBound(); }
  @Override public InetAddress getInetAddress() { return delegate != null ? delegate.getInetAddress() : super.getInetAddress(); }
  @Override public int getPort() { return delegate != null ? delegate.getPort() : super.getPort(); }
  @Override public InetAddress getLocalAddress() { return delegate != null ? delegate.getLocalAddress() : super.getLocalAddress(); }
  @Override public int getLocalPort() { return delegate != null ? delegate.getLocalPort() : super.getLocalPort(); }
  @Override public SocketAddress getRemoteSocketAddress() { return delegate != null ? delegate.getRemoteSocketAddress() : super.getRemoteSocketAddress(); }
  @Override public SocketAddress getLocalSocketAddress() { return delegate != null ? delegate.getLocalSocketAddress() : super.getLocalSocketAddress(); }
  @Override public void setSoTimeout(int timeout) throws SocketException {
    if (delegate != null) delegate.setSoTimeout(timeout); else super.setSoTimeout(timeout);
  }
  @Override public int getSoTimeout() throws SocketException { return delegate != null ? delegate.getSoTimeout() : super.getSoTimeout(); }
  @Override public void setTcpNoDelay(boolean on) throws SocketException {
    if (delegate != null) delegate.setTcpNoDelay(on); else super.setTcpNoDelay(on);
  }
  @Override public boolean getTcpNoDelay() throws SocketException { return delegate != null ? delegate.getTcpNoDelay() : super.getTcpNoDelay(); }
  @Override public void setKeepAlive(boolean on) throws SocketException {
    if (delegate != null) delegate.setKeepAlive(on); else super.setKeepAlive(on);
  }
  @Override public boolean getKeepAlive() throws SocketException { return delegate != null ? delegate.getKeepAlive() : super.getKeepAlive(); }
  @Override public void setSoLinger(boolean on, int linger) throws SocketException {
    if (delegate != null) delegate.setSoLinger(on, linger); else super.setSoLinger(on, linger);
  }
  @Override public int getSoLinger() throws SocketException { return delegate != null ? delegate.getSoLinger() : super.getSoLinger(); }
  @Override public void setSendBufferSize(int size) throws SocketException {
    if (delegate != null) delegate.setSendBufferSize(size); else super.setSendBufferSize(size);
  }
  @Override public int getSendBufferSize() throws SocketException { return delegate != null ? delegate.getSendBufferSize() : super.getSendBufferSize(); }
  @Override public void setReceiveBufferSize(int size) throws SocketException {
    if (delegate != null) delegate.setReceiveBufferSize(size); else super.setReceiveBufferSize(size);
  }
  @Override public int getReceiveBufferSize() throws SocketException { return delegate != null ? delegate.getReceiveBufferSize() : super.getReceiveBufferSize(); }
  @Override public void connect(SocketAddress endpoint, int timeout) throws IOException {
    if (delegate != null) throw new SocketException("Already connected");
    super.connect(endpoint, timeout);
    if (peerHostname == null && endpoint instanceof a2w.jdk.net.InetSocketAddress) {
      peerHostname = ((a2w.jdk.net.InetSocketAddress) endpoint).getHostString();
    }
  }

  // ------------------------------------------------------------------ parameters

  @Override public String[] getSupportedCipherSuites() { return SslParams.supportedSuites(); }
  @Override public synchronized String[] getEnabledCipherSuites() { return params.getEnabledSuites(); }
  @Override public synchronized void setEnabledCipherSuites(String[] suites) { params.setEnabledSuites(suites); }
  @Override public String[] getSupportedProtocols() { return SslParams.SUPPORTED_PROTOCOLS.clone(); }
  @Override public synchronized String[] getEnabledProtocols() { return params.enabledProtocols.clone(); }
  @Override public synchronized void setEnabledProtocols(String[] protocols) { params.setEnabledProtocols(protocols); }

  @Override public SSLSession getSession() {
    try {
      startHandshake();
    } catch (IOException e) {
      return SslSessionImpl.nullSession(peerHost(), getPort());
    }
    return session;
  }
  @Override public SSLSession getHandshakeSession() {
    TlsConnection c = conn;
    return c != null && !c.isHandshakeComplete() && !c.isFailed() ? session : null;
  }

  @Override public synchronized void setUseClientMode(boolean mode) {
    if (conn != null) throw new IllegalArgumentException("Could not change the mode after the initial handshake has begun.");
    params.client = mode;
    params.clientModeSet = true;
  }
  @Override public synchronized boolean getUseClientMode() { return params.client; }
  @Override public synchronized void setNeedClientAuth(boolean need) { params.setNeedClientAuth(need); }
  @Override public synchronized boolean getNeedClientAuth() { return params.needClientAuth; }
  @Override public synchronized void setWantClientAuth(boolean want) { params.setWantClientAuth(want); }
  @Override public synchronized boolean getWantClientAuth() { return params.wantClientAuth; }
  @Override public synchronized void setEnableSessionCreation(boolean flag) { params.sessionCreation = flag; }
  @Override public synchronized boolean getEnableSessionCreation() { return params.sessionCreation; }

  @Override public synchronized SSLParameters getSSLParameters() { return params.toParameters(); }
  @Override public synchronized void setSSLParameters(SSLParameters p) { params.apply(p); }

  @Override public String getApplicationProtocol() {
    TlsConnection c = conn;
    return c != null && c.isHandshakeComplete() ? c.applicationProtocol : null;
  }
  @Override public String getHandshakeApplicationProtocol() {
    TlsConnection c = conn;
    return c != null && !c.isHandshakeComplete() ? c.applicationProtocol : null;
  }
  @Override public synchronized void setHandshakeApplicationProtocolSelector(BiFunction<SSLSocket, List<String>, String> selector) {
    this.selector = selector;
    if (callbacks != null) callbacks.socketSelector = selector;
  }
  @Override public synchronized BiFunction<SSLSocket, List<String>, String> getHandshakeApplicationProtocolSelector() { return selector; }

  /** android.net.ssl.SSLSockets and Conscrypt: keying material from the connection (RFC 5705) */
  public byte[] exportKeyingMaterial(String label, byte[] context, int length) throws SSLException {
    TlsConnection c = conn;
    return c == null ? null : c.exportKeyingMaterial(label, context, length);
  }

  @Override public String toString() {
    return "SSL socket over " + (delegate != null ? delegate.toString() : "Socket[addr=" + getInetAddress() + ",port=" + getPort() + ",localport=" + getLocalPort() + "]");
  }
}
