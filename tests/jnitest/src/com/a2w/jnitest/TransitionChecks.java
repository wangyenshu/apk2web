package com.a2w.jnitest;

import android.animation.Keyframe;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.transition.ChangeBounds;
import android.transition.Fade;
import android.transition.Transition;
import android.transition.TransitionInflater;
import android.transition.TransitionManager;
import android.transition.TransitionSet;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/** Property animation keyframes and paths, view overlays, and android.transition (inflated, and a delayed transition). */
final class TransitionChecks {
  private TransitionChecks() {}

  static void animators(MainActivity t) {
    try {
      View v = new View(t);
      Path path = new Path();
      path.moveTo(0, 0);
      path.lineTo(100, 50);
      ObjectAnimator a = ObjectAnimator.ofFloat(v, "translationX", "translationY", path);
      a.setInterpolator(null);
      a.setCurrentFraction(0.5f);
      boolean onPath = Math.abs(v.getTranslationX() - 50) < 1 && Math.abs(v.getTranslationY() - 25) < 1;
      ObjectAnimator k = ObjectAnimator.ofPropertyValuesHolder(v, PropertyValuesHolder.ofKeyframe(View.ALPHA,
          Keyframe.ofFloat(0f, 0f), Keyframe.ofFloat(0.25f, 1f), Keyframe.ofFloat(1f, 0f)));
      k.setInterpolator(null);
      k.setCurrentFraction(0.25f);
      float a1 = v.getAlpha();
      k.setCurrentFraction(0.625f);
      float a2 = v.getAlpha();
      boolean keyframes = Math.abs(a1 - 1) < 1e-4 && Math.abs(a2 - 0.5f) < 1e-4;
      Transition inflated = TransitionInflater.from(t).inflateTransition(R.transition.test);
      boolean xml = inflated instanceof TransitionSet && ((TransitionSet) inflated).getTransitionCount() == 2
          && ((TransitionSet) inflated).getOrdering() == TransitionSet.ORDERING_SEQUENTIAL && inflated.getDuration() == 120
          && ((TransitionSet) inflated).getTransitionAt(0) instanceof Fade && ((Fade) ((TransitionSet) inflated).getTransitionAt(0)).getMode() == Fade.OUT
          && ((TransitionSet) inflated).getTransitionAt(1).getTargetIds().contains(R.id.remote_title);
      String set = inflated instanceof TransitionSet ? ((TransitionSet) inflated).getTransitionCount() + " " + ((TransitionSet) inflated).getOrdering()
          + " " + inflated.getDuration() + " " + ((TransitionSet) inflated).getTransitionAt(0) + " " + ((TransitionSet) inflated).getTransitionAt(1).getTargetIds() : String.valueOf(inflated);
      t.check("animators: keyframes, paths; TransitionInflater", onPath && keyframes && xml,
          v.getTranslationX() + "," + v.getTranslationY() + " " + a1 + " " + a2 + " " + set);
    } catch (Throwable e) { t.check("animators/TransitionInflater", false, String.valueOf(e)); android.util.Log.e("JNITEST", "anim", e); }
  }

