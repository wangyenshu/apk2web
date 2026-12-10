package a2w.jdk.security.spec;

import java.math.BigInteger;

/** java.security.spec.RSAKeyGenParameterSpec */
public class RSAKeyGenParameterSpec implements a2w.jdk.sec.spec.AlgorithmParameterSpec {
  public static final BigInteger F0 = BigInteger.valueOf(3);
  public static final BigInteger F4 = BigInteger.valueOf(65537);
  private final int keysize;
  private final BigInteger publicExponent;
  private final a2w.jdk.sec.spec.AlgorithmParameterSpec keyParams;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public RSAKeyGenParameterSpec(a2w.Hidden hidden) { this(2048, F4); }
  public RSAKeyGenParameterSpec(int keysize, BigInteger publicExponent) { this(keysize, publicExponent, null); }
  public RSAKeyGenParameterSpec(int keysize, BigInteger publicExponent, a2w.jdk.sec.spec.AlgorithmParameterSpec keyParams) {
    this.keysize = keysize; this.publicExponent = publicExponent; this.keyParams = keyParams;
  }
  public int getKeysize() { return keysize; }
  public BigInteger getPublicExponent() { return publicExponent; }
  public a2w.jdk.sec.spec.AlgorithmParameterSpec getKeyParams() { return keyParams; }
}
