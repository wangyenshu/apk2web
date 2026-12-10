package android.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import java.util.ArrayList;

/**
 * A layer drawn over a view's content (after its children, before its foreground): drawables, and for a view group's
 * overlay, views taken out of the layout. Overlay content is not laid out and receives no input, as on a device.
 */
public class ViewOverlay {
  final OverlayViewGroup mOverlayViewGroup;
  ViewOverlay(Context context, View hostView) { mOverlayViewGroup = new OverlayViewGroup(context, hostView); }
  /** (hidden) the view group that draws the overlay */
  ViewGroup getOverlayView() { return mOverlayViewGroup; }
  public void add(Drawable drawable) { mOverlayViewGroup.add(drawable); }
  public void remove(Drawable drawable) { mOverlayViewGroup.remove(drawable); }
  public void clear() { mOverlayViewGroup.clear(); }
  boolean isEmpty() { return mOverlayViewGroup.isEmpty(); }

  static class OverlayViewGroup extends ViewGroup {
    final View mHostView;
    ArrayList<Drawable> mDrawables;
    OverlayViewGroup(Context context, View hostView) {
      super(context);
      mHostView = hostView;
      mRight = hostView.getWidth();
      mBottom = hostView.getHeight();
      if (hostView.mAttachInfo != null) dispatchAttachedToWindow(hostView.mAttachInfo, View.VISIBLE);
    }
    void add(Drawable drawable) {
      if (drawable == null) throw new IllegalArgumentException("drawable must be non-null");
      if (mDrawables == null) mDrawables = new ArrayList<>();
      if (!mDrawables.contains(drawable)) {
        mDrawables.add(drawable);
        drawable.setCallback(this);
        invalidate();
      }
    }
    void remove(Drawable drawable) {
      if (drawable == null) throw new IllegalArgumentException("drawable must be non-null");
      if (mDrawables != null && mDrawables.remove(drawable)) {
        drawable.setCallback(null);
        invalidate();
      }
    }
    @Override protected boolean verifyDrawable(Drawable who) { return super.verifyDrawable(who) || (mDrawables != null && mDrawables.contains(who)); }
    void add(View child) {
      if (child == null) throw new IllegalArgumentException("view must be non-null");
      if (child.getParent() instanceof ViewGroup) {
        ViewGroup parent = (ViewGroup) child.getParent();
        if (parent != mHostView && parent.getParent() != null && parent.mAttachInfo != null) {
          // keep the child where it is on the screen
          int[] parentLocation = new int[2], hostViewLocation = new int[2];
          parent.getLocationOnScreen(parentLocation);
          mHostView.getLocationOnScreen(hostViewLocation);
          child.offsetLeftAndRight(parentLocation[0] - hostViewLocation[0]);
          child.offsetTopAndBottom(parentLocation[1] - hostViewLocation[1]);
        }
        parent.removeView(child);
        if (parent.getLayoutTransition() != null) parent.getLayoutTransition().cancel(android.animation.LayoutTransition.DISAPPEARING);
        if (child.getParent() != null) child.mParent = null;
      }
      super.addView(child);
    }
    void remove(View view) {
      if (view == null) throw new IllegalArgumentException("view must be non-null");
      super.removeView(view);
    }
    void clear() {
      removeAllViews();
      if (mDrawables != null) {
        for (Drawable d : mDrawables) d.setCallback(null);
        mDrawables.clear();
      }
    }
    boolean isEmpty() { return getChildCount() == 0 && (mDrawables == null || mDrawables.isEmpty()); }
    @Override public void invalidateDrawable(Drawable drawable) { invalidate(); }
    @Override public void invalidate() { mHostView.invalidate(); }
    @Override public void invalidate(Rect dirty) { mHostView.invalidate(); }
    @Override public void invalidate(int l, int t, int r, int b) { mHostView.invalidate(); }
    @Override public void requestLayout() {}
    /** sized as its host (its children keep the frames they had) */
    void hostSized() {
      mLeft = 0;
      mTop = 0;
      mRight = mHostView.getWidth();
      mBottom = mHostView.getHeight();
    }
    @Override protected void dispatchDraw(Canvas canvas) {
      super.dispatchDraw(canvas);
      if (mDrawables != null) for (int i = 0; i < mDrawables.size(); i++) mDrawables.get(i).draw(canvas);
    }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {}
    @Override public boolean dispatchTouchEvent(MotionEvent ev) { return false; }
  }
}
