package a2w.crypto;

/** HKDF (RFC 5869) over an HMAC digest: TLS 1.3's key schedule and HPKE's. */
public final class Hkdf {
  private Hkdf() {}

  /** HKDF-Extract: HMAC(salt, ikm), an empty salt meaning a string of zeros */
  public static byte[] extract(String digest, byte[] salt, byte[] ikm) {
    if (salt == null || salt.length == 0) salt = new byte[a2w.jdk.MessageDigest.newDigest(digest).getDigestLength()];
    Macs.Hmac h = new Macs.Hmac(digest, salt);
    h.update(ikm, 0, ikm.length);
    return h.doFinal();
  }

  /** HKDF-Expand: length bytes of T(1) | T(2) | ... */
  public static byte[] expand(String digest, byte[] prk, byte[] info, int length) {
    Macs.Hmac h = new Macs.Hmac(digest, prk);
    int n = h.length();
    if (length > 255 * n) throw new IllegalArgumentException("HKDF output too long: " + length);
    byte[] out = new byte[length], t = new byte[0];
    if (info == null) info = new byte[0];
    for (int i = 1, off = 0; off < length; i++) {
      h.reset();
      h.update(t, 0, t.length);
      h.update(info, 0, info.length);
      h.update(new byte[] {(byte) i}, 0, 1);
      t = h.doFinal();
      int c = Math.min(n, length - off);
      System.arraycopy(t, 0, out, off, c);
      off += c;
    }
    return out;
  }
}
