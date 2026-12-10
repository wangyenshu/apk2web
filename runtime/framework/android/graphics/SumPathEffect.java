// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics;

/** Both effects on the path, drawn together. */
public class SumPathEffect extends PathEffect {
  private final PathEffect mFirst, mSecond;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SumPathEffect(a2w.Hidden hidden) { mFirst = null; mSecond = null; }
  public SumPathEffect(PathEffect first, PathEffect second) { mFirst = first; mSecond = second; }

  @Override Path apply(Path src, boolean[] fill) {
    Path a = mFirst == null ? null : mFirst.apply(src, fill);
    Path b = mSecond == null ? null : mSecond.apply(src, fill);
    if (a == null && b == null) return null;
    Path out = new Path(a != null ? a : src);
    out.addPath(b != null ? b : src);
    return out;
  }
}
