package android.view.accessibility;

import android.os.Bundle;
import android.os.Message;
import android.view.View;
import java.lang.ref.WeakReference;

/** Prepares a view's extra data before an accessibility service reads it; registered while the view is attached. */
public abstract class AccessibilityRequestPreparer {
  public static final int REQUEST_TYPE_EXTRA_DATA = 0x00000001;
  private final WeakReference<View> mViewRef;
  private final int mAccessibilityViewId;
  private final int mRequestTypes;

  public AccessibilityRequestPreparer(View view, int requestTypes) {
    if (!view.isAttachedToWindow()) throw new IllegalStateException("View must be attached to a window");
    mViewRef = new WeakReference<>(view);
    mAccessibilityViewId = view.getAccessibilityViewId();
    mRequestTypes = requestTypes;
    view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
      @Override public void onViewAttachedToWindow(View v) {}
      @Override public void onViewDetachedFromWindow(View v) {
        AccessibilityManager.getInstance(v.getContext()).removeAccessibilityRequestPreparer(AccessibilityRequestPreparer.this);
      }
    });
    AccessibilityManager.getInstance(view.getContext()).addAccessibilityRequestPreparer(this);
  }
  public abstract void onPrepareExtraData(int virtualViewId, String extraDataKey, Bundle args, Message preparationFinishedMessage);
  public View getView() { return mViewRef.get(); }
  int getAccessibilityViewId() { return mAccessibilityViewId; }
  int getRequestTypes() { return mRequestTypes; }
}
