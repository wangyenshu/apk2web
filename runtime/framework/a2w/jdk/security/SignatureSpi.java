package a2w.jdk.security;

import a2w.jdk.sec.InvalidAlgorithmParameterException;
import a2w.jdk.sec.InvalidKeyException;
import a2w.jdk.sec.spec.AlgorithmParameterSpec;
import java.nio.ByteBuffer;
import java.security.SecureRandom;

/** java.security.SignatureSpi */
public abstract class SignatureSpi {
  protected SecureRandom appRandom;
  public SignatureSpi() {}
  protected abstract void engineInitVerify(PublicKey publicKey) throws InvalidKeyException;
  protected abstract void engineInitSign(PrivateKey privateKey) throws InvalidKeyException;
  protected void engineInitSign(PrivateKey privateKey, SecureRandom random) throws InvalidKeyException {
    appRandom = random;
    engineInitSign(privateKey);
  }
  protected abstract void engineUpdate(byte b) throws SignatureException;
  protected abstract void engineUpdate(byte[] b, int off, int len) throws SignatureException;
  protected void engineUpdate(ByteBuffer input) {
    if (!input.hasRemaining()) return;
    byte[] b = new byte[input.remaining()];
    input.get(b);
    try {
      engineUpdate(b, 0, b.length);
    } catch (SignatureException e) {
      throw new a2w.jdk.security.ProviderException("update() failed", e);
    }
  }
  protected abstract byte[] engineSign() throws SignatureException;
  protected int engineSign(byte[] outbuf, int offset, int len) throws SignatureException {
    byte[] sig = engineSign();
    if (len < sig.length) throw new SignatureException("partial signatures not returned");
    if (outbuf.length - offset < sig.length) throw new SignatureException("insufficient space in the output buffer to store the signature");
    System.arraycopy(sig, 0, outbuf, offset, sig.length);
    return sig.length;
  }
  protected abstract boolean engineVerify(byte[] sigBytes) throws SignatureException;
  protected boolean engineVerify(byte[] sigBytes, int offset, int length) throws SignatureException {
    byte[] s = new byte[length];
    System.arraycopy(sigBytes, offset, s, 0, length);
    return engineVerify(s);
  }
  @Deprecated protected abstract void engineSetParameter(String param, Object value) throws a2w.jdk.security.InvalidParameterException;
  protected void engineSetParameter(AlgorithmParameterSpec params) throws InvalidAlgorithmParameterException {
    throw new UnsupportedOperationException();
  }
  protected AlgorithmParameters engineGetParameters() { throw new UnsupportedOperationException(); }
  @Deprecated protected abstract Object engineGetParameter(String param) throws a2w.jdk.security.InvalidParameterException;
  public Object clone() throws CloneNotSupportedException {
    if (this instanceof Cloneable) return super.clone();
    throw new CloneNotSupportedException();
  }
}
