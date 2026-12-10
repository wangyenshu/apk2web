package a2w.jdk.crypto;

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** javax.crypto.CipherOutputStream: writes its output through the cipher (an AEAD tag mismatch at close is an IOException). */
public class CipherOutputStream extends FilterOutputStream {
  private final Cipher cipher;
  private final OutputStream output;
  private final byte[] ibuffer = new byte[1];
  private boolean closed;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CipherOutputStream(a2w.Hidden hidden) { super(null); cipher = null; output = null; }
  public CipherOutputStream(OutputStream os, Cipher c) { super(os); output = os; cipher = c; }
  protected CipherOutputStream(OutputStream os) { super(os); output = os; cipher = new NullCipher(); }

  public void write(int b) throws IOException {
    ibuffer[0] = (byte) b;
    byte[] o = cipher.update(ibuffer, 0, 1);
    if (o != null) output.write(o);
  }
  public void write(byte[] b) throws IOException { write(b, 0, b.length); }
  public void write(byte[] b, int off, int len) throws IOException {
    byte[] o = cipher.update(b, off, len);
    if (o != null) output.write(o);
  }
  public void flush() throws IOException { output.flush(); }
  public void close() throws IOException {
    if (closed) return;
    closed = true;
    IOException failure = null;
    try {
      byte[] o = cipher.doFinal();
      if (o != null) output.write(o);
    } catch (IllegalBlockSizeException | BadPaddingException e) {
      if (e instanceof AEADBadTagException) failure = new IOException(e);
    }
    try {
      flush();
    } catch (IOException ignored) {
      // closed anyway
    }
    out.close();
    if (failure != null) throw failure;
  }
}
