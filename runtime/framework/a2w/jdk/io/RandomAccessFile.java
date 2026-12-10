package a2w.jdk.io;

import a2w.Host;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/**
 * java.io.RandomAccessFile on the page's files: the file's bytes are read when it opens and written back when it
 * closes (and after every write in "rws" and "rwd" modes); TeaVM's class never wrote them back. App code's
 * RandomAccessFile is this class; so is android.system.Os's open files.
 */
public class RandomAccessFile implements java.io.DataOutput, java.io.DataInput, java.io.Closeable {
  private final String path;
  private final boolean writable, sync;
  private byte[] data;
  private int size;
  private long pos;
  private boolean dirty, closed;
  private a2w.jdk.FileDescriptor fd;

  public RandomAccessFile(String name, String mode) throws FileNotFoundException {
    this(name != null ? new File(name) : null, mode);
  }

  public RandomAccessFile(File file, String mode) throws FileNotFoundException {
    switch (mode) {
      case "r": writable = false; sync = false; break;
      case "rw": writable = true; sync = false; break;
      case "rws": case "rwd": writable = true; sync = true; break;
      default:
        throw new IllegalArgumentException("Illegal mode \"" + mode + "\" must be one of \"r\", \"rw\", \"rws\", or \"rwd\"");
    }
    if (file == null) throw new NullPointerException("file == null");
    path = a2w.Vfs.canonicalPath(file.getAbsolutePath());
    android.os.StrictMode.noteDiskRead();
    if (writable) android.os.StrictMode.noteDiskWrite();
    if (Host.dirExists(path)) throw new FileNotFoundException(file.getPath() + ": open failed: EISDIR (Is a directory)");
    if (!Host.fileExists(path)) {
      if (!writable) throw new FileNotFoundException(file.getPath() + ": open failed: ENOENT (No such file or directory)");
      int slash = path.lastIndexOf('/');
      String parent = slash <= 0 ? "/" : path.substring(0, slash);
      if (!parent.equals("/") && !Host.dirExists(parent)) throw new FileNotFoundException(file.getPath() + ": open failed: ENOENT (No such file or directory)");
      Host.fileWrite(path, new byte[0], false);
    }
    data = Host.fileRead(path);
    size = data.length;
  }

  private void open() throws IOException {
    if (closed) throw new IOException("Stream Closed");
  }

  private void writable() throws IOException {
    open();
    if (!writable) throw new IOException("write failed: EBADF (Bad file descriptor)");
  }

  public final a2w.jdk.FileDescriptor getFD() throws IOException {
    if (fd == null) {
      fd = new a2w.jdk.FileDescriptor();
      fd.path = path;
    }
    return fd;
  }

  // ---------------------------------------------------------------- reading

  public int read() throws IOException {
    open();
    if (pos >= size) return -1;
    return data[(int) pos++] & 0xff;
  }

  public int read(byte[] b, int off, int len) throws IOException {
    java.util.Objects.checkFromIndexSize(off, len, b.length);
    open();
    if (len == 0) return 0;
    if (pos >= size) return -1;
    int n = (int) Math.min(len, size - pos);
    System.arraycopy(data, (int) pos, b, off, n);
    pos += n;
    return n;
  }

  public int read(byte[] b) throws IOException { return read(b, 0, b.length); }

  public final void readFully(byte[] b) throws IOException { readFully(b, 0, b.length); }

  public final void readFully(byte[] b, int off, int len) throws IOException {
    int n = 0;
    while (n < len) {
      int count = read(b, off + n, len - n);
      if (count < 0) throw new EOFException();
      n += count;
    }
  }

  public int skipBytes(int n) throws IOException {
    open();
    if (n <= 0) return 0;
    long newPos = Math.min(pos + n, size);
    int skipped = (int) Math.max(0, newPos - pos);
    pos = Math.max(pos, newPos);
    return skipped;
  }

  public long getFilePointer() throws IOException {
    open();
    return pos;
  }

  public void seek(long pos) throws IOException {
    open();
    if (pos < 0) throw new IOException("offset < 0: " + pos);
    this.pos = pos;
  }

  public long length() throws IOException {
    open();
    return size;
  }

  public void setLength(long newLength) throws IOException {
    writable();
    if (newLength < 0) throw new IllegalArgumentException("newLength < 0");
    if (newLength > Integer.MAX_VALUE) throw new IOException("File too large");
    ensure((int) newLength);
    if (newLength > size) java.util.Arrays.fill(data, size, (int) newLength, (byte) 0);
    size = (int) newLength;
    if (pos > newLength) pos = newLength;
    changed();
  }

  // ---------------------------------------------------------------- writing

  private void ensure(int n) {
    if (n > data.length) data = java.util.Arrays.copyOf(data, Math.max(n, data.length * 2 + 16));
  }

  private void changed() throws IOException {
    dirty = true;
    if (sync) flush();
  }

  private void flush() {
    if (!dirty) return;
    if (!Host.fileExists(path)) { dirty = false; return; }   // deleted while open: the bytes go with it, as with an unlinked file
    Host.fileWrite(path, size == data.length ? data : java.util.Arrays.copyOf(data, size), false);
    dirty = false;
  }

  public void write(int b) throws IOException {
    writable();
    if (pos > Integer.MAX_VALUE - 1) throw new IOException("File too large");
    int p = (int) pos;
    ensure(p + 1);
    if (p > size) java.util.Arrays.fill(data, size, p, (byte) 0);
    data[p] = (byte) b;
    pos = p + 1;
    if (pos > size) size = (int) pos;
    changed();
  }

  public void write(byte[] b) throws IOException { write(b, 0, b.length); }

