package android.graphics;

/**
 * A path effect: Canvas and Paint.getFillPath apply it to the geometry, as Skia does (a plain DashPathEffect goes to the
 * page's canvas as a line dash instead).
 */
public class PathEffect {
  /** the effect on a path, or null when it changes nothing; fill[0] is set when the result is filled (Skia's 1D effects) */
  Path apply(Path src, boolean[] fill) { return null; }
  /** whether drawing must apply it to the geometry */
  boolean geometric() { return true; }

  // ---- polylines (a path's flattened contours) for the effects

  /** a contour as points, a closed one ending at its first point again, with the distance to each point */
  static final class Poly {
    final float[] p;
    final float[] cum;
    final int count;
    final boolean closed;
    Poly(Path.Contour c) {
      int k = c.n / 2;
      closed = c.closed && k > 1;
      count = closed ? k + 1 : k;
      p = new float[count * 2];
      System.arraycopy(c.p, 0, p, 0, k * 2);
      if (closed) { p[k * 2] = c.p[0]; p[k * 2 + 1] = c.p[1]; }
      cum = new float[count];
      for (int i = 1; i < count; i++) cum[i] = cum[i - 1] + (float) Math.hypot(p[2 * i] - p[2 * i - 2], p[2 * i + 1] - p[2 * i - 1]);
    }
    float length() { return count == 0 ? 0 : cum[count - 1]; }
    /** the point at a distance (clamped), and the unit tangent there */
    void posTan(float d, float[] pos, float[] tan) {
      if (count == 1) { pos[0] = p[0]; pos[1] = p[1]; if (tan != null) { tan[0] = 1; tan[1] = 0; } return; }
      d = Math.max(0, Math.min(d, length()));
      int i = 1;
      while (i < count - 1 && cum[i] < d) i++;
      float seg = cum[i] - cum[i - 1], t = seg > 0 ? (d - cum[i - 1]) / seg : 0;
      float dx = p[2 * i] - p[2 * i - 2], dy = p[2 * i + 1] - p[2 * i - 1];
      pos[0] = p[2 * i - 2] + dx * t;
      pos[1] = p[2 * i - 1] + dy * t;
      if (tan != null) {
        float l = (float) Math.hypot(dx, dy);
        tan[0] = l > 0 ? dx / l : 1;
        tan[1] = l > 0 ? dy / l : 0;
      }
    }
    /** the part between two distances, as a new subpath */
    void segment(float d0, float d1, Path out) {
      d0 = Math.max(0, d0);
      d1 = Math.min(length(), d1);
      if (d1 <= d0) return;
      float[] a = new float[2];
      posTan(d0, a, null);
      out.moveTo(a[0], a[1]);
      for (int i = 1; i < count; i++) if (cum[i] > d0 && cum[i] < d1) out.lineTo(p[2 * i], p[2 * i + 1]);
      posTan(d1, a, null);
      out.lineTo(a[0], a[1]);
    }
  }

  static java.util.List<Poly> polys(Path src) {
    java.util.ArrayList<Poly> l = new java.util.ArrayList<>();
    for (Path.Contour c : src.contours(0.25f)) if (c.n >= 2) l.add(new Poly(c));
    return l;
  }
}
