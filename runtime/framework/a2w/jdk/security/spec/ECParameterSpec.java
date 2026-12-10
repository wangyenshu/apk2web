package a2w.jdk.security.spec;

import java.math.BigInteger;

/** java.security.spec.ECParameterSpec */
public class ECParameterSpec implements a2w.jdk.sec.spec.AlgorithmParameterSpec {
  private final EllipticCurve curve;
  private final ECPoint g;
  private final BigInteger n;
  private final int h;
  /** the named curve's name when the runtime made it (Android's ECParameterSpec.getCurveName is hidden) */
  private String curveName;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ECParameterSpec(a2w.Hidden hidden) { curve = null; g = null; n = null; h = 0; }
  public ECParameterSpec(EllipticCurve curve, ECPoint g, BigInteger n, int h) {
    if (curve == null) throw new NullPointerException("curve is null");
    if (g == null) throw new NullPointerException("g is null");
    if (n == null) throw new NullPointerException("n is null");
    if (n.signum() != 1) throw new IllegalArgumentException("n is not positive");
    if (h <= 0) throw new IllegalArgumentException("h is not positive");
    this.curve = curve; this.g = g; this.n = n; this.h = h;
  }
  public EllipticCurve getCurve() { return curve; }
  public ECPoint getGenerator() { return g; }
  public BigInteger getOrder() { return n; }
  public int getCofactor() { return h; }
  /** @hide */
  public void setCurveName(String curveName) { this.curveName = curveName; }
  /** @hide */
  public String getCurveName() { return curveName; }
}
