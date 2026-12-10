package a2w.jdk.nio.channels;

import a2w.jdk.net.SocketAddress;
import a2w.jdk.net.SocketOption;
import a2w.jdk.nio.channels.spi.AsynchronousChannelProvider;
import a2w.jdk.util.concurrent.CompletableFuture;
import a2w.jdk.util.concurrent.ExecutorService;
import a2w.jdk.util.concurrent.Executors;
import a2w.jdk.util.concurrent.Future;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.ClosedChannelException;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * (not API) The default asynchronous channel provider: each operation runs as a blocking one of the page's channels
 * (A2wChannels, FileChannel) on its group's executor, and completes a future or calls its handler there. A timeout
 * makes the operation fail with InterruptedByTimeoutException when nothing came in time.
 */
public final class A2wAsyncChannels {
  private A2wAsyncChannels() {}

  public static final AsynchronousChannelProvider PROVIDER = new Provider();
  private static GroupImpl sDefault;

  static synchronized GroupImpl defaultGroup() {
    if (sDefault == null) sDefault = new GroupImpl(PROVIDER, Executors.newCachedThreadPool(), true);
    return sDefault;
  }
  static GroupImpl group(AsynchronousChannelGroup g) throws IOException {
    if (g == null) return defaultGroup();
    if (!(g instanceof GroupImpl)) throw new IllegalChannelGroupException();
    if (g.isShutdown()) throw new ShutdownChannelGroupException();
    return (GroupImpl) g;
  }

  static final class Provider extends AsynchronousChannelProvider {
    @Override public AsynchronousChannelGroup openAsynchronousChannelGroup(int nThreads, a2w.jdk.util.concurrent.ThreadFactory threadFactory) throws IOException {
      if (nThreads <= 0) throw new IllegalArgumentException("'nThreads' must be > 0");
      return new GroupImpl(this, Executors.newFixedThreadPool(nThreads, threadFactory), false);
    }
    @Override public AsynchronousChannelGroup openAsynchronousChannelGroup(ExecutorService executor, int initialSize) throws IOException {
      if (executor == null) throw new NullPointerException("'executor' is null");
      return new GroupImpl(this, executor, false);
    }
    @Override public AsynchronousServerSocketChannel openAsynchronousServerSocketChannel(AsynchronousChannelGroup group) throws IOException {
      return new ServerImpl(this, group(group));
    }
    @Override public AsynchronousSocketChannel openAsynchronousSocketChannel(AsynchronousChannelGroup group) throws IOException {
      return new SocketImpl(this, group(group), SocketChannel.open());
    }
  }

  static final class GroupImpl extends AsynchronousChannelGroup {
    final ExecutorService executor;
    private final boolean isDefault;
    private final java.util.Set<java.nio.channels.Channel> channels = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private volatile boolean shutdown;
    GroupImpl(AsynchronousChannelProvider p, ExecutorService executor, boolean isDefault) {
      super(p);
      this.executor = executor;
      this.isDefault = isDefault;
    }
    void add(java.nio.channels.Channel c) { synchronized (channels) { channels.add(c); } }
    void remove(java.nio.channels.Channel c) {
      boolean empty;
      synchronized (channels) { channels.remove(c); empty = channels.isEmpty(); }
      if (empty && shutdown) executor.shutdown();
    }
    void execute(Runnable r) {
      if (shutdown && !isDefault) throw new ShutdownChannelGroupException();
      executor.execute(r);
    }
    @Override public boolean isShutdown() { return shutdown; }
    @Override public boolean isTerminated() { return shutdown && executor.isTerminated(); }
    /** no new channels; terminates when its channels are closed */
    @Override public void shutdown() {
      if (isDefault) return;
      shutdown = true;
      boolean empty;
      synchronized (channels) { empty = channels.isEmpty(); }
      if (empty) executor.shutdown();
    }
    @Override public void shutdownNow() throws IOException {
      if (isDefault) return;
      shutdown = true;
      java.util.List<java.nio.channels.Channel> l;
      synchronized (channels) { l = new java.util.ArrayList<>(channels); }
      for (java.nio.channels.Channel c : l) c.close();
      executor.shutdownNow();
    }
    @Override public boolean awaitTermination(long timeout, TimeUnit unit) throws InterruptedException {
      return executor.awaitTermination(timeout, unit);
    }
  }

