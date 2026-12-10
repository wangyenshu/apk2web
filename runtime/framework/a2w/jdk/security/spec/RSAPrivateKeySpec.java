package a2w.jdk.security.spec;

import java.math.BigInteger;

/** java.security.spec.RSAPrivateKeySpec */
public class RSAPrivateKeySpec implements a2w.jdk.sec.spec.KeySpec {
  private final BigInteger modulus, privateExponent;
  private final a2w.jdk.sec.spec.AlgorithmParameterSpec params;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public RSAPrivateKeySpec(a2w.Hidden hidden) { this(null, null, null); }
  public RSAPrivateKeySpec(BigInteger modulus, BigInteger privateExponent) { this(modulus, privateExponent, null); }
  public RSAPrivateKeySpec(BigInteger modulus, BigInteger privateExponent, a2w.jdk.sec.spec.AlgorithmParameterSpec params) {
    this.modulus = modulus;
    this.privateExponent = privateExponent;
    this.params = params;
  }
  public BigInteger getModulus() { return modulus; }
  public BigInteger getPrivateExponent() { return privateExponent; }
  public a2w.jdk.sec.spec.AlgorithmParameterSpec getParams() { return params; }
}
