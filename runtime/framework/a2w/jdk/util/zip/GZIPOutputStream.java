package a2w.jdk.util.zip;

import java.io.IOException;
import java.io.OutputStream;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/**
 * java.util.zip.GZIPOutputStream, written for the runtime: TeaVM's flushed with SYNC_FLUSH on every flush() (the JDK
 * does only for a stream made with syncFlush), and a second flush with nothing written in between failed with
 * RuntimeException. The header is the JDK's (no name, time or extra fields, OS 0), the data raw deflate, the trailer
 * the CRC-32 and size. App code's GZIPOutputStream is this class.
 */
public class GZIPOutputStream extends DeflaterOutputStream {
  protected CRC32 crc = new CRC32();
  private final boolean syncFlush;
  private boolean finished;

  public GZIPOutputStream(OutputStream out, int size) throws IOException { this(out, size, false); }
  public GZIPOutputStream(OutputStream out, int size, boolean syncFlush) throws IOException {
    super(out, new Deflater(Deflater.DEFAULT_COMPRESSION, true), checkSize(size));
    this.syncFlush = syncFlush;
    out.write(new byte[] {0x1f, (byte) 0x8b, Deflater.DEFLATED, 0, 0, 0, 0, 0, 0, 0});
  }
  public GZIPOutputStream(OutputStream out) throws IOException { this(out, 512, false); }
  public GZIPOutputStream(OutputStream out, boolean syncFlush) throws IOException { this(out, 512, syncFlush); }

  private static int checkSize(int size) {
    if (size <= 0) throw new IllegalArgumentException("buffer size <= 0");
    return size;
  }

  @Override public synchronized void write(byte[] b, int off, int len) throws IOException {
    super.write(b, off, len);
    crc.update(b, off, len);
  }

  @Override public void flush() throws IOException {
    if (syncFlush && !def.finished()) {
      int n;
      while ((n = a2w.jdk.Compat.Deflater_deflate(def, buf, 0, buf.length, Deflater.SYNC_FLUSH)) > 0) {
        out.write(buf, 0, n);
        if (n < buf.length) break;
      }
    }
    out.flush();
  }

  @Override public void finish() throws IOException {
    if (finished) return;
    finished = true;
    def.finish();
    while (!def.finished()) {
      int n = def.deflate(buf, 0, buf.length);
      if (n > 0) out.write(buf, 0, n);
    }
    long c = crc.getValue(), size = def.getBytesRead();
    out.write(new byte[] {(byte) c, (byte) (c >> 8), (byte) (c >> 16), (byte) (c >> 24),
        (byte) size, (byte) (size >> 8), (byte) (size >> 16), (byte) (size >> 24)});
  }
}