  /** an operation with a result or an exception */
  interface Op<V> { V run() throws Throwable; }

  static <V> Future<V> future(GroupImpl g, Op<V> op, AtomicBoolean pending) {
    CompletableFuture<V> f = new CompletableFuture<>();
    g.execute(() -> {
      try {
        f.complete(op.run());
      } catch (Throwable t) {
        f.completeExceptionally(t);
      } finally {
        if (pending != null) pending.set(false);
      }
    });
    return f;
  }

  static <V, A> void handle(GroupImpl g, Op<V> op, AtomicBoolean pending, A attachment, CompletionHandler<V, ? super A> handler) {
    if (handler == null) throw new NullPointerException("'handler' is null");
    g.execute(() -> {
      V v;
      try {
        v = op.run();
      } catch (Throwable t) {
        if (pending != null) pending.set(false);
        handler.failed(t, attachment);
        return;
      }
      if (pending != null) pending.set(false);
      handler.completed(v, attachment);
    });
  }

  // ------------------------------------------------------------------ sockets

  static final class SocketImpl extends AsynchronousSocketChannel {
    final GroupImpl group;
    final SocketChannel ch;
    private final AtomicBoolean reading = new AtomicBoolean(), writing = new AtomicBoolean(), connecting = new AtomicBoolean();
    SocketImpl(AsynchronousChannelProvider p, GroupImpl g, SocketChannel ch) {
      super(p);
      group = g;
      this.ch = ch;
      g.add(this);
    }
    @Override public boolean isOpen() { return ch.isOpen(); }
    @Override public void close() throws IOException {
      ch.close();
      group.remove(this);
    }
    @Override public AsynchronousSocketChannel bind(SocketAddress local) throws IOException { ch.bind(local); return this; }
    @Override public <T> AsynchronousSocketChannel setOption(SocketOption<T> name, T value) throws IOException { ch.setOption(name, value); return this; }
    @Override public <T> T getOption(SocketOption<T> name) throws IOException { return ch.getOption(name); }
    @Override public Set<SocketOption<?>> supportedOptions() { return ch.supportedOptions(); }
    @Override public AsynchronousSocketChannel shutdownInput() throws IOException { ch.shutdownInput(); return this; }
    @Override public AsynchronousSocketChannel shutdownOutput() throws IOException { ch.shutdownOutput(); return this; }
    @Override public SocketAddress getRemoteAddress() throws IOException { return ch.getRemoteAddress(); }
    @Override public SocketAddress getLocalAddress() throws IOException { return ch.getLocalAddress(); }

    private Op<Void> connectOp(SocketAddress remote) {
      if (!ch.isOpen()) return () -> { throw new ClosedChannelException(); };
      if (ch.isConnected()) throw new AlreadyConnectedException();
      if (!connecting.compareAndSet(false, true)) throw new ConnectionPendingException();
      return () -> {
        try { ch.connect(remote); } finally { connecting.set(false); }
        return null;
      };
    }
    @Override public <A> void connect(SocketAddress remote, A attachment, CompletionHandler<Void, ? super A> handler) {
      handle(group, connectOp(remote), null, attachment, handler);
    }
    @Override public Future<Void> connect(SocketAddress remote) { return future(group, connectOp(remote), null); }

