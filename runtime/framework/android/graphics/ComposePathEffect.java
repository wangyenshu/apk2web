// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics;

/** The inner effect, then the outer one on its result. */
public class ComposePathEffect extends PathEffect {
  private final PathEffect mOuter, mInner;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ComposePathEffect(a2w.Hidden hidden) { mOuter = null; mInner = null; }
  public ComposePathEffect(PathEffect outerpe, PathEffect innerpe) { mOuter = outerpe; mInner = innerpe; }

  @Override Path apply(Path src, boolean[] fill) {
    Path a = mInner == null ? null : mInner.apply(src, fill);
    Path b = mOuter == null ? null : mOuter.apply(a != null ? a : src, fill);
    return b != null ? b : a;
  }
}
