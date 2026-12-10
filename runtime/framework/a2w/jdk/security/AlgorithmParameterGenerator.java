package a2w.jdk.security;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import java.security.SecureRandom;

/** java.security.AlgorithmParameterGenerator: BC's AES, DES and DESede (random IVs). */
public class AlgorithmParameterGenerator {
  private final Provider provider;
  private final AlgorithmParameterGeneratorSpi spi;
  private final String algorithm;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AlgorithmParameterGenerator(a2w.Hidden hidden) { this(null, null, null); }
  protected AlgorithmParameterGenerator(AlgorithmParameterGeneratorSpi paramGenSpi, Provider provider, String algorithm) {
    this.spi = paramGenSpi;
    this.provider = provider;
    this.algorithm = algorithm;
  }

  private static AlgorithmParameterGenerator of(a2w.crypto.jca.Providers.Found f, String algorithm) throws NoSuchAlgorithmException {
    if (!(f.spi instanceof AlgorithmParameterGeneratorSpi)) throw new NoSuchAlgorithmException(algorithm + " AlgorithmParameterGenerator not available");
    return new AlgorithmParameterGenerator((AlgorithmParameterGeneratorSpi) f.spi, f.provider, algorithm);
  }
  public static AlgorithmParameterGenerator getInstance(String algorithm) throws NoSuchAlgorithmException {
    return of(a2w.crypto.jca.Providers.find("AlgorithmParameterGenerator", algorithm), algorithm);
  }
  public static AlgorithmParameterGenerator getInstance(String algorithm, String provider) throws NoSuchAlgorithmException, NoSuchProviderException {
    return of(a2w.crypto.jca.Providers.find("AlgorithmParameterGenerator", algorithm, provider), algorithm);
  }
  public static AlgorithmParameterGenerator getInstance(String algorithm, Provider provider) throws NoSuchAlgorithmException {
    return of(a2w.crypto.jca.Providers.find("AlgorithmParameterGenerator", algorithm, provider), algorithm);
  }

  public final String getAlgorithm() { return algorithm; }
  public final Provider getProvider() { return provider; }
  public final void init(int size) { spi.engineInit(size, new SecureRandom()); }
  public final void init(int size, SecureRandom random) { spi.engineInit(size, random); }
  public final void init(AlgorithmParameterSpec genParamSpec) throws InvalidAlgorithmParameterException { spi.engineInit(genParamSpec, new SecureRandom()); }
  public final void init(AlgorithmParameterSpec genParamSpec, SecureRandom random) throws InvalidAlgorithmParameterException {
    spi.engineInit(genParamSpec, random);
  }
  public final AlgorithmParameters generateParameters() { return spi.engineGenerateParameters(); }
}
