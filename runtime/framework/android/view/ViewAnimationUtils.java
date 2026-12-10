// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.view;

public final class ViewAnimationUtils {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ViewAnimationUtils(a2w.Hidden hidden) { }
  public static android.animation.Animator createCircularReveal(android.view.View view, int centerX, int centerY, float startRadius, float endRadius) { return a2w.CircularReveal.create(view, centerX, centerY, startRadius, endRadius); }
}
