// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.view;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/**
 * Copies of what a window, a SurfaceView or a surface shows, scaled into a bitmap. A window is drawn again into the
 * bitmap; a SurfaceView's software frame is its buffer, a GL one the page's GL canvas where the view is (it is kept
 * between frames); a SurfaceTexture's surface is its latest frame. The result comes on the handler's thread (or the
 * executor), as on Android.
 */
public final class PixelCopy {
  public static final int ERROR_DESTINATION_INVALID = 5;
  public static final int ERROR_SOURCE_INVALID = 4;
  public static final int ERROR_SOURCE_NO_DATA = 3;
  public static final int ERROR_TIMEOUT = 2;
  public static final int ERROR_UNKNOWN = 1;
  public static final int SUCCESS = 0;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PixelCopy(a2w.Hidden hidden) { }

  public interface OnPixelCopyFinishedListener {
    void onPixelCopyFinished(int copyResult);
  }

  public static void request(SurfaceView source, Bitmap dest, OnPixelCopyFinishedListener listener, Handler listenerThread) {
    request(source, null, dest, listener, listenerThread);
  }
  public static void request(SurfaceView source, Rect srcRect, Bitmap dest, OnPixelCopyFinishedListener listener, Handler listenerThread) {
    validate(dest, srcRect);
    int r = copyView(source, srcRect, dest);
    deliver(listenerThread, () -> listener.onPixelCopyFinished(r));
  }
  public static void request(Surface source, Bitmap dest, OnPixelCopyFinishedListener listener, Handler listenerThread) {
    request(source, null, dest, listener, listenerThread);
  }
  public static void request(Surface source, Rect srcRect, Bitmap dest, OnPixelCopyFinishedListener listener, Handler listenerThread) {
    validate(dest, srcRect);
    if (!source.isValid()) throw new IllegalArgumentException("Surface isn't valid, source.isValid() == false");
    int r = copySurface(source, srcRect, dest);
    deliver(listenerThread, () -> listener.onPixelCopyFinished(r));
  }
  public static void request(Window source, Bitmap dest, OnPixelCopyFinishedListener listener, Handler listenerThread) {
    request(source, null, dest, listener, listenerThread);
  }
  public static void request(Window source, Rect srcRect, Bitmap dest, OnPixelCopyFinishedListener listener, Handler listenerThread) {
    validate(dest, srcRect);
    if (source == null) throw new IllegalArgumentException("source is null");
    View decor = source.peekDecorView();
    if (decor == null) throw new IllegalArgumentException("Window doesn't have a backing surface!");
    int r = copyWindow(decor, srcRect, dest);
    deliver(listenerThread, () -> listener.onPixelCopyFinished(r));
  }