  /** a delayed transition in a window of its own: a view disappears (fade) and its sibling moves up and grows */
  static void delayed(final MainActivity t) {
    try {
      final WindowManager wm = (WindowManager) t.getApplicationContext().getSystemService(Context.WINDOW_SERVICE);
      final FrameLayout frame = new FrameLayout(t);
      final LinearLayout root = new LinearLayout(t);
      root.setOrientation(LinearLayout.VERTICAL);
      final View a = new View(t), b = new View(t);
      a.setBackgroundColor(0xffff0000);
      b.setBackgroundColor(0xff0000ff);
      root.addView(a, new LinearLayout.LayoutParams(20, 20));
      root.addView(b, new LinearLayout.LayoutParams(20, 20));
      frame.addView(root, new FrameLayout.LayoutParams(100, 100));
      final int[] overlayDraws = {0};
      final Drawable marker = new Drawable() {
        @Override public void draw(Canvas canvas) { overlayDraws[0]++; }
        @Override public void setAlpha(int alpha) {}
        @Override public void setColorFilter(ColorFilter colorFilter) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
      };
      wm.addView(frame, new WindowManager.LayoutParams(120, 120, WindowManager.LayoutParams.TYPE_APPLICATION, 0, PixelFormat.OPAQUE));
      final StringBuilder log = new StringBuilder();
      root.postDelayed(() -> {
        root.getOverlay().add(marker);
        TransitionSet set = new TransitionSet().addTransition(new ChangeBounds()).addTransition(new Fade());
        set.setDuration(300);
        set.addListener(new android.transition.TransitionListenerAdapter() {
          @Override public void onTransitionStart(Transition transition) { log.append("start "); }
          @Override public void onTransitionEnd(Transition transition) {
            log.append("end top=").append(b.getTop()).append(" h=").append(b.getHeight()).append(" alpha=").append(a.getTransitionAlpha())
                .append(" vis=").append(a.getVisibility()).append(" overlay=").append(overlayDraws[0]);
            boolean ok = log.toString().contains("mid:true") && b.getTop() == 0 && b.getHeight() == 40 && a.getVisibility() == View.GONE
                && a.getTransitionAlpha() == 1 && overlayDraws[0] > 0 && b.getWindowId() != null && b.getWindowId().equals(root.getWindowId());
            root.getOverlay().clear();
            wm.removeView(frame);
            t.check("TransitionManager.beginDelayedTransition: ChangeBounds and Fade; view overlay; WindowId", ok, log.toString());
          }
        });
        TransitionManager.beginDelayedTransition(root, set);
        a.setVisibility(View.GONE);
        b.getLayoutParams().height = 40;
        b.requestLayout();
        root.postDelayed(() -> {
          float alpha = a.getTransitionAlpha();
          int top = b.getTop();
          log.append("mid:").append(top > 0 && top < 20 && alpha > 0 && alpha < 1).append(" (top=").append(top).append(" alpha=").append(alpha).append(") ");
        }, 150);
      }, 100);
      new android.os.Handler().postDelayed(() -> { if (!log.toString().contains("end")) t.check("TransitionManager", false, "no end: " + log); }, 5000);
    } catch (Throwable e) { t.check("TransitionManager", false, String.valueOf(e)); android.util.Log.e("JNITEST", "transition", e); }
  }

  /** a LayoutTransition: a removed view fades out while drawn as a disappearing child, its sibling moves up, an added one fades in */
  static void layoutTransition(final MainActivity t) {
    try {
      final WindowManager wm = (WindowManager) t.getApplicationContext().getSystemService(Context.WINDOW_SERVICE);
      final FrameLayout frame = new FrameLayout(t);
      final LinearLayout root = new LinearLayout(t);
      root.setOrientation(LinearLayout.VERTICAL);
      final View a = new View(t), b = new View(t), c = new View(t);
      root.addView(a, new LinearLayout.LayoutParams(20, 20));
      root.addView(b, new LinearLayout.LayoutParams(20, 20));
      frame.addView(root, new FrameLayout.LayoutParams(100, 100));
      final android.animation.LayoutTransition lt = new android.animation.LayoutTransition();
      lt.setDuration(120);
      root.setLayoutTransition(lt);
      wm.addView(frame, new WindowManager.LayoutParams(120, 120, WindowManager.LayoutParams.TYPE_APPLICATION, 0, PixelFormat.OPAQUE));
      final StringBuilder log = new StringBuilder();
      final boolean[] done = {false};
      lt.addTransitionListener(new android.animation.LayoutTransition.TransitionListener() {
        @Override public void startTransition(android.animation.LayoutTransition tr, android.view.ViewGroup container, View view, int type) {
          log.append("s").append(type).append(view == a ? "a" : view == b ? "b" : "c").append('@').append(android.os.SystemClock.uptimeMillis() % 100000).append(' ');
        }
        @Override public void endTransition(android.animation.LayoutTransition tr, android.view.ViewGroup container, View view, int type) {
          log.append("e").append(type).append(view == a ? "a" : view == b ? "b" : "c").append('@').append(android.os.SystemClock.uptimeMillis() % 100000).append(' ');
          if (type == android.animation.LayoutTransition.DISAPPEARING) {
            log.append("[gone parent=").append(a.getParent() != null).append(" attached=").append(a.isAttachedToWindow()).append("] ");
            root.addView(c, new LinearLayout.LayoutParams(20, 20));
            root.postDelayed(() -> log.append("[mid alpha=").append(c.getAlpha() > 0 && c.getAlpha() < 1).append(" ").append(c.getAlpha()).append(" top=").append(b.getTop()).append("@").append(android.os.SystemClock.uptimeMillis() % 100000).append("] "), 60);
          }
          if (type == android.animation.LayoutTransition.APPEARING && !done[0]) {
            done[0] = true;
            root.postDelayed(() -> {
            String l = log.toString();
            boolean ok = l.contains("[removed parent=true attached=true]") && l.contains("[gone parent=false attached=false]")
                && l.contains("s1b@") && l.contains("e1b@") && l.contains("s2c@") && l.contains("[mid alpha=true") && b.getTop() == 0
                && c.getAlpha() == 1 && c.getTop() == 20;
            wm.removeView(frame);
            t.check("LayoutTransition: disappearing child, change and appearing animations", ok, l + " top=" + b.getTop() + " c=" + c.getTop() + "/" + c.getAlpha());
            }, 300);
          }
        }
      });
      root.postDelayed(() -> {
        root.removeView(a);
        log.append("[removed parent=").append(a.getParent() == root).append(" attached=").append(a.isAttachedToWindow()).append("] ");
      }, 100);
      new android.os.Handler().postDelayed(() -> { if (!done[0]) t.check("LayoutTransition", false, "not done: " + log); }, 6000);
    } catch (Throwable e) { t.check("LayoutTransition", false, String.valueOf(e)); android.util.Log.e("JNITEST", "layouttransition", e); }
  }

