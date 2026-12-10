// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.view;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.SurfaceTexture;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;

/**
 * A view that shows a SurfaceTexture's frames, as AOSP's TextureView does with its hardware layer: the texture is
 * made at the first draw after attaching (when the listener hears it is available), sized to the view, and each
 * posted frame is drawn scaled to the view through the transform and the layer paint. A texture fed by GL through an
 * EGL window shows the page's GL canvas where the view is (as a SurfaceView does).
 */
public class TextureView extends View {
  private static final String LOG_TAG = "TextureView";
  private SurfaceTexture mSurface;
  private SurfaceTextureListener mListener;
  private boolean mOpaque = true, mHadSurface;
  private final Matrix mMatrix = new Matrix();
  private Paint mLayerPaint;
  private Canvas mCanvas;
  private int mSaveCount;
  private final SurfaceTexture.OnFrameAvailableListener mUpdateListener = st -> invalidate();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public TextureView(a2w.Hidden hidden) { super((Context) null); }
  public TextureView(Context context) { super(context); setWillNotDraw(false); }
  public TextureView(Context context, AttributeSet attrs) { super(context, attrs); setWillNotDraw(false); }
  public TextureView(Context context, AttributeSet attrs, int defStyleAttr) { super(context, attrs, defStyleAttr); setWillNotDraw(false); }
  public TextureView(Context context, AttributeSet attrs, int defStyleAttr, int defStyleRes) { this(context, attrs, defStyleAttr); }

  public boolean isOpaque() { return mOpaque; }
  public void setOpaque(boolean opaque) { if (opaque != mOpaque) { mOpaque = opaque; invalidate(); } }

  @Override protected void onAttachedToWindow() {
    super.onAttachedToWindow();
    if (mHadSurface) { invalidate(); mHadSurface = false; }
  }
  @Override protected void onDetachedFromWindow() {
    releaseSurfaceTexture();
    super.onDetachedFromWindow();
  }
  private void releaseSurfaceTexture() {
    if (mSurface != null) {
      boolean shouldRelease = true;
      if (mListener != null) shouldRelease = mListener.onSurfaceTextureDestroyed(mSurface);
      mSurface.setOnFrameAvailableListener(null);
      if (mSurface.a2w$owner == this) mSurface.a2w$owner = null;
      if (shouldRelease) mSurface.release();
      mSurface = null;
      mHadSurface = true;
    }
  }

  // the view is its layer: the layer paint draws it, and its type is always hardware
  @Override public void setLayerType(int layerType, Paint paint) { setLayerPaint(paint); }
  @Override public void setLayerPaint(Paint paint) { if (paint != mLayerPaint) { mLayerPaint = paint; invalidate(); } }
  @Override public int getLayerType() { return LAYER_TYPE_HARDWARE; }
  @Override public void buildLayer() { }

  /** apps targeting API 23 or lower may set them (they are ignored); newer ones may not */
  private boolean ignoresDrawableSetters() {
    Context c = getContext();
    return c == null || c.getApplicationInfo() == null || c.getApplicationInfo().targetSdkVersion <= 23;
  }
  @Override public void setForeground(Drawable foreground) {
    if (foreground != null && !ignoresDrawableSetters()) throw new UnsupportedOperationException("TextureView doesn't support displaying a foreground drawable");
  }
  @Override public void setBackgroundDrawable(Drawable background) {
    if (background != null && !ignoresDrawableSetters()) throw new UnsupportedOperationException("TextureView doesn't support displaying a background drawable");
  }

  /** the texture's frame, and nothing else (no background, scrolling or fading edges) */
  @Override public final void draw(Canvas canvas) {
    SurfaceTexture st = ensureSurface();
    if (st == null) return;
    if (st.a2w$glProducer) { canvas.drawColor(0, PorterDuff.Mode.CLEAR); return; }
    boolean[] fresh = new boolean[1];
    Bitmap frame = st.a2w$latchForView(fresh);
    if (fresh[0] && mListener != null) mListener.onSurfaceTextureUpdated(st);
    if (frame != null) drawFrame(canvas, frame, getWidth(), getHeight(), mLayerPaint);
  }
  private void drawFrame(Canvas canvas, Bitmap frame, int w, int h, Paint paint) {
    int save = canvas.save();
    canvas.clipRect(0, 0, w, h);
    canvas.concat(mMatrix);
    Paint p = paint;
    if (p == null) { p = new Paint(Paint.FILTER_BITMAP_FLAG); }
    canvas.drawBitmap(frame, new Rect(0, 0, frame.getWidth(), frame.getHeight()), new RectF(0, 0, w, h), p);
    canvas.restoreToCount(save);
  }
  @Override protected final void onDraw(Canvas canvas) { }

