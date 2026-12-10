package android.view;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.widget.FrameLayout;

/**
 * (hidden) Draws a view in another group's overlay (with a matrix from the view's parent to that group) while the view
 * itself is not drawn: transitions move views between parents this way. Drawn in software from the view's own draw.
 */
public class GhostView extends View {
  private final View mView;
  private final Matrix mMatrix = new Matrix();
  private int mReferences;
  private boolean mBeingMoved;

  private GhostView(View view) {
    super(view.getContext());
    mView = view;
    mView.mGhostView = this;
    final ViewGroup parent = (ViewGroup) mView.getParent();
    mView.setTransitionVisibility(View.INVISIBLE);
    parent.invalidate();
  }
  @Override protected void onDraw(Canvas canvas) {
    int save = canvas.save();
    canvas.concat(mMatrix);
    canvas.translate(mView.mLeft, mView.mTop);
    if (mView.hasTransform()) canvas.concat(mView.getMatrix());
    if (mView.getAnimationMatrix() != null) canvas.concat(mView.getAnimationMatrix());
    float alpha = mView.getAlpha() * mView.getTransitionAlpha();
    if (alpha > 0.002f) {
      if (alpha < 1) canvas.multiplyAlpha(alpha);
      canvas.translate(-mView.mScrollX, -mView.mScrollY);
      mView.draw(canvas);
    }
    canvas.restoreToCount(save);
  }
  public void setMatrix(Matrix matrix) {
    mMatrix.set(matrix);
    invalidate();
  }
  @Override public void setVisibility(int visibility) {
    super.setVisibility(visibility);
    if (mView.mGhostView == this) {
      int inverseVisibility = (visibility == View.VISIBLE) ? View.INVISIBLE : View.VISIBLE;
      mView.setTransitionVisibility(inverseVisibility);
    }
  }
  @Override protected void onDetachedFromWindow() {
    super.onDetachedFromWindow();
    if (!mBeingMoved) release();
  }
  private void release() {
    if (mView.mGhostView != this) return;
    mView.setTransitionVisibility(View.VISIBLE);
    mView.mGhostView = null;
    final ViewGroup parent = (ViewGroup) mView.getParent();
    if (parent != null) parent.invalidate();
  }
  public static void calculateMatrix(View view, ViewGroup host, Matrix matrix) {
    ViewGroup parent = (ViewGroup) view.getParent();
    matrix.reset();
    parent.transformMatrixToGlobal(matrix);
    matrix.preTranslate(-parent.getScrollX(), -parent.getScrollY());
    host.transformMatrixToLocal(matrix);
  }
  public static GhostView addGhost(View view, ViewGroup viewGroup, Matrix matrix) {
    if (!(view.getParent() instanceof ViewGroup)) throw new IllegalArgumentException("Ghosted views must be parented by a ViewGroup");
    ViewGroupOverlay overlay = viewGroup.getOverlay();
    ViewOverlay.OverlayViewGroup overlayViewGroup = overlay.mOverlayViewGroup;
    GhostView ghostView = view.mGhostView;
    int previousRefCount = 0;
    if (ghostView != null) {
      View oldParent = (View) ghostView.getParent();
      ViewGroup oldGrandParent = oldParent == null ? null : (ViewGroup) oldParent.getParent();
      if (oldGrandParent != overlayViewGroup) {
        previousRefCount = ghostView.mReferences;
        ghostView.mBeingMoved = true;
        if (oldGrandParent != null) oldGrandParent.removeView(oldParent);
        ghostView.mBeingMoved = false;
        ghostView = null;
      }
    }
    if (ghostView == null) {
      if (matrix == null) {
        matrix = new Matrix();
        calculateMatrix(view, viewGroup, matrix);
      }
      ghostView = new GhostView(view);
      ghostView.setMatrix(matrix);
      FrameLayout parent = new FrameLayout(view.getContext());
      parent.setClipChildren(false);
      copySize(viewGroup, parent);
      copySize(viewGroup, ghostView);
      parent.addView(ghostView);
      overlayViewGroup.add(parent);
      ghostView.mReferences = previousRefCount;
    } else if (matrix != null) {
      ghostView.setMatrix(matrix);
    }
    ghostView.mReferences++;
    return ghostView;
  }
  public static GhostView addGhost(View view, ViewGroup viewGroup) { return addGhost(view, viewGroup, null); }
  public static void removeGhost(View view) {
    GhostView ghostView = view.mGhostView;
    if (ghostView != null) {
      ghostView.mReferences--;
      if (ghostView.mReferences == 0) {
        ViewGroup parent = (ViewGroup) ghostView.getParent();
        ViewGroup grandParent = parent == null ? null : (ViewGroup) parent.getParent();
        if (grandParent != null) grandParent.removeView(parent);
        ghostView.release();
      }
    }
  }
  public static GhostView getGhost(View view) { return view.mGhostView; }
  private static void copySize(View from, View to) {
    to.setLeft(0);
    to.setTop(0);
    to.setRight(from.getWidth());
    to.setBottom(from.getHeight());
  }
}