  /** an animated vector drawable (rotation, path morph, trim keyframes, color) and a state list animator */
  static void animatedVector(final MainActivity t) {
    try {
      final android.graphics.drawable.AnimatedVectorDrawable avd = (android.graphics.drawable.AnimatedVectorDrawable) t.getDrawable(R.drawable.avd_test);
      final android.graphics.drawable.AnimatedVectorDrawable other = (android.graphics.drawable.AnimatedVectorDrawable) t.getDrawable(R.drawable.avd_test);
      avd.setBounds(0, 0, 48, 48);
      other.setBounds(0, 0, 48, 48);
      final StringBuilder log = new StringBuilder();
      final View v = new View(t);
      v.setStateListAnimator(android.animation.AnimatorInflater.loadStateListAnimator(t, R.animator.sla_test));
      v.setPressed(true);
      avd.registerAnimationCallback(new android.graphics.drawable.Animatable2.AnimationCallback() {
        @Override public void onAnimationStart(Drawable d) { log.append("start "); }
        @Override public void onAnimationEnd(Drawable d) {
          int[] end = pixels(avd), base = pixels(other);
          log.append("end ").append(Integer.toHexString(end[0])).append('/').append(Integer.toHexString(end[1])).append(" other ")
              .append(Integer.toHexString(base[0])).append(" z=").append(v.getTranslationZ());
          boolean ok = log.toString().startsWith("start running ") && end[0] == 0 && end[1] == 0xffff0000 && base[0] == 0xff0000ff
              && !avd.isRunning() && v.getTranslationZ() == 8 && v.getStateListAnimator() != null;
          t.check("AnimatedVectorDrawable (rotation, path morph, trim keyframes, color); StateListAnimator", ok, log.toString());
        }
      });
      avd.start();
      new android.os.Handler().postDelayed(() -> log.append(avd.isRunning() ? "running " : "stopped "), 80);
    } catch (Throwable e) { t.check("AnimatedVectorDrawable", false, String.valueOf(e)); android.util.Log.e("JNITEST", "avd", e); }
  }
  /** the pixels at (16, 8), outside the morphed triangle, and (40, 20), inside it */
  static int[] pixels(Drawable d) {
    android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(48, 48, android.graphics.Bitmap.Config.ARGB_8888);
    d.draw(new Canvas(b));
    return new int[] {b.getPixel(16, 8), b.getPixel(40, 20)};
  }
}
