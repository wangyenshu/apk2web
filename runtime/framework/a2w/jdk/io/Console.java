package a2w.jdk.io;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.io.Reader;
import java.nio.charset.Charset;

/**
 * java.io.Console: the process's terminal. An app on Android has none (System.console() is null); a Console made by
 * the runtime reads standard input and writes standard output.
 */
public final class Console implements java.io.Flushable {
  private final Object readLock = new Object(), writeLock = new Object();
  private final Charset cs;
  private final BufferedReader reader;
  private final PrintWriter pw;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Console(a2w.Hidden hidden) { this(new InputStreamReader(System.in), new OutputStreamWriter(System.out), Charset.defaultCharset()); }
  Console(Reader in, java.io.Writer out, Charset cs) {
    this.cs = cs;
    reader = in instanceof BufferedReader ? (BufferedReader) in : new BufferedReader(in);
    pw = new PrintWriter(out, true) {
      @Override public void close() { }
    };
  }

  public PrintWriter writer() { return pw; }
  public Reader reader() { return reader; }
  public Charset charset() { return cs; }

  public Console format(String fmt, Object... args) {
    synchronized (writeLock) {
      pw.format(fmt, args).flush();
    }
    return this;
  }
  public Console printf(String format, Object... args) { return format(format, args); }

  public String readLine(String fmt, Object... args) {
    synchronized (writeLock) {
      synchronized (readLock) {
        if (fmt.length() != 0) pw.format(fmt, args);
        pw.flush();
        try {
          return reader.readLine();
        } catch (IOException x) {
          throw new a2w.jdk.io.IOError(x);
        }
      }
    }
  }
  public String readLine() { return readLine(""); }

  /** a line read without showing it (the runtime's terminal does not echo input anyway) */
  public char[] readPassword(String fmt, Object... args) {
    String line = readLine(fmt, args);
    pw.println();
    return line == null ? null : line.toCharArray();
  }
  public char[] readPassword() { return readPassword(""); }

  @Override public void flush() { pw.flush(); }
}
