// From the Android SDK's declaration (tools/genapi.sh), moved here and written for the runtime after AOSP's
// InlineContentView (platform/frameworks/base@cc8bb19595c6 core/java/android/widget/inline/InlineContentView.java,
// Apache License 2.0): a SurfaceView showing the remote content's package, without the surface reparenting AOSP
// does for clipping inside the input method's window.
package android.widget.inline;

import android.content.Context;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.SurfaceControl;
import android.view.SurfaceControlViewHost;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.ViewGroup;
import java.util.function.Consumer;

/**
 * An inline suggestion's view, as InlineSuggestion.inflate gives it: a SurfaceView inside, showing the package the
 * suggestion's renderer provides while the view is attached (and released when it detaches).
 */
public class InlineContentView extends ViewGroup {

  /** Callback for observing the lifecycle of the surface control that manipulates the backing secure embedded UI surface. */
  public interface SurfaceControlCallback {
    void onCreated(SurfaceControl surfaceControl);
    void onDestroyed(SurfaceControl surfaceControl);
  }

  /** (hidden) Provides and releases the remote content's package. */
  public interface SurfacePackageUpdater {
    void onSurfacePackageReleased();
    void getSurfacePackage(Consumer<SurfaceControlViewHost.SurfacePackage> consumer);
  }

  private final SurfaceView mSurfaceView;
  private SurfaceControlCallback mSurfaceControlCallback;
  private SurfacePackageUpdater mSurfacePackageUpdater;
  private boolean mZOrderedOnTop = true;

  private final SurfaceHolder.Callback mSurfaceCallback = new SurfaceHolder.Callback() {
    @Override public void surfaceCreated(SurfaceHolder holder) {
      if (mSurfaceControlCallback != null) mSurfaceControlCallback.onCreated(mSurfaceView.getSurfaceControl());
    }
    @Override public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) { }
    @Override public void surfaceDestroyed(SurfaceHolder holder) {
      if (mSurfaceControlCallback != null) mSurfaceControlCallback.onDestroyed(mSurfaceView.getSurfaceControl());
    }
  };

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public InlineContentView(a2w.Hidden hidden) { super((Context) null); mSurfaceView = null; }

  /** (hidden) */
  public InlineContentView(Context context) { this(context, null); }

  /** (hidden) */
  public InlineContentView(Context context, AttributeSet attrs) { this(context, attrs, 0); }

  /** (hidden) */
  public InlineContentView(Context context, AttributeSet attrs, int defStyleAttr) { this(context, attrs, defStyleAttr, 0); }

  /** (hidden) */
  public InlineContentView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) {
    super(context, attrs, defStyleAttr, defStyleRes);
    mSurfaceView = new SurfaceView(context, attrs, defStyleAttr, defStyleRes);
    mSurfaceView.setZOrderOnTop(true);
    mSurfaceView.getHolder().setFormat(PixelFormat.TRANSPARENT);
    addView(mSurfaceView);
    setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
  }

  /** (hidden) the package's provider */
  public void setChildSurfacePackageUpdater(SurfacePackageUpdater updater) {
    mSurfacePackageUpdater = updater;
  }

  /** the surface control of the view's surface, or null while it has none */
  public SurfaceControl getSurfaceControl() {
    return mSurfaceView == null ? null : mSurfaceView.getSurfaceControl();
  }

  @Override public void setClipBounds(Rect clipBounds) {
    super.setClipBounds(clipBounds);
    if (mSurfaceView != null) mSurfaceView.setClipBounds(clipBounds);
  }

  @Override protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    if (mSurfaceView == null) return;
    mSurfaceView.getHolder().addCallback(mSurfaceCallback);
    if (mSurfacePackageUpdater != null) {
      mSurfacePackageUpdater.getSurfacePackage(sp -> {
        if (sp != null && isAttachedToWindow()) mSurfaceView.setChildSurfacePackage(sp);
      });
    }
  }

  @Override protected void onDetachedFromWindow() {
    super.onDetachedFromWindow();
    if (mSurfaceView == null) return;
    mSurfaceView.getHolder().removeCallback(mSurfaceCallback);
    if (mSurfacePackageUpdater != null) mSurfacePackageUpdater.onSurfacePackageReleased();
  }

  @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
    if (mSurfaceView == null) { super.onMeasure(widthMeasureSpec, heightMeasureSpec); return; }
    measureChild(mSurfaceView, widthMeasureSpec, heightMeasureSpec);
    setMeasuredDimension(resolveSize(mSurfaceView.getMeasuredWidth(), widthMeasureSpec), resolveSize(mSurfaceView.getMeasuredHeight(), heightMeasureSpec));
  }

  @Override public void onLayout(boolean changed, int l, int t, int r, int b) {
    if (mSurfaceView != null) mSurfaceView.layout(0, 0, r - l, b - t);
  }

  /** the surface's lifecycle callbacks */
  public void setSurfaceControlCallback(SurfaceControlCallback callback) {
    mSurfaceControlCallback = callback;
  }

  public boolean isZOrderedOnTop() { return mZOrderedOnTop; }

  /** whether the surface is over the window (true) or under it; returns whether that changed */
  public boolean setZOrderedOnTop(boolean onTop) {
    if (onTop == mZOrderedOnTop) return false;
    mZOrderedOnTop = onTop;
    if (mSurfaceView != null) mSurfaceView.setZOrderOnTop(onTop);
    return true;
  }
}
