package a2w.jdk.nio.channels;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.ClosedChannelException;
import java.nio.channels.NonReadableChannelException;
import java.nio.channels.NonWritableChannelException;
import java.nio.channels.ReadableByteChannel;
import java.nio.channels.WritableByteChannel;
import java.nio.file.OpenOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Set;

/**
 * The FileChannel of a RandomAccessFile, a FileInputStream, a ParcelFileDescriptor's stream or FileChannel.open: reads
 * and writes go to the store the channel shares its position with. Locks are kept per file in the page (the one
 * process): an overlapping lock throws OverlappingFileLockException, as a second lock in one JVM does.
 */
public final class FileChannelImpl extends FileChannel {
  /** what a channel reads and writes */
  public interface Store {
    /** bytes at the position (not moving it); -1 at the end */
    int readAt(long pos, byte[] b, int off, int len) throws IOException;
    void writeAt(long pos, byte[] b, int off, int len) throws IOException;
    long size() throws IOException;
    void truncate(long size) throws IOException;
    void force() throws IOException;
    long position() throws IOException;
    void position(long pos) throws IOException;
    void close() throws IOException;
    /** the file's path, for locks (null when there is none) */
    String path();
  }

  /** a store over an android.system.Os descriptor (a ParcelFileDescriptor's): its offset is the position */
  public static Store osStore(final a2w.jdk.FileDescriptor fd, final java.io.Closeable owner) {
    return new Store() {
      public int readAt(long pos, byte[] b, int off, int len) throws IOException {
        try {
          int n = android.system.Os.pread(fd, b, off, len, pos);
          return n == 0 ? -1 : n;
        } catch (android.system.ErrnoException e) { throw e.rethrowAsIOException(); }
      }
      public void writeAt(long pos, byte[] b, int off, int len) throws IOException {
        try {
          while (len > 0) { int n = android.system.Os.pwrite(fd, b, off, len, pos); off += n; len -= n; pos += n; }
        } catch (android.system.ErrnoException e) { throw e.rethrowAsIOException(); }
      }
      public long size() throws IOException {
        try { return android.system.Os.fstat(fd).st_size; } catch (android.system.ErrnoException e) { throw e.rethrowAsIOException(); }
      }
      public void truncate(long size) throws IOException {
        try { android.system.Os.ftruncate(fd, size); } catch (android.system.ErrnoException e) { throw e.rethrowAsIOException(); }
      }
      public void force() throws IOException {
        try { android.system.Os.fsync(fd); } catch (android.system.ErrnoException e) { throw e.rethrowAsIOException(); }
      }
      public long position() throws IOException {
        try { return android.system.Os.lseek(fd, 0, android.system.OsConstants.SEEK_CUR); } catch (android.system.ErrnoException e) { throw e.rethrowAsIOException(); }
      }
      public void position(long pos) throws IOException {
        try { android.system.Os.lseek(fd, pos, android.system.OsConstants.SEEK_SET); } catch (android.system.ErrnoException e) { throw e.rethrowAsIOException(); }
      }
      public void close() throws IOException { if (owner != null) owner.close(); }
      public String path() { return fd.path; }
    };
  }

  private final Store store;
  private final boolean readable, writable, append;
  private final Runnable onClose;

  public FileChannelImpl(Store store, boolean readable, boolean writable, boolean append, Runnable onClose) {
    this.store = store;
    this.readable = readable;
    this.writable = writable;
    this.append = append;
    this.onClose = onClose;
  }

  /** FileChannel.open: the options as the JDK reads them */
  static FileChannel open(File file, Set<? extends OpenOption> options) throws IOException {
    boolean write = options.contains(StandardOpenOption.WRITE), appendOpt = options.contains(StandardOpenOption.APPEND);
    boolean read = options.contains(StandardOpenOption.READ) || !write && !appendOpt;
    boolean writable = write || appendOpt;
    if (appendOpt && read && options.contains(StandardOpenOption.READ)) throw new IllegalArgumentException("READ + APPEND not allowed");
    if (appendOpt && options.contains(StandardOpenOption.TRUNCATE_EXISTING)) throw new IllegalArgumentException("APPEND + TRUNCATE_EXISTING not allowed");
    String path = file.getAbsolutePath();
    boolean exists = file.exists();
    if (writable && options.contains(StandardOpenOption.CREATE_NEW)) {
      if (exists) throw new java.nio.file.FileAlreadyExistsException(path);
    } else if (!exists && !(writable && options.contains(StandardOpenOption.CREATE))) {
      throw new java.nio.file.NoSuchFileException(path);
    }
    if (file.isDirectory() && writable) throw new java.nio.file.FileSystemException(path + ": Is a directory");
    boolean sync = options.contains(StandardOpenOption.SYNC) || options.contains(StandardOpenOption.DSYNC);
    final a2w.jdk.io.RandomAccessFile raf = new a2w.jdk.io.RandomAccessFile(file, writable ? (sync ? "rws" : "rw") : "r");
    if (writable && options.contains(StandardOpenOption.TRUNCATE_EXISTING)) raf.setLength(0);
    final boolean deleteOnClose = options.contains(StandardOpenOption.DELETE_ON_CLOSE);
    return new FileChannelImpl(raf.channelStore(), read, writable, appendOpt, deleteOnClose ? () -> file.delete() : null);
  }

