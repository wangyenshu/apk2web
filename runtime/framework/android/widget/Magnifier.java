// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.widget;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Point;
import android.graphics.PointF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;

/**
 * A magnifier: a panel window over the view's window showing the source rectangle (the magnifier's size divided by
 * the zoom, centered on the point asked) drawn again, scaled, with rounded corners and the overlay on top. The source
 * stays within the view's window (or its visible part with SOURCE_BOUND_MAX_VISIBLE), and with clipping the panel
 * stays within the window too.
 */
public final class Magnifier {
  public static final int SOURCE_BOUND_MAX_IN_SURFACE = 0;
  public static final int SOURCE_BOUND_MAX_VISIBLE = 1;

  private final View mView;
  private final int mWindowWidth, mWindowHeight;
  private float mZoom;
  private final float mElevation, mCornerRadius;
  private final Drawable mOverlay;
  private final int mHorizontalDefaultOffset, mVerticalDefaultOffset;
  private final boolean mClippingEnabled;
  private final int mLeftBound, mTopBound, mRightBound, mBottomBound;
  // the panel and what it shows
  private ImageViewPanel mPanel;
  private Point mWindowPosition, mSourcePosition;
  private float mLastSourceX, mLastSourceY, mLastMagX, mLastMagY;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Magnifier(a2w.Hidden hidden) { this(new Builder((View) null, true)); }
  /** (deprecated) a magnifier with the platform's defaults */
  @Deprecated public Magnifier(View view) { this(new Builder(view)); }
  private Magnifier(Builder b) {
    mView = b.mView;
    mWindowWidth = b.mWidth;
    mWindowHeight = b.mHeight;
    mZoom = b.mZoom;
    mElevation = b.mElevation;
    mCornerRadius = b.mCornerRadius;
    mOverlay = b.mOverlay;
    mHorizontalDefaultOffset = b.mHorizontalDefaultOffset;
    mVerticalDefaultOffset = b.mVerticalDefaultOffset;
    mClippingEnabled = b.mClippingEnabled;
    mLeftBound = b.mLeftBound; mTopBound = b.mTopBound; mRightBound = b.mRightBound; mBottomBound = b.mBottomBound;
  }

  public int getWidth() { return mWindowWidth; }
  public int getHeight() { return mWindowHeight; }
  public int getSourceWidth() { return Math.round(mWindowWidth / mZoom); }
  public int getSourceHeight() { return Math.round(mWindowHeight / mZoom); }
  public float getZoom() { return mZoom; }
  public void setZoom(float zoom) {
    if (!(zoom > 0)) throw new IllegalArgumentException("Zoom should be positive");
    mZoom = zoom;
    update();
  }
  public float getElevation() { return mElevation; }
  public float getCornerRadius() { return mCornerRadius; }
  public Drawable getOverlay() { return mOverlay; }
  public boolean isClippingEnabled() { return mClippingEnabled; }
  public int getDefaultHorizontalSourceToMagnifierOffset() { return mHorizontalDefaultOffset; }
  public int getDefaultVerticalSourceToMagnifierOffset() { return mVerticalDefaultOffset; }
  /** the panel's top left in the view's window, or null when it isn't showing */
  public Point getPosition() { return mPanel == null || mWindowPosition == null ? null : new Point(mWindowPosition); }
  /** the source's top left in the view's window, or null when it isn't showing */
  public Point getSourcePosition() { return mPanel == null || mSourcePosition == null ? null : new Point(mSourcePosition); }

  public void show(float sourceCenterX, float sourceCenterY) {
    show(sourceCenterX, sourceCenterY, sourceCenterX + mHorizontalDefaultOffset, sourceCenterY + mVerticalDefaultOffset);
  }

  /** the source and the panel centered on the given points (in the view's coordinates) */
  public void show(float sourceCenterX, float sourceCenterY, float magnifierCenterX, float magnifierCenterY) {
    mLastSourceX = sourceCenterX; mLastSourceY = sourceCenterY; mLastMagX = magnifierCenterX; mLastMagY = magnifierCenterY;
    if (mView == null || !mView.isAttachedToWindow()) return;
    View root = mView.getRootView();
    int[] at = new int[2];
    mView.getLocationInWindow(at);
    int sw = getSourceWidth(), sh = getSourceHeight();
    // the source, within the window (or the view's visible part)
    int minX = 0, minY = 0, maxX = root.getWidth(), maxY = root.getHeight();
    if (mLeftBound == SOURCE_BOUND_MAX_VISIBLE) minX = Math.max(minX, at[0]);
    if (mTopBound == SOURCE_BOUND_MAX_VISIBLE) minY = Math.max(minY, at[1]);
    if (mRightBound == SOURCE_BOUND_MAX_VISIBLE) maxX = Math.min(maxX, at[0] + mView.getWidth());
    if (mBottomBound == SOURCE_BOUND_MAX_VISIBLE) maxY = Math.min(maxY, at[1] + mView.getHeight());
    int sx = Math.round(at[0] + sourceCenterX - sw / 2f), sy = Math.round(at[1] + sourceCenterY - sh / 2f);
    sx = Math.max(minX, Math.min(sx, maxX - sw));
    sy = Math.max(minY, Math.min(sy, maxY - sh));
    mSourcePosition = new Point(sx, sy);
    int wx = Math.round(at[0] + magnifierCenterX - mWindowWidth / 2f), wy = Math.round(at[1] + magnifierCenterY - mWindowHeight / 2f);
    if (mClippingEnabled) {
      wx = Math.max(0, Math.min(wx, root.getWidth() - mWindowWidth));
      wy = Math.max(0, Math.min(wy, root.getHeight() - mWindowHeight));
    }
    mWindowPosition = new Point(wx, wy);
    WindowManager wm = (WindowManager) mView.getContext().getSystemService(android.content.Context.WINDOW_SERVICE);
    if (mPanel == null) {
      mPanel = new ImageViewPanel(mView.getContext());
      WindowManager.LayoutParams lp = params(wx, wy);
      wm.addView(mPanel, lp);
    } else {
      wm.updateViewLayout(mPanel, params(wx, wy));
    }
    render();
  }