    private void begin(AtomicBoolean pending, boolean read) {
      if (!ch.isConnected() && ch.isOpen()) throw new NotYetConnectedException();
      if (!pending.compareAndSet(false, true)) {
        if (read) throw new ReadPendingException();
        throw new WritePendingException();
      }
    }
    /** a read that waits at most the timeout for its first byte (a blocking read otherwise) */
    private int timedRead(ByteBuffer dst, long timeout, TimeUnit unit) throws IOException {
      if (!ch.isOpen()) throw new ClosedChannelException();
      if (timeout <= 0) return ch.read(dst);
      long deadline = System.currentTimeMillis() + unit.toMillis(timeout);
      a2w.jdk.net.Socket s = ch.socket();
      while (!s.a2w$readable()) {
        long left = deadline - System.currentTimeMillis();
        if (left <= 0) throw new InterruptedByTimeoutException();
        try { a2w.jdk.net.A2wReadiness.await(Math.min(left, 200)); } catch (InterruptedException e) { throw new ClosedByInterruptException(); }
        if (!ch.isOpen()) throw new AsynchronousCloseException();
      }
      return ch.read(dst);
    }
    @Override public <A> void read(ByteBuffer dst, long timeout, TimeUnit unit, A attachment, CompletionHandler<Integer, ? super A> handler) {
      if (dst.isReadOnly()) throw new IllegalArgumentException("Read-only buffer");
      begin(reading, true);
      handle(group, () -> timedRead(dst, timeout, unit), reading, attachment, handler);
    }
    @Override public Future<Integer> read(ByteBuffer dst) {
      if (dst.isReadOnly()) throw new IllegalArgumentException("Read-only buffer");
      begin(reading, true);
      return future(group, () -> timedRead(dst, 0, TimeUnit.MILLISECONDS), reading);
    }
    @Override public <A> void read(ByteBuffer[] dsts, int offset, int length, long timeout, TimeUnit unit, A attachment, CompletionHandler<Long, ? super A> handler) {
      if (offset < 0 || length < 0 || offset > dsts.length - length) throw new IndexOutOfBoundsException();
      begin(reading, true);
      handle(group, () -> {
        int first = offset;
        while (first < offset + length && !dsts[first].hasRemaining()) first++;
        if (first == offset + length) return 0L;
        int n = timedRead(dsts[first], timeout, unit);
        if (n < 0) return -1L;
        long total = n;
        for (int i = first + 1; i < offset + length && ch.socket().a2w$available() > 0; i++) {
          int k = ch.read(dsts[i]);
          if (k <= 0) break;
          total += k;
        }
        return total;
      }, reading, attachment, handler);
    }
    private int fullWrite(ByteBuffer src) throws IOException {
      if (!ch.isOpen()) throw new ClosedChannelException();
      return ch.write(src);
    }
    @Override public <A> void write(ByteBuffer src, long timeout, TimeUnit unit, A attachment, CompletionHandler<Integer, ? super A> handler) {
      begin(writing, false);
      handle(group, () -> fullWrite(src), writing, attachment, handler);
    }
    @Override public Future<Integer> write(ByteBuffer src) {
      begin(writing, false);
      return future(group, () -> fullWrite(src), writing);
    }
    @Override public <A> void write(ByteBuffer[] srcs, int offset, int length, long timeout, TimeUnit unit, A attachment, CompletionHandler<Long, ? super A> handler) {
      if (offset < 0 || length < 0 || offset > srcs.length - length) throw new IndexOutOfBoundsException();
      begin(writing, false);
      handle(group, () -> ch.write(srcs, offset, length), writing, attachment, handler);
    }
    @Override public String toString() { return getClass().getSuperclass().getName() + ch.toString().substring(ch.toString().indexOf('[')); }
  }

  static final class ServerImpl extends AsynchronousServerSocketChannel {
    final GroupImpl group;
    final ServerSocketChannel ch;
    private final AtomicBoolean accepting = new AtomicBoolean();
    ServerImpl(AsynchronousChannelProvider p, GroupImpl g) throws IOException {
      super(p);
      group = g;
      ch = ServerSocketChannel.open();
      g.add(this);
    }
    @Override public boolean isOpen() { return ch.isOpen(); }
    @Override public void close() throws IOException {
      ch.close();
      group.remove(this);
    }
    @Override public AsynchronousServerSocketChannel bind(SocketAddress local, int backlog) throws IOException { ch.bind(local, backlog); return this; }
    @Override public <T> AsynchronousServerSocketChannel setOption(SocketOption<T> name, T value) throws IOException { ch.setOption(name, value); return this; }
    @Override public <T> T getOption(SocketOption<T> name) throws IOException { return ch.getOption(name); }
    @Override public Set<SocketOption<?>> supportedOptions() { return ch.supportedOptions(); }
    @Override public SocketAddress getLocalAddress() throws IOException { return ch.getLocalAddress(); }
    private Op<AsynchronousSocketChannel> acceptOp() {
      if (ch.isOpen() && ch.socket().getLocalSocketAddress() == null) throw new NotYetBoundException();
      if (!accepting.compareAndSet(false, true)) throw new AcceptPendingException();
      return () -> {
        if (!ch.isOpen()) throw new ClosedChannelException();
        SocketChannel s;
        try {
          s = ch.accept();
        } catch (IOException e) {
          if (!ch.isOpen()) throw new AsynchronousCloseException();
          throw e;
        }
        return new SocketImpl(provider(), group, s);
      };
    }
    @Override public <A> void accept(A attachment, CompletionHandler<AsynchronousSocketChannel, ? super A> handler) {
      handle(group, acceptOp(), accepting, attachment, handler);
    }
    @Override public Future<AsynchronousSocketChannel> accept() { return future(group, acceptOp(), accepting); }
  }

