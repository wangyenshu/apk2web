package a2w.jdk.io;

import java.io.IOException;
import java.io.Writer;

/** java.io.FilterWriter: a writer that passes everything to another. */
public abstract class FilterWriter extends Writer {
  protected Writer out;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public FilterWriter(a2w.Hidden hidden) { super(); }
  protected FilterWriter(Writer out) {
    super(out);
    this.out = out;
  }

  @Override public void write(int c) throws IOException { out.write(c); }
  @Override public void write(char[] cbuf, int off, int len) throws IOException { out.write(cbuf, off, len); }
  @Override public void write(String str, int off, int len) throws IOException { out.write(str, off, len); }
  @Override public void flush() throws IOException { out.flush(); }
  @Override public void close() throws IOException { out.close(); }
}