  /** the request's way (API 34): the bitmap is the source's size (or the rectangle's) unless one is given */
  public static void request(Request request, Executor callbackExecutor, Consumer<Result> listener) {
    if (request.mDest != null) validate(request.mDest, null);
    Rect src = request.mSourceRect;
    int[] size = sourceSize(request);
    Rect clipped = null;
    if (src != null) { clipped = new Rect(src); if (!clipped.intersect(0, 0, size[0], size[1])) clipped.setEmpty(); }
    Bitmap dest = request.mDest;
    int status;
    if (dest == null) {
      int w = clipped != null ? clipped.width() : size[0], h = clipped != null ? clipped.height() : size[1];
      dest = w > 0 && h > 0 ? Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) : null;
    }
    if (dest == null) status = ERROR_SOURCE_NO_DATA;
    else if (request.mView != null) status = copyView(request.mView, clipped, dest);
    else if (request.mSurface != null) status = request.mSurface.isValid() ? copySurface(request.mSurface, clipped, dest) : ERROR_SOURCE_INVALID;
    else status = request.mWindowView == null ? ERROR_SOURCE_INVALID : copyWindow(request.mWindowView, clipped, dest);
    Result result = new Result(status, status == SUCCESS ? dest : null);
    callbackExecutor.execute(() -> listener.accept(result));
  }

  private static int[] sourceSize(Request r) {
    View v = r.mView != null ? r.mView : r.mWindowView;
    if (v != null) return new int[] {v.getWidth(), v.getHeight()};
    if (r.mSurface != null && r.mSurface.texture != null) {
      Bitmap f = r.mSurface.texture.a2w$latchForView(null);
      return f == null ? new int[] {0, 0} : new int[] {f.getWidth(), f.getHeight()};
    }
    if (r.mSurface != null && r.mSurface.owner != null) return new int[] {r.mSurface.owner.getWidth(), r.mSurface.owner.getHeight()};
    return new int[] {0, 0};
  }

  private static void validate(Bitmap dest, Rect srcRect) {
    if (dest == null) throw new IllegalArgumentException("dest is null");
    if (dest.isRecycled()) throw new IllegalArgumentException("Bitmap is recycled");
    if (!dest.isMutable()) throw new IllegalArgumentException("Bitmap is immutable");
    if (srcRect != null && srcRect.isEmpty()) throw new IllegalArgumentException("sourceRect is empty");
  }

  private static void deliver(Handler h, Runnable r) {
    if (h == null) throw new IllegalArgumentException("listenerThread is null");
    h.post(r);
  }

  /** a source of the given size, a region of it, scaled into the bitmap */
  private static Canvas into(Bitmap dest, Rect src, int w, int h) {
    Rect r = src != null ? src : new Rect(0, 0, w, h);
    Canvas c = new Canvas(dest);
    c.drawColor(0, android.graphics.PorterDuff.Mode.CLEAR);
    c.scale(dest.getWidth() / (float) r.width(), dest.getHeight() / (float) r.height());
    c.translate(-r.left, -r.top);
    return c;
  }

  private static int copyWindow(View decor, Rect src, Bitmap dest) {
    if (decor.getWidth() <= 0 || decor.getHeight() <= 0) return ERROR_SOURCE_NO_DATA;
    Canvas c = into(dest, src, decor.getWidth(), decor.getHeight());
    decor.draw(c);
    return SUCCESS;
  }

  private static int copyView(SurfaceView v, Rect src, Bitmap dest) {
    if (v == null || !v.mSurfaceExists || v.getWidth() <= 0 || v.getHeight() <= 0) return ERROR_SOURCE_INVALID;
    if (v.mBuffer != null && v.mPosted) {
      Canvas c = into(dest, src, v.getWidth(), v.getHeight());
      c.drawBitmap(v.mBuffer, 0, 0, null);
      return SUCCESS;
    }
    // GL: the page's GL canvas under the view
    int[] at = new int[2];
    v.getLocationOnScreen(at);
    Rect r = src != null ? src : new Rect(0, 0, v.getWidth(), v.getHeight());
    drawGL(new Canvas(dest).ctx(), at[0] + r.left, at[1] + r.top, r.width(), r.height(), dest.getWidth(), dest.getHeight());
    return SUCCESS;
  }

  private static int copySurface(Surface s, Rect src, Bitmap dest) {
    if (s.texture != null) {
      Bitmap f = s.texture.a2w$latchForView(null);
      if (f == null) return ERROR_SOURCE_NO_DATA;
      Canvas c = into(dest, src, f.getWidth(), f.getHeight());
      c.drawBitmap(f, 0, 0, null);
      return SUCCESS;
    }
    if (s.owner != null) return copyView(s.owner, src, dest);
    return ERROR_SOURCE_INVALID;
  }

  @JSBody(params = {"c", "sx", "sy", "sw", "sh", "dw", "dh"}, script = "HW.cv.drawGL(c, sx, sy, sw, sh, dw, dh);")
  private static native void drawGL(JSObject c, int sx, int sy, int sw, int sh, int dw, int dh);

  public static final class Request {
    final Bitmap mDest;
    final Rect mSourceRect;
    final SurfaceView mView;
    final Surface mSurface;
    final View mWindowView;
    private Request(Builder b) { mDest = b.mDest; mSourceRect = b.mSourceRect; mView = b.mView; mSurface = b.mSurface; mWindowView = b.mWindowView; }
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Request(a2w.Hidden hidden) { mDest = null; mSourceRect = null; mView = null; mSurface = null; mWindowView = null; }
    public Bitmap getDestinationBitmap() { return mDest; }
    public Rect getSourceRect() { return mSourceRect; }

    public static final class Builder {
      private Bitmap mDest;
      private Rect mSourceRect;
      private SurfaceView mView;
      private Surface mSurface;
      private View mWindowView;
      /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
      public Builder(a2w.Hidden hidden) { }
      private Builder() { }
      public static Builder ofWindow(Window source) {
        if (source == null || source.peekDecorView() == null) throw new IllegalArgumentException("Window doesn't have a backing surface!");
        Builder b = new Builder();
        b.mWindowView = source.peekDecorView();
        return b;
      }
      /** the window the view is in */
      public static Builder ofWindow(View source) {
        if (source == null || !source.isAttachedToWindow()) throw new IllegalArgumentException("View must not be null & must be attached to window");
        Builder b = new Builder();
        b.mWindowView = source.getRootView();
        return b;
      }
      public static Builder ofSurface(Surface source) {
        if (source == null || !source.isValid()) throw new IllegalArgumentException("Source must not be null & must be valid");
        Builder b = new Builder();
        b.mSurface = source;
        return b;
      }
      public static Builder ofSurface(SurfaceView source) {
        if (source == null) throw new IllegalArgumentException("Source must not be null");
        Builder b = new Builder();
        b.mView = source;
        return b;
      }
      public Builder setSourceRect(Rect srcRect) { mSourceRect = srcRect == null ? null : new Rect(srcRect); return this; }
      public Builder setDestinationBitmap(Bitmap destination) {
        if (destination != null) validate(destination, null);
        mDest = destination;
        return this;
      }
      public Request build() { return new Request(this); }
    }
  }

  public static final class Result {
    private final int mStatus;
    private final Bitmap mBitmap;
    Result(int status, Bitmap bitmap) { mStatus = status; mBitmap = bitmap; }
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Result(a2w.Hidden hidden) { this(ERROR_UNKNOWN, null); }
    public int getStatus() { return mStatus; }
    /** the copy, when it succeeded */
    public Bitmap getBitmap() {
      if (mStatus != SUCCESS) throw new IllegalStateException("Copy request didn't succeed, status = " + mStatus);
      return mBitmap;
    }
  }
}
