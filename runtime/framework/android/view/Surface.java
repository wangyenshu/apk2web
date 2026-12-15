package android.view;

import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.SurfaceTexture;
import android.os.Parcel;
import android.os.Parcelable;

/**
 * A surface: a SurfaceView's (GL draws through the page's canvas; lockCanvas draws through the view's bitmap) or a
 * SurfaceTexture's (lockCanvas draws a frame its consumer latches) or a SurfaceControl's (lockCanvas draws the layer's
 * content, which shows where its tree is drawn). Surfaces cross parcels within the app by a registry number.
 */
public class Surface implements Parcelable {
  public static final int CHANGE_FRAME_RATE_ALWAYS = 1;
  public static final int CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS = 0;
  public static final int FRAME_RATE_COMPATIBILITY_DEFAULT = 0;
  public static final int FRAME_RATE_COMPATIBILITY_FIXED_SOURCE = 1;
  public static final int ROTATION_0 = 0, ROTATION_90 = 1, ROTATION_180 = 2, ROTATION_270 = 3;
  SurfaceView owner;
  SurfaceTexture texture;
  /** a SurfaceControl's layer, whose content this surface draws */
  SurfaceControl.Layer layer;
  private boolean mReleased, mNoSurface;
  private Canvas mLocked;
  private String mName;

  public Surface() {}
  public Surface(SurfaceTexture surfaceTexture) {
    if (surfaceTexture == null) throw new IllegalArgumentException("surfaceTexture must not be null");
    texture = surfaceTexture;
    mName = surfaceTexture.toString();
  }
  public Surface(SurfaceControl from) {
    if (from == null) throw new IllegalArgumentException("Source SurfaceControl cannot be null");
    if (!from.isValid()) throw new NullPointerException("null SurfaceControl native object. Are you using a released SurfaceControl?");
    layer = from.mLayer;
    mName = from.toString();
  }

  /** (runtime) where a producer surface's frames go when it feeds neither a view nor a texture: an encoder, a reader */
  public interface A2wConsumer {
    Canvas lock(int width, int height);
    /** the frame drawn, with its timestamp (ns: the producer's, or the time it was posted) */
    void post(Canvas c, long timestampNs);
    boolean valid();
    /** the consumer's buffers: {width, height, HAL format, kind} (kind: 0 other, 1 preview, 2 video encoder, 3 CPU reader) */
    default int[] info() { return new int[] {0, 0, 0x22, 0}; }
  }
  /** @hide the buffer generation (a surface that changes consumers gets a new one) */
  public int getGenerationId() { return 0; }
  /** (runtime) the surface's consumer side: {width, height, HAL format, kind}, as SurfaceUtils asks a producer for */
  public int[] a2w$info() {
    if (consumer != null) return consumer.info();
    if (texture != null) return new int[] {texture.a2w$width(), texture.a2w$height(), 0x22, 1};
    if (owner != null) return new int[] {owner.getWidth(), owner.getHeight(), 0x22, 1};
    if (layer != null) return new int[] {Math.max(1, layer.bufferWidth), Math.max(1, layer.bufferHeight), 0x22, 0};
    return new int[] {0, 0, 0x22, 0};
  }
  A2wConsumer consumer;
  /** the next frame's timestamp (native_window_set_buffers_timestamp), or Long.MIN_VALUE for the time it is posted */
  private long mTimestamp = Long.MIN_VALUE;
  /** (runtime) the timestamp the next frame posted carries (a codec's presentation time, MediaSync's display time) */
  public void a2w$setTimestamp(long timestampNs) { mTimestamp = timestampNs; }
  /** (runtime) a surface whose frames go to the consumer */
  public static Surface a2w$forConsumer(A2wConsumer c, String name) { Surface s = new Surface(); s.consumer = c; s.mName = name; return s; }
  /** (runtime) makes the surface feed the consumer (a persistent input surface) */
  public void a2w$setConsumer(A2wConsumer c) { consumer = c; }
  /** (runtime) the surface's consumer, if any */
  public A2wConsumer a2w$consumer() { return consumer; }

  /** @hide (no surface here is single-buffered) */
  public boolean isSingleBuffered() { return false; }
  public boolean isValid() {
    if (mReleased || mNoSurface) return false;
    if (consumer != null) return consumer.valid();
    if (texture != null) return !texture.isReleased();
    return owner == null || owner.mSurfaceExists;
  }

  /** (runtime) the SurfaceView whose surface this is, or null */
  public View a2w$owner() { return owner; }
  public Canvas lockCanvas(Rect dirty) { return a2w$lockCanvas(0, 0); }
  /** (runtime) a SurfaceTexture's producer of a known size (a video's): its buffers take that size */
  public Canvas a2w$lockCanvas(int width, int height) {
    if (mReleased) throw new IllegalStateException("Surface has already been released.");
    if (mLocked != null) throw new IllegalArgumentException("Surface was already locked");
    if (consumer != null) mLocked = consumer.lock(width, height);
    else if (texture != null) mLocked = texture.a2w$lock(width, height);
    else if (owner != null) mLocked = owner.lock();
    else if (layer != null) mLocked = lockLayer(width, height);
    return mLocked;
  }
  public Canvas lockHardwareCanvas() { return lockCanvas(null); }
  public void unlockCanvasAndPost(Canvas c) {
    if (c != mLocked || c == null) {
      if (mLocked == null && c == null) return;
      throw new IllegalArgumentException("canvas object must be the same instance that was previously returned by lockCanvas");
    }
    mLocked = null;
    long ts = mTimestamp != Long.MIN_VALUE ? mTimestamp : System.nanoTime();
    mTimestamp = Long.MIN_VALUE;
    if (consumer != null) consumer.post(c, ts);
    else if (texture != null) texture.a2w$post(ts);
    else if (owner != null) owner.post(c);
    else if (layer != null) { layer.surfaceBitmap = mLayerBitmap; SurfaceControl.changed(); }
  }

