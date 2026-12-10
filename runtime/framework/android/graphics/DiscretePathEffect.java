// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics;

/**
 * Chops the path into segments of about the given length and moves each joint off the path by up to the deviation,
 * as Skia's effect does (its generator, seeded by the contour's length).
 */
public class DiscretePathEffect extends PathEffect {
  private final float mSegmentLength, mDeviation;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DiscretePathEffect(a2w.Hidden hidden) { mSegmentLength = 0; mDeviation = 0; }
  public DiscretePathEffect(float segmentLength, float deviation) { mSegmentLength = segmentLength; mDeviation = deviation; }

  @Override Path apply(Path src, boolean[] fill) {
    if (mSegmentLength <= 0) return null;
    Path out = new Path();
    float[] pos = new float[2], tan = new float[2];
    for (Poly c : polys(src)) {
      float length = c.length();
      int seed = Math.round(length);
      if (mSegmentLength * 2 > length) { c.segment(0, length, out); continue; }
      int n = Math.min(Math.round(length / mSegmentLength), 100000);
      float delta = length / n, distance = 0;
      if (c.closed) { n -= 1; distance += delta / 2; }
      int[] rnd = {seed};
      c.posTan(distance, pos, tan);
      // each joint moves along the tangent turned counterclockwise
      float s0 = next(rnd) * mDeviation;
      out.moveTo(pos[0] + tan[1] * s0, pos[1] - tan[0] * s0);
      while (--n >= 0) {
        distance += delta;
        c.posTan(distance, pos, tan);
        float s = next(rnd) * mDeviation;
        out.lineTo(pos[0] + tan[1] * s, pos[1] - tan[0] * s);
      }
      if (c.closed) out.close();
    }
    return out;
  }

  /** Skia's LCG: a signed 16.16 value in [-1, 1) */
  private static float next(int[] seed) {
    seed[0] = seed[0] * 1664525 + 1013904223;
    return (seed[0] >> 15) / 65536f;
  }
}
