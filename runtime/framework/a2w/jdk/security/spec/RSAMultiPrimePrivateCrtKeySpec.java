package a2w.jdk.security.spec;

import java.math.BigInteger;

/** java.security.spec.RSAMultiPrimePrivateCrtKeySpec */
public class RSAMultiPrimePrivateCrtKeySpec extends RSAPrivateKeySpec {
  private final BigInteger publicExponent, primeP, primeQ, primeExponentP, primeExponentQ, crtCoefficient;
  private final RSAOtherPrimeInfo[] otherPrimeInfo;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public RSAMultiPrimePrivateCrtKeySpec(a2w.Hidden hidden) {
    super(null, null);
    publicExponent = primeP = primeQ = primeExponentP = primeExponentQ = crtCoefficient = null;
    otherPrimeInfo = null;
  }
  public RSAMultiPrimePrivateCrtKeySpec(BigInteger modulus, BigInteger publicExponent, BigInteger privateExponent, BigInteger primeP,
      BigInteger primeQ, BigInteger primeExponentP, BigInteger primeExponentQ, BigInteger crtCoefficient, RSAOtherPrimeInfo[] otherPrimeInfo) {
    this(modulus, publicExponent, privateExponent, primeP, primeQ, primeExponentP, primeExponentQ, crtCoefficient, otherPrimeInfo, null);
  }
  public RSAMultiPrimePrivateCrtKeySpec(BigInteger modulus, BigInteger publicExponent, BigInteger privateExponent, BigInteger primeP,
      BigInteger primeQ, BigInteger primeExponentP, BigInteger primeExponentQ, BigInteger crtCoefficient, RSAOtherPrimeInfo[] otherPrimeInfo,
      a2w.jdk.sec.spec.AlgorithmParameterSpec keyParams) {
    super(modulus, privateExponent, keyParams);
    if (modulus == null) throw new NullPointerException("the modulus parameter must be non-null");
    if (publicExponent == null) throw new NullPointerException("the publicExponent parameter must be non-null");
    if (privateExponent == null) throw new NullPointerException("the privateExponent parameter must be non-null");
    if (primeP == null) throw new NullPointerException("the primeP parameter must be non-null");
    if (primeQ == null) throw new NullPointerException("the primeQ parameter must be non-null");
    if (primeExponentP == null) throw new NullPointerException("the primeExponentP parameter must be non-null");
    if (primeExponentQ == null) throw new NullPointerException("the primeExponentQ parameter must be non-null");
    if (crtCoefficient == null) throw new NullPointerException("the crtCoefficient parameter must be non-null");
    this.publicExponent = publicExponent;
    this.primeP = primeP;
    this.primeQ = primeQ;
    this.primeExponentP = primeExponentP;
    this.primeExponentQ = primeExponentQ;
    this.crtCoefficient = crtCoefficient;
    if (otherPrimeInfo == null) {
      this.otherPrimeInfo = null;
    } else if (otherPrimeInfo.length == 0) {
      throw new IllegalArgumentException("the otherPrimeInfo parameter must not be empty");
    } else {
      this.otherPrimeInfo = otherPrimeInfo.clone();
    }
  }
  public BigInteger getPublicExponent() { return publicExponent; }
  public BigInteger getPrimeP() { return primeP; }
  public BigInteger getPrimeQ() { return primeQ; }
  public BigInteger getPrimeExponentP() { return primeExponentP; }
  public BigInteger getPrimeExponentQ() { return primeExponentQ; }
  public BigInteger getCrtCoefficient() { return crtCoefficient; }
  public RSAOtherPrimeInfo[] getOtherPrimeInfo() { return otherPrimeInfo == null ? null : otherPrimeInfo.clone(); }
}
