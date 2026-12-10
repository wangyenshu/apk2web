package a2w.jdk.ctor;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/**
 * new java.io.FileInputStream(...) in framework code: TeaVM's read() returns its byte sign-extended (a byte of 0x80 or
 * more reads as a negative number, which callers take for the end of the stream); this one returns it unsigned.
 */
public class FileInputStream extends java.io.FileInputStream {
  public FileInputStream(File file) throws FileNotFoundException { super(file); }
  public FileInputStream(String name) throws FileNotFoundException { super(name); }
  @Override public int read() throws IOException {
    byte[] b = new byte[1];
    int n;
    while ((n = read(b, 0, 1)) == 0) { }
    return n < 0 ? -1 : b[0] & 0xff;
  }
}
