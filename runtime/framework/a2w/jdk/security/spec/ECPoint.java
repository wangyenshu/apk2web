package a2w.jdk.security.spec;

import java.math.BigInteger;

/** java.security.spec.ECPoint: affine coordinates, or the point at infinity */
public class ECPoint {
  public static final ECPoint POINT_INFINITY = new ECPoint();
  private final BigInteger x, y;
  private ECPoint() { x = null; y = null; }
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ECPoint(a2w.Hidden hidden) { this(); }
  public ECPoint(BigInteger x, BigInteger y) {
    if (x == null || y == null) throw new NullPointerException("affine coordinate x or y is null");
    this.x = x; this.y = y;
  }
  public BigInteger getAffineX() { return x; }
  public BigInteger getAffineY() { return y; }
  public boolean equals(Object obj) {
    if (this == obj) return true;
    if (this == POINT_INFINITY || !(obj instanceof ECPoint)) return false;
    ECPoint p = (ECPoint) obj;
    return p != POINT_INFINITY && x.equals(p.x) && y.equals(p.y);
  }
  public int hashCode() { return this == POINT_INFINITY ? 0 : x.hashCode() << 5 + y.hashCode(); }
}
