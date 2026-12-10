package a2w;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.View;

/**
 * ViewAnimationUtils.createCircularReveal, in the role of Android's RevealAnimator: the view is clipped to a circle
 * whose radius runs from the start radius to the end one. The clip is set when the animation starts and taken off when
 * it ends or is canceled, before the app's listeners hear of it (they usually hide the view when it shrank to nothing).
 */
public final class CircularReveal {
  private CircularReveal() {}

  public static Animator create(View view, int centerX, int centerY, float startRadius, float endRadius) {
    ValueAnimator a = ValueAnimator.ofFloat(startRadius, endRadius);
    a.addListener(new AnimatorListenerAdapter() {
      @Override public void onAnimationStart(Animator animation) { view.a2w$revealClip(true, centerX, centerY, startRadius); }
      @Override public void onAnimationEnd(Animator animation) { view.a2w$revealClip(false, 0, 0, 0); }
    });
    a.addUpdateListener(an -> view.a2w$revealClip(true, centerX, centerY, (Float) an.getAnimatedValue()));
    return a;
  }
}
