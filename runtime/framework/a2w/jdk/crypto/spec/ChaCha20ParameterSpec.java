package a2w.jdk.crypto.spec;

/** javax.crypto.spec.ChaCha20ParameterSpec */
public final class ChaCha20ParameterSpec implements a2w.jdk.sec.spec.AlgorithmParameterSpec {
  private final byte[] nonce;
  private final int counter;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ChaCha20ParameterSpec(a2w.Hidden hidden) { nonce = new byte[12]; counter = 0; }
  public ChaCha20ParameterSpec(byte[] nonce, int counter) {
    if (nonce == null) throw new NullPointerException("Nonce must be non-null");
    if (nonce.length != 12) throw new IllegalArgumentException("Nonce must be 12-bytes in length");
    this.nonce = nonce.clone();
    this.counter = counter;
  }
  public byte[] getNonce() { return nonce.clone(); }
  public int getCounter() { return counter; }
}
