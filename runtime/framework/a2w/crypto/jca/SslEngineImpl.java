package a2w.crypto.jca;

import a2w.jdk.javax.net.ssl.SSLEngine;
import a2w.jdk.javax.net.ssl.SSLEngineResult;
import a2w.jdk.javax.net.ssl.SSLEngineResult.HandshakeStatus;
import a2w.jdk.javax.net.ssl.SSLEngineResult.Status;
import a2w.jdk.javax.net.ssl.SSLException;
import a2w.jdk.javax.net.ssl.SSLParameters;
import a2w.jdk.javax.net.ssl.SSLSession;
import java.nio.ByteBuffer;
import java.nio.ReadOnlyBufferException;
import java.util.List;
import java.util.function.BiFunction;

/**
 * AndroidOpenSSL's SSLEngine (Conscrypt's ConscryptEngine): TlsConnection behind wrap and unwrap, one record at a
 * time. Tasks are never delegated; the client or server mode must be set before the handshake.
 */
public final class SslEngineImpl extends SSLEngine {
  private final SslParams params;
  private TlsConnection conn;
  private SslSessionImpl session;
  private SslCallbacks callbacks;
  private BiFunction<SSLEngine, List<String>, String> selector;
  private boolean outboundClosedEarly, inboundClosedEarly, finishedPending, sessionRegistered;

  SslEngineImpl(SslParams params, String host, int port) {
    super(host, port);
    this.params = params;
  }

  // ------------------------------------------------------------------ the handshake

  private synchronized void start() throws SSLException {
    if (conn != null) return;
    if (!params.clientModeSet) throw new IllegalStateException("Client/server mode must be set before calling beginHandshake");
    callbacks = new SslCallbacks(params, null, this, getPeerHost());
    callbacks.engineSelector = selector;
    TlsConnection.Config cfg = params.config(params.client, getPeerHost(), callbacks);
    conn = new TlsConnection(cfg);
    session = new SslSessionImpl(conn, getPeerHost(), getPeerPort(), params.client, cfg.serverName);
    conn.beginHandshake();
  }

  @Override public synchronized void beginHandshake() throws SSLException {
    if (conn != null && conn.isHandshakeComplete()) throw new SSLException("Renegotiation is not supported");
    if (outboundClosedEarly || inboundClosedEarly) throw new SSLException("Engine has already been closed");
    start();
  }

  private void afterStep(boolean wasComplete) {
    if (!wasComplete && conn.isHandshakeComplete()) {
      finishedPending = true;
      if (!sessionRegistered) {
        sessionRegistered = true;
        session.setContext(params.client ? params.clientSessions : params.serverSessions);
      }
    }
  }

  private HandshakeStatus status() {
    if (conn == null) return HandshakeStatus.NOT_HANDSHAKING;
    if (conn.pendingOutput() > 0) return HandshakeStatus.NEED_WRAP;
    if (finishedPending) {
      finishedPending = false;
      return HandshakeStatus.FINISHED;
    }
    if (!conn.isHandshakeComplete() && !conn.isFailed() && !conn.isInboundClosed()) return HandshakeStatus.NEED_UNWRAP;
    return HandshakeStatus.NOT_HANDSHAKING;
  }

  @Override public synchronized HandshakeStatus getHandshakeStatus() {
    if (conn == null) return HandshakeStatus.NOT_HANDSHAKING;
    if (conn.pendingOutput() > 0) return HandshakeStatus.NEED_WRAP;
    if (!conn.isHandshakeComplete() && !conn.isFailed() && !conn.isInboundClosed()) return HandshakeStatus.NEED_UNWRAP;
    return HandshakeStatus.NOT_HANDSHAKING;
  }

  @Override public Runnable getDelegatedTask() { return null; }

  // ------------------------------------------------------------------ wrap and unwrap

  private static int remaining(ByteBuffer[] bufs, int off, int len) {
    int n = 0;
    for (int i = off; i < off + len; i++) {
      if (bufs[i] == null) throw new IllegalArgumentException("buffers[" + i + "] == null");
      n += bufs[i].remaining();
    }
    return n;
  }

  private static void checkRange(ByteBuffer[] bufs, int off, int len) {
    if (bufs == null) throw new IllegalArgumentException("buffers == null");
    if (off < 0 || len < 0 || off > bufs.length - len) throw new IndexOutOfBoundsException("offset=" + off + ", length=" + len + ", size=" + bufs.length);
  }

