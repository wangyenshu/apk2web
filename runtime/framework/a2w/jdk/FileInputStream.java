package a2w.jdk;

import a2w.Host;
import java.io.*;

public class FileInputStream extends InputStream {
  private final byte[] data;
  private int pos, mark;
  private final FileDescriptor fd;

  public FileInputStream(File f) throws FileNotFoundException {
    if (!f.isFile()) throw new FileNotFoundException(f.getPath() + ": open failed: ENOENT (No such file or directory)");
    data = Host.fileRead(f.getAbsolutePath());
    fd = new FileDescriptor(); fd.path = f.getAbsolutePath();
  }
  public FileInputStream(String p) throws FileNotFoundException { this(new File(p)); }
  public FileInputStream(FileDescriptor fd) {
    this.fd = fd;
    os = fd.data == null && android.system.Os.isOpenFile(fd);
    data = os ? new byte[0] : fd.data != null ? fd.data : (fd.path != null ? Host.fileRead(fd.path) : new byte[0]);
  }
  /** on one of android.system.Os's open files: reads at the descriptor's offset, moving it (as a device's stream does) */
  private boolean os;
  private int osRead(byte[] b, int off, int len) throws IOException {
    if (len == 0) return 0;
    try {
      int n = android.system.Os.read(fd, b, off, len);
      return n == 0 ? -1 : n;
    } catch (android.system.ErrnoException e) {
      if (e.errno == android.system.OsConstants.EAGAIN) return -1;   // nothing more can arrive while the page's one thread reads
      throw new IOException(e.getMessage());
    }
  }
  private int osAvailable() {
    try { return android.system.Os.ioctlInt(fd, android.system.OsConstants.FIONREAD); } catch (android.system.ErrnoException e) { return 0; }
  }
  /** Web: a subclass's stream (ParcelFileDescriptor.AutoCloseInputStream) that reads the descriptor itself */
  protected FileInputStream(FileDescriptor fd, boolean subclassReads) {
    this.fd = fd;
    data = new byte[0];
  }
  /** Web: a stream over bytes that pretends to be a file (assets). */
  public FileInputStream(byte[] bytes, int off, int len) {
    if (off == 0 && len == bytes.length) data = bytes;
    else { data = new byte[len]; System.arraycopy(bytes, off, data, 0, len); }
    fd = new FileDescriptor(); fd.data = data;
  }
  public final FileDescriptor getFD() { return fd; }
  public byte[] buffer() {
    if (!os) return data;
    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
    byte[] b = new byte[8192];
    try {
      for (int n; (n = osRead(b, 0, b.length)) > 0; ) out.write(b, 0, n);
    } catch (IOException e) {
      // what was read
    }
    return out.toByteArray();
  }
  @Override public int read() throws IOException {
    if (os) { byte[] b = new byte[1]; return osRead(b, 0, 1) == 1 ? b[0] & 0xff : -1; }
    return pos < data.length ? data[pos++] & 0xff : -1;
  }
  @Override public int read(byte[] b, int off, int len) throws IOException {
    if (os) { java.util.Objects.checkFromIndexSize(off, len, b.length); return osRead(b, off, len); }
    if (len == 0) return 0;
    if (pos >= data.length) return -1;
    int n = Math.min(len, data.length - pos);
    System.arraycopy(data, pos, b, off, n);
    pos += n;
    return n;
  }
  @Override public long skip(long n) throws IOException {
    if (os) {
      long k = Math.max(0, Math.min(n, osAvailable()));
      byte[] b = new byte[(int) Math.min(k, 8192)];
      long done = 0;
      while (done < k) {
        int r = osRead(b, 0, (int) Math.min(b.length, k - done));
        if (r <= 0) break;
        done += r;
      }
      return done;
    }
    long k = Math.max(0, Math.min(n, data.length - pos)); pos += (int) k; return k;
  }
  @Override public int available() throws IOException { return os ? osAvailable() : data.length - pos; }
  @Override public boolean markSupported() { return !os; }
  @Override public synchronized void mark(int l) { mark = pos; }
  @Override public synchronized void reset() throws IOException {
    if (os) throw new IOException("mark/reset not supported");
    pos = mark;
  }
  @Override public void close() throws IOException {
    if (channel != null) channel.close();
  }

  private a2w.jdk.nio.channels.FileChannel channel;

  /** a read-only channel over the file's bytes: its position is this stream's */
  public a2w.jdk.nio.channels.FileChannel getChannel() {
    synchronized (this) {
      if (channel == null && os) {
        channel = new a2w.jdk.nio.channels.FileChannelImpl(a2w.jdk.nio.channels.FileChannelImpl.osStore(fd, this), true, false, false, null);
      }
      if (channel == null) {
        final FileInputStream s = this;
        channel = new a2w.jdk.nio.channels.FileChannelImpl(new a2w.jdk.nio.channels.FileChannelImpl.Store() {
          public int readAt(long at, byte[] b, int off, int len) {
            if (at >= data.length) return -1;
            int n = (int) Math.min(len, data.length - at);
            System.arraycopy(data, (int) at, b, off, n);
            return n;
          }
          public void writeAt(long at, byte[] b, int off, int len) throws IOException { throw new java.nio.channels.NonWritableChannelException(); }
          public long size() { return data.length; }
          public void truncate(long n) { throw new java.nio.channels.NonWritableChannelException(); }
          public void force() {}
          public long position() { return pos; }
          public void position(long p) { pos = (int) Math.min(p, Integer.MAX_VALUE); }
          public void close() throws IOException { s.close(); }
          public String path() { return fd.path; }
        }, true, false, false, null);
      }
      return channel;
    }
  }
}