  /** the texture, made (and announced) when the view is attached and sized */
  private SurfaceTexture ensureSurface() {
    if (!isAttachedToWindow() || getWidth() <= 0 || getHeight() <= 0) return mSurface;
    if (mSurface == null) {
      mSurface = new SurfaceTexture(false);
      mSurface.a2w$owner = this;
      mSurface.setDefaultBufferSize(getWidth(), getHeight());
      if (getVisibility() == VISIBLE) mSurface.setOnFrameAvailableListener(mUpdateListener, new android.os.Handler(android.os.Looper.getMainLooper()));
      if (mListener != null) mListener.onSurfaceTextureAvailable(mSurface, getWidth(), getHeight());
    }
    return mSurface;
  }

  @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
    super.onSizeChanged(w, h, oldw, oldh);
    if (mSurface != null) {
      mSurface.setDefaultBufferSize(getWidth(), getHeight());
      if (mListener != null) mListener.onSurfaceTextureSizeChanged(mSurface, getWidth(), getHeight());
    }
  }

  @Override protected void onVisibilityChanged(View changedView, int visibility) {
    super.onVisibilityChanged(changedView, visibility);
    if (mSurface != null) {
      if (visibility == VISIBLE) {
        mSurface.setOnFrameAvailableListener(mUpdateListener, new android.os.Handler(android.os.Looper.getMainLooper()));
        invalidate();
      } else {
        mSurface.setOnFrameAvailableListener(null);
      }
    }
  }

  public void setTransform(Matrix transform) { mMatrix.set(transform); invalidate(); }
  public Matrix getTransform(Matrix transform) {
    if (transform == null) transform = new Matrix();
    transform.set(mMatrix);
    return transform;
  }

  public Bitmap getBitmap() { return getBitmap(getWidth(), getHeight()); }
  public Bitmap getBitmap(int width, int height) {
    if (isAvailable() && width > 0 && height > 0) {
      return getBitmap(Bitmap.createBitmap(getResources().getDisplayMetrics(), width, height, Bitmap.Config.ARGB_8888));
    }
    return null;
  }
  /** the current frame, through the transform, scaled to the bitmap */
  public Bitmap getBitmap(Bitmap bitmap) {
    if (bitmap != null && isAvailable()) {
      Bitmap frame = mSurface.a2w$latchForView(null);
      if (frame != null && getWidth() > 0 && getHeight() > 0) {
        Canvas c = new Canvas(bitmap);
        c.scale(bitmap.getWidth() / (float) getWidth(), bitmap.getHeight() / (float) getHeight());
        drawFrame(c, frame, getWidth(), getHeight(), null);
      }
    }
    return bitmap;
  }

  public boolean isAvailable() { return mSurface != null; }

  public Canvas lockCanvas() { return lockCanvas(null); }
  public Canvas lockCanvas(Rect dirty) {
    if (!isAvailable()) return null;
    mCanvas = mSurface.a2w$lock(0, 0);
    if (mCanvas == null) return null;
    mSaveCount = mCanvas.save();
    return mCanvas;
  }
  public void unlockCanvasAndPost(Canvas canvas) {
    if (mCanvas != null && canvas == mCanvas) {
      canvas.restoreToCount(mSaveCount);
      mSaveCount = 0;
      mCanvas = null;
      if (mSurface != null) mSurface.a2w$post();
    }
  }

  public SurfaceTexture getSurfaceTexture() { return mSurface; }
  public void setSurfaceTexture(SurfaceTexture surfaceTexture) {
    if (surfaceTexture == null) throw new NullPointerException("surfaceTexture must not be null");
    if (surfaceTexture == mSurface) throw new IllegalArgumentException("Trying to setSurfaceTexture to the same SurfaceTexture that's already set.");
    if (surfaceTexture.isReleased()) throw new IllegalArgumentException("Cannot setSurfaceTexture to a released SurfaceTexture");
    if (mSurface != null) {
      if (mSurface.a2w$owner == this) mSurface.a2w$owner = null;
      mSurface.release();
    }
    mSurface = surfaceTexture;
    mSurface.a2w$owner = this;
    if (getVisibility() == VISIBLE && isAttachedToWindow()) mSurface.setOnFrameAvailableListener(mUpdateListener, new android.os.Handler(android.os.Looper.getMainLooper()));
    if (getWidth() > 0) mSurface.setDefaultBufferSize(getWidth(), getHeight());
    invalidate();
  }

  public SurfaceTextureListener getSurfaceTextureListener() { return mListener; }
  public void setSurfaceTextureListener(SurfaceTextureListener listener) { mListener = listener; }

  public interface SurfaceTextureListener {
    void onSurfaceTextureAvailable(SurfaceTexture surface, int width, int height);
    void onSurfaceTextureSizeChanged(SurfaceTexture surface, int width, int height);
    boolean onSurfaceTextureDestroyed(SurfaceTexture surface);
    void onSurfaceTextureUpdated(SurfaceTexture surface);
  }
}
