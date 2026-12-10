package a2w.jdk.io;

import java.io.IOException;
import java.io.Writer;

/** java.io.PipedWriter: the writing end of a character pipe, connected to a PipedReader. */
public class PipedWriter extends Writer {
  private PipedReader sink;
  private boolean closed;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PipedWriter(a2w.Hidden hidden) { super(); }
  public PipedWriter(PipedReader snk) throws IOException { connect(snk); }
  public PipedWriter() { }

  public synchronized void connect(PipedReader snk) throws IOException {
    if (snk == null) throw new NullPointerException();
    if (sink != null || snk.connected) throw new IOException("Already connected");
    if (snk.closedByReader || closed) throw new IOException("Pipe closed");
    sink = snk;
    snk.in = -1;
    snk.out = 0;
    snk.connected = true;
  }

  @Override public void write(int c) throws IOException {
    if (sink == null) throw new IOException("Pipe not connected");
    sink.receive(c);
  }

  @Override public void write(char[] cbuf, int off, int len) throws IOException {
    if (sink == null) throw new IOException("Pipe not connected");
    if ((off | len | (off + len) | (cbuf.length - (off + len))) < 0) throw new IndexOutOfBoundsException();
    sink.receive(cbuf, off, len);
  }

  @Override public synchronized void flush() throws IOException {
    if (sink != null) {
      if (sink.closedByReader || closed) throw new IOException("Pipe closed");
      synchronized (sink) {
        sink.notifyAll();
      }
    }
  }

  @Override public void close() throws IOException {
    closed = true;
    if (sink != null) sink.receivedLast();
  }
}
