package a2w.jdk.crypto;

import a2w.jdk.NoSuchAlgorithmException;
import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.Key;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import a2w.jdk.security.AlgorithmParameters;
import java.nio.ByteBuffer;
import java.security.SecureRandom;

/** javax.crypto.CipherSpi */
public abstract class CipherSpi {
  public CipherSpi() {}
  protected abstract void engineSetMode(String mode) throws NoSuchAlgorithmException;
  protected abstract void engineSetPadding(String padding) throws NoSuchPaddingException;
  protected abstract int engineGetBlockSize();
  protected abstract int engineGetOutputSize(int inputLen);
  protected abstract byte[] engineGetIV();
  protected abstract AlgorithmParameters engineGetParameters();
  protected abstract void engineInit(int opmode, Key key, SecureRandom random) throws InvalidKeyException;
  protected abstract void engineInit(int opmode, Key key, AlgorithmParameterSpec params, SecureRandom random)
      throws InvalidKeyException, InvalidAlgorithmParameterException;
  protected abstract void engineInit(int opmode, Key key, AlgorithmParameters params, SecureRandom random)
      throws InvalidKeyException, InvalidAlgorithmParameterException;
  protected abstract byte[] engineUpdate(byte[] input, int inputOffset, int inputLen);
  protected abstract int engineUpdate(byte[] input, int inputOffset, int inputLen, byte[] output, int outputOffset) throws ShortBufferException;
  protected int engineUpdate(ByteBuffer input, ByteBuffer output) throws ShortBufferException {
    if (input == null || output == null) throw new NullPointerException("Input and output buffers must not be null");
    int len = input.remaining();
    if (output.remaining() < engineGetOutputSize(len)) throw new ShortBufferException("Need at least " + engineGetOutputSize(len) + " bytes of space in output buffer");
    byte[] in = new byte[len];
    input.get(in);
    byte[] out = engineUpdate(in, 0, len);
    if (out != null) output.put(out);
    return out == null ? 0 : out.length;
  }
  protected abstract byte[] engineDoFinal(byte[] input, int inputOffset, int inputLen) throws IllegalBlockSizeException, BadPaddingException;
  protected abstract int engineDoFinal(byte[] input, int inputOffset, int inputLen, byte[] output, int outputOffset)
      throws ShortBufferException, IllegalBlockSizeException, BadPaddingException;
  protected int engineDoFinal(ByteBuffer input, ByteBuffer output) throws ShortBufferException, IllegalBlockSizeException, BadPaddingException {
    if (input == null || output == null) throw new NullPointerException("Input and output buffers must not be null");
    int len = input.remaining();
    if (output.remaining() < engineGetOutputSize(len)) throw new ShortBufferException("Need at least " + engineGetOutputSize(len) + " bytes of space in output buffer");
    byte[] in = new byte[len];
    input.get(in);
    byte[] out = engineDoFinal(in, 0, len);
    if (out != null) output.put(out);
    return out == null ? 0 : out.length;
  }
  protected byte[] engineWrap(Key key) throws IllegalBlockSizeException, InvalidKeyException { throw new UnsupportedOperationException(); }
  protected Key engineUnwrap(byte[] wrappedKey, String wrappedKeyAlgorithm, int wrappedKeyType) throws InvalidKeyException, NoSuchAlgorithmException {
    throw new UnsupportedOperationException();
  }
  protected int engineGetKeySize(Key key) throws InvalidKeyException { throw new UnsupportedOperationException(); }
  protected void engineUpdateAAD(byte[] src, int offset, int len) {
    throw new UnsupportedOperationException("The underlying Cipher implementation does not support this method");
  }
  protected void engineUpdateAAD(ByteBuffer src) {
    byte[] b = new byte[src.remaining()];
    src.get(b);
    engineUpdateAAD(b, 0, b.length);
  }
}
