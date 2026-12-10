package a2w.jdk.net;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * (not API) The page's sockets: there is no network for them, but the loopback interface works inside the app, as on a
 * device. Listening sockets are registered by port; a stream connection is a pair of in-memory pipes; datagrams go
 * to the sockets bound to the destination port.
 */
final class Loopback {
  private Loopback() {}
  static final int FIRST_EPHEMERAL = 32768, LAST_EPHEMERAL = 60999, BUFFER = 65536;
  static final HashMap<Integer, ServerSocket> listeners = new HashMap<>();
  /** ports bound by stream sockets that are not listening */
  static final HashMap<Integer, Socket> streams = new HashMap<>();
  static final HashMap<Integer, List<DatagramSocket>> datagrams = new HashMap<>();
  private static int nextPort = FIRST_EPHEMERAL;
  /** what selectors wait on: notified whenever a socket's readiness may have changed */
  static final Object READY = new Object();
  static void signal() { synchronized (READY) { READY.notifyAll(); } }

  static synchronized int ephemeral(boolean stream) {
    for (int i = 0; i <= LAST_EPHEMERAL - FIRST_EPHEMERAL; i++) {
      int p = nextPort;
      nextPort = p == LAST_EPHEMERAL ? FIRST_EPHEMERAL : p + 1;
      if (stream ? !listeners.containsKey(p) && !streams.containsKey(p) : !datagrams.containsKey(p)) return p;
    }
    return -1;
  }
  /** an address sockets can bind to: the loopback and wildcard addresses */
  static void checkLocal(InetAddress a) throws BindException {
    if (a != null && !a.isLoopbackAddress() && !a.isAnyLocalAddress()) {
      throw new BindException("bind failed: EADDRNOTAVAIL (Cannot assign requested address)");
    }
  }
  /** whether a socket bound to local accepts traffic sent to dest */
  static boolean accepts(InetAddress local, InetAddress dest) {
    if (local == null || local.isAnyLocalAddress()) return true;
    if (dest.isAnyLocalAddress()) return local.isLoopbackAddress();
    return local.equals(dest);
  }
  static boolean reachable(InetAddress dest) { return dest.isLoopbackAddress() || dest.isAnyLocalAddress(); }
  static String errnoText(String call, String errno, String text) { return call + " failed: " + errno + " (" + text + ")"; }

  // ---------------------------------------------------------------- streams
  /** one direction of a connection; the reader blocks until data, end of stream or a timeout */
  static final class Pipe {
    private byte[] buf = new byte[1024];
    private int start, count;
    private boolean eof, readerClosed, discard;
    synchronized void write(byte[] b, int off, int len) throws IOException {
      if (eof) throw new SocketException(errnoText("sendto", "EPIPE", "Broken pipe"));
      if (readerClosed) throw new SocketException("Connection reset");
      if (discard) return;
      while (count + len > Math.max(BUFFER * 16, len)) {
        try { wait(); } catch (InterruptedException e) { throw new InterruptedIOException(); }
        if (readerClosed) throw new SocketException("Connection reset");
      }
      if (start + count + len > buf.length) {
        if (count + len > buf.length) {
          byte[] n = new byte[Math.max(buf.length * 2, count + len)];
          System.arraycopy(buf, start, n, 0, count);
          buf = n;
        } else {
          System.arraycopy(buf, start, buf, 0, count);
        }
        start = 0;
      }
      System.arraycopy(b, off, buf, start + count, len);
      count += len;
      notifyAll();
      signal();
    }
    /** what a write can add without waiting */
    synchronized int space() { return eof || readerClosed ? 0 : Math.max(0, BUFFER * 16 - count); }
    /** a read would not wait: data, the end of the stream, or a closed reader */
    synchronized boolean readable() { return count > 0 || eof || discard || readerClosed; }
    /** a write would fail at once */
    synchronized boolean broken() { return eof || readerClosed; }
    synchronized int read(byte[] b, int off, int len, int timeout) throws IOException {
      if (len == 0) return 0;
      long deadline = timeout > 0 ? System.currentTimeMillis() + timeout : 0;
      while (count == 0) {
        if (readerClosed) throw new SocketException("Socket closed");
        if (eof || discard) return -1;
        long wait = 0;
        if (deadline != 0) {
          wait = deadline - System.currentTimeMillis();
          if (wait <= 0) throw new SocketTimeoutException("Read timed out");
        }
        try { wait(wait); } catch (InterruptedException e) { throw new InterruptedIOException(); }
      }
      int n = Math.min(len, count);
      System.arraycopy(buf, start, b, off, n);
      start += n;
      count -= n;
      notifyAll();
      signal();
      return n;
    }
    synchronized int available() { return discard ? 0 : count; }
    /** the writer is done: the reader sees the end of the stream after the data */
    synchronized void finish() { eof = true; notifyAll(); signal(); }
    /** the reader is gone: data is dropped and the writer gets an error */
    synchronized void closeReader() { readerClosed = true; count = 0; notifyAll(); signal(); }
    /** shutdownInput: reads see the end of the stream, data is dropped */
    synchronized void discard() { discard = true; count = 0; notifyAll(); signal(); }
  }

  /** connects a client to the listener on the port: the server's side waits in its backlog for accept */
  static void connect(Socket client, InetAddress dest, int port, int timeout) throws IOException {
    ServerSocket server;
    synchronized (Loopback.class) { server = listeners.get(port); }
    String target = dest + " (port " + port + ")";
    if (!reachable(dest)) {
      throw new ConnectException("failed to connect to " + target + " from " + client.getLocalAddress() + " (port " + client.getLocalPort()
          + ") after " + timeout + "ms: " + errnoText("connect", "ENETUNREACH", "Network is unreachable"));
    }
    if (server == null || !accepts(server.bindAddress(), dest) || !server.offer(client, dest, port)) {
      throw new ConnectException("failed to connect to " + target + " from " + client.getLocalAddress() + " (port " + client.getLocalPort()
          + ") after " + timeout + "ms: isConnected failed: ECONNREFUSED (Connection refused)");
    }
  }

  // ---------------------------------------------------------------- datagrams
  static void send(DatagramSocket from, DatagramPacket p, InetAddress dest, int port) throws IOException {
    if (dest.isMulticastAddress()) {
      List<DatagramSocket> targets;
      synchronized (Loopback.class) { targets = new ArrayList<>(datagrams.getOrDefault(port, List.of())); }
      if (from instanceof MulticastSocket ms && ms.getLoopbackMode()) return;
      for (DatagramSocket s : targets) if (s instanceof MulticastSocket m && m.isMember(dest)) s.deliver(p, from);
      return;
    }
    if (!reachable(dest)) {
      if (dest instanceof Inet4Address && ((Inet4Address) dest).address == -1 && !from.getBroadcast()) {
        throw new SocketException(errnoText("sendto", "EACCES", "Permission denied"));
      }
      throw new SocketException(errnoText("sendto", "ENETUNREACH", "Network is unreachable"));
    }
    List<DatagramSocket> targets;
    synchronized (Loopback.class) { targets = new ArrayList<>(datagrams.getOrDefault(port, List.of())); }
    for (DatagramSocket s : targets) {
      if (accepts(s.boundAddress(), dest)) { s.deliver(p, from); return; }   // the first socket bound to the port gets unicast
    }
  }
}