  private WindowManager.LayoutParams params(int x, int y) {
    WindowManager.LayoutParams lp = new WindowManager.LayoutParams(mWindowWidth, mWindowHeight, WindowManager.LayoutParams.TYPE_APPLICATION_PANEL,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        android.graphics.PixelFormat.TRANSLUCENT);
    lp.gravity = Gravity.TOP | Gravity.START;
    lp.token = mView.getWindowToken();
    int[] w = new int[2];
    mView.getRootView().getLocationOnScreen(w);
    lp.x = x + w[0];
    lp.y = y + w[1];
    lp.setTitle("Magnifier");
    return lp;
  }

  /** the source drawn again from the view's window, scaled, with the overlay */
  private void render() {
    if (mPanel == null || mSourcePosition == null) return;
    View root = mView.getRootView();
    Bitmap b = Bitmap.createBitmap(mWindowWidth, mWindowHeight, Bitmap.Config.ARGB_8888);
    Canvas c = new Canvas(b);
    c.scale(mWindowWidth / (float) getSourceWidth(), mWindowHeight / (float) getSourceHeight());
    c.translate(-mSourcePosition.x, -mSourcePosition.y);
    // the panel isn't part of the root view: drawing the root doesn't draw the magnifier itself
    root.draw(c);
    mPanel.setContent(b);
  }

  public void update() { if (mPanel != null) render(); }

  public void dismiss() {
    if (mPanel == null) return;
    WindowManager wm = (WindowManager) mView.getContext().getSystemService(android.content.Context.WINDOW_SERVICE);
    try { wm.removeViewImmediate(mPanel); } catch (RuntimeException e) { }
    mPanel = null;
  }

  /** the panel: the magnified bitmap with rounded corners, the overlay over it */
  private final class ImageViewPanel extends View {
    private Bitmap mContent;
    ImageViewPanel(android.content.Context c) {
      super(c);
      setElevation(mElevation);
      setOutlineProvider(new ViewOutlineProvider() {
        @Override public void getOutline(View view, Outline outline) { outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), mCornerRadius); }
      });
      setClipToOutline(mCornerRadius > 0);
    }
    void setContent(Bitmap b) { mContent = b; invalidate(); }
    @Override protected void onDraw(Canvas canvas) {
      if (mContent != null) canvas.drawBitmap(mContent, 0, 0, null);
      if (mOverlay != null) { mOverlay.setBounds(0, 0, getWidth(), getHeight()); mOverlay.draw(canvas); }
    }
  }

  public static final class Builder {
    private View mView;
    private int mWidth, mHeight;
    private float mZoom, mElevation, mCornerRadius;
    private Drawable mOverlay;
    private int mHorizontalDefaultOffset, mVerticalDefaultOffset;
    private boolean mClippingEnabled = true;
    private int mLeftBound = SOURCE_BOUND_MAX_VISIBLE, mTopBound = SOURCE_BOUND_MAX_IN_SURFACE, mRightBound = SOURCE_BOUND_MAX_VISIBLE,
        mBottomBound = SOURCE_BOUND_MAX_IN_SURFACE;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { this((View) null, true); }
    private Builder(View view, boolean unused) { mView = view; mWidth = 100; mHeight = 48; mZoom = 1.25f; }
    /** the platform's defaults: 100 by 48 dp, zoom 1.25, 2 dp corners, 4 dp elevation, 42 dp above the source */
    public Builder(View view) {
      java.util.Objects.requireNonNull(view);
      mView = view;
      float d = view.getResources().getDisplayMetrics().density;
      mWidth = Math.round(100 * d);
      mHeight = Math.round(48 * d);
      mZoom = 1.25f;
      mElevation = 4 * d;
      mCornerRadius = 2 * d;
      mHorizontalDefaultOffset = 0;
      mVerticalDefaultOffset = -Math.round(42 * d);
    }
    public Builder setSize(int width, int height) {
      if (width <= 0) throw new IllegalArgumentException("Width should be positive");
      if (height <= 0) throw new IllegalArgumentException("Height should be positive");
      mWidth = width;
      mHeight = height;
      return this;
    }
    public Builder setInitialZoom(float zoom) {
      if (!(zoom > 0)) throw new IllegalArgumentException("Zoom should be positive");
      mZoom = zoom;
      return this;
    }
    public Builder setElevation(float elevation) {
      if (elevation < 0) throw new IllegalArgumentException("Elevation should be non-negative");
      mElevation = elevation;
      return this;
    }
    public Builder setCornerRadius(float cornerRadius) {
      if (cornerRadius < 0) throw new IllegalArgumentException("Corner radius should be non-negative");
      mCornerRadius = cornerRadius;
      return this;
    }
    public Builder setOverlay(Drawable overlay) { mOverlay = overlay; return this; }
    public Builder setDefaultSourceToMagnifierOffset(int horizontalOffset, int verticalOffset) {
      mHorizontalDefaultOffset = horizontalOffset;
      mVerticalDefaultOffset = verticalOffset;
      return this;
    }
    public Builder setClippingEnabled(boolean clip) { mClippingEnabled = clip; return this; }
    public Builder setSourceBounds(int left, int top, int right, int bottom) {
      mLeftBound = left; mTopBound = top; mRightBound = right; mBottomBound = bottom;
      return this;
    }
    public Magnifier build() { return new Magnifier(this); }
  }
}
