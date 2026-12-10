// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in with AOSP's default methods
// (platform/frameworks/base@cc8bb19595c6 core/java/android/view/AttachedSurfaceControl.java, Apache License 2.0).
package android.view;

/** A window's root SurfaceControl: children reparented to it are drawn with the window (WindowSurface). */
public interface AttachedSurfaceControl {
  /** a transaction reparenting the child to the window's root layer */
  SurfaceControl.Transaction buildReparentTransaction(SurfaceControl child);

  /** the transaction is applied with the window's next frame */
  boolean applyTransactionOnDraw(SurfaceControl.Transaction t);

  default int getBufferTransformHint() { return SurfaceControl.BUFFER_TRANSFORM_IDENTITY; }

  default void addOnBufferTransformHintChangedListener(OnBufferTransformHintChangedListener listener) { }

  default void removeOnBufferTransformHintChangedListener(OnBufferTransformHintChangedListener listener) { }

  default void setTouchableRegion(android.graphics.Region r) { }

  default void setChildBoundingInsets(android.graphics.Rect insets) { }

  default android.window.InputTransferToken getInputTransferToken() {
    throw new UnsupportedOperationException("The getInputTransferToken needs to be implemented before making this call.");
  }

  public interface OnBufferTransformHintChangedListener {
    void onBufferTransformHintChanged(int hint);
  }
}
