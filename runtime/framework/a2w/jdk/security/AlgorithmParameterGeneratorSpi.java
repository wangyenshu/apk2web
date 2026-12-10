package a2w.jdk.security;

/** java.security.AlgorithmParameterGeneratorSpi */
public abstract class AlgorithmParameterGeneratorSpi {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AlgorithmParameterGeneratorSpi(a2w.Hidden hidden) { }
  public AlgorithmParameterGeneratorSpi() { }
  protected abstract void engineInit(int size, java.security.SecureRandom random);
  protected abstract void engineInit(a2w.jdk.sec.spec.AlgorithmParameterSpec genParamSpec, java.security.SecureRandom random)
      throws a2w.jdk.sec.InvalidAlgorithmParameterException;
  protected abstract AlgorithmParameters engineGenerateParameters();
}