  public void write(byte[] b, int off, int len) throws IOException {
    java.util.Objects.checkFromIndexSize(off, len, b.length);
    writable();
    if (len == 0) return;
    if (pos + len > Integer.MAX_VALUE) throw new IOException("File too large");
    int p = (int) pos;
    ensure(p + len);
    if (p > size) java.util.Arrays.fill(data, size, p, (byte) 0);
    System.arraycopy(b, off, data, p, len);
    pos = p + len;
    if (pos > size) size = (int) pos;
    changed();
  }

  public void close() throws IOException {
    if (closed) return;
    flush();
    closed = true;
    data = null;
    if (channel != null) channel.close();
  }

  // ---------------------------------------------------------------- the channel

  private a2w.jdk.nio.channels.FileChannel channel;

  /** the file's channel: its position is this file's pointer; closing either closes both */
  public final a2w.jdk.nio.channels.FileChannel getChannel() {
    synchronized (this) {
      if (channel == null) channel = new a2w.jdk.nio.channels.FileChannelImpl(channelStore(), true, writable, false, null);
      return channel;
    }
  }

  /** @hide what a channel reads and writes: this file */
  public a2w.jdk.nio.channels.FileChannelImpl.Store channelStore() {
    final RandomAccessFile f = this;
    return new a2w.jdk.nio.channels.FileChannelImpl.Store() {
      public int readAt(long at, byte[] b, int off, int len) throws IOException {
        open();
        if (at >= size) return -1;
        int n = (int) Math.min(len, size - at);
        System.arraycopy(data, (int) at, b, off, n);
        return n;
      }
      public void writeAt(long at, byte[] b, int off, int len) throws IOException {
        long keep = pos;
        pos = at;
        try { f.write(b, off, len); } finally { pos = keep; }
      }
      public long size() throws IOException { return f.length(); }
      public void truncate(long n) throws IOException { f.setLength(n); }
      public void force() throws IOException { open(); flush(); }
      public long position() throws IOException { return f.getFilePointer(); }
      public void position(long p) throws IOException { f.seek(p); }
      public void close() throws IOException { f.close(); }
      public String path() { return path; }
    };
  }

  // ---------------------------------------------------------------- DataInput

  public final boolean readBoolean() throws IOException { return readUnsignedByte() != 0; }
  public final byte readByte() throws IOException { return (byte) readUnsignedByte(); }
  public final int readUnsignedByte() throws IOException {
    int b = read();
    if (b < 0) throw new EOFException();
    return b;
  }
  public final short readShort() throws IOException { return (short) readUnsignedShort(); }
  public final int readUnsignedShort() throws IOException {
    int a = readUnsignedByte(), b = readUnsignedByte();
    return (a << 8) | b;
  }
  public final char readChar() throws IOException { return (char) readUnsignedShort(); }
  public final int readInt() throws IOException {
    int a = readUnsignedByte(), b = readUnsignedByte(), c = readUnsignedByte(), d = readUnsignedByte();
    return (a << 24) | (b << 16) | (c << 8) | d;
  }
  public final long readLong() throws IOException { return ((long) readInt() << 32) | (readInt() & 0xffffffffL); }
  public final float readFloat() throws IOException { return Float.intBitsToFloat(readInt()); }
  public final double readDouble() throws IOException { return Double.longBitsToDouble(readLong()); }
  public final String readLine() throws IOException {
    StringBuilder input = new StringBuilder();
    int c = -1;
    boolean eol = false;
    while (!eol) {
      switch (c = read()) {
        case -1: case '\n': eol = true; break;
        case '\r':
          eol = true;
          long cur = getFilePointer();
          if (read() != '\n') seek(cur);
          break;
        default: input.append((char) c); break;
      }
    }
    if (c == -1 && input.length() == 0) return null;
    return input.toString();
  }
  public final String readUTF() throws IOException { return DataInputStream.readUTF(this); }

  // ---------------------------------------------------------------- DataOutput

  public final void writeBoolean(boolean v) throws IOException { write(v ? 1 : 0); }
  public final void writeByte(int v) throws IOException { write(v); }
  public final void writeShort(int v) throws IOException { write(new byte[] {(byte) (v >>> 8), (byte) v}, 0, 2); }
  public final void writeChar(int v) throws IOException { writeShort(v); }
  public final void writeInt(int v) throws IOException {
    write(new byte[] {(byte) (v >>> 24), (byte) (v >>> 16), (byte) (v >>> 8), (byte) v}, 0, 4);
  }
  public final void writeLong(long v) throws IOException {
    writeInt((int) (v >>> 32));
    writeInt((int) v);
  }
  public final void writeFloat(float v) throws IOException { writeInt(Float.floatToIntBits(v)); }
  public final void writeDouble(double v) throws IOException { writeLong(Double.doubleToLongBits(v)); }
  public final void writeBytes(String s) throws IOException {
    byte[] b = new byte[s.length()];
    for (int i = 0; i < b.length; i++) b[i] = (byte) s.charAt(i);
    write(b, 0, b.length);
  }
  public final void writeChars(String s) throws IOException {
    byte[] b = new byte[s.length() * 2];
    for (int i = 0; i < s.length(); i++) {
      char c = s.charAt(i);
      b[2 * i] = (byte) (c >>> 8);
      b[2 * i + 1] = (byte) c;
    }
    write(b, 0, b.length);
  }
  public final void writeUTF(String str) throws IOException {
    java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
    new java.io.DataOutputStream(bytes).writeUTF(str);
    byte[] b = bytes.toByteArray();
    write(b, 0, b.length);
  }
}