  // ------------------------------------------------------------------ files

  static AsynchronousFileChannel openFile(java.nio.file.Path file, Set<? extends java.nio.file.OpenOption> options, ExecutorService executor,
      java.nio.file.attribute.FileAttribute<?>... attrs) throws IOException {
    if (options.contains(java.nio.file.StandardOpenOption.APPEND)) throw new UnsupportedOperationException("APPEND not allowed");
    FileChannel fc = FileChannel.open(file, options, attrs);
    GroupImpl g = executor == null ? defaultGroup() : new GroupImpl(PROVIDER, executor, false);
    return new FileImpl(fc, g);
  }

  static final class FileImpl extends AsynchronousFileChannel {
    final FileChannel fc;
    final GroupImpl group;
    FileImpl(FileChannel fc, GroupImpl group) {
      this.fc = fc;
      this.group = group;
    }
    @Override public boolean isOpen() { return fc.isOpen(); }
    @Override public void close() throws IOException { fc.close(); }
    @Override public long size() throws IOException { return fc.size(); }
    @Override public AsynchronousFileChannel truncate(long size) throws IOException { fc.truncate(size); return this; }
    @Override public void force(boolean metaData) throws IOException { fc.force(metaData); }
    private Op<FileLock> lockOp(long position, long size, boolean shared) {
      if (position < 0 || size < 0) throw new IllegalArgumentException("Negative position or size");
      return () -> {
        FileLock l = fc.lock(position, size, shared);
        return new AsyncLock(this, l);
      };
    }
    @Override public <A> void lock(long position, long size, boolean shared, A attachment, CompletionHandler<FileLock, ? super A> handler) {
      handle(group, lockOp(position, size, shared), null, attachment, handler);
    }
    @Override public Future<FileLock> lock(long position, long size, boolean shared) { return future(group, lockOp(position, size, shared), null); }
    @Override public FileLock tryLock(long position, long size, boolean shared) throws IOException {
      FileLock l = fc.tryLock(position, size, shared);
      return l == null ? null : new AsyncLock(this, l);
    }
    private Op<Integer> readOp(ByteBuffer dst, long position) {
      if (position < 0) throw new IllegalArgumentException("Negative position");
      if (dst.isReadOnly()) throw new IllegalArgumentException("Read-only buffer");
      return () -> fc.read(dst, position);
    }
    @Override public <A> void read(ByteBuffer dst, long position, A attachment, CompletionHandler<Integer, ? super A> handler) {
      handle(group, readOp(dst, position), null, attachment, handler);
    }
    @Override public Future<Integer> read(ByteBuffer dst, long position) { return future(group, readOp(dst, position), null); }
    private Op<Integer> writeOp(ByteBuffer src, long position) {
      if (position < 0) throw new IllegalArgumentException("Negative position");
      return () -> fc.write(src, position);
    }
    @Override public <A> void write(ByteBuffer src, long position, A attachment, CompletionHandler<Integer, ? super A> handler) {
      handle(group, writeOp(src, position), null, attachment, handler);
    }
    @Override public Future<Integer> write(ByteBuffer src, long position) { return future(group, writeOp(src, position), null); }
  }

  /** a lock of the file channel, acquired by the asynchronous one */
  static final class AsyncLock extends FileLock {
    private final FileLock inner;
    AsyncLock(AsynchronousFileChannel channel, FileLock inner) {
      super(channel, inner.position(), inner.size(), inner.isShared());
      this.inner = inner;
    }
    @Override public boolean isValid() { return inner.isValid(); }
    @Override public void release() throws IOException { inner.release(); }
  }
}
