package a2w.jdk.ctor;

import java.io.IOException;
import java.io.PipedOutputStream;

/**
 * java.io.PipedInputStream with a pipe size (TeaVM's are 1024 bytes, made when the pipe connects): the buffer is
 * replaced by one of the size asked for before the first byte arrives.
 */
public class PipedInputStream extends java.io.PipedInputStream {
  private final int size;
  private boolean sized;

  public PipedInputStream() { super(); size = 0; }
  public PipedInputStream(PipedOutputStream src) throws IOException { super(src); size = 0; }
  public PipedInputStream(int pipeSize) {
    super();
    if (pipeSize <= 0) throw new IllegalArgumentException("Pipe Size <= 0");
    size = pipeSize;
  }
  public PipedInputStream(PipedOutputStream src, int pipeSize) throws IOException {
    this(pipeSize);
    connect(src);
  }

  @Override protected synchronized void receive(int b) throws IOException {
    if (!sized && size > 0 && buffer != null) {
      buffer = new byte[size];
      sized = true;
    }
    super.receive(b);
  }
}
