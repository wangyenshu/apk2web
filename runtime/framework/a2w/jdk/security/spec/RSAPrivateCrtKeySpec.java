package a2w.jdk.security.spec;

import java.math.BigInteger;

/** java.security.spec.RSAPrivateCrtKeySpec */
public class RSAPrivateCrtKeySpec extends RSAPrivateKeySpec {
  private final BigInteger publicExponent, primeP, primeQ, primeExponentP, primeExponentQ, crtCoefficient;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public RSAPrivateCrtKeySpec(a2w.Hidden hidden) { this(null, null, null, null, null, null, null, null, null); }
  public RSAPrivateCrtKeySpec(BigInteger modulus, BigInteger publicExponent, BigInteger privateExponent, BigInteger primeP, BigInteger primeQ,
      BigInteger primeExponentP, BigInteger primeExponentQ, BigInteger crtCoefficient) {
    this(modulus, publicExponent, privateExponent, primeP, primeQ, primeExponentP, primeExponentQ, crtCoefficient, null);
  }
  public RSAPrivateCrtKeySpec(BigInteger modulus, BigInteger publicExponent, BigInteger privateExponent, BigInteger primeP, BigInteger primeQ,
      BigInteger primeExponentP, BigInteger primeExponentQ, BigInteger crtCoefficient, a2w.jdk.sec.spec.AlgorithmParameterSpec keyParams) {
    super(modulus, privateExponent, keyParams);
    this.publicExponent = publicExponent;
    this.primeP = primeP;
    this.primeQ = primeQ;
    this.primeExponentP = primeExponentP;
    this.primeExponentQ = primeExponentQ;
    this.crtCoefficient = crtCoefficient;
  }
  public BigInteger getPublicExponent() { return publicExponent; }
  public BigInteger getPrimeP() { return primeP; }
  public BigInteger getPrimeQ() { return primeQ; }
  public BigInteger getPrimeExponentP() { return primeExponentP; }
  public BigInteger getPrimeExponentQ() { return primeExponentQ; }
  public BigInteger getCrtCoefficient() { return crtCoefficient; }
}
