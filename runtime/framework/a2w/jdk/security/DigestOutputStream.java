package a2w.jdk.security;

import a2w.jdk.MessageDigest;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** java.security.DigestOutputStream: updates its digest with the bytes written while on. */
public class DigestOutputStream extends FilterOutputStream {
  private boolean on = true;
  protected MessageDigest digest;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DigestOutputStream(a2w.Hidden hidden) { super(null); }
  public DigestOutputStream(OutputStream stream, MessageDigest digest) { super(stream); this.digest = digest; }

  public MessageDigest getMessageDigest() { return digest; }
  public void setMessageDigest(MessageDigest digest) { this.digest = digest; }
  public void write(int b) throws IOException {
    out.write(b);
    if (on) digest.update((byte) b);
  }
  public void write(byte[] b, int off, int len) throws IOException {
    out.write(b, off, len);
    if (on) digest.update(b, off, len);
  }
  public void on(boolean on) { this.on = on; }
  public String toString() { return "[Digest Output Stream] " + digest.toString(); }
}
