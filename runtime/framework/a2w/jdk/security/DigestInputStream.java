package a2w.jdk.security;

import a2w.jdk.MessageDigest;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

/** java.security.DigestInputStream: updates its digest with the bytes read while on. */
public class DigestInputStream extends FilterInputStream {
  private boolean on = true;
  protected MessageDigest digest;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DigestInputStream(a2w.Hidden hidden) { super(null); }
  public DigestInputStream(InputStream stream, MessageDigest digest) { super(stream); this.digest = digest; }

  public MessageDigest getMessageDigest() { return digest; }
  public void setMessageDigest(MessageDigest digest) { this.digest = digest; }
  public int read() throws IOException {
    int ch = in.read();
    if (on && ch != -1) digest.update((byte) ch);
    return ch;
  }
  public int read(byte[] b, int off, int len) throws IOException {
    int n = in.read(b, off, len);
    if (on && n != -1) digest.update(b, off, n);
    return n;
  }
  public void on(boolean on) { this.on = on; }
  public String toString() { return "[Digest Input Stream] " + digest.toString(); }
}
