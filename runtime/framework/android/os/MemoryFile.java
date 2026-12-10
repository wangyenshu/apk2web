package android.os;

import android.system.ErrnoException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;

/** android.os.MemoryFile: a named SharedMemory region mapped read-write, read and written by offset or as streams */
public class MemoryFile {
  private final SharedMemory mSharedMemory;
  private ByteBuffer mMapping;
  private boolean mAllowPurging;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public MemoryFile(a2w.Hidden hidden) { mSharedMemory = null; }

  public MemoryFile(String name, int length) throws IOException {
    try {
      mSharedMemory = SharedMemory.create(name, length);
      mMapping = mSharedMemory.mapReadWrite();
    } catch (ErrnoException e) {
      throw e.rethrowAsIOException();
    }
  }

  public void close() {
    if (mMapping != null) {
      SharedMemory.unmap(mMapping);
      mMapping = null;
    }
    mSharedMemory.close();
  }

  public int length() { return mSharedMemory.getSize(); }

  /** (deprecated: memory is never purged) */
  public synchronized boolean isPurgingAllowed() { return mAllowPurging; }

  public synchronized boolean allowPurging(boolean allowPurging) throws IOException {
    boolean old = mAllowPurging;
    mAllowPurging = allowPurging;
    return old;
  }

  private ByteBuffer mapping() throws IOException {
    if (mMapping == null) throw new IOException("MemoryFile is closed");
    return mMapping;
  }

  public int readBytes(byte[] buffer, int srcOffset, int destOffset, int count) throws IOException {
    ByteBuffer m = mapping();
    synchronized (m) {
      m.position(srcOffset);
      m.get(buffer, destOffset, count);
    }
    return count;
  }

  public void writeBytes(byte[] buffer, int srcOffset, int destOffset, int count) throws IOException {
    ByteBuffer m = mapping();
    synchronized (m) {
      m.position(destOffset);
      m.put(buffer, srcOffset, count);
    }
  }

  public InputStream getInputStream() {
    return new InputStream() {
      private int offset, mark;
      @Override public int available() throws IOException { return offset >= length() ? 0 : length() - offset; }
      @Override public boolean markSupported() { return true; }
      @Override public void mark(int readlimit) { mark = offset; }
      @Override public void reset() { offset = mark; }
      @Override public int read() throws IOException {
        byte[] one = new byte[1];
        return read(one, 0, 1) == 1 ? one[0] & 0xff : -1;
      }
      @Override public int read(byte[] b, int off, int count) throws IOException {
        if (off < 0 || count < 0 || off + count > b.length) throw new IndexOutOfBoundsException();
        count = Math.min(count, available());
        if (count < 1) return -1;
        int n = readBytes(b, offset, off, count);
        if (n > 0) offset += n;
        return n;
      }
      @Override public long skip(long n) throws IOException {
        if (offset + n > length()) n = length() - offset;
        offset += (int) n;
        return n;
      }
    };
  }

  public OutputStream getOutputStream() {
    return new OutputStream() {
      private int offset;
      @Override public void write(byte[] b, int off, int count) throws IOException {
        writeBytes(b, off, offset, count);
        offset += count;
      }
      @Override public void write(int b) throws IOException { write(new byte[] {(byte) b}, 0, 1); }
    };
  }
}
