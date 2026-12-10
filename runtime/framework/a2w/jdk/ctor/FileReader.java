package a2w.jdk.ctor;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;

/**
 * the java.io.FileReader constructors TeaVM lacks: with a charset, or on the app's FileDescriptor
 * (a2w.jdk.FileDescriptor). The characters come from a reader of this class's own, in that charset.
 */
public class FileReader extends java.io.FileReader {
  private final InputStreamReader r;

  public FileReader(String fileName, Charset charset) throws IOException { this(new File(fileName), charset); }
  public FileReader(File file, Charset charset) throws IOException {
    super(file);
    r = new InputStreamReader(new a2w.jdk.FileInputStream(file), charset);
  }
  public FileReader(a2w.jdk.FileDescriptor fd) throws FileNotFoundException {
    super(fileOf(fd));
    r = new InputStreamReader(new a2w.jdk.FileInputStream(fd));
  }
  /** the descriptor's file (or a scratch file with its bytes) */
  private static File fileOf(a2w.jdk.FileDescriptor fd) {
    if (fd.path != null) return new File(fd.path);
    File f = new File("/data/local/tmp/fd-" + System.identityHashCode(fd));
    f.getParentFile().mkdirs();
    a2w.Host.fileWrite(f.getPath(), fd.data != null ? fd.data : new byte[0], false);
    return f;
  }

  @Override public int read() throws IOException { return r.read(); }
  @Override public int read(char[] cbuf, int off, int len) throws IOException { return r.read(cbuf, off, len); }
  @Override public boolean ready() throws IOException { return r.ready(); }
  @Override public String getEncoding() { return r.getEncoding(); }
  @Override public void close() throws IOException {
    r.close();
    super.close();
  }
}
