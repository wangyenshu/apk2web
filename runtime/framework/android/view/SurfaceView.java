package android.view;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.util.AttributeSet;
import java.util.ArrayList;

/**
 * A transparent hole in the 2D layer; what is behind it (the WebGL canvas) shows through. Its SurfaceControl's
 * children (layers parented to it, an embedded SurfaceControlViewHost's package) are drawn over it, and a child
 * package's window gets the touches on the view (and its keys while the view has focus).
 */
public class SurfaceView extends View {
  public static final int SURFACE_LIFECYCLE_DEFAULT = 0;
  public static final int SURFACE_LIFECYCLE_FOLLOWS_ATTACHMENT = 2;
  public static final int SURFACE_LIFECYCLE_FOLLOWS_VISIBILITY = 1;
  final ArrayList<SurfaceHolder.Callback> mCallbacks = new ArrayList<>();
  final Surface mSurface = new Surface();
  final SurfaceHolder mHolder = new SurfaceHolder() {
    public void addCallback(Callback c) { if (!mCallbacks.contains(c)) mCallbacks.add(c); }
    public void removeCallback(Callback c) { mCallbacks.remove(c); }
    public boolean isCreating() { return false; }
    public void setType(int t) {}
    public void setFixedSize(int w, int h) {}
    public void setSizeFromLayout() {}
    public void setFormat(int f) { mFormat = f; }
    public void setKeepScreenOn(boolean k) {}
    public Canvas lockCanvas() { return lock(); }
    public Canvas lockCanvas(Rect d) { return lock(); }
    public void unlockCanvasAndPost(Canvas c) { post(c); }
    public Rect getSurfaceFrame() { return new Rect(0, 0, getWidth(), getHeight()); }
    public Surface getSurface() { return mSurface; }
  };
  public SurfaceView(Context c) { super(c); setWillNotDraw(false); mSurface.owner = this; }
  public SurfaceView(Context c, AttributeSet a) { super(c, a); setWillNotDraw(false); mSurface.owner = this; }
  public SurfaceView(Context c, AttributeSet a, int d) { super(c, a, d); setWillNotDraw(false); mSurface.owner = this; }
  public SurfaceView(Context c, AttributeSet a, int d, int r) { this(c, a, d); }
  public SurfaceHolder getHolder() { return mHolder; }
  /** the holder's pixel format (PixelFormat.RGB_565 until setFormat, as on Android) */
  int mFormat = android.graphics.PixelFormat.RGB_565;
  /** (runtime) the format the holder asked for */
  public int a2w$format() { return mFormat; }
  /** (runtime) whether the surface exists (the view is attached and has a size) */
  public boolean a2w$surfaceExists() { return mSurfaceExists; }
  /** (runtime) after the holder's callbacks heard of a new or resized surface */
  protected void a2w$surfaceChanged() {}
  /** the view an EGL window (a SurfaceHolder, Surface or SurfaceView) draws into, or null */
  public static View viewOf(Object window) {
    if (window instanceof SurfaceView) return (View) window;
    if (window instanceof SurfaceHolder) { Surface s = ((SurfaceHolder) window).getSurface(); return s == null ? null : s.owner; }
    // a SurfaceTexture's GL producer draws where its TextureView is, which then shows the GL canvas
    android.graphics.SurfaceTexture st = window instanceof android.graphics.SurfaceTexture ? (android.graphics.SurfaceTexture) window
        : window instanceof Surface ? ((Surface) window).texture : null;
    if (st != null) {
      st.a2w$glProducer = true;
      if (st.a2w$owner instanceof View) ((View) st.a2w$owner).postInvalidate();
      return st.a2w$owner instanceof View ? (View) st.a2w$owner : null;
    }
    if (window instanceof Surface) return ((Surface) window).owner;
    if (window instanceof View) return (View) window;
    return null;
  }
  public void setZOrderOnTop(boolean t) {}
  public void setZOrderMediaOverlay(boolean t) {}
  // the page has no compositor surfaces: the surface is the view's own, which always follows the view's attachment
  private boolean mSecure;
  private int mSurfaceLifecycle = SURFACE_LIFECYCLE_DEFAULT;
  private float mHdrHeadroom;
  /** kept: the page can't keep its pixels out of screenshots */
  public void setSecure(boolean isSecure) { mSecure = isSecure; }
  public void setSurfaceLifecycle(int lifecycleStrategy) {
    if (lifecycleStrategy < SURFACE_LIFECYCLE_DEFAULT || lifecycleStrategy > SURFACE_LIFECYCLE_FOLLOWS_ATTACHMENT) throw new IllegalArgumentException("Invalid lifecycle strategy " + lifecycleStrategy);
    mSurfaceLifecycle = lifecycleStrategy;
  }
  public void setDesiredHdrHeadroom(float desiredHeadroom) {
    if (!Float.isFinite(desiredHeadroom)) throw new IllegalArgumentException("desiredHeadroom must be finite: " + desiredHeadroom);
    if (desiredHeadroom != 0 && (desiredHeadroom < 1.0f || desiredHeadroom > 10000.0f)) {
      throw new IllegalArgumentException("desiredHeadroom must be 0.0 or in the range [1.0, 10000.0], received: " + desiredHeadroom);
    }
    mHdrHeadroom = desiredHeadroom;
  }
  /** the host window's token */
  public android.os.IBinder getHostToken() { return getWindowToken(); }
  /** the surface's layer, while the surface exists: children parented to it are drawn over the view */
  public SurfaceControl getSurfaceControl() { return mSurfaceExists ? layerControl() : null; }
  private SurfaceControl mSurfaceControl;
  private SurfaceControlViewHost.SurfacePackage mSurfacePackage;
  /** the view's layer (kept while the view lives, so its children stay) */
  SurfaceControl layerControl() {
    if (mSurfaceControl == null) mSurfaceControl = SurfaceControl.forView(this, null, "SurfaceView[" + getClass().getSimpleName() + "]");
    return mSurfaceControl;
  }
  /** the topmost child layer showing an embedded window, if any */
  private SurfaceControl.Layer embeddedLayer() {
    if (mSurfaceControl == null) return null;
    SurfaceControl.Layer best = null;
    for (SurfaceControl.Layer l : mSurfaceControl.mLayer.children) {
      if (l.embedded != null && l.visible && (best == null || l.z >= best.z)) best = l;
    }
    return best;
  }
  /** the transaction applies with the view's next frame */
  public void applyTransactionToFrame(SurfaceControl.Transaction transaction) {
    if (transaction == null) throw new NullPointerException("transaction must not be null");
    post(transaction::apply);
    invalidate();
  }
  /** the package's layer becomes the surface's child (in place of the last package's, which is released) */
  public void setChildSurfacePackage(SurfaceControlViewHost.SurfacePackage p) {
    if (p == null) throw new NullPointerException("p must not be null");
    SurfaceControl sc = p.getSurfaceControl();
    if (mSurfacePackage != null && mSurfacePackage != p) {
      SurfaceControl last = mSurfacePackage.getSurfaceControl();
      if (last != null && last.isValid() && (sc == null || last.mLayer != sc.mLayer)) last.mLayer.reparent(null);
      mSurfacePackage.release();
    }
    if (sc != null && sc.isValid()) {
      sc.mLayer.reparent(layerControl().mLayer);
      if (sc.mLayer.embedded != null) sc.mLayer.embedded.setEmbeddedWindowFocus(isFocused() && hasWindowFocus());
    }
    mSurfacePackage = p;
    SurfaceControl.changed();
    invalidate();
  }