  // a SurfaceControl's surface: one buffer of the layer's size (its content stays between frames)
  private android.graphics.Bitmap mLayerBitmap;
  private Canvas lockLayer(int width, int height) {
    int w = width > 0 ? width : Math.max(1, layer.bufferWidth), h = height > 0 ? height : Math.max(1, layer.bufferHeight);
    if (mLayerBitmap == null || mLayerBitmap.getWidth() != w || mLayerBitmap.getHeight() != h) {
      android.graphics.Bitmap old = layer.surfaceBitmap;
      mLayerBitmap = old != null && old.getWidth() == w && old.getHeight() == h ? old
          : android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888);
    }
    return new Canvas(mLayerBitmap);
  }
  /** (removed in API 19) */
  @Deprecated public void unlockCanvas(Canvas canvas) { throw new UnsupportedOperationException(); }
  public void release() { mReleased = true; mLocked = null; }

  /** (runtime) the SurfaceTexture this surface feeds, if any */
  public SurfaceTexture a2w$texture() { return texture; }

  // frame rates: the page's display has one rate; the requests are checked and kept nowhere
  public void setFrameRate(float frameRate, int compatibility) { setFrameRate(frameRate, compatibility, CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS); }
  public void setFrameRate(float frameRate, int compatibility, int changeFrameRateStrategy) {
    if (Float.isNaN(frameRate) || Float.isInfinite(frameRate) || frameRate < 0) throw new IllegalArgumentException("Invalid argument to Surface.setFrameRate()");
    if (compatibility != FRAME_RATE_COMPATIBILITY_DEFAULT && compatibility != FRAME_RATE_COMPATIBILITY_FIXED_SOURCE) {
      throw new IllegalArgumentException("Invalid compatibility value " + compatibility);
    }
    if (changeFrameRateStrategy != CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS && changeFrameRateStrategy != CHANGE_FRAME_RATE_ALWAYS) {
      throw new IllegalArgumentException("Invalid changeFrameRateStrategy value " + changeFrameRateStrategy);
    }
  }
  public void clearFrameRate() { }

  // the window manager's surface operations of API 1 to 17: a compositor the page doesn't have
  public void setLayer(int zorder) { }
  public void setPosition(int x, int y) { }
  public void setSize(int w, int h) { }
  public void hide() { }
  public void show() { }
  public void setTransparentRegionHint(android.graphics.Region region) { }
  public void setAlpha(float alpha) { }
  public void setMatrix(float dsdx, float dtdx, float dsdy, float dtdy) { }
  public void freeze() { }
  public void unfreeze() { }
  public void setFreezeTint(int tint) { }
  public void setFlags(int flags, int mask) { }
  public void setOrientation(int display, int orientation) { }

  // ---- parcels: a registry number (the surface stays in the app)
  private static final java.util.HashMap<Integer, java.lang.ref.WeakReference<Surface>> sRegistry = new java.util.HashMap<>();
  private static int sNext = 1;
  private int mId;

  public int describeContents() { return 0; }
  public void writeToParcel(Parcel dest, int flags) {
    synchronized (sRegistry) {
      if (mId == 0) { mId = sNext++; sRegistry.put(mId, new java.lang.ref.WeakReference<>(this)); }
    }
    dest.writeString(mName);
    dest.writeInt(mId);
  }
  /** takes on the parceled surface's state */
  public void readFromParcel(Parcel source) {
    if (source == null) throw new IllegalArgumentException("source must not be null");
    mName = source.readString();
    int id = source.readInt();
    Surface s;
    synchronized (sRegistry) { java.lang.ref.WeakReference<Surface> w = sRegistry.get(id); s = w == null ? null : w.get(); }
    if (s == null) { mNoSurface = true; owner = null; texture = null; return; }
    owner = s.owner;
    texture = s.texture;
    layer = s.layer;
    mNoSurface = s.mNoSurface;
    mReleased = false;
  }
  public static final Parcelable.Creator<Surface> CREATOR = new Parcelable.Creator<Surface>() {
    public Surface createFromParcel(Parcel source) { Surface s = new Surface(); s.readFromParcel(source); return s; }
    public Surface[] newArray(int size) { return new Surface[size]; }
  };

  @Override public String toString() { return "Surface(name=" + mName + ")/@0x" + Integer.toHexString(System.identityHashCode(this)); }

  public static class OutOfResourcesException extends RuntimeException {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public OutOfResourcesException(a2w.Hidden hidden) { super(); }
    public OutOfResourcesException() { super(); }
    public OutOfResourcesException(String name) { super(name); }
  }
}
