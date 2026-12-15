// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics;

import android.opengl.GLES11Ext;
import android.opengl.GLES20;
import android.opengl.GLUtils;
import android.os.Handler;
import android.os.Looper;

/**
 * A buffer queue of bitmaps: a producer (a Surface made from it: lockCanvas, a media player's frames) posts frames,
 * and the consumer latches the latest one: updateTexImage uploads it to the GL texture the SurfaceTexture is attached
 * to (an external texture is a 2D texture here, see gles.js), and a TextureView draws it.
 *
 * <p>Producers that draw with GL through an EGL window on it draw into the page's GL canvas where their TextureView
 * is (as a SurfaceView's do); such frames don't reach updateTexImage.
 */
public class SurfaceTexture {
  private final Object mLock = new Object();
  private final Looper mCreatorLooper;
  private final boolean mSingleBuffer;
  private int mWidth = 1, mHeight = 1;
  /** the latest posted frame, not yet latched, and the latched one */
  private Bitmap mQueued, mCurrent;
  private long mQueuedTime, mTimestamp;
  /** whether the latched frame still has to reach the GL texture */
  private boolean mUpload;
  private int mTexName = -1;
  private boolean mReleased;
  private Handler mFrameHandler;
  private OnFrameAvailableListener mFrameListener;
  // the producer's buffer while it draws
  private Bitmap mBack;
  private long mLastPost;
  /** (runtime) the TextureView showing this texture, if any */
  public Object a2w$owner;
  /** (runtime) a producer draws into it with GL (its frames are the page's GL canvas, where the view is) */
  public boolean a2w$glProducer;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SurfaceTexture(a2w.Hidden hidden) { this(false); }
  public SurfaceTexture(int texName) { this(texName, false); }
  public SurfaceTexture(int texName, boolean singleBufferMode) {
    mCreatorLooper = Looper.myLooper();
    mSingleBuffer = singleBufferMode;
    mTexName = texName;
  }
  public SurfaceTexture(boolean singleBufferMode) {
    mCreatorLooper = Looper.myLooper();
    mSingleBuffer = singleBufferMode;
  }

  public void setOnFrameAvailableListener(OnFrameAvailableListener listener) { setOnFrameAvailableListener(listener, null); }
  /** the listener hears of each frame on the handler's thread, else the creating thread's looper, else the main one */
  public void setOnFrameAvailableListener(OnFrameAvailableListener listener, Handler handler) {
    synchronized (mLock) {
      mFrameListener = listener;
      if (listener == null) { mFrameHandler = null; return; }
      Looper looper = handler != null ? handler.getLooper() : mCreatorLooper != null ? mCreatorLooper : Looper.getMainLooper();
      mFrameHandler = new Handler(looper);
    }
  }

  /** (runtime) the buffers' size (setDefaultBufferSize's) */
  public int a2w$width() { return mWidth; }
  public int a2w$height() { return mHeight; }
  public void setDefaultBufferSize(int width, int height) {
    synchronized (mLock) { mWidth = Math.max(1, width); mHeight = Math.max(1, height); }
  }

  /** latches the latest frame and uploads it to the attached texture (which must be bound to the current context) */
  public void updateTexImage() {
    Bitmap frame;
    synchronized (mLock) {
      if (mReleased || mTexName < 0) throw new IllegalStateException("Unable to update texture contents (see logcat for details)");
      latch();
      if (!mUpload || mCurrent == null) return;
      mUpload = false;
      frame = mCurrent;
    }
    upload(frame, mTexName);
  }

