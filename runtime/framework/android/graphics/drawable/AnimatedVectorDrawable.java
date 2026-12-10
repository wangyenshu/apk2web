package android.graphics.drawable;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.graphics.*;
import java.util.ArrayList;

/**
 * A vector drawable whose named groups, paths and root are animated by property animators (rotation, path morphs,
 * trims, colors, alpha), together as one animator set on the UI thread, as AOSP's VectorDrawableAnimatorUI runs them.
 */
public class AnimatedVectorDrawable extends Drawable implements Animatable2 {
  Drawable mVector;
  /** the targets' names and their animators, as inflated (bound to a mutated copy of the vector when they start) */
  final ArrayList<String> mTargetNames = new ArrayList<>();
  final ArrayList<Animator> mTargetAnimators = new ArrayList<>();
  private AnimatorSet mSet;
  private boolean mStarted;
  private final ArrayList<Animatable2.AnimationCallback> mCallbacks = new ArrayList<>();
  private final ValueAnimator.AnimatorUpdateListener mInvalidator = a -> invalidateSelf();
  private final Callback mVectorCallback = new Callback() {
    @Override public void invalidateDrawable(Drawable who) { invalidateSelf(); }
    @Override public void scheduleDrawable(Drawable who, Runnable what, long when) { scheduleSelf(what, when); }
    @Override public void unscheduleDrawable(Drawable who, Runnable what) { unscheduleSelf(what); }
  };

  public AnimatedVectorDrawable() { this(null); }
  public AnimatedVectorDrawable(Drawable vector) {
    mVector = vector == null ? null : vector.mutate();
    if (mVector != null) mVector.setCallback(mVectorCallback);
  }
  /** (a2w) a target's animator, from the <target> elements */
  public void addTarget(String name, Animator animator) {
    mTargetNames.add(name);
    mTargetAnimators.add(animator);
    mSet = null;
  }
  public Drawable getVector() { return mVector; }

  private AnimatorSet set() {
    if (mSet == null) {
      AnimatorSet set = new AnimatorSet();
      ArrayList<Animator> all = new ArrayList<>();
      for (int i = 0; i < mTargetAnimators.size(); i++) {
        Object target = mVector instanceof VectorDrawable ? ((VectorDrawable) mVector).getTargetByName(mTargetNames.get(i)) : null;
        if (target == null) {
          android.util.Log.w("AnimatedVectorDrawable", "Target with the name \"" + mTargetNames.get(i) + "\" cannot be found in the VectorDrawable to be animated.");
          continue;
        }
        Animator a = mTargetAnimators.get(i).clone();
        a.setTarget(target);
        invalidateOnUpdate(a);
        all.add(a);
      }
      set.playTogether(all);
      set.addListener(new AnimatorListenerAdapter() {
        @Override public void onAnimationStart(Animator animation) {
          for (Animatable2.AnimationCallback cb : new ArrayList<>(mCallbacks)) cb.onAnimationStart(AnimatedVectorDrawable.this);
        }
        @Override public void onAnimationEnd(Animator animation) {
          invalidateSelf();
          for (Animatable2.AnimationCallback cb : new ArrayList<>(mCallbacks)) cb.onAnimationEnd(AnimatedVectorDrawable.this);
        }
      });
      mSet = set;
    }
    return mSet;
  }
  private void invalidateOnUpdate(Animator a) {
    if (a instanceof ValueAnimator) ((ValueAnimator) a).addUpdateListener(mInvalidator);
    else if (a instanceof AnimatorSet) for (Animator c : ((AnimatorSet) a).getChildAnimations()) invalidateOnUpdate(c);
  }

