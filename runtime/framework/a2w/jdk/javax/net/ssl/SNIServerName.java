package a2w.jdk.javax.net.ssl;

import java.util.Arrays;

/** javax.net.ssl.SNIServerName: a server name's type and encoding. */
public abstract class SNIServerName {
  private final int type;
  private final byte[] encoded;
  private static final char[] HEX = "0123456789ABCDEF".toCharArray();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SNIServerName(a2w.Hidden hidden) { type = 0; encoded = new byte[0]; }

  protected SNIServerName(int type, byte[] encoded) {
    if (type < 0) throw new IllegalArgumentException("Server name type cannot be less than zero");
    if (type > 255) throw new IllegalArgumentException("Server name type cannot be greater than 255");
    this.type = type;
    if (encoded == null) throw new NullPointerException("Server name encoded value cannot be null");
    this.encoded = encoded.clone();
  }

  public final int getType() { return type; }
  public final byte[] getEncoded() { return encoded.clone(); }

  @Override public boolean equals(Object other) {
    if (this == other) return true;
    if (other == null || getClass() != other.getClass()) return false;
    SNIServerName n = (SNIServerName) other;
    return type == n.type && Arrays.equals(encoded, n.encoded);
  }
  @Override public int hashCode() {
    int result = 17;
    result = 31 * result + type;
    result = 31 * result + Arrays.hashCode(encoded);
    return result;
  }
  @Override public String toString() {
    if (type == StandardConstants.SNI_HOST_NAME) return "type=host_name (0), value=" + hex(encoded);
    return "type=(" + type + "), value=" + hex(encoded);
  }
  private static String hex(byte[] b) {
    if (b.length == 0) return "{}";
    StringBuilder sb = new StringBuilder(b.length * 3);
    for (int i = 0; i < b.length; i++) {
      if (i > 0) sb.append(':');
      sb.append(HEX[(b[i] >> 4) & 0xf]).append(HEX[b[i] & 0xf]);
    }
    return sb.toString();
  }
}
