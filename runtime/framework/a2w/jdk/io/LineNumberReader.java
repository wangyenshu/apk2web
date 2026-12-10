package a2w.jdk.io;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;

/**
 * java.io.LineNumberReader: a buffered reader that counts lines. A line ends at '\n', '\r' or "\r\n"; read() turns
 * each ending into a single '\n', read(char[]...) keeps the characters as they are, and mark/reset bring the count back.
 */
public class LineNumberReader extends BufferedReader {
  private final Reader in;
  private char[] buf;
  private int pos, end, markPos = -1, readAheadLimit;
  private int lineNumber, markedLineNumber;
  private boolean skipLF, markedSkipLF, closed;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public LineNumberReader(a2w.Hidden hidden) { super((java.io.Reader) null); in = null; }
  public LineNumberReader(Reader in) { this(in, 8192); }
  public LineNumberReader(Reader in, int sz) {
    super(in, Math.max(1, sz));
    if (sz <= 0) throw new IllegalArgumentException("Buffer size <= 0");
    this.in = in;
    buf = new char[sz];
  }

  public void setLineNumber(int lineNumber) {
    synchronized (lock) {
      this.lineNumber = lineNumber;
    }
  }
  public int getLineNumber() {
    synchronized (lock) {
      return lineNumber;
    }
  }

  private void ensureOpen() throws IOException {
    if (closed) throw new IOException("Stream closed");
  }
  /** more characters in the buffer (keeping the marked ones); false at the end of the stream */
  private boolean fill() throws IOException {
    if (markPos < 0) {
      pos = end = 0;
    } else if (end - markPos >= readAheadLimit) {
      markPos = -1;   // past the read-ahead limit: the mark is gone
      pos = end = 0;
    } else {
      int keep = end - markPos;
      if (markPos > 0) {
        System.arraycopy(buf, markPos, buf, 0, keep);
      } else if (end == buf.length) {
        char[] b = new char[Math.max(buf.length * 2, readAheadLimit)];
        System.arraycopy(buf, 0, b, 0, end);
        buf = b;
      }
      pos -= markPos;
      end = keep;
      markPos = 0;
    }
    int n;
    do {
      n = in.read(buf, end, buf.length - end);
    } while (n == 0);
    if (n < 0) return false;
    end += n;
    return true;
  }
  private int raw() throws IOException {
    if (pos >= end && !fill()) return -1;
    return buf[pos++];
  }

  @Override public int read() throws IOException {
    synchronized (lock) {
      ensureOpen();
      int c = raw();
      if (skipLF) {
        if (c == '\n') c = raw();
        skipLF = false;
      }
      switch (c) {
        case '\r':
          skipLF = true;
          lineNumber++;
          return '\n';
        case '\n':
          lineNumber++;
          return '\n';
        default:
          return c;
      }
    }
  }

  @Override public int read(char[] cbuf, int off, int len) throws IOException {
    synchronized (lock) {
      ensureOpen();
      if (off < 0 || len < 0 || off > cbuf.length - len) throw new IndexOutOfBoundsException();
      if (len == 0) return 0;
      if (pos >= end && !fill()) return -1;
      int n = Math.min(len, end - pos);
      System.arraycopy(buf, pos, cbuf, off, n);
      pos += n;
      for (int i = off; i < off + n; i++) {
        char c = cbuf[i];
        if (skipLF) {
          skipLF = false;
          if (c == '\n') continue;
        }
        if (c == '\r') {
          skipLF = true;
          lineNumber++;
        } else if (c == '\n') {
          lineNumber++;
        }
      }
      return n;
    }
  }

  @Override public String readLine() throws IOException {
    synchronized (lock) {
      ensureOpen();
      StringBuilder sb = null;
      while (true) {
        if (pos >= end && !fill()) {
          if (sb != null && sb.length() > 0) {
            lineNumber++;   // the last line, without an ending
            return sb.toString();
          }
          return null;
        }
        if (skipLF) {
          skipLF = false;
          if (buf[pos] == '\n') {
            pos++;
            continue;
          }
        }
        int start = pos;
        while (pos < end) {
          char c = buf[pos];
          if (c == '\n' || c == '\r') {
            String line = sb == null ? new String(buf, start, pos - start) : sb.append(buf, start, pos - start).toString();
            pos++;
            if (c == '\r') skipLF = true;
            lineNumber++;
            return line;
          }
          pos++;
        }
        if (sb == null) sb = new StringBuilder(Math.max(80, pos - start));
        sb.append(buf, start, pos - start);
      }
    }
  }

  @Override public long skip(long n) throws IOException {
    if (n < 0) throw new IllegalArgumentException("skip() value is negative");
    synchronized (lock) {
      ensureOpen();
      char[] skipBuffer = new char[(int) Math.min(n, 8192)];
      long r = n;
      while (r > 0) {
        int k = read(skipBuffer, 0, (int) Math.min(r, skipBuffer.length));
        if (k < 0) break;
        r -= k;
      }
      return n - r;
    }
  }

  @Override public boolean ready() throws IOException {
    synchronized (lock) {
      ensureOpen();
      if (skipLF && pos < end && buf[pos] == '\n') {
        pos++;
        skipLF = false;
      }
      return pos < end || in.ready();
    }
  }

  @Override public boolean markSupported() { return true; }

  @Override public void mark(int readAheadLimit) throws IOException {
    if (readAheadLimit < 0) throw new IllegalArgumentException("Read-ahead limit < 0");
    synchronized (lock) {
      ensureOpen();
      // a '\r' just read may hide a '\n' after it: one character more
      this.readAheadLimit = skipLF ? readAheadLimit + 1 : readAheadLimit;
      markPos = pos;
      markedLineNumber = lineNumber;
      markedSkipLF = skipLF;
    }
  }

  @Override public void reset() throws IOException {
    synchronized (lock) {
      ensureOpen();
      if (markPos < 0) throw new IOException("Stream not marked");
      pos = markPos;
      lineNumber = markedLineNumber;
      skipLF = markedSkipLF;
    }
  }

  @Override public void close() throws IOException {
    synchronized (lock) {
      if (closed) return;
      closed = true;
      buf = new char[0];
      pos = end = 0;
      in.close();
    }
  }
}
