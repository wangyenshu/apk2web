package android.view;

import android.graphics.Rect;
import android.graphics.Region;
import java.util.ArrayList;
import java.util.Objects;

/**
 * (runtime) A window's root SurfaceControl (ViewRootImpl's, as AttachedSurfaceControl): its children are drawn with
 * the window, those with a negative z under its views. Transactions to apply on draw wait for the window's next
 * frame; a touchable region narrows where the window takes touches.
 */
final class WindowSurface implements AttachedSurfaceControl {
  final a2w.ViewRoot root;
  final SurfaceControl surfaceControl;
  private final ArrayList<SurfaceControl.Transaction> mOnDraw = new ArrayList<>();
  private final ArrayList<OnBufferTransformHintChangedListener> mHintListeners = new ArrayList<>();
  private android.window.InputTransferToken mToken;
  Region touchableRegion;
  Rect childBoundingInsets = new Rect();

  WindowSurface(a2w.ViewRoot root) {
    this.root = root;
    surfaceControl = SurfaceControl.forView(null, root, "ViewRoot[" + root.view.getClass().getSimpleName() + "]");
  }

  @Override public SurfaceControl.Transaction buildReparentTransaction(SurfaceControl child) {
    Objects.requireNonNull(child);
    return new SurfaceControl.Transaction().reparent(child, surfaceControl);
  }

  @Override public boolean applyTransactionOnDraw(SurfaceControl.Transaction t) {
    Objects.requireNonNull(t);
    synchronized (mOnDraw) { mOnDraw.add(new SurfaceControl.Transaction().merge(t)); }
    root.invalidate();
    a2w.Windows.scheduleFrame(true);
    return true;
  }

  /** (ViewRoot) the frame is about to draw: the transactions waiting for it are applied */
  void applyPending() {
    ArrayList<SurfaceControl.Transaction> ts;
    synchronized (mOnDraw) {
      if (mOnDraw.isEmpty()) return;
      ts = new ArrayList<>(mOnDraw);
      mOnDraw.clear();
    }
    for (SurfaceControl.Transaction t : ts) t.apply();
  }

  @Override public void addOnBufferTransformHintChangedListener(OnBufferTransformHintChangedListener listener) {
    Objects.requireNonNull(listener);
    if (mHintListeners.contains(listener)) {
      throw new IllegalArgumentException("attempt to call addOnBufferTransformHintChangedListener() with a previously registered listener");
    }
    mHintListeners.add(listener);
  }

  @Override public void removeOnBufferTransformHintChangedListener(OnBufferTransformHintChangedListener listener) {
    Objects.requireNonNull(listener);
    mHintListeners.remove(listener);
  }

  @Override public void setTouchableRegion(Region r) {
    touchableRegion = r == null ? null : new Region(r);
  }

  @Override public void setChildBoundingInsets(Rect insets) {
    Objects.requireNonNull(insets, "insets cannot be null");
    if (insets.left < 0 || insets.top < 0 || insets.right < 0 || insets.bottom < 0) {
      throw new IllegalArgumentException("Negative insets passed to setChildBoundingInsets.");
    }
    childBoundingInsets = new Rect(insets);
  }

  @Override public android.window.InputTransferToken getInputTransferToken() {
    if (mToken == null) mToken = new android.window.InputTransferToken(root.token);
    return mToken;
  }
}
