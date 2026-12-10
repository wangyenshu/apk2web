// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.widget;

import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.WindowManager;

/**
 * (deprecated) Zoom buttons over a view: a panel window the size of the owner view, with ZoomControls at its bottom
 * center, shown and hidden on request and dismissed by itself after the platform's timeout (ViewConfiguration's) unless
 * told otherwise. Touches on the panel outside the controls go on to the owner view.
 */
@Deprecated
public class ZoomButtonsController implements View.OnTouchListener {
  private final View mOwnerView;
  private final FrameLayout mContainer;
  private final ZoomControls mControls;
  private OnZoomListener mCallback;
  private boolean mVisible, mAutoDismissed = true, mFocusable;
  private final Handler mHandler = new Handler(Looper.getMainLooper());
  private final Runnable mDismiss = () -> setVisible(false);

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ZoomButtonsController(a2w.Hidden hidden) { mOwnerView = null; mContainer = null; mControls = null; }
  public ZoomButtonsController(View ownerView) {
    mOwnerView = ownerView;
    mContainer = new FrameLayout(ownerView.getContext()) {
      @Override public boolean dispatchTouchEvent(MotionEvent ev) {
        if (mAutoDismissed) dismissLater();
        return super.dispatchTouchEvent(ev);
      }
    };
    mContainer.setOnTouchListener(this);
    mControls = new ZoomControls(ownerView.getContext());
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
        Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
    mContainer.addView(mControls, lp);
    mControls.setOnZoomInClickListener(v -> { dismissLater(); if (mCallback != null) mCallback.onZoom(true); });
    mControls.setOnZoomOutClickListener(v -> { dismissLater(); if (mCallback != null) mCallback.onZoom(false); });
  }

  public void setZoomInEnabled(boolean enabled) { mControls.setIsZoomInEnabled(enabled); }
  public void setZoomOutEnabled(boolean enabled) { mControls.setIsZoomOutEnabled(enabled); }
  public void setZoomSpeed(long speed) { mControls.setZoomSpeed(speed); }
  public void setOnZoomListener(OnZoomListener listener) { mCallback = listener; }
  public void setFocusable(boolean focusable) {
    mFocusable = focusable;
    if (mVisible) update();
  }
  public boolean isAutoDismissed() { return mAutoDismissed; }
  public void setAutoDismissed(boolean autoDismiss) {
    if (mAutoDismissed == autoDismiss) return;
    mAutoDismissed = autoDismiss;
    if (!autoDismiss) mHandler.removeCallbacks(mDismiss); else if (mVisible) dismissLater();
  }
  public boolean isVisible() { return mVisible; }
  public ViewGroup getContainer() { return mContainer; }
  public View getZoomControls() { return mControls; }

  private WindowManager wm() { return (WindowManager) mOwnerView.getContext().getSystemService(android.content.Context.WINDOW_SERVICE); }
  private WindowManager.LayoutParams params() {
    WindowManager.LayoutParams lp = new WindowManager.LayoutParams(mOwnerView.getWidth(), mOwnerView.getHeight(), WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            | (mFocusable ? 0 : WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE), PixelFormat.TRANSLUCENT);
    lp.gravity = Gravity.TOP | Gravity.START;
    lp.token = mOwnerView.getWindowToken();
    int[] at = new int[2];
    mOwnerView.getLocationOnScreen(at);
    lp.x = at[0];
    lp.y = at[1];
    lp.setTitle("ZoomButtonsController");
    return lp;
  }
  private void update() { try { wm().updateViewLayout(mContainer, params()); } catch (RuntimeException e) { } }

  public void setVisible(boolean visible) {
    if (visible) {
      if (mOwnerView.getWindowToken() == null) {
        android.util.Log.e("ZoomButtonsController", "Cannot make the zoom controller visible if the owner view is not attached to a window.");
        return;
      }
      dismissLater();
    }
    if (mVisible == visible) return;
    mVisible = visible;
    if (visible) {
      wm().addView(mContainer, params());
      mControls.show();
    } else {
      mHandler.removeCallbacks(mDismiss);
      try { wm().removeView(mContainer); } catch (RuntimeException e) { }
    }
    if (mCallback != null) mCallback.onVisibilityChanged(visible);
  }

  private void dismissLater() {
    mHandler.removeCallbacks(mDismiss);
    if (mAutoDismissed) mHandler.postDelayed(mDismiss, ViewConfiguration.getZoomControlsTimeout());
  }

  /** a touch on the panel outside the controls goes to the owner view (in its coordinates) */
  public boolean onTouch(View v, MotionEvent event) {
    int[] c = new int[2], o = new int[2];
    mControls.getLocationOnScreen(c);
    float x = event.getRawX(), y = event.getRawY();
    boolean onControls = x >= c[0] && x < c[0] + mControls.getWidth() && y >= c[1] && y < c[1] + mControls.getHeight();
    if (onControls) return false;
    mOwnerView.getLocationOnScreen(o);
    MotionEvent copy = MotionEvent.obtain(event);
    copy.setLocation(x - o[0], y - o[1]);
    boolean handled = mOwnerView.dispatchTouchEvent(copy);
    copy.recycle();
    return handled;
  }

  public interface OnZoomListener {
    void onVisibilityChanged(boolean visible);
    void onZoom(boolean zoomIn);
  }
}