  @Override public void draw(Canvas c) {
    if (mVector != null) { mVector.setBounds(getBounds()); mVector.draw(c); }
    if (mSet != null && mSet.isStarted()) invalidateSelf();
  }
  @Override public void start() {
    AnimatorSet set = set();
    if (set.isStarted()) return;
    mStarted = true;
    set.start();
    invalidateSelf();
  }
  /** ends the animation at its end values */
  @Override public void stop() { if (mSet != null) mSet.end(); }
  @Override public boolean isRunning() { return mSet != null && mSet.isRunning(); }
  /** back to the start values (the animation is not running) */
  public void reset() {
    AnimatorSet set = set();
    set.start();
    set.cancel();
    invalidateSelf();
  }
  public boolean canReverse() { return set().canReverse(); }
  public void reverse() {
    AnimatorSet set = set();
    if (!set.canReverse()) {
      android.util.Log.w("AnimatedVectorDrawable", "AnimatedVectorDrawable can't reverse()");
      return;
    }
    set.reverse();
    invalidateSelf();
  }
  @Override public void registerAnimationCallback(Animatable2.AnimationCallback cb) { if (cb != null && !mCallbacks.contains(cb)) mCallbacks.add(cb); }
  @Override public boolean unregisterAnimationCallback(Animatable2.AnimationCallback cb) { return mCallbacks.remove(cb); }
  @Override public void clearAnimationCallbacks() { mCallbacks.clear(); }

  @Override public void setAlpha(int a) { if (mVector != null) mVector.setAlpha(a); }
  @Override public int getAlpha() { return mVector != null ? mVector.getAlpha() : 255; }
  @Override public void setColorFilter(ColorFilter cf) { if (mVector != null) mVector.setColorFilter(cf); }
  @Override public ColorFilter getColorFilter() { return mVector != null ? mVector.getColorFilter() : null; }
  @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
  @Override public int getIntrinsicWidth() { return mVector != null ? mVector.getIntrinsicWidth() : -1; }
  @Override public int getIntrinsicHeight() { return mVector != null ? mVector.getIntrinsicHeight() : -1; }
  @Override public void setTintList(android.content.res.ColorStateList t) { if (mVector != null) mVector.setTintList(t); }
  @Override public void setTintMode(PorterDuff.Mode m) { if (mVector != null) mVector.setTintMode(m); }
  @Override public void setHotspot(float x, float y) { if (mVector != null) mVector.setHotspot(x, y); }
  @Override public void setHotspotBounds(int left, int top, int right, int bottom) { if (mVector != null) mVector.setHotspotBounds(left, top, right, bottom); }
  @Override public boolean isStateful() { return mVector != null && mVector.isStateful(); }
  @Override protected boolean onStateChange(int[] s) { return mVector != null && mVector.setState(s); }
  @Override protected boolean onLevelChange(int level) { return mVector != null && mVector.setLevel(level); }
  @Override protected void onBoundsChange(Rect bounds) { if (mVector != null) mVector.setBounds(bounds); }
  @Override public boolean canApplyTheme() { return mVector != null && mVector.canApplyTheme(); }
  @Override public void applyTheme(android.content.res.Resources.Theme t) { if (mVector != null) mVector.applyTheme(t); }
  @Override public boolean setVisible(boolean visible, boolean restart) {
    if (mSet != null && mSet.isStarted()) {
      if (visible) mSet.resume(); else mSet.pause();
    }
    if (mVector != null) mVector.setVisible(visible, restart);
    return super.setVisible(visible, restart);
  }
  /** the vector is already this drawable's own (animations change only it) */
  @Override public Drawable mutate() { return this; }
  @Override public ConstantState getConstantState() {
    final Drawable v = mVector;
    final ArrayList<String> names = new ArrayList<>(mTargetNames);
    final ArrayList<Animator> animators = new ArrayList<>(mTargetAnimators);
    return new ConstantState() {
      @Override public Drawable newDrawable() {
        ConstantState cs = v == null ? null : v.getConstantState();
        AnimatedVectorDrawable d = new AnimatedVectorDrawable(cs != null ? cs.newDrawable() : v);
        for (int i = 0; i < names.size(); i++) d.addTarget(names.get(i), animators.get(i));
        return d;
      }
      @Override public int getChangingConfigurations() { return 0; }
    };
  }
}
