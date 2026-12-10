// Written for the runtime after AOSP's InlineTooltipUi (platform/frameworks/base@cc8bb19595c6
// core/java/com/android/internal/view/inline/InlineTooltipUi.java, Apache License 2.0), without the hidden
// PopupWindow internals it relies on.
package com.android.internal.view.inline;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupWindow;
import android.widget.inline.InlineContentView;

/** An inline suggestion's tooltip: its content view in a popup above the suggestion, shown while the suggestion is. */
public final class InlineTooltipUi implements AutoCloseable {
  private final PopupWindow mPopup;
  private InlineContentView mTooltipView;
  private View mAnchor;
  private final View.OnAttachStateChangeListener mAnchorListener = new View.OnAttachStateChangeListener() {
    @Override public void onViewAttachedToWindow(View v) { }
    @Override public void onViewDetachedFromWindow(View v) { dismiss(); }
  };

  public InlineTooltipUi(Context context) {
    mPopup = new PopupWindow(context);
    mPopup.setBackgroundDrawable(null);
    mPopup.setTouchable(false);
    mPopup.setFocusable(false);
    mPopup.setOutsideTouchable(false);
    mPopup.setClippingEnabled(false);
  }

  /** the tooltip's content */
  public void setTooltipView(InlineContentView v) {
    mTooltipView = v;
    mPopup.setContentView(v);
    if (mAnchor != null) update(mAnchor);
  }

  /** shows (or moves) the tooltip above the anchor, while the anchor is shown */
  public void update(View anchor) {
    if (mAnchor != anchor) {
      if (mAnchor != null) mAnchor.removeOnAttachStateChangeListener(mAnchorListener);
      mAnchor = anchor;
      if (anchor != null) anchor.addOnAttachStateChangeListener(mAnchorListener);
    }
    if (anchor == null || mTooltipView == null || !anchor.isAttachedToWindow() || !anchor.isShown()) {
      dismiss();
      return;
    }
    mPopup.setWidth(ViewGroup.LayoutParams.WRAP_CONTENT);
    mPopup.setHeight(ViewGroup.LayoutParams.WRAP_CONTENT);
    mTooltipView.measure(View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
    int yoff = -(anchor.getHeight() + mTooltipView.getMeasuredHeight());
    if (mPopup.isShowing()) mPopup.update(anchor, 0, yoff, -1, -1);
    else mPopup.showAsDropDown(anchor, 0, yoff, Gravity.TOP | Gravity.START);
  }

  public void dismiss() {
    if (mPopup.isShowing()) mPopup.dismiss();
  }

  @Override public void close() {
    dismiss();
    if (mAnchor != null) mAnchor.removeOnAttachStateChangeListener(mAnchorListener);
    mAnchor = null;
  }
}
