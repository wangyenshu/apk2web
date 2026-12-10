// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics;

/**
 * Stamps a shape along the path every advance, from the phase: moved to each place, or turned with the path too
 * (morphing is turning here). The stamps are filled, as Skia's 1D effects are.
 */
public class PathDashPathEffect extends PathEffect {
  private final Path mShape;
  private final float mAdvance, mInitialOffset;
  private final Style mStyle;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PathDashPathEffect(a2w.Hidden hidden) { mShape = new Path(); mAdvance = 0; mInitialOffset = 0; mStyle = Style.TRANSLATE; }
  public PathDashPathEffect(Path shape, float advance, float phase, Style style) {
    mShape = new Path(shape);
    mAdvance = advance;
    mStyle = style;
    // Skia's SkPath1DPathEffect: the phase as an offset into the first advance
    if (advance > 0) {
      if (phase < 0) { phase = -phase; if (phase > advance) phase = phase % advance; }
      else { if (phase > advance) phase = phase % advance; phase = advance - phase; }
      if (phase >= advance) phase = 0;
    }
    mInitialOffset = phase;
  }

  @Override Path apply(Path src, boolean[] fill) {
    if (mAdvance <= 0 || mShape.isEmpty()) return null;
    Path out = new Path();
    float[] pos = new float[2], tan = new float[2];
    for (Poly c : polys(src)) {
      float length = c.length();
      for (float d = mInitialOffset; d < length; d += mAdvance) {
        c.posTan(d, pos, tan);
        Matrix m = new Matrix();
        if (mStyle != Style.TRANSLATE) m.setSinCos(tan[1], tan[0]);
        m.postTranslate(pos[0], pos[1]);
        out.addPath(mShape, m);
      }
    }
    fill[0] = true;
    return out;
  }

  public enum Style {
    MORPH, ROTATE, TRANSLATE;
  }
}
