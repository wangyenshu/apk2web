// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics;

/** Rounds the corners between segments by up to the radius, with a quadratic through the corner (Skia's effect). */
public class CornerPathEffect extends PathEffect {
  private final float mRadius;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CornerPathEffect(a2w.Hidden hidden) { mRadius = 0; }
  public CornerPathEffect(float radius) { mRadius = radius; }

  @Override Path apply(Path src, boolean[] fill) {
    if (mRadius <= 0) return null;
    Path out = new Path();
    for (Poly c : polys(src)) {
      // the points without the closing repeat
      int k = c.closed ? c.count - 1 : c.count;
      if (k < 2) continue;
      float[] p = c.p;
      if (!c.closed) {
        out.moveTo(p[0], p[1]);
        for (int i = 1; i < k - 1; i++) corner(out, p, i - 1, i, i + 1, false);
        out.lineTo(p[2 * (k - 1)], p[2 * (k - 1) + 1]);
      } else {
        // start halfway into the first segment's rounding and go round every corner
        for (int i = 0; i < k; i++) corner(out, p, (i - 1 + k) % k, i, (i + 1) % k, i == 0);
        out.close();
      }
    }
    return out;
  }

  private void corner(Path out, float[] p, int a, int b, int c, boolean first) {
    float bx = p[2 * b], by = p[2 * b + 1];
    float ax = p[2 * a] - bx, ay = p[2 * a + 1] - by, cx = p[2 * c] - bx, cy = p[2 * c + 1] - by;
    float la = (float) Math.hypot(ax, ay), lc = (float) Math.hypot(cx, cy);
    float sa = la > 0 ? Math.min(mRadius, la / 2) / la : 0, sc = lc > 0 ? Math.min(mRadius, lc / 2) / lc : 0;
    float x0 = bx + ax * sa, y0 = by + ay * sa, x1 = bx + cx * sc, y1 = by + cy * sc;
    if (first) out.moveTo(x0, y0); else out.lineTo(x0, y0);
    out.quadTo(bx, by, x1, y1);
  }
}
