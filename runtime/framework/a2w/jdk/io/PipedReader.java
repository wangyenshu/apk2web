package a2w.jdk.io;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.io.Reader;

/**
 * java.io.PipedReader: the reading end of a character pipe; a writer on another thread fills its circular buffer.
 * Reading waits for characters (in one-second waits, noticing a writer thread that has died) until the writer closes.
 */
public class PipedReader extends Reader {
  private static final int DEFAULT_PIPE_SIZE = 1024;
  boolean closedByWriter, closedByReader, connected;
  Thread readSide, writeSide;
  char[] buffer;
  /** where the next character is stored (-1: the buffer is empty), and where the next is read */
  int in = -1, out;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PipedReader(a2w.Hidden hidden) { super(); }
  public PipedReader(PipedWriter src) throws IOException { this(src, DEFAULT_PIPE_SIZE); }
  public PipedReader(PipedWriter src, int pipeSize) throws IOException {
    initPipe(pipeSize);
    connect(src);
  }
  public PipedReader() { initPipe(DEFAULT_PIPE_SIZE); }
  public PipedReader(int pipeSize) { initPipe(pipeSize); }

  private void initPipe(int pipeSize) {
    if (pipeSize <= 0) throw new IllegalArgumentException("Pipe size <= 0");
    buffer = new char[pipeSize];
  }

  public void connect(PipedWriter src) throws IOException { src.connect(this); }

  /** a character from the writer: waits while the buffer is full */
  synchronized void receive(int c) throws IOException {
    if (!connected) throw new IOException("Pipe not connected");
    if (closedByWriter || closedByReader) throw new IOException("Pipe closed");
    if (readSide != null && !readSide.isAlive()) throw new IOException("Read end dead");
    writeSide = Thread.currentThread();
    while (in == out) {
      if (readSide != null && !readSide.isAlive()) throw new IOException("Pipe broken");
      notifyAll();
      try {
        wait(1000);
      } catch (InterruptedException ex) {
        Thread.currentThread().interrupt();
        throw new InterruptedIOException();
      }
    }
    if (in < 0) {
      in = 0;
      out = 0;
    }
    buffer[in++] = (char) c;
    if (in >= buffer.length) in = 0;
  }

  synchronized void receive(char[] c, int off, int len) throws IOException {
    while (--len >= 0) receive(c[off++]);
  }

  /** the writer closed: readers see the end once the buffer is empty */
  synchronized void receivedLast() {
    closedByWriter = true;
    notifyAll();
  }

  @Override public synchronized int read() throws IOException {
    if (!connected) throw new IOException("Pipe not connected");
    if (closedByReader) throw new IOException("Pipe closed");
    if (writeSide != null && !writeSide.isAlive() && !closedByWriter && in < 0) throw new IOException("Write end dead");
    readSide = Thread.currentThread();
    int trials = 2;
    while (in < 0) {
      if (closedByWriter) return -1;
      if (writeSide != null && !writeSide.isAlive() && --trials < 0) throw new IOException("Pipe broken");
      notifyAll();
      try {
        wait(1000);
      } catch (InterruptedException ex) {
        Thread.currentThread().interrupt();
        throw new InterruptedIOException();
      }
    }
    int ret = buffer[out++];
    if (out >= buffer.length) out = 0;
    if (in == out) in = -1;   // now empty
    return ret;
  }

  @Override public synchronized int read(char[] cbuf, int off, int len) throws IOException {
    if (!connected) throw new IOException("Pipe not connected");
    if (closedByReader) throw new IOException("Pipe closed");
    if (writeSide != null && !writeSide.isAlive() && !closedByWriter && in < 0) throw new IOException("Write end dead");
    if (off < 0 || off > cbuf.length || len < 0 || off + len > cbuf.length || off + len < 0) throw new IndexOutOfBoundsException();
    if (len == 0) return 0;
    int c = read();
    if (c < 0) return -1;
    cbuf[off] = (char) c;
    int rlen = 1;
    while (in >= 0 && --len > 0) {
      cbuf[off + rlen] = buffer[out++];
      rlen++;
      if (out >= buffer.length) out = 0;
      if (in == out) in = -1;
    }
    notifyAll();
    return rlen;
  }

  @Override public synchronized boolean ready() throws IOException {
    if (!connected) throw new IOException("Pipe not connected");
    if (closedByReader) throw new IOException("Pipe closed");
    if (writeSide != null && !writeSide.isAlive() && !closedByWriter && in < 0) throw new IOException("Write end dead");
    return in >= 0;
  }

  @Override public void close() throws IOException {
    synchronized (this) {
      in = -1;
      closedByReader = true;
      notifyAll();
    }
  }
}
