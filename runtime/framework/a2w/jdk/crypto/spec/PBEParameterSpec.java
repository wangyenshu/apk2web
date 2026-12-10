package a2w.jdk.crypto.spec;

/** javax.crypto.spec.PBEParameterSpec */
public class PBEParameterSpec implements a2w.jdk.sec.spec.AlgorithmParameterSpec {
  private final byte[] salt;
  private final int iterationCount;
  private final a2w.jdk.sec.spec.AlgorithmParameterSpec paramSpec;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PBEParameterSpec(a2w.Hidden hidden) { this(new byte[0], 1); }
  public PBEParameterSpec(byte[] salt, int iterationCount) { this(salt, iterationCount, null); }
  public PBEParameterSpec(byte[] salt, int iterationCount, a2w.jdk.sec.spec.AlgorithmParameterSpec paramSpec) {
    this.salt = salt.clone(); this.iterationCount = iterationCount; this.paramSpec = paramSpec;
  }
  public byte[] getSalt() { return salt.clone(); }
  public int getIterationCount() { return iterationCount; }
  public a2w.jdk.sec.spec.AlgorithmParameterSpec getParameterSpec() { return paramSpec; }
}
