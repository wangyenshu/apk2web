package a2w.jdk.security.spec;

/** java.security.spec.EncodedKeySpec */
public abstract class EncodedKeySpec implements a2w.jdk.sec.spec.KeySpec {
  private final byte[] encodedKey;
  private final String algorithmName;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public EncodedKeySpec(a2w.Hidden hidden) { encodedKey = new byte[0]; algorithmName = null; }
  public EncodedKeySpec(byte[] encodedKey) { this.encodedKey = encodedKey.clone(); algorithmName = null; }
  protected EncodedKeySpec(byte[] encodedKey, String algorithm) {
    if (algorithm == null) throw new NullPointerException("algorithm name may not be null");
    if (algorithm.isEmpty()) throw new IllegalArgumentException("algorithm name may not be empty");
    this.encodedKey = encodedKey.clone();
    algorithmName = algorithm;
  }
  public String getAlgorithm() { return algorithmName; }
  public byte[] getEncoded() { return encodedKey.clone(); }
  public abstract String getFormat();
}
