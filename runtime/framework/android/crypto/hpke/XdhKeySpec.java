package android.crypto.hpke;

/** An X25519 key as its raw 32 bytes (Conscrypt's XdhKeySpec). */
public final class XdhKeySpec extends a2w.jdk.security.spec.EncodedKeySpec {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public XdhKeySpec(a2w.Hidden hidden) { super(hidden); }
  public XdhKeySpec(byte[] encoded) { super(encoded); }
  public String getFormat() { return "raw"; }
  public byte[] getKey() { return getEncoded(); }
  public boolean equals(Object o) {
    return this == o || o instanceof XdhKeySpec && java.util.Arrays.equals(getEncoded(), ((XdhKeySpec) o).getEncoded());
  }
  public int hashCode() { return java.util.Arrays.hashCode(getEncoded()); }
}
