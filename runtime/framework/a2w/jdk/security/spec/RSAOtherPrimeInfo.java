package a2w.jdk.security.spec;

import java.math.BigInteger;

/** java.security.spec.RSAOtherPrimeInfo */
public class RSAOtherPrimeInfo {
  private final BigInteger prime, primeExponent, crtCoefficient;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public RSAOtherPrimeInfo(a2w.Hidden hidden) { prime = primeExponent = crtCoefficient = null; }
  public RSAOtherPrimeInfo(BigInteger prime, BigInteger primeExponent, BigInteger crtCoefficient) {
    if (prime == null) throw new NullPointerException("the prime parameter must be non-null");
    if (primeExponent == null) throw new NullPointerException("the primeExponent parameter must be non-null");
    if (crtCoefficient == null) throw new NullPointerException("the crtCoefficient parameter must be non-null");
    this.prime = prime;
    this.primeExponent = primeExponent;
    this.crtCoefficient = crtCoefficient;
  }
  public final BigInteger getPrime() { return prime; }
  public final BigInteger getExponent() { return primeExponent; }
  public final BigInteger getCrtCoefficient() { return crtCoefficient; }
}
