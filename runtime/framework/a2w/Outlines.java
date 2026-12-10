package a2w;

import android.graphics.Outline;
import android.graphics.Path;
import android.graphics.RectF;

/** Outlines as clip paths: a view's or a render node's clip to its outline. */
public final class Outlines {
  private Outlines() {}

  /** the outline's shape, or null when it has none */
  public static Path path(Outline o) {
    if (o == null) return null;
    if (o.mMode == Outline.MODE_PATH && o.mPath != null) return new Path(o.mPath);
    if (o.mMode != Outline.MODE_ROUND_RECT) return null;
    Path p = new Path();
    float r = Float.isInfinite(o.mRadius) || o.mRadius < 0 ? 0 : o.mRadius;
    if (r == 0) p.addRect(new RectF(o.mRect), Path.Direction.CW);
    else p.addRoundRect(new RectF(o.mRect), r, r, Path.Direction.CW);
    return p;
  }
}
