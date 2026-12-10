package a2w.jdk.crypto;

import a2w.jdk.sec.Key;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import a2w.jdk.security.AlgorithmParameters;
import java.security.SecureRandom;

/** javax.crypto.NullCipher: the identity transformation, usable without init. */
public class NullCipher extends Cipher {
  public NullCipher() { super(new Spi(), null, "Null"); }

  static final class Spi extends CipherSpi {
    protected void engineSetMode(String mode) { }
    protected void engineSetPadding(String padding) { }
    protected int engineGetBlockSize() { return 1; }
    protected int engineGetOutputSize(int inputLen) { return inputLen; }
    protected byte[] engineGetIV() { return new byte[8]; }
    protected AlgorithmParameters engineGetParameters() { return null; }
    protected void engineInit(int opmode, Key key, SecureRandom random) { }
    protected void engineInit(int opmode, Key key, AlgorithmParameterSpec params, SecureRandom random) { }
    protected void engineInit(int opmode, Key key, AlgorithmParameters params, SecureRandom random) { }
    protected byte[] engineUpdate(byte[] input, int off, int len) {
      if (input == null) return null;
      byte[] r = new byte[len];
      System.arraycopy(input, off, r, 0, len);
      return r;
    }
    protected int engineUpdate(byte[] input, int off, int len, byte[] output, int outOff) throws ShortBufferException {
      if (input == null) return 0;
      if (output.length - outOff < len) throw new ShortBufferException("output buffer too small");
      System.arraycopy(input, off, output, outOff, len);
      return len;
    }
    protected byte[] engineDoFinal(byte[] input, int off, int len) {
      byte[] r = engineUpdate(input, off, len);
      return r == null ? new byte[0] : r;
    }
    protected int engineDoFinal(byte[] input, int off, int len, byte[] output, int outOff) throws ShortBufferException {
      return engineUpdate(input, off, len, output, outOff);
    }
    protected int engineGetKeySize(Key key) { return 0; }
  }
}
