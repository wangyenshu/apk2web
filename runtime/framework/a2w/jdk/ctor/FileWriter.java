package a2w.jdk.ctor;

import java.io.File;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.Charset;

/**
 * the java.io.FileWriter constructors TeaVM lacks: with a charset, or on the app's FileDescriptor
 * (a2w.jdk.FileDescriptor). The characters go to a writer of this class's own, in that charset.
 */
public class FileWriter extends java.io.FileWriter {
  private final OutputStreamWriter w;

  public FileWriter(String fileName, Charset charset) throws IOException { this(new File(fileName), charset, false); }
  public FileWriter(String fileName, Charset charset, boolean append) throws IOException { this(new File(fileName), charset, append); }
  public FileWriter(File file, Charset charset) throws IOException { this(file, charset, false); }
  public FileWriter(File file, Charset charset, boolean append) throws IOException {
    super(file, append);   // creates (or empties) the file
    w = new OutputStreamWriter(new java.io.FileOutputStream(file, true), charset);
  }
  public FileWriter(a2w.jdk.FileDescriptor fd) throws IOException {
    super(FileOutputStream.target(fd), true);
    w = new OutputStreamWriter(new FileOutputStream(fd));
  }

  @Override public void write(int c) throws IOException { w.write(c); }
  @Override public void write(char[] cbuf, int off, int len) throws IOException { w.write(cbuf, off, len); }
  @Override public void write(String str, int off, int len) throws IOException { w.write(str, off, len); }
  @Override public void flush() throws IOException { w.flush(); }
  @Override public String getEncoding() { return w.getEncoding(); }
  @Override public void close() throws IOException {
    w.close();
    super.close();
  }
}