  // ---- input for the embedded window
  private boolean mEmbeddedGesture, mGestureTransferred;
  @Override public boolean dispatchTouchEvent(MotionEvent e) {
    int a = e.getActionMasked();
    if (a == MotionEvent.ACTION_DOWN) { mEmbeddedGesture = false; mGestureTransferred = false; }
    SurfaceControl.Layer l = embeddedLayer();
    if (l != null && !mGestureTransferred && (a == MotionEvent.ACTION_DOWN || mEmbeddedGesture)) {
      mEmbeddedGesture = a != MotionEvent.ACTION_UP && a != MotionEvent.ACTION_CANCEL;
      l.touchHost = mEmbeddedGesture ? this : null;
      if (a == MotionEvent.ACTION_DOWN && isFocusable() && isFocusableInTouchMode()) requestFocus();
      MotionEvent m = MotionEvent.obtain(e);
      m.offsetLocation(-l.x, -l.y);
      try { l.embedded.view.dispatchTouchEvent(m); } finally { m.recycle(); }
      return true;
    }
    return super.dispatchTouchEvent(e);
  }
  /** (SurfaceControlViewHost.transferTouchGestureToHost) the embedded window's gesture is cancelled; the rest is the host's */
  boolean transferGesture() {
    SurfaceControl.Layer l = embeddedLayer();
    if (!mEmbeddedGesture || l == null) return false;
    long t = android.os.SystemClock.uptimeMillis();
    MotionEvent cancel = MotionEvent.obtain(t, t, MotionEvent.ACTION_CANCEL, 0, 0, 0);
    try { l.embedded.view.dispatchTouchEvent(cancel); } finally { cancel.recycle(); }
    l.touchHost = null;
    mEmbeddedGesture = false;
    mGestureTransferred = true;
    if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
    return true;
  }
  /** the embedded window has window focus while the view is focused */
  @Override protected void onFocusChanged(boolean gainFocus, int direction, android.graphics.Rect previouslyFocusedRect) {
    super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);
    SurfaceControl.Layer l = embeddedLayer();
    if (l != null) l.embedded.setEmbeddedWindowFocus(gainFocus && hasWindowFocus());
  }
  @Override public void onWindowFocusChanged(boolean hasWindowFocus) {
    super.onWindowFocusChanged(hasWindowFocus);
    SurfaceControl.Layer l = embeddedLayer();
    if (l != null) l.embedded.setEmbeddedWindowFocus(hasWindowFocus && isFocused());
  }
  @Override public boolean dispatchKeyEvent(KeyEvent e) {
    SurfaceControl.Layer l = isFocused() ? embeddedLayer() : null;
    if (l != null && l.embedded.processKey(e, false)) return true;
    return super.dispatchKeyEvent(e);
  }
  @Override public void draw(Canvas c) {
    if (mBuffer != null && mPosted) c.drawBitmap(mBuffer, 0, 0, null);   // software rendering (lockCanvas)
    else c.drawColor(0, PorterDuff.Mode.CLEAR);   // the hole the GL canvas shows through
    super.draw(c);
    if (mSurfaceControl != null && mSurfaceExists) {
      // the surface's child layers (an embedded window among them), clipped to the view
      int save = c.save();
      c.clipRect(0, 0, getWidth(), getHeight());
      SurfaceControl.drawChildren(c, mSurfaceControl.mLayer, true);
      SurfaceControl.drawChildren(c, mSurfaceControl.mLayer, false);
      c.restoreToCount(save);
    }
  }

  // software rendering: lockCanvas draws into a bitmap the size of the view, which unlockCanvasAndPost shows. A
  // drawing loop on its own thread is paced to the display (its thread waits for the next frame), as on a device.
  android.graphics.Bitmap mBuffer;
  boolean mPosted;
  long mLastPost;
  Canvas lock() {
    int w = getWidth(), h = getHeight();
    if (!mSurfaceExists || w <= 0 || h <= 0) { pace(16); return null; }
    if (mBuffer == null || mBuffer.getWidth() != w || mBuffer.getHeight() != h) {
      android.graphics.Bitmap old = mBuffer;
      mBuffer = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
      if (old != null) new Canvas(mBuffer).drawBitmap(old, 0, 0, null);
    }
    return new Canvas(mBuffer);
  }
  void post(Canvas c) {
    mPosted = true;
    postInvalidate();
    long now = android.os.SystemClock.uptimeMillis();
    long wait = mLastPost + 16 - now;
    mLastPost = Math.max(now, mLastPost + 16);
    pace(wait > 0 ? wait : 1);
  }
  /** a thread other than the main one waits (the page draws and handles input meanwhile) */
  static void pace(long ms) {
    // (nor Java code native code called: it cannot suspend, and libandroid paces native windows itself)
    if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper() || a2w.Host.inNative()) return;
    try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
  }
  @Override protected void dispatchDraw(Canvas c) {}
  @Override protected void onMeasure(int ws, int hs) { setMeasuredDimension(getDefaultSize(0, ws), getDefaultSize(0, hs)); }

  // the surface exists while the view is attached and has a size: its holder's callbacks hear of it, as on Android
  boolean mSurfaceExists;
  @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); updateSurface(); }
  @Override protected void onDetachedFromWindow() {
    if (mSurfaceExists) {
      mSurfaceExists = false;
      for (SurfaceHolder.Callback c : mCallbacks.toArray(new SurfaceHolder.Callback[0])) c.surfaceDestroyed(mHolder);
    }
    super.onDetachedFromWindow();
  }
  @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); updateSurface(); }
  private void updateSurface() {
    if (!isAttachedToWindow() || getWidth() <= 0 || getHeight() <= 0) return;
    SurfaceHolder.Callback[] cbs = mCallbacks.toArray(new SurfaceHolder.Callback[0]);
    if (!mSurfaceExists) { mSurfaceExists = true; for (SurfaceHolder.Callback c : cbs) c.surfaceCreated(mHolder); }
    for (SurfaceHolder.Callback c : cbs) c.surfaceChanged(mHolder, android.graphics.PixelFormat.RGBA_8888, getWidth(), getHeight());
    a2w$surfaceChanged();
  }
}
