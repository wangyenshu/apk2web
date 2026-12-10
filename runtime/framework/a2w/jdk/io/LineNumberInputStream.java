package a2w.jdk.io;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * java.io.LineNumberInputStream (deprecated): bytes with a line count; '\r', '\n' and "\r\n" each read as one '\n'.
 */
@Deprecated
public class LineNumberInputStream extends FilterInputStream {
  private int pushBack = -1, lineNumber, markLineNumber, markPushBack = -1;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public LineNumberInputStream(a2w.Hidden hidden) { super((java.io.InputStream) null); }
  public LineNumberInputStream(InputStream in) { super(in); }

  @Override public int read() throws IOException {
    int c = pushBack;
    if (c != -1) pushBack = -1;
    else c = in.read();
    switch (c) {
      case '\r':
        pushBack = in.read();
        if (pushBack == '\n') pushBack = -1;
        // fall through
      case '\n':
        lineNumber++;
        return '\n';
      default:
        return c;
    }
  }

  @Override public int read(byte[] b, int off, int len) throws IOException {
    if (b == null) throw new NullPointerException();
    if (off < 0 || off > b.length || len < 0 || off + len > b.length || off + len < 0) throw new IndexOutOfBoundsException();
    if (len == 0) return 0;
    int c = read();
    if (c == -1) return -1;
    b[off] = (byte) c;
    int i = 1;
    try {
      for (; i < len; i++) {
        c = read();
        if (c == -1) break;
        b[off + i] = (byte) c;
      }
    } catch (IOException e) {
      // what was read so far
    }
    return i;
  }

  @Override public long skip(long n) throws IOException {
    int chunk = 2048;
    long remaining = n;
    if (n <= 0) return 0;
    byte[] data = new byte[chunk];
    while (remaining > 0) {
      int nr = read(data, 0, (int) Math.min(chunk, remaining));
      if (nr < 0) break;
      remaining -= nr;
    }
    return n - remaining;
  }

  public void setLineNumber(int lineNumber) { this.lineNumber = lineNumber; }
  public int getLineNumber() { return lineNumber; }

  @Override public int available() throws IOException {
    return pushBack == -1 ? super.available() / 2 : super.available() / 2 + 1;
  }

  @Override public void mark(int readlimit) {
    markLineNumber = lineNumber;
    markPushBack = pushBack;
    in.mark(readlimit);
  }

  @Override public void reset() throws IOException {
    lineNumber = markLineNumber;
    pushBack = markPushBack;
    in.reset();
  }
}
