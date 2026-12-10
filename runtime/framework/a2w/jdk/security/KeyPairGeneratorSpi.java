package a2w.jdk.security;

import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import java.security.SecureRandom;

/** java.security.KeyPairGeneratorSpi */
public abstract class KeyPairGeneratorSpi {
  public KeyPairGeneratorSpi() {}
  public abstract void initialize(int keysize, SecureRandom random);
  public void initialize(AlgorithmParameterSpec params, SecureRandom random) throws InvalidAlgorithmParameterException {
    throw new UnsupportedOperationException();
  }
  public abstract KeyPair generateKeyPair();
}
