package a2w.jdk.security.spec;

import java.math.BigInteger;

/** java.security.spec.ECFieldFp */
public class ECFieldFp implements ECField {
  private final BigInteger p;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ECFieldFp(a2w.Hidden hidden) { p = BigInteger.ONE; }
  public ECFieldFp(BigInteger p) {
    if (p.signum() != 1) throw new IllegalArgumentException("p is not positive");
    this.p = p;
  }
  public int getFieldSize() { return p.bitLength(); }
  public BigInteger getP() { return p; }
  public boolean equals(Object obj) { return this == obj || obj instanceof ECFieldFp && p.equals(((ECFieldFp) obj).p); }
  public int hashCode() { return p.hashCode(); }
}
