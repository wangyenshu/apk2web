// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.view;

public final class WindowInsetsAnimation {
  /** (state of the property alpha, not part of the API) */ public float a2w$alpha;
  /** (state of the property durationMillis, not part of the API) */ public long a2w$durationMillis;
  /** (state of the property fraction, not part of the API) */ public float a2w$fraction;
  /** (state of the property interpolator, not part of the API) */ public android.view.animation.Interpolator a2w$interpolator;
  /** (state of the property typeMask, not part of the API) */ public int a2w$typeMask;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public WindowInsetsAnimation(a2w.Hidden hidden) { }
  @a2w.Derived public WindowInsetsAnimation(int typeMask, android.view.animation.Interpolator interpolator, long durationMillis) { this((a2w.Hidden) null); this.a2w$typeMask = typeMask; this.a2w$interpolator = interpolator; this.a2w$durationMillis = durationMillis; }
  @a2w.Derived public float getAlpha() { return this.a2w$alpha; }
  @a2w.Derived public long getDurationMillis() { return this.a2w$durationMillis; }
  @a2w.Derived public float getFraction() { return this.a2w$fraction; }
  public float getInterpolatedFraction() { return a2w$interpolator != null ? a2w$interpolator.getInterpolation(a2w$fraction) : a2w$fraction; }
  @a2w.Derived public android.view.animation.Interpolator getInterpolator() { return this.a2w$interpolator; }
  @a2w.Derived public int getTypeMask() { return this.a2w$typeMask; }
  @a2w.Derived public void setAlpha(float alpha) { this.a2w$alpha = alpha; }
  @a2w.Derived public void setFraction(float fraction) { this.a2w$fraction = fraction; }

    public static final class Bounds {
    /** (state of the property lowerBound, not part of the API) */ public android.graphics.Insets a2w$lowerBound;
    /** (state of the property upperBound, not part of the API) */ public android.graphics.Insets a2w$upperBound;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Bounds(a2w.Hidden hidden) { }
    private static android.graphics.Insets shrink(android.graphics.Insets i, android.graphics.Insets by) {
      return android.graphics.Insets.of(Math.max(0, i.left - by.left), Math.max(0, i.top - by.top), Math.max(0, i.right - by.right), Math.max(0, i.bottom - by.bottom));
    }
    @a2w.Derived public Bounds(android.graphics.Insets lowerBound, android.graphics.Insets upperBound) { this((a2w.Hidden) null); this.a2w$lowerBound = lowerBound; this.a2w$upperBound = upperBound; }
    @a2w.Derived public android.graphics.Insets getLowerBound() { return this.a2w$lowerBound; }
    @a2w.Derived public android.graphics.Insets getUpperBound() { return this.a2w$upperBound; }
    public android.view.WindowInsetsAnimation.Bounds inset(android.graphics.Insets insets) { return new Bounds(shrink(a2w$lowerBound, insets), shrink(a2w$upperBound, insets)); }
    @a2w.Derived public java.lang.String toString() { return "WindowInsetsAnimation.Bounds{" + "lowerBound=" + java.lang.String.valueOf(a2w$lowerBound) + ", upperBound=" + java.lang.String.valueOf(a2w$upperBound) + "}"; }
  }

    public static abstract class Callback {
    public static final int DISPATCH_MODE_CONTINUE_ON_SUBTREE = 1;
    public static final int DISPATCH_MODE_STOP = 0;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Callback(a2w.Hidden hidden) { }
    private int mDispatchMode;
    public Callback(int dispatchMode) { this((a2w.Hidden) null); mDispatchMode = dispatchMode; }
    public final int getDispatchMode() { return mDispatchMode; }
    public void onEnd(android.view.WindowInsetsAnimation animation) { }
    public void onPrepare(android.view.WindowInsetsAnimation animation) { }
    public abstract android.view.WindowInsets onProgress(android.view.WindowInsets p0, java.util.List<android.view.WindowInsetsAnimation> p1);
    public android.view.WindowInsetsAnimation.Bounds onStart(android.view.WindowInsetsAnimation animation, android.view.WindowInsetsAnimation.Bounds bounds) { return bounds; }
  }
}
