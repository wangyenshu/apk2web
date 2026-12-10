package a2w.jdk.nio.channels;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Reader;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.channels.ClosedChannelException;
import java.nio.channels.ReadableByteChannel;
import java.nio.channels.WritableByteChannel;
import java.nio.charset.Charset;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CharsetEncoder;

/** java.nio.channels.Channels: streams on channels and channels on streams, readers and writers on channels. */
public final class Channels {
  private Channels() {}
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Channels(a2w.Hidden hidden) { }

  public static InputStream newInputStream(final ReadableByteChannel ch) {
    java.util.Objects.requireNonNull(ch, "ch");
    return new InputStream() {
      private final byte[] one = new byte[1];
      @Override public int read() throws IOException { return read(one, 0, 1) <= 0 ? -1 : one[0] & 0xff; }
      @Override public int read(byte[] b, int off, int len) throws IOException {
        java.util.Objects.checkFromIndexSize(off, len, b.length);
        if (len == 0) return 0;
        ByteBuffer bb = ByteBuffer.wrap(b, off, len);
        int n;
        do n = ch.read(bb); while (n == 0);   // a channel in non-blocking mode: try again
        return n;
      }
      @Override public int available() throws IOException {
        if (ch instanceof java.nio.channels.SeekableByteChannel) {
          java.nio.channels.SeekableByteChannel s = (java.nio.channels.SeekableByteChannel) ch;
          long rem = Math.max(0, s.size() - s.position());
          return rem > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) rem;
        }
        return 0;
      }
      @Override public void close() throws IOException { ch.close(); }
    };
  }

  public static OutputStream newOutputStream(final WritableByteChannel ch) {
    java.util.Objects.requireNonNull(ch, "ch");
    return new OutputStream() {
      @Override public void write(int b) throws IOException { write(new byte[] {(byte) b}, 0, 1); }
      @Override public void write(byte[] b, int off, int len) throws IOException {
        java.util.Objects.checkFromIndexSize(off, len, b.length);
        ByteBuffer bb = ByteBuffer.wrap(b, off, len);
        while (bb.hasRemaining()) ch.write(bb);
      }
      @Override public void close() throws IOException { ch.close(); }
    };
  }

  public static InputStream newInputStream(final AsynchronousByteChannel ch) {
    java.util.Objects.requireNonNull(ch, "ch");
    return new InputStream() {
      private final byte[] one = new byte[1];
      @Override public int read() throws IOException { return read(one, 0, 1) <= 0 ? -1 : one[0] & 0xff; }
      @Override public int read(byte[] b, int off, int len) throws IOException {
        java.util.Objects.checkFromIndexSize(off, len, b.length);
        if (len == 0) return 0;
        try {
          return ch.read(ByteBuffer.wrap(b, off, len)).get();
        } catch (java.util.concurrent.ExecutionException e) {
          Throwable c = e.getCause();
          if (c instanceof IOException) throw (IOException) c;
          throw new IOException(c);
        } catch (InterruptedException e) {
          throw new java.io.InterruptedIOException();
        }
      }
      @Override public void close() throws IOException { ch.close(); }
    };
  }

  public static OutputStream newOutputStream(final AsynchronousByteChannel ch) {
    java.util.Objects.requireNonNull(ch, "ch");
    return new OutputStream() {
      @Override public void write(int b) throws IOException { write(new byte[] {(byte) b}, 0, 1); }
      @Override public void write(byte[] b, int off, int len) throws IOException {
        java.util.Objects.checkFromIndexSize(off, len, b.length);
        ByteBuffer bb = ByteBuffer.wrap(b, off, len);
        try {
          while (bb.hasRemaining()) ch.write(bb).get();
        } catch (java.util.concurrent.ExecutionException e) {
          Throwable c = e.getCause();
          if (c instanceof IOException) throw (IOException) c;
          throw new IOException(c);
        } catch (InterruptedException e) {
          throw new java.io.InterruptedIOException();
        }
      }
      @Override public void close() throws IOException { ch.close(); }
    };
  }

  public static ReadableByteChannel newChannel(final InputStream in) {
    java.util.Objects.requireNonNull(in, "in");
    return new ReadableByteChannel() {
      private boolean open = true;
      @Override public int read(ByteBuffer dst) throws IOException {
        if (!open) throw new ClosedChannelException();
        int len = dst.remaining();
        if (len == 0) return 0;
        byte[] b = new byte[Math.min(len, 8192)];
        int n = in.read(b, 0, b.length);
        if (n > 0) dst.put(b, 0, n);
        return n;
      }
      @Override public boolean isOpen() { return open; }
      @Override public void close() throws IOException {
        if (!open) return;
        open = false;
        in.close();
      }
    };
  }

  public static WritableByteChannel newChannel(final OutputStream out) {
    java.util.Objects.requireNonNull(out, "out");
    return new WritableByteChannel() {
      private boolean open = true;
      @Override public int write(ByteBuffer src) throws IOException {
        if (!open) throw new ClosedChannelException();
        int len = src.remaining();
        byte[] b = new byte[len];
        src.get(b);
        out.write(b, 0, len);
        return len;
      }
      @Override public boolean isOpen() { return open; }
      @Override public void close() throws IOException {
        if (!open) return;
        open = false;
        out.close();
      }
    };
  }

  public static Reader newReader(ReadableByteChannel ch, CharsetDecoder dec, int minBufferCap) {
    java.util.Objects.requireNonNull(ch, "ch");
    java.util.Objects.requireNonNull(dec, "dec");
    return new java.io.InputStreamReader(newInputStream(ch), dec.reset());
  }

  public static Reader newReader(ReadableByteChannel ch, String csName) {
    java.util.Objects.requireNonNull(csName, "csName");
    return newReader(ch, Charset.forName(csName).newDecoder(), -1);
  }

  public static Reader newReader(ReadableByteChannel ch, Charset charset) {
    java.util.Objects.requireNonNull(charset, "charset");
    return newReader(ch, charset.newDecoder(), -1);
  }

  public static Writer newWriter(WritableByteChannel ch, CharsetEncoder enc, int minBufferCap) {
    java.util.Objects.requireNonNull(ch, "ch");
    java.util.Objects.requireNonNull(enc, "enc");
    return new java.io.OutputStreamWriter(newOutputStream(ch), enc.reset());
  }

  public static Writer newWriter(WritableByteChannel ch, String csName) {
    java.util.Objects.requireNonNull(csName, "csName");
    return newWriter(ch, Charset.forName(csName).newEncoder(), -1);
  }

  public static Writer newWriter(WritableByteChannel ch, Charset charset) {
    java.util.Objects.requireNonNull(charset, "charset");
    return newWriter(ch, charset.newEncoder(), -1);
  }
}