  /** the most a record of n plaintext bytes takes */
  private static int recordSize(int n) { return 5 + 16 + n + 20 + 16 + 1; }

  @Override public synchronized SSLEngineResult wrap(ByteBuffer[] srcs, int offset, int length, ByteBuffer dst) throws SSLException {
    checkRange(srcs, offset, length);
    if (dst == null) throw new IllegalArgumentException("dst == null");
    if (dst.isReadOnly()) throw new ReadOnlyBufferException();
    int avail = remaining(srcs, offset, length);
    if (conn == null) {
      if (outboundClosedEarly) return new SSLEngineResult(Status.CLOSED, HandshakeStatus.NOT_HANDSHAKING, 0, 0);
      start();
    }
    boolean wasComplete = conn.isHandshakeComplete();
    if (conn.pendingOutput() > 0) {
      byte[] out = conn.takeOutput(dst.remaining());
      if (out.length == 0) return new SSLEngineResult(Status.BUFFER_OVERFLOW, getHandshakeStatus(), 0, 0);
      dst.put(out);
      afterStep(wasComplete);
      Status st = conn.isOutboundClosed() && conn.pendingOutput() == 0 ? Status.CLOSED : Status.OK;
      return new SSLEngineResult(st, status(), 0, out.length);
    }
    if (conn.isFailed() || conn.isOutboundClosed()) return new SSLEngineResult(Status.CLOSED, status(), 0, 0);
    if (!conn.isHandshakeComplete()) return new SSLEngineResult(Status.OK, status(), 0, 0);
    if (avail == 0) return new SSLEngineResult(Status.OK, status(), 0, 0);
    int n = Math.min(avail, TlsConnection.MAX_PLAINTEXT);
    if (dst.remaining() < recordSize(n)) return new SSLEngineResult(Status.BUFFER_OVERFLOW, status(), 0, 0);
    byte[] data = new byte[n];
    int got = 0;
    for (int i = offset; i < offset + length && got < n; i++) {
      int k = Math.min(srcs[i].remaining(), n - got);
      srcs[i].get(data, got, k);
      got += k;
    }
    conn.writeApplicationData(data, 0, n);
    byte[] out = conn.takeOutput();
    dst.put(out);
    session.touch();
    return new SSLEngineResult(Status.OK, status(), n, out.length);
  }

  @Override public synchronized SSLEngineResult unwrap(ByteBuffer src, ByteBuffer[] dsts, int offset, int length) throws SSLException {
    if (src == null) throw new IllegalArgumentException("src == null");
    checkRange(dsts, offset, length);
    for (int i = offset; i < offset + length; i++) if (dsts[i] != null && dsts[i].isReadOnly()) throw new ReadOnlyBufferException();
    int room = remaining(dsts, offset, length);
    if (conn == null) {
      if (inboundClosedEarly) return new SSLEngineResult(Status.CLOSED, HandshakeStatus.NOT_HANDSHAKING, 0, 0);
      start();
    }
    boolean wasComplete = conn.isHandshakeComplete();
    // plaintext still held from an earlier record
    if (conn.availableAppData() > 0) {
      int produced = deliver(dsts, offset, length);
      return new SSLEngineResult(Status.OK, status(), 0, produced);
    }
    if (conn.isInboundClosed()) return new SSLEngineResult(Status.CLOSED, status(), 0, 0);
    if (src.remaining() < 5) return new SSLEngineResult(Status.BUFFER_UNDERFLOW, status(), 0, 0);
    byte[] header = new byte[5];
    int pos = src.position();
    for (int i = 0; i < 5; i++) header[i] = src.get(pos + i);
    int recLen = TlsConnection.recordLength(header, 0);
    if (recLen < 0) {
      src.position(pos + 5);
      conn.receiveRecord(header);   // not a TLS record: the connection fails with an alert
      return new SSLEngineResult(Status.CLOSED, status(), 5, 0);
    }
    if (src.remaining() < recLen) return new SSLEngineResult(Status.BUFFER_UNDERFLOW, status(), 0, 0);
    if (conn.isHandshakeComplete()) {
      // the plaintext an application record may hold must fit (records carry at least a 16-byte tag)
      int bound = Math.max(0, Math.min(recLen - 5 - 16, TlsConnection.MAX_PLAINTEXT));
      if (room < bound) return new SSLEngineResult(Status.BUFFER_OVERFLOW, status(), 0, 0);
    }
    byte[] rec = new byte[recLen];
    src.get(rec);
    try {
      conn.receiveRecord(rec);
    } finally {
      afterStep(wasComplete);
    }
    int produced = deliver(dsts, offset, length);
    if (produced > 0) session.touch();
    Status st = conn.isInboundClosed() && conn.availableAppData() == 0 ? Status.CLOSED : Status.OK;
    return new SSLEngineResult(st, status(), recLen, produced);
  }

