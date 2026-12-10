package a2w.jdk.ctor;

import java.io.IOException;
import java.io.OutputStream;
import java.util.zip.Deflater;

/**
 * java.util.zip.DeflaterOutputStream with the syncFlush constructors TeaVM's lacks: flush() then deflates what has
 * been written with SYNC_FLUSH (a2w.jdk.Compat.Deflater_deflate) and writes it out before flushing the stream under
 * it.
 */
public class DeflaterOutputStream extends java.util.zip.DeflaterOutputStream {
  private final boolean syncFlush;

  public DeflaterOutputStream(OutputStream out, Deflater def, int size, boolean syncFlush) {
    super(out, def, size);
    this.syncFlush = syncFlush;
  }
  public DeflaterOutputStream(OutputStream out, Deflater def, boolean syncFlush) { this(out, def, 512, syncFlush); }
  public DeflaterOutputStream(OutputStream out, boolean syncFlush) {
    super(out);
    this.syncFlush = syncFlush;
  }
  public DeflaterOutputStream(OutputStream out, Deflater def, int size) { this(out, def, size, false); }
  public DeflaterOutputStream(OutputStream out, Deflater def) { this(out, def, 512, false); }
  public DeflaterOutputStream(OutputStream out) { this(out, false); }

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
}
