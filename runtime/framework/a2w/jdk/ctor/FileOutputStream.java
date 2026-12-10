package a2w.jdk.ctor;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/**
 * java.io.FileOutputStream as the app and the framework make it: TeaVM's, remembering its file, so that getFD() and
 * getChannel() work, and on the app's FileDescriptor (app code sees java.io.FileDescriptor as a2w.jdk.FileDescriptor).
 * On a descriptor that is one of android.system.Os's open files, it writes at the descriptor's offset (Os.write).
 * Once its channel is asked for, writes go through the channel (a RandomAccessFile on the file), so the two agree on
 * the position.
 */
public class FileOutputStream extends java.io.FileOutputStream {
  private final File file;
  private final boolean append;
  private final a2w.jdk.FileDescriptor fd;
  private long written;
  private a2w.jdk.io.RandomAccessFile raf;
  private a2w.jdk.nio.channels.FileChannel channel;
  private boolean closed;

  public FileOutputStream(String name) throws FileNotFoundException { this(name == null ? null : new File(name), false); }
  public FileOutputStream(String name, boolean append) throws FileNotFoundException { this(name == null ? null : new File(name), append); }
  public FileOutputStream(File file) throws FileNotFoundException { this(file, false); }
  public FileOutputStream(File file, boolean append) throws FileNotFoundException {
    super(checked(file), append);
    os = false;
    this.file = file;
    this.append = append;
    fd = new a2w.jdk.FileDescriptor();
    fd.path = file.getAbsolutePath();
    written = append ? file.length() : 0;
  }
  public FileOutputStream(a2w.jdk.FileDescriptor fd) throws FileNotFoundException {
    super(android.system.Os.isOpenFile(fd) ? placeholder() : target(fd), true);
    os = android.system.Os.isOpenFile(fd);
    this.file = os ? null : target(fd);
    this.append = true;
    this.fd = fd;
    written = os ? 0 : file.length();
  }
  /** on one of android.system.Os's open files: writes at the descriptor's offset, moving it (as a device's stream does) */
  private final boolean os;
  private static File placeholder() {
    File f = new File("/data/local/tmp/.a2w-descriptor-stream");
    f.getParentFile().mkdirs();
    return f;
  }
  private void osWrite(byte[] b, int off, int len) throws IOException {
    java.util.Objects.checkFromIndexSize(off, len, b.length);
    try {
      while (len > 0) { int n = android.system.Os.write(fd, b, off, len); off += n; len -= n; }
    } catch (android.system.ErrnoException e) {
      throw new IOException(e.getMessage());
    }
  }
  private static File checked(File f) {
    if (f == null) throw new NullPointerException();
    return f;
  }
  static File target(a2w.jdk.FileDescriptor fd) {
    if (fd != null && fd.path != null) return new File(fd.path);
    File f = new File("/data/local/tmp/fd-" + System.identityHashCode(fd));
    f.getParentFile().mkdirs();
    if (fd != null) fd.path = f.getAbsolutePath();
    return f;
  }

  public final a2w.jdk.FileDescriptor fd() throws IOException {
    if (fd == null) throw new IOException();
    return fd;
  }

  /** a write-only channel on the file, at the stream's position (the end, in append mode) */
  public a2w.jdk.nio.channels.FileChannel channel() {
    synchronized (this) {
      if (channel == null && os) {
        channel = new a2w.jdk.nio.channels.FileChannelImpl(a2w.jdk.nio.channels.FileChannelImpl.osStore(fd, this), false, true, false, null);
      }
      if (channel == null) {
        try {
          super.flush();
          raf = new a2w.jdk.io.RandomAccessFile(file, "rw");
          raf.seek(append ? raf.length() : written);
          final a2w.jdk.nio.channels.FileChannelImpl.Store s = raf.channelStore();
          channel = new a2w.jdk.nio.channels.FileChannelImpl(new a2w.jdk.nio.channels.FileChannelImpl.Store() {
            public int readAt(long at, byte[] b, int off, int len) throws IOException { return s.readAt(at, b, off, len); }
            public void writeAt(long at, byte[] b, int off, int len) throws IOException { s.writeAt(at, b, off, len); }
            public long size() throws IOException { return s.size(); }
            public void truncate(long n) throws IOException { s.truncate(n); }
            public void force() throws IOException { s.force(); }
            public long position() throws IOException { return s.position(); }
            public void position(long p) throws IOException { s.position(p); }
            public void close() throws IOException { FileOutputStream.this.close(); }   // closing the channel closes the stream
            public String path() { return s.path(); }
          }, false, true, append, null);
        } catch (IOException e) {
          throw new java.io.UncheckedIOException(e);
        }
      }
      return channel;
    }
  }

  @Override public void write(int b) throws IOException {
    if (os) { osWrite(new byte[] {(byte) b}, 0, 1); return; }
    synchronized (this) {
      if (raf != null) {
        if (append) raf.seek(raf.length());
        raf.write(b);
        return;
      }
    }
    super.write(b);
    written++;
  }
  @Override public void write(byte[] b) throws IOException { write(b, 0, b.length); }
  @Override public void write(byte[] b, int off, int len) throws IOException {
    if (os) { osWrite(b, off, len); return; }
    synchronized (this) {
      if (raf != null) {
        if (append) raf.seek(raf.length());
        raf.write(b, off, len);
        return;
      }
    }
    super.write(b, off, len);
    written += len;
  }
  @Override public void flush() throws IOException {
    if (raf == null) super.flush();
  }
  @Override public void close() throws IOException {
    synchronized (this) {
      if (closed) return;
      closed = true;
    }
    if (channel != null) channel.close();   // its store's close comes back here and returns
    if (raf != null) raf.close();
    super.close();
  }
}