  private static void upload(Bitmap frame, int tex) {
    int target = GLES11Ext.GL_TEXTURE_EXTERNAL_OES;
    int[] prev = new int[1];
    GLES20.glGetIntegerv(GLES20.GL_TEXTURE_BINDING_2D, prev, 0);
    GLES20.glBindTexture(target, tex);
    // an external texture samples linearly and clamps unless the app chose otherwise (WebGL's defaults would leave a
    // non-mipmapped texture incomplete)
    int[] p = new int[1];
    GLES20.glGetTexParameteriv(target, GLES20.GL_TEXTURE_MIN_FILTER, p, 0);
    if (p[0] != GLES20.GL_NEAREST && p[0] != GLES20.GL_LINEAR) GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR);
    GLES20.glGetTexParameteriv(target, GLES20.GL_TEXTURE_WRAP_S, p, 0);
    if (p[0] != GLES20.GL_CLAMP_TO_EDGE) GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE);
    GLES20.glGetTexParameteriv(target, GLES20.GL_TEXTURE_WRAP_T, p, 0);
    if (p[0] != GLES20.GL_CLAMP_TO_EDGE) GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE);
    GLUtils.texImage2D(target, 0, frame, 0);
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, prev[0]);
  }

  /** the queued frame becomes the current one */
  private void latch() {
    if (mQueued != null) {
      mCurrent = mQueued;
      mTimestamp = mQueuedTime;
      mQueued = null;
      mUpload = true;
    }
  }

  /** the current frame is let go: the texture keeps its content */
  public void releaseTexImage() {
    synchronized (mLock) { if (!mReleased) mCurrent = null; }
  }

  public void detachFromGLContext() {
    int tex;
    synchronized (mLock) {
      if (mTexName < 0 || mReleased) throw new RuntimeException("Error during detachFromGLContext (see logcat for details)");
      tex = mTexName;
      mTexName = -1;
    }
    GLES20.glDeleteTextures(1, new int[] {tex}, 0);
  }

  public void attachToGLContext(int texName) {
    Bitmap frame;
    synchronized (mLock) {
      if (mTexName >= 0 || mReleased) throw new RuntimeException("Error during attachToGLContext (see logcat for details)");
      mTexName = texName;
      frame = mCurrent;
      mUpload = false;
    }
    if (frame != null) upload(frame, texName);
  }

  /** the texture's rows are the frame's from the top: texture coordinates are flipped vertically, as Android's are */
  public void getTransformMatrix(float[] mtx) {
    if (mtx.length != 16) throw new IllegalArgumentException();
    float[] flip = {1, 0, 0, 0, 0, -1, 0, 0, 0, 0, 1, 0, 0, 1, 0, 1};
    System.arraycopy(flip, 0, mtx, 0, 16);
  }

  public long getTimestamp() { synchronized (mLock) { return mTimestamp; } }

  /** frames drawn through a canvas are sRGB once there is one */
  public int getDataSpace() { synchronized (mLock) { return mCurrent == null ? android.hardware.DataSpace.DATASPACE_UNKNOWN : android.hardware.DataSpace.DATASPACE_SRGB; } }

  public void release() {
    synchronized (mLock) {
      mReleased = true;
      mQueued = mCurrent = mBack = null;
      mFrameListener = null;
      mFrameHandler = null;
    }
  }

  public boolean isReleased() { synchronized (mLock) { return mReleased; } }

  @Override protected void finalize() throws Throwable { try { release(); } finally { super.finalize(); } }

  // ---------------------------------------------------------------- the producer side (Surface, TextureView)

  /** (runtime) a canvas over a buffer of the default size (or the given one), holding the last frame */
  public Canvas a2w$lock(int width, int height) {
    synchronized (mLock) {
      if (mReleased) return null;
      int w = width > 0 ? width : mWidth, h = height > 0 ? height : mHeight;
      if (mBack == null || mBack.getWidth() != w || mBack.getHeight() != h) {
        Bitmap last = mQueued != null ? mQueued : mCurrent;
        mBack = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        if (last != null) new Canvas(mBack).drawBitmap(last, 0, 0, null);
      }
      return new Canvas(mBack);
    }
  }

  /** (runtime) the drawn buffer is queued: the listener hears of it; a producer thread waits for the next display frame */
  public void a2w$post() { a2w$post(System.nanoTime()); }
  /** (runtime) as a2w$post, the frame carrying the timestamp */
  public void a2w$post(long timestampNs) {
    long wait;
    synchronized (mLock) {
      if (mReleased || mBack == null) return;
      mQueued = mBack;
      mQueuedTime = timestampNs;
      // the next frame starts from this one (a canvas may draw only what changed)
      mBack = mBack.copy(Bitmap.Config.ARGB_8888, true);
      if (mFrameHandler != null) {
        OnFrameAvailableListener l = mFrameListener;
        mFrameHandler.post(() -> { if (!isReleased()) l.onFrameAvailable(this); });
      }
      long now = android.os.SystemClock.uptimeMillis();
      wait = mLastPost + 16 - now;
      mLastPost = Math.max(now, mLastPost + 16);
    }
    if (Looper.myLooper() != Looper.getMainLooper() && wait > 0 && !a2w.Host.inNative()) {
      try { Thread.sleep(wait); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }
  }

  /** (runtime) the consumer view's latch: the latest frame, and whether it is new since the last call */
  public Bitmap a2w$latchForView(boolean[] fresh) {
    synchronized (mLock) {
      boolean had = mQueued != null;
      latch();
      if (fresh != null) fresh[0] = had;
      return mCurrent;
    }
  }

  public interface OnFrameAvailableListener {
    void onFrameAvailable(SurfaceTexture surfaceTexture);
  }

  public static class OutOfResourcesException extends java.lang.Exception {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public OutOfResourcesException(a2w.Hidden hidden) { super(); }
    public OutOfResourcesException() { super(); }
    public OutOfResourcesException(java.lang.String name) { super(name); }
  }
}
