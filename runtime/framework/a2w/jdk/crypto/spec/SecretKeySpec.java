package a2w.jdk.crypto.spec;

/** javax.crypto.spec.SecretKeySpec: a raw key */
public class SecretKeySpec implements a2w.jdk.sec.spec.KeySpec, a2w.jdk.crypto.SecretKey {
  private static final long serialVersionUID = 6577238317307289933L;
  private final byte[] key;
  private final String algorithm;
  public SecretKeySpec(byte[] key, String algorithm) {
    if (key == null || algorithm == null) throw new IllegalArgumentException("Missing argument");
    if (key.length == 0) throw new IllegalArgumentException("Empty key");
    this.key = key.clone();
    this.algorithm = algorithm;
  }
  public SecretKeySpec(byte[] key, int offset, int len, String algorithm) {
    if (key == null || algorithm == null) throw new IllegalArgumentException("Missing argument");
    if (key.length == 0) throw new IllegalArgumentException("Empty key");
    if (key.length - offset < len) throw new IllegalArgumentException("Invalid offset/length combination");
    if (len < 0) throw new ArrayIndexOutOfBoundsException("len is negative");
    this.key = new byte[len];
    System.arraycopy(key, offset, this.key, 0, len);
    this.algorithm = algorithm;
  }
  public String getAlgorithm() { return algorithm; }
  public String getFormat() { return "RAW"; }
  public byte[] getEncoded() { return key.clone(); }
  public int hashCode() {
    int v = 0;
    for (int i = 1; i < key.length; i++) v += key[i] * i;
    String a = algorithm.toLowerCase(java.util.Locale.ENGLISH);
    return a.equals("tripledes") ? v ^ "desede".hashCode() : v ^ a.hashCode();
  }
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if (!(obj instanceof a2w.jdk.crypto.SecretKey)) return false;
    a2w.jdk.crypto.SecretKey k = (a2w.jdk.crypto.SecretKey) obj;
    String a = k.getAlgorithm();
    if (!(a.equalsIgnoreCase(algorithm) || a.equalsIgnoreCase("DESede") && algorithm.equalsIgnoreCase("TripleDES")
        || a.equalsIgnoreCase("TripleDES") && algorithm.equalsIgnoreCase("DESede"))) return false;
    return java.security.MessageDigest.isEqual(key, k.getEncoded());
  }
}
