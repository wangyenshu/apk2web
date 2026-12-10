package a2w.jdk.security.spec;

import java.math.BigInteger;
import java.util.Arrays;

/** java.security.spec.ECFieldF2m: a characteristic-2 field, with a normal or a polynomial (trinomial/pentanomial) basis. */
public class ECFieldF2m implements ECField {
  private final int m;
  private final int[] ks;
  private final BigInteger rp;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ECFieldF2m(a2w.Hidden hidden) { m = 0; ks = null; rp = null; }
  public ECFieldF2m(int m) {
    if (m <= 0) throw new IllegalArgumentException("m is not positive");
    this.m = m;
    this.ks = null;
    this.rp = null;
  }
  public ECFieldF2m(int m, BigInteger rp) {
    this.m = m;
    this.rp = rp;
    if (m <= 0) throw new IllegalArgumentException("m is not positive");
    int bitCount = rp.bitCount();
    if (!rp.testBit(0) || !rp.testBit(m) || (bitCount != 3 && bitCount != 5)) throw new IllegalArgumentException("rp does not represent a valid reduction polynomial");
    BigInteger temp = rp.clearBit(0).clearBit(m);
    ks = new int[bitCount - 2];
    for (int i = ks.length - 1; i >= 0; i--) {
      int index = temp.getLowestSetBit();
      ks[i] = index;
      temp = temp.clearBit(index);
    }
  }
  public ECFieldF2m(int m, int[] ks) {
    this.m = m;
    this.ks = ks.clone();
    if (m <= 0) throw new IllegalArgumentException("m is not positive");
    if (this.ks.length != 1 && this.ks.length != 3) throw new IllegalArgumentException("length of ks is neither 1 nor 3");
    for (int i = 0; i < this.ks.length; i++) {
      if (this.ks[i] < 1 || this.ks[i] > m - 1) throw new IllegalArgumentException("ks[" + i + "] is out of range");
      if (i != 0 && this.ks[i] >= this.ks[i - 1]) throw new IllegalArgumentException("values in ks are not in descending order");
    }
    BigInteger r = BigInteger.ONE.setBit(m);
    for (int k : this.ks) r = r.setBit(k);
    rp = r;
  }
  public int getFieldSize() { return m; }
  public int getM() { return m; }
  public BigInteger getReductionPolynomial() { return rp; }
  public int[] getMidTermsOfReductionPolynomial() { return ks == null ? null : ks.clone(); }
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if (!(obj instanceof ECFieldF2m)) return false;
    ECFieldF2m o = (ECFieldF2m) obj;
    return m == o.m && Arrays.equals(ks, o.ks);
  }
  public int hashCode() { return m << 5 + (rp == null ? 0 : rp.hashCode()); }
}
