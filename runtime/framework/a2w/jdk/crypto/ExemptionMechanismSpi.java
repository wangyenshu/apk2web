package a2w.jdk.crypto;

import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.Key;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import a2w.jdk.security.AlgorithmParameters;

/** javax.crypto.ExemptionMechanismSpi */
public abstract class ExemptionMechanismSpi {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ExemptionMechanismSpi(a2w.Hidden hidden) { }
  public ExemptionMechanismSpi() { }
  protected abstract int engineGetOutputSize(int inputLen);
  protected abstract void engineInit(Key key) throws InvalidKeyException, ExemptionMechanismException;
  protected abstract void engineInit(Key key, AlgorithmParameterSpec params)
      throws InvalidKeyException, InvalidAlgorithmParameterException, ExemptionMechanismException;
  protected abstract void engineInit(Key key, AlgorithmParameters params)
      throws InvalidKeyException, InvalidAlgorithmParameterException, ExemptionMechanismException;
  protected abstract byte[] engineGenExemptionBlob() throws ExemptionMechanismException;
  protected abstract int engineGenExemptionBlob(byte[] output, int outputOffset) throws ShortBufferException, ExemptionMechanismException;
}