  private void ensureOpen() throws IOException {
    if (!isOpen()) throw new ClosedChannelException();
  }
  private void ensureReadable() throws IOException {
    ensureOpen();
    if (!readable) throw new NonReadableChannelException();
  }
  private void ensureWritable() throws IOException {
    ensureOpen();
    if (!writable) throw new NonWritableChannelException();
  }

  // ---------------------------------------------------------------- reading

  private int readInto(ByteBuffer dst, long pos) throws IOException {
    int want = dst.remaining();
    if (want == 0) return 0;
    byte[] b = new byte[Math.min(want, 1 << 16)];
    int total = 0;
    while (total < want) {
      int n = store.readAt(pos + total, b, 0, Math.min(b.length, want - total));
      if (n <= 0) break;
      dst.put(b, 0, n);
      total += n;
    }
    return total == 0 ? -1 : total;
  }

  @Override public int read(ByteBuffer dst) throws IOException {
    ensureReadable();
    begin();
    boolean done = false;
    try {
      long pos = store.position();
      int n = readInto(dst, pos);
      if (n > 0) store.position(pos + n);
      done = true;
      return n;
    } finally {
      end(done);
    }
  }

  @Override public long read(ByteBuffer[] dsts, int offset, int length) throws IOException {
    java.util.Objects.checkFromIndexSize(offset, length, dsts.length);
    ensureReadable();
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

  @Override public int read(ByteBuffer dst, long position) throws IOException {
    if (dst == null) throw new NullPointerException();
    if (position < 0) throw new IllegalArgumentException("Negative position");
    ensureReadable();
    return readInto(dst, position);
  }

  // ---------------------------------------------------------------- writing

  private int writeFrom(ByteBuffer src, long pos) throws IOException {
    int n = src.remaining();
    if (n == 0) return 0;
    byte[] b = new byte[n];
    src.get(b);
    store.writeAt(pos, b, 0, n);
    return n;
  }

  @Override public int write(ByteBuffer src) throws IOException {
    ensureWritable();
    begin();
    boolean done = false;
    try {
      long pos = append ? store.size() : store.position();
      int n = writeFrom(src, pos);
      store.position(pos + n);
      done = true;
      return n;
    } finally {
      end(done);
    }
  }

  @Override public long write(ByteBuffer[] srcs, int offset, int length) throws IOException {
    java.util.Objects.checkFromIndexSize(offset, length, srcs.length);
    ensureWritable();
    long total = 0;
    for (int i = offset; i < offset + length; i++) total += write(srcs[i]);
    return total;
  }

  @Override public int write(ByteBuffer src, long position) throws IOException {
    if (src == null) throw new NullPointerException();
    if (position < 0) throw new IllegalArgumentException("Negative position");
    ensureWritable();
    return writeFrom(src, position);
  }

  // ---------------------------------------------------------------- position and size

  @Override public long position() throws IOException {
    ensureOpen();
    return append ? store.size() : store.position();
  }

  @Override public FileChannel position(long newPosition) throws IOException {
    if (newPosition < 0) throw new IllegalArgumentException("Negative position");
    ensureOpen();
    store.position(newPosition);
    return this;
  }

  @Override public long size() throws IOException {
    ensureOpen();
    return store.size();
  }

  @Override public FileChannel truncate(long size) throws IOException {
    if (size < 0) throw new IllegalArgumentException("Negative size");
    ensureWritable();
    long pos = store.position();
    if (size < store.size()) store.truncate(size);
    if (pos > size) store.position(size);
    return this;
  }

  @Override public void force(boolean metaData) throws IOException {
    ensureOpen();
    store.force();
  }

  // ---------------------------------------------------------------- transfers

  @Override public long transferTo(long position, long count, WritableByteChannel target) throws IOException {
    if (position < 0 || count < 0) throw new IllegalArgumentException();
    ensureReadable();
    if (!target.isOpen()) throw new ClosedChannelException();
    long size = store.size();
    if (position > size) return 0;
    long left = Math.min(count, size - position), done = 0;
    byte[] b = new byte[(int) Math.min(left, 1 << 16)];
    while (left > 0) {
      int n = store.readAt(position + done, b, 0, (int) Math.min(b.length, left));
      if (n <= 0) break;
      ByteBuffer buf = ByteBuffer.wrap(b, 0, n);
      int w = 0;
      while (buf.hasRemaining()) {
        int k = target.write(buf);
        if (k <= 0) break;
        w += k;
      }
      done += w;
      left -= w;
      if (w < n) break;
    }
    return done;
  }

  @Override public long transferFrom(ReadableByteChannel src, long position, long count) throws IOException {
    if (position < 0 || count < 0) throw new IllegalArgumentException();
    ensureWritable();
    if (!src.isOpen()) throw new ClosedChannelException();
    if (position > store.size()) return 0;
    long done = 0;
    ByteBuffer buf = ByteBuffer.allocate((int) Math.min(Math.max(count, 1), 1 << 16));
    while (done < count) {
      buf.clear();
      if (count - done < buf.capacity()) buf.limit((int) (count - done));
      int n = src.read(buf);
      if (n <= 0) break;
      buf.flip();
      byte[] b = new byte[buf.remaining()];
      buf.get(b);
      store.writeAt(position + done, b, 0, b.length);
      done += b.length;
    }
    return done;
  }

  // ---------------------------------------------------------------- locks

  private static final HashMap<String, ArrayList<Lock>> LOCKS = new HashMap<>();

  private final class Lock extends FileLock {
    private boolean valid = true;
    Lock(long position, long size, boolean shared) { super(FileChannelImpl.this, position, size, shared); }
    @Override public boolean isValid() { return valid && isOpen(); }
    @Override public void release() throws IOException {
      if (!isOpen()) throw new ClosedChannelException();
      if (!valid) return;
      valid = false;
      forget(this);
    }
    void invalidate() { valid = false; }
  }

  private synchronized void forget(Lock l) {
    String p = store.path();
    ArrayList<Lock> list = p == null ? null : LOCKS.get(p);
    if (list != null) {
      list.remove(l);
      if (list.isEmpty()) LOCKS.remove(p);
    }
  }

  @Override public FileLock lock(long position, long size, boolean shared) throws IOException {
    return tryLock(position, size, shared);   // no other process holds a lock: taking it never waits
  }

  @Override public FileLock tryLock(long position, long size, boolean shared) throws IOException {
    if (position < 0 || size < 0 || position + size < 0) throw new IllegalArgumentException();
    ensureOpen();
    if (shared && !readable) throw new NonReadableChannelException();
    if (!shared && !writable) throw new NonWritableChannelException();
    Lock l = new Lock(position, size, shared);
    String p = store.path();
    if (p != null) {
      synchronized (LOCKS) {
        ArrayList<Lock> list = LOCKS.computeIfAbsent(p, k -> new ArrayList<>());
        for (Lock other : list) if (other.isValid() && other.overlaps(position, size)) throw new OverlappingFileLockException();
        list.add(l);
      }
    }
    return l;
  }

  /** read-write mappings made by this channel, written back when it closes */
  private ArrayList<Mappings.Mapping> mappings;

  @Override public ByteBuffer map(MapMode mode, long position, long size) throws IOException {
    ensureOpen();
    if (mode == null) throw new NullPointerException("Mode is null");
    if (mode != MapMode.READ_ONLY && !writable) throw new NonWritableChannelException();
    if (!readable) throw new NonReadableChannelException();
    if (position < 0L) throw new IllegalArgumentException("Negative position");
    if (size < 0L) throw new IllegalArgumentException("Negative size");
    if (position + size < 0) throw new IllegalArgumentException("Position + size overflow");
    if (size > Integer.MAX_VALUE) throw new IllegalArgumentException("Size exceeds Integer.MAX_VALUE");
    if (store.size() < position + size) {
      if (!writable) throw new IOException("Channel not open for writing - cannot extend file to required size");
      store.truncate(position + size);
      store.force();
    }
    byte[] data = new byte[(int) size];
    for (int done = 0; done < data.length; ) {
      int n = store.readAt(position + done, data, done, data.length - done);
      if (n < 0) break;
      done += n;
    }
    ByteBuffer b = ByteBuffer.wrap(data);
    if (mode == MapMode.READ_ONLY) return b.asReadOnlyBuffer();
    if (mode == MapMode.READ_WRITE) {
      Mappings.Mapping m = Mappings.add(data, store, store.path(), position);
      synchronized (this) {
        if (mappings == null) mappings = new ArrayList<>();
        mappings.add(m);
      }
    }
    return b;   // (PRIVATE: changes stay in the buffer)
  }

  @Override protected void implCloseChannel() throws IOException {
    ArrayList<Mappings.Mapping> ms;
    synchronized (this) { ms = mappings; mappings = null; }
    if (ms != null) for (Mappings.Mapping m : ms) m.closing();
    String p = store.path();
    if (p != null) {
      synchronized (LOCKS) {
        ArrayList<Lock> list = LOCKS.get(p);
        if (list != null) {
          for (Lock l : new ArrayList<>(list)) if (l.channel() == this) { l.invalidate(); list.remove(l); }
          if (list.isEmpty()) LOCKS.remove(p);
        }
      }
    }
    store.close();
    if (onClose != null) onClose.run();
  }
}
