package a2w.jdk.crypto;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * javax.crypto.CipherInputStream: reads its input through the cipher. As on Android, a failed final block (a bad
 * padding or an AEAD tag that doesn't match) is an IOException rather than silently dropped data.
 */
public class CipherInputStream extends FilterInputStream {
  private final Cipher cipher;
  private final InputStream input;
  private final byte[] ibuffer = new byte[512];
  private boolean done;
  private byte[] obuffer;
  private int ostart, ofinish;
  private boolean closed;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CipherInputStream(a2w.Hidden hidden) { super(null); cipher = null; input = null; }
  public CipherInputStream(InputStream is, Cipher c) { super(is); input = is; cipher = c; }
  protected CipherInputStream(InputStream is) { super(is); input = is; cipher = new NullCipher(); }

  private int getMoreData() throws IOException {
    if (done) return -1;
    int n = input.read(ibuffer);
    if (n == -1) {
      done = true;
      try {
        obuffer = cipher.doFinal();
      } catch (IllegalBlockSizeException | BadPaddingException e) {
        obuffer = null;
        throw new IOException(e);
      }
      if (obuffer == null) return -1;
      ostart = 0;
      ofinish = obuffer.length;
      return ofinish;
    }
    try {
      obuffer = cipher.update(ibuffer, 0, n);
    } catch (IllegalStateException e) {
      obuffer = null;
      throw e;
    }
    ostart = 0;
    ofinish = obuffer == null ? 0 : obuffer.length;
    return ofinish;
  }

  public int read() throws IOException {
    if (ostart >= ofinish) {
      int i = 0;
      while (i == 0) i = getMoreData();
      if (i == -1) return -1;
    }
    return obuffer[ostart++] & 0xff;
  }

  public int read(byte[] b) throws IOException { return read(b, 0, b.length); }

  public int read(byte[] b, int off, int len) throws IOException {
    if (ostart >= ofinish) {
      int i = 0;
      while (i == 0) i = getMoreData();
      if (i == -1) return -1;
    }
    if (len <= 0) return 0;
    int available = ofinish - ostart;
    if (len < available) available = len;
    if (b != null) System.arraycopy(obuffer, ostart, b, off, available);
    ostart += available;
    return available;
  }

  public long skip(long n) throws IOException {
    int available = ofinish - ostart;
    if (n > available) n = available;
    if (n < 0) return 0;
    ostart += (int) n;
    return n;
  }

  public int available() throws IOException { return ofinish - ostart; }

  public void close() throws IOException {
    if (closed) return;
    closed = true;
    input.close();
    if (!done) {
      try {
        cipher.doFinal();
      } catch (BadPaddingException | IllegalBlockSizeException e) {
        if (e instanceof AEADBadTagException) throw new IOException(e);
      }
    }
    ostart = 0;
    ofinish = 0;
  }

  public boolean markSupported() { return false; }
}
