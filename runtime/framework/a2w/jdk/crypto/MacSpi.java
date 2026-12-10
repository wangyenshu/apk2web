package a2w.jdk.crypto;

import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.Key;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import java.nio.ByteBuffer;

/** javax.crypto.MacSpi */
public abstract class MacSpi {
  public MacSpi() {}
  protected abstract int engineGetMacLength();
  protected abstract void engineInit(Key key, AlgorithmParameterSpec params) throws InvalidKeyException, InvalidAlgorithmParameterException;
  protected abstract void engineUpdate(byte input);
  protected abstract void engineUpdate(byte[] input, int offset, int len);
  protected void engineUpdate(ByteBuffer input) {
    byte[] b = new byte[input.remaining()];
    input.get(b);
    engineUpdate(b, 0, b.length);
  }
  protected abstract byte[] engineDoFinal();
  protected abstract void engineReset();
  public Object clone() throws CloneNotSupportedException {
    if (this instanceof Cloneable) return super.clone();
    throw new CloneNotSupportedException();
  }
}
