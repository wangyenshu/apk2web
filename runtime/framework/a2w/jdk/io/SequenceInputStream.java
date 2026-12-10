package a2w.jdk.io;

import java.io.IOException;
import java.io.InputStream;
import java.util.Enumeration;
import java.util.Vector;

/** java.io.SequenceInputStream: one stream after another, each closed when it ends. */
public class SequenceInputStream extends InputStream {
  private final Enumeration<? extends InputStream> e;
  private InputStream in;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SequenceInputStream(a2w.Hidden hidden) { super(); e = null; }
  public SequenceInputStream(Enumeration<? extends InputStream> e) {
    this.e = e;
    peekNextStream();
  }
  public SequenceInputStream(InputStream s1, InputStream s2) {
    Vector<InputStream> v = new Vector<>(2);
    v.addElement(s1);
    v.addElement(s2);
    e = v.elements();
    peekNextStream();
  }

  final void nextStream() throws IOException {
    if (in != null) in.close();
    peekNextStream();
  }
  private void peekNextStream() {
    if (e.hasMoreElements()) {
      in = e.nextElement();
      if (in == null) throw new NullPointerException();
    } else {
      in = null;
    }
  }

  @Override public int available() throws IOException { return in == null ? 0 : in.available(); }

  @Override public int read() throws IOException {
    while (in != null) {
      int c = in.read();
      if (c != -1) return c;
      nextStream();
    }
    return -1;
  }

  @Override public int read(byte[] b, int off, int len) throws IOException {
    if (in == null) return -1;
    if (b == null) throw new NullPointerException();
    if (off < 0 || len < 0 || len > b.length - off) throw new IndexOutOfBoundsException();
    if (len == 0) return 0;
    do {
      int n = in.read(b, off, len);
      if (n > 0) return n;
      nextStream();
    } while (in != null);
    return -1;
  }

  @Override public void close() throws IOException {
    IOException first = null;
    while (in != null) {
      try {
        in.close();
      } catch (IOException x) {
        if (first == null) first = x;
      }
      peekNextStream();
    }
    if (first != null) throw first;
  }
}
