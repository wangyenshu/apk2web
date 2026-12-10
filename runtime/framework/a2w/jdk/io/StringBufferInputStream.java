package a2w.jdk.io;

import java.io.InputStream;

/** java.io.StringBufferInputStream (deprecated): a string's characters as bytes (the low eight bits of each). */
@Deprecated
public class StringBufferInputStream extends InputStream {
  protected String buffer;
  protected int pos;
  protected int count;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public StringBufferInputStream(a2w.Hidden hidden) { super(); }
  public StringBufferInputStream(String s) {
    buffer = s;
    count = s.length();
  }

  @Override public synchronized int read() { return pos < count ? buffer.charAt(pos++) & 0xFF : -1; }

  @Override public synchronized int read(byte[] b, int off, int len) {
    if (b == null) throw new NullPointerException();
    if (off < 0 || off > b.length || len < 0 || off + len > b.length || off + len < 0) throw new IndexOutOfBoundsException();
    if (pos >= count) return -1;
    int avail = count - pos;
    if (len > avail) len = avail;
    if (len <= 0) return 0;
    for (int i = 0; i < len; i++) b[off + i] = (byte) buffer.charAt(pos + i);
    pos += len;
    return len;
  }

  @Override public synchronized long skip(long n) {
    if (n < 0) return 0;
    if (n > count - pos) n = count - pos;
    pos += (int) n;
    return n;
  }

  @Override public synchronized int available() { return count - pos; }

  @Override public synchronized void reset() { pos = 0; }
}