  private int deliver(ByteBuffer[] dsts, int offset, int length) {
    int produced = 0;
    byte[] buf = new byte[4096];
    for (int i = offset; i < offset + length && conn.availableAppData() > 0; i++) {
      while (dsts[i].hasRemaining() && conn.availableAppData() > 0) {
        int n = conn.readAppData(buf, 0, Math.min(buf.length, dsts[i].remaining()));
        if (n <= 0) break;
        dsts[i].put(buf, 0, n);
        produced += n;
      }
    }
    return produced;
  }

  // ------------------------------------------------------------------ closing

  @Override public synchronized void closeInbound() throws SSLException {
    if (conn == null) inboundClosedEarly = true;
    else conn.closeInbound();
  }
  @Override public synchronized boolean isInboundDone() { return conn == null ? inboundClosedEarly : conn.isInboundClosed() && conn.availableAppData() == 0; }

  @Override public synchronized void closeOutbound() {
    if (conn == null) outboundClosedEarly = true;
    else conn.closeOutbound();
  }
  @Override public synchronized boolean isOutboundDone() {
    return conn == null ? outboundClosedEarly : conn.isOutboundClosed() && conn.pendingOutput() == 0;
  }

  // ------------------------------------------------------------------ parameters

  @Override public String[] getSupportedCipherSuites() { return SslParams.supportedSuites(); }
  @Override public synchronized String[] getEnabledCipherSuites() { return params.getEnabledSuites(); }
  @Override public synchronized void setEnabledCipherSuites(String[] suites) { params.setEnabledSuites(suites); }
  @Override public String[] getSupportedProtocols() { return SslParams.SUPPORTED_PROTOCOLS.clone(); }
  @Override public synchronized String[] getEnabledProtocols() { return params.enabledProtocols.clone(); }
  @Override public synchronized void setEnabledProtocols(String[] protocols) { params.setEnabledProtocols(protocols); }

  @Override public synchronized SSLSession getSession() {
    if (conn == null || !conn.isHandshakeComplete()) return SslSessionImpl.nullSession(getPeerHost(), getPeerPort());
    return session;
  }
  @Override public synchronized SSLSession getHandshakeSession() {
    return conn != null && !conn.isHandshakeComplete() && !conn.isFailed() ? session : null;
  }

  @Override public synchronized void setUseClientMode(boolean mode) {
    if (conn != null) throw new IllegalArgumentException("Can not change mode after handshake: state == " + (conn.isHandshakeComplete() ? "ready" : "handshaking"));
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

  @Override public synchronized String getApplicationProtocol() {
    return conn != null && conn.isHandshakeComplete() ? conn.applicationProtocol : null;
  }
  @Override public synchronized String getHandshakeApplicationProtocol() {
    return conn != null && !conn.isHandshakeComplete() ? conn.applicationProtocol : null;
  }
  @Override public synchronized void setHandshakeApplicationProtocolSelector(BiFunction<SSLEngine, List<String>, String> selector) {
    this.selector = selector;
    if (callbacks != null) callbacks.engineSelector = selector;
  }
  @Override public synchronized BiFunction<SSLEngine, List<String>, String> getHandshakeApplicationProtocolSelector() { return selector; }

  /** android.net.ssl.SSLEngines and Conscrypt: keying material from the connection (RFC 5705) */
  public synchronized byte[] exportKeyingMaterial(String label, byte[] context, int length) throws SSLException {
    return conn == null ? null : conn.exportKeyingMaterial(label, context, length);
  }
  public synchronized void setUseSessionTickets(boolean useSessionTickets) { params.useSessionTickets = useSessionTickets; }
}
