package com.a2w.jnitest;

import java.io.File;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.StandardSocketOptions;
import java.nio.ByteBuffer;
import java.nio.channels.AsynchronousChannelGroup;
import java.nio.channels.AsynchronousCloseException;
import java.nio.channels.AsynchronousFileChannel;
import java.nio.channels.AsynchronousServerSocketChannel;
import java.nio.channels.AsynchronousSocketChannel;
import java.nio.channels.CompletionHandler;
import java.nio.channels.DatagramChannel;
import java.nio.channels.FileLock;
import java.nio.channels.IllegalBlockingModeException;
import java.nio.channels.InterruptedByTimeoutException;
import java.nio.channels.MembershipKey;
import java.nio.channels.Pipe;
import java.nio.channels.ReadPendingException;
import java.nio.channels.SelectionKey;
import java.nio.channels.Selector;
import java.nio.channels.ServerSocketChannel;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** java.nio.channels: selectors over socket, server, datagram and pipe channels, and the asynchronous channels. */
final class NioChecks {
  private NioChecks() {}

  static final String TITLE = "nio channels: Selector with ServerSocketChannel, SocketChannel, DatagramChannel and Pipe, wakeup, select(Consumer), asynchronous socket and file channels";

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok = true;
      try { ok &= selector(b); } catch (Throwable e) { android.util.Log.e("JNITEST", "nio", e); b.append(" selector=").append(e); ok = false; }
      try { ok &= datagrams(b); } catch (Throwable e) { android.util.Log.e("JNITEST", "nio", e); b.append(" datagrams=").append(e); ok = false; }
      try { ok &= pipes(b); } catch (Throwable e) { android.util.Log.e("JNITEST", "nio", e); b.append(" pipes=").append(e); ok = false; }
      try { ok &= async(b); } catch (Throwable e) { android.util.Log.e("JNITEST", "nio", e); b.append(" async=").append(e); ok = false; }
      try { ok &= files(t, b); } catch (Throwable e) { android.util.Log.e("JNITEST", "nio", e); b.append(" files=").append(e); ok = false; }
      final boolean pass = ok;
      new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> t.check(TITLE, pass, b.toString()));
    }).start();
  }

  private static InetAddress lo() throws Exception { return InetAddress.getByName("127.0.0.1"); }

  /** an echo server written as one selector loop over non-blocking channels */
  static boolean selector(StringBuilder b) throws Exception {
    final ServerSocketChannel server = ServerSocketChannel.open();
    server.bind(new InetSocketAddress(lo(), 0), 8);
    server.configureBlocking(false);
    final Selector sel = Selector.open();
    SelectionKey acceptKey = server.register(sel, SelectionKey.OP_ACCEPT);
    boolean empty = sel.selectNow() == 0 && sel.keys().size() == 1 && acceptKey.interestOps() == SelectionKey.OP_ACCEPT
        && server.validOps() == SelectionKey.OP_ACCEPT && server.accept() == null && server.keyFor(sel) == acceptKey;
    boolean blockingMode = false;
    try {
      server.configureBlocking(true);
    } catch (IllegalBlockingModeException e) {
      blockingMode = true;
    }
    final int port = ((InetSocketAddress) server.getLocalAddress()).getPort();

    final String[] loop = new String[1];
    Thread srv = new Thread(() -> {
      try {
        int echoed = 0;
        while (echoed < 2) {
          sel.select(5000);
          Iterator<SelectionKey> it = sel.selectedKeys().iterator();
          while (it.hasNext()) {
            SelectionKey k = it.next();
            it.remove();
            if (k.isAcceptable()) {
              SocketChannel s = ((ServerSocketChannel) k.channel()).accept();
              s.configureBlocking(false);
              s.register(sel, SelectionKey.OP_READ, ByteBuffer.allocate(64));
            } else if (k.isReadable()) {
              SocketChannel s = (SocketChannel) k.channel();
              ByteBuffer buf = (ByteBuffer) k.attachment();
              int n = s.read(buf);
              if (n < 0) {
                k.cancel();
                s.close();
                echoed++;
                continue;
              }
              buf.flip();
              byte[] got = new byte[buf.remaining()];
              buf.get(got);
              buf.clear();
              s.write(ByteBuffer.wrap(new String(got, StandardCharsets.UTF_8).toUpperCase().getBytes(StandardCharsets.UTF_8)));
            }
          }
        }
        loop[0] = "done";
      } catch (Exception e) {
        loop[0] = String.valueOf(e);
      }
    });
    srv.start();

    // a blocking client and a non-blocking one with finishConnect and OP_CONNECT
    SocketChannel c1 = SocketChannel.open(new InetSocketAddress(lo(), port));
    c1.setOption(StandardSocketOptions.TCP_NODELAY, true);
    c1.write(ByteBuffer.wrap("hello".getBytes(StandardCharsets.UTF_8)));
    ByteBuffer r1 = ByteBuffer.allocate(16);
    while (r1.position() < 5 && c1.read(r1) >= 0) { }
    String reply1 = new String(r1.array(), 0, r1.position(), StandardCharsets.UTF_8);
    boolean clientState = c1.isConnected() && c1.isBlocking() && c1.getOption(StandardSocketOptions.TCP_NODELAY)
        && ((InetSocketAddress) c1.getRemoteAddress()).getPort() == port && c1.socket().getChannel() == c1;

    Selector cs = Selector.open();
    SocketChannel c2 = SocketChannel.open();
    c2.configureBlocking(false);
    boolean immediate = c2.connect(new InetSocketAddress(lo(), port));
    SelectionKey ck = c2.register(cs, SelectionKey.OP_CONNECT);
    if (!immediate) {
      cs.select(3000);
    }
    boolean connected = (immediate || ck.isConnectable()) && c2.finishConnect() && c2.isConnected() && !c2.isConnectionPending();
    ck.interestOps(SelectionKey.OP_WRITE);
    cs.selectedKeys().clear();
    boolean writable = cs.select(1000) == 1 && ck.isWritable();
    c2.write(ByteBuffer.wrap("world".getBytes(StandardCharsets.UTF_8)));
    ck.interestOps(SelectionKey.OP_READ);
    cs.selectedKeys().clear();
    ByteBuffer r2 = ByteBuffer.allocate(16);
    long t0 = System.currentTimeMillis();
    while (r2.position() < 5 && System.currentTimeMillis() - t0 < 5000) {
      final List<SelectionKey> seen = new ArrayList<>();
      cs.select(seen::add, 1000);
      if (!seen.isEmpty()) c2.read(r2);
    }
    String reply2 = new String(r2.array(), 0, r2.position(), StandardCharsets.UTF_8);
    boolean nothing = c2.read(ByteBuffer.allocate(4)) == 0;
    c1.close();
    c2.close();
    srv.join(10000);
    boolean echo = "HELLO".equals(reply1) && "WORLD".equals(reply2) && "done".equals(loop[0]) && nothing;

    // wakeup: before select (the next select returns at once), and from another thread during it
    sel.wakeup();
    long w0 = System.currentTimeMillis();
    sel.selectedKeys().clear();
    int none = sel.select(5000);
    boolean early = System.currentTimeMillis() - w0 < 2000 && none == 0;
    new Thread(() -> {
      try {
        Thread.sleep(150);
      } catch (InterruptedException e) {
      }
      sel.wakeup();
    }).start();
    long w1 = System.currentTimeMillis();
    sel.select();
    long woke = System.currentTimeMillis() - w1;
    boolean wakeups = early && woke >= 100 && woke < 3000;

    sel.close();
    boolean closed = !sel.isOpen() && !acceptKey.isValid() && !server.isRegistered();
    server.close();
    cs.close();
    b.append(" selector{empty=").append(empty).append(" blockingMode=").append(blockingMode).append(" client=").append(clientState)
        .append(" connected=").append(connected).append(" writable=").append(writable).append(" echo=").append(reply1).append('/').append(reply2)
        .append('/').append(loop[0]).append('/').append(nothing).append(" wakeups=").append(early).append('/').append(woke)
        .append(" closed=").append(closed).append('}');
    return empty && blockingMode && clientState && connected && writable && echo && wakeups && closed;
  }

  /** datagram channels: non-blocking receive, a connected channel's read and write, a selector, a multicast group */
  static boolean datagrams(StringBuilder b) throws Exception {
    DatagramChannel d1 = DatagramChannel.open().bind(new InetSocketAddress(lo(), 0));
    DatagramChannel d2 = DatagramChannel.open();
    d1.configureBlocking(false);
    boolean empty = d1.receive(ByteBuffer.allocate(8)) == null;
    Selector sel = Selector.open();
    SelectionKey k = d1.register(sel, SelectionKey.OP_READ);
    d2.send(ByteBuffer.wrap(new byte[] {9, 8, 7}), d1.getLocalAddress());
    boolean selected = sel.select(2000) == 1 && k.isReadable();
    ByteBuffer got = ByteBuffer.allocate(8);
    InetSocketAddress from = (InetSocketAddress) d1.receive(got);
    boolean received = from != null && got.position() == 3 && got.get(2) == 7
        && from.getPort() == ((InetSocketAddress) d2.getLocalAddress()).getPort();

    // connected: read and write without addresses, and the datagram's excess dropped
    d2.connect(d1.getLocalAddress());
    d1.connect(d2.getLocalAddress());
    d1.write(ByteBuffer.wrap("abcdef".getBytes(StandardCharsets.UTF_8)));
    ByteBuffer small = ByteBuffer.allocate(3);
    int n = d2.read(small);
    boolean connected = d2.isConnected() && n == 3 && "abc".equals(new String(small.array(), StandardCharsets.UTF_8))
        && d2.getRemoteAddress().equals(d1.getLocalAddress());
    d1.disconnect();
    d2.disconnect();
    sel.close();
    d1.close();
    d2.close();

    // a multicast group on the loopback interface
    NetworkInterface lo = NetworkInterface.getNetworkInterfaces().nextElement();
    InetAddress group = InetAddress.getByName("239.1.2.3");
    DatagramChannel m = DatagramChannel.open(java.net.StandardProtocolFamily.INET)
        .setOption(StandardSocketOptions.SO_REUSEADDR, true).bind(new InetSocketAddress(0));
    MembershipKey key = m.join(group, lo);
    DatagramChannel sender = DatagramChannel.open();
    sender.setOption(StandardSocketOptions.IP_MULTICAST_IF, lo);
    sender.send(ByteBuffer.wrap(new byte[] {42}), new InetSocketAddress(group, ((InetSocketAddress) m.getLocalAddress()).getPort()));
    ByteBuffer mb = ByteBuffer.allocate(4);
    m.receive(mb);
    boolean multicast = mb.position() == 1 && mb.get(0) == 42 && key.isValid() && key.group().equals(group) && key.channel() == m
        && m.join(group, lo) == key;
    key.drop();
    multicast &= !key.isValid();
    m.close();
    sender.close();
    b.append(" datagrams{empty=").append(empty).append(" selected=").append(selected).append(" received=").append(received)
        .append(" connected=").append(connected).append(" multicast=").append(multicast).append('}');
    return empty && selected && received && connected && multicast;
  }

  /** a pipe: a full sink, the source readable in a selector, the end */
  static boolean pipes(StringBuilder b) throws Exception {
    Pipe p = Pipe.open();
    Pipe.SinkChannel sink = p.sink();
    Pipe.SourceChannel source = p.source();
    sink.configureBlocking(false);
    source.configureBlocking(false);
    Selector sel = Selector.open();
    SelectionKey rk = source.register(sel, SelectionKey.OP_READ);
    SelectionKey wk = sink.register(sel, SelectionKey.OP_WRITE);
    boolean writableOnly = sel.selectNow() == 1 && wk.isWritable() && rk.isValid() && !rk.isReadable() && sel.selectedKeys().size() == 1;
    // fill the pipe until a non-blocking write takes nothing
    long written = 0;
    ByteBuffer chunk = ByteBuffer.allocate(4096);
    for (int i = 0; i < 10000; i++) {
      chunk.clear();
      int n = sink.write(chunk);
      if (n == 0) break;
      written += n;
    }
    sel.selectedKeys().clear();
    int ready = sel.selectNow();
    // (a key left out keeps its last ready set: only the selected set tells the sink is full)
    boolean full = written > 0 && ready == 1 && rk.isReadable() && sel.selectedKeys().contains(rk) && !sel.selectedKeys().contains(wk);
    long read = 0;
    ByteBuffer in = ByteBuffer.allocate(8192);
    while (true) {
      in.clear();
      int n = source.read(in);
      if (n <= 0) break;
      read += n;
    }
    sink.close();
    sel.selectedKeys().clear();
    boolean end = sel.selectNow() == 1 && rk.isReadable() && source.read(ByteBuffer.allocate(4)) == -1;
    sel.close();
    source.close();
    b.append(" pipes{writable=").append(writableOnly).append(" full=").append(full).append('/').append(written).append(" read=").append(read)
        .append(" end=").append(end).append('}');
    return writableOnly && full && read == written && end;
  }

  /** asynchronous sockets: accept and connect with futures, reads and writes with handlers, a pending read, a timeout */
  static boolean async(StringBuilder b) throws Exception {
    AsynchronousChannelGroup group = AsynchronousChannelGroup.withFixedThreadPool(2, Executors.defaultThreadFactory());
    AsynchronousServerSocketChannel server = AsynchronousServerSocketChannel.open(group).bind(new InetSocketAddress(lo(), 0));
    Future<AsynchronousSocketChannel> accepted = server.accept();
    AsynchronousSocketChannel client = AsynchronousSocketChannel.open(group);
    client.connect(server.getLocalAddress()).get(5, TimeUnit.SECONDS);
    AsynchronousSocketChannel peer = accepted.get(5, TimeUnit.SECONDS);
    boolean connected = client.getRemoteAddress().equals(server.getLocalAddress()) && peer.isOpen() && client.provider() == server.provider();

    // a handler read, and a second read while it is pending
    final CountDownLatch done = new CountDownLatch(1);
    final AtomicReference<String> handled = new AtomicReference<>();
    final ByteBuffer hb = ByteBuffer.allocate(16);
    peer.read(hb, "att", new CompletionHandler<Integer, String>() {
      @Override public void completed(Integer n, String att) {
        handled.set(att + ":" + n + ":" + new String(hb.array(), 0, hb.position(), StandardCharsets.UTF_8));
        done.countDown();
      }
      @Override public void failed(Throwable e, String att) {
        handled.set(att + ":" + e);
        done.countDown();
      }
    });
    boolean pending = false;
    try {
      peer.read(ByteBuffer.allocate(4));
    } catch (ReadPendingException e) {
      pending = true;
    }
    int w = client.write(ByteBuffer.wrap("ping".getBytes(StandardCharsets.UTF_8))).get(5, TimeUnit.SECONDS);
    done.await(5, TimeUnit.SECONDS);
    boolean handler = w == 4 && "att:4:ping".equals(handled.get());

    // a read that times out
    final CountDownLatch timed = new CountDownLatch(1);
    final AtomicReference<Throwable> timeout = new AtomicReference<>();
    client.read(ByteBuffer.allocate(4), 200, TimeUnit.MILLISECONDS, null, new CompletionHandler<Integer, Object>() {
      @Override public void completed(Integer n, Object att) { timed.countDown(); }
      @Override public void failed(Throwable e, Object att) { timeout.set(e); timed.countDown(); }
    });
    timed.await(5, TimeUnit.SECONDS);
    boolean timedOut = timeout.get() instanceof InterruptedByTimeoutException;

    // the end, and a close failing the pending accept
    peer.shutdownOutput();
    int end = client.read(ByteBuffer.allocate(4)).get(5, TimeUnit.SECONDS);
    Future<AsynchronousSocketChannel> never = server.accept();
    server.close();
    boolean closedAccept = false;
    try {
      never.get(5, TimeUnit.SECONDS);
    } catch (ExecutionException e) {
      closedAccept = e.getCause() instanceof AsynchronousCloseException || e.getCause() instanceof java.nio.channels.ClosedChannelException;
    }
    client.close();
    peer.close();
    group.shutdown();
    boolean terminated = group.awaitTermination(5, TimeUnit.SECONDS) && group.isTerminated();
    b.append(" async{connected=").append(connected).append(" pending=").append(pending).append(" handler=").append(handled.get())
        .append(" timeout=").append(timeout.get() == null ? null : timeout.get().getClass().getSimpleName()).append(" end=").append(end)
        .append(" closedAccept=").append(closedAccept).append(" terminated=").append(terminated).append('}');
    return connected && pending && handler && timedOut && end == -1 && closedAccept && terminated;
  }

  /** an asynchronous file channel: positional writes and reads, a lock, the size */
  static boolean files(MainActivity t, StringBuilder b) throws Exception {
    File f = new File(t.getCacheDir(), "async.bin");
    f.delete();
    AsynchronousFileChannel ch = AsynchronousFileChannel.open(f.toPath(), StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE);
    int w1 = ch.write(ByteBuffer.wrap("world".getBytes(StandardCharsets.UTF_8)), 6).get();
    final CountDownLatch done = new CountDownLatch(1);
    final int[] w2 = new int[1];
    ch.write(ByteBuffer.wrap("hello ".getBytes(StandardCharsets.UTF_8)), 0, null, new CompletionHandler<Integer, Object>() {
      @Override public void completed(Integer n, Object att) { w2[0] = n; done.countDown(); }
      @Override public void failed(Throwable e, Object att) { done.countDown(); }
    });
    done.await(5, TimeUnit.SECONDS);
    ByteBuffer all = ByteBuffer.allocate(32);
    int r = ch.read(all, 0).get();
    String text = new String(all.array(), 0, all.position(), StandardCharsets.UTF_8);
    FileLock lock = ch.lock(0, 5, false).get();
    boolean locked = lock.isValid() && lock.acquiredBy() == ch && lock.channel() == null && lock.position() == 0 && lock.size() == 5;
    boolean overlap = false;
    try {
      ch.tryLock(2, 4, false);
    } catch (java.nio.channels.OverlappingFileLockException e) {
      overlap = true;
    }
    lock.release();
    FileLock second = ch.tryLock(2, 4, true);
    locked &= !lock.isValid() && overlap && second != null && second.isShared();
    second.release();
    long size = ch.size();
    ch.truncate(5);
    boolean truncated = ch.size() == 5;
    ch.close();
    boolean appendRefused = false;
    try {
      AsynchronousFileChannel.open(f.toPath(), StandardOpenOption.APPEND).close();
    } catch (UnsupportedOperationException e) {
      appendRefused = true;
    }
    b.append(" files{w=").append(w1).append('/').append(w2[0]).append(" read=").append(r).append(":").append(text).append(" locked=").append(locked)
        .append(" size=").append(size).append(" truncated=").append(truncated).append(" append=").append(appendRefused).append('}');
    return w1 == 5 && w2[0] == 6 && r == 11 && "hello world".equals(text) && locked && size == 11 && truncated && appendRefused;
  }
}
