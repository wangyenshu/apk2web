// From the Android SDK's declaration (tools/genapi.sh), moved here and written for the runtime: the page has no
// compositor, so a SurfaceControl's layer is drawn by the view that shows its tree (a SurfaceView's surface, a window's
// root surface), as AOSP's SurfaceControl (platform/frameworks/base@cc8bb19595c6, Apache License 2.0) describes
// SurfaceFlinger drawing it.
package android.view;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Region;
import android.hardware.HardwareBuffer;
import android.hardware.SyncFence;
import android.os.Parcel;
import android.os.Parcelable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.concurrent.Executor;
import java.util.function.Consumer;

/**
 * A handle to a layer. Layers form trees under the layers views own: a SurfaceView's (its getSurfaceControl), a
 * window's root (View.getRootSurfaceControl), and a SurfaceControlViewHost's (its view hierarchy). When the owner
 * draws, its layer's children are drawn in z order: their position, scale, crop, alpha and visibility from the
 * transactions applied, their content a buffer set on them, what a Surface made from them draws, or an embedded
 * window. Handles cross parcels within the app by a registry number.
 */
public final class SurfaceControl implements Parcelable {
  public static final int BUFFER_TRANSFORM_IDENTITY = 0;
  public static final int BUFFER_TRANSFORM_MIRROR_HORIZONTAL = 1;
  public static final int BUFFER_TRANSFORM_MIRROR_VERTICAL = 2;
  public static final int BUFFER_TRANSFORM_ROTATE_180 = 3;
  public static final int BUFFER_TRANSFORM_ROTATE_270 = 7;
  public static final int BUFFER_TRANSFORM_ROTATE_90 = 4;

  // ---------------------------------------------------------------- layers

  /** (runtime) the state SurfaceFlinger keeps for a layer */
  static final class Layer {
    private static int sNextId = 1;
    final int id;
    String name;
    Layer parent;
    final ArrayList<Layer> children = new ArrayList<>();
    int bufferWidth, bufferHeight, format;
    boolean opaque, visible = true;
    float x, y, scaleX = 1, scaleY = 1, alpha = 1;
    Rect crop, destFrame;
    int z, transform;
    /** a buffer set by a transaction, and what to tell when it is replaced */
    HardwareBuffer buffer;
    Consumer<SyncFence> bufferRelease;
    /** what a Surface made from the layer draws */
    Bitmap surfaceBitmap;
    /** a SurfaceControlViewHost's window, drawn as the layer's content */
    a2w.ViewRoot embedded;
    SurfaceControlViewHost embeddedHost;
    /** the view that draws this layer's tree (a SurfaceView), or the window whose root this is */
    View ownerView;
    a2w.ViewRoot ownerRoot;
    /** the SurfaceView that last passed the embedded window a touch, while the gesture goes on */
    SurfaceView touchHost;
    // kept, as the compositor would use them
    float frameRate;
    int frameRateCompatibility, changeFrameRateStrategy, dataSpace;
    float hdrHeadroom, currentBufferRatio = 1, desiredRatio = 1;
    Region damage;
    // trusted presentation
    TrustedPresentationThresholds tpThresholds;
    Executor tpExecutor;
    Consumer<Boolean> tpListener;
    boolean tpInside;
    long tpSince = -1;

    Layer(String name) {
      synchronized (Layer.class) { id = sNextId++; }
      this.name = name;
    }

    void reparent(Layer p) {
      if (parent == p) return;
      if (parent != null) parent.children.remove(this);
      parent = p;
      if (p != null) p.children.add(this);
    }

    void setBuffer(HardwareBuffer b, Consumer<SyncFence> release) {
      if (buffer != null && buffer != b) releaseBuffer();
      buffer = b;
      bufferRelease = release;
    }

    void releaseBuffer() {
      final Consumer<SyncFence> r = bufferRelease;
      bufferRelease = null;
      if (r != null) a2w.ViewRoot.mainHandler().post(() -> r.accept(SyncFence.createEmpty()));
    }

    /** the root of the layer's tree */
    Layer root() {
      Layer l = this;
      while (l.parent != null) l = l.parent;
      return l;
    }

    /** whether the layer's tree is shown: its root is owned by a view or window, and every layer up to it visible */
    boolean shown() {
      for (Layer l = this; l != null; l = l.parent) {
        if (!l.visible || l.alpha <= 0) return false;
        if (l.parent == null) return l.ownerView != null ? l.ownerView.isShown() : l.ownerRoot != null && l.ownerRoot.isVisible();
      }
      return false;
    }

    float effectiveAlpha() {
      float a = 1;
      for (Layer l = this; l != null; l = l.parent) a *= l.alpha;
      return a;
    }

    int width() { return destFrame != null ? destFrame.width() : crop != null && !crop.isEmpty() ? crop.width() : contentWidth(); }
    int height() { return destFrame != null ? destFrame.height() : crop != null && !crop.isEmpty() ? crop.height() : contentHeight(); }
    int contentWidth() {
      if (embedded != null) return embedded.windowWidth();
      if (buffer != null) return (transform & BUFFER_TRANSFORM_ROTATE_90) != 0 ? buffer.getHeight() : buffer.getWidth();
      if (surfaceBitmap != null) return surfaceBitmap.getWidth();
      return bufferWidth;
    }
    int contentHeight() {
      if (embedded != null) return embedded.windowHeight();
      if (buffer != null) return (transform & BUFFER_TRANSFORM_ROTATE_90) != 0 ? buffer.getWidth() : buffer.getHeight();
      if (surfaceBitmap != null) return surfaceBitmap.getHeight();
      return bufferHeight;
    }
  }

  private static final Paint FILTER = new Paint(Paint.FILTER_BITMAP_FLAG);

  /** (runtime) draws the children of the layer (in z order; those below 0 only when below is set, the others when not) */
  static void drawChildren(Canvas c, Layer layer, boolean below) {
    if (layer == null || layer.children.isEmpty()) return;
    ArrayList<Layer> sorted = new ArrayList<>(layer.children);
    java.util.Collections.sort(sorted, (a, b) -> Integer.compare(a.z, b.z));   // stable: equal z in order added
    for (Layer l : sorted) {
      if ((l.z < 0) != below) continue;
      drawLayer(c, l);
    }
  }

  private static void drawLayer(Canvas c, Layer l) {
    if (!l.visible || l.alpha <= 0) return;
    int save = c.save();
    c.translate(l.x, l.y);
    if (l.scaleX != 1 || l.scaleY != 1) c.scale(l.scaleX, l.scaleY);
    if (l.crop != null && !l.crop.isEmpty()) c.clipRect(l.crop);
    if (l.alpha < 1) c.multiplyAlpha(l.alpha);
    // the children below the layer's content, the content, then those above it
    drawChildren(c, l, true);
    try {
      if (l.embedded != null) l.embedded.drawEmbedded(c);
      else if (l.buffer != null && !l.buffer.isClosed()) drawBuffer(c, l, l.buffer.a2w$pixels());
      else if (l.surfaceBitmap != null) drawBuffer(c, l, l.surfaceBitmap);
    } catch (RuntimeException e) {
      a2w.Host.uncaught(e);
    }
    drawChildren(c, l, false);
    c.restoreToCount(save);
  }

  /** a buffer, with its transform, into the layer's destination frame (or at its size) */
  private static void drawBuffer(Canvas c, Layer l, Bitmap b) {
    int bw = b.getWidth(), bh = b.getHeight();
    boolean rot = (l.transform & BUFFER_TRANSFORM_ROTATE_90) != 0;
    float w = rot ? bh : bw, h = rot ? bw : bh;
    Matrix m = new Matrix();
    // mirror, then rotate, about the buffer's center, into the frame of the transformed buffer
    m.postTranslate(-bw / 2f, -bh / 2f);
    if ((l.transform & BUFFER_TRANSFORM_MIRROR_HORIZONTAL) != 0) m.postScale(-1, 1);
    if ((l.transform & BUFFER_TRANSFORM_MIRROR_VERTICAL) != 0) m.postScale(1, -1);
    if (rot) m.postRotate(90);
    m.postTranslate(w / 2f, h / 2f);
    if (l.destFrame != null && !l.destFrame.isEmpty()) {
      m.postScale(l.destFrame.width() / w, l.destFrame.height() / h);
      m.postTranslate(l.destFrame.left, l.destFrame.top);
    }
    c.drawBitmap(b, m, FILTER);
  }

  /** (runtime) the page redraws (the screen is drawn whole each frame) */
  static void changed() {
    a2w.Windows.scheduleFrame(true);
  }

  // ---------------------------------------------------------------- the handle

  Layer mLayer;
  private String mName;
  private boolean mReleased;

  /** (runtime) a handle to the layer */
  SurfaceControl(Layer layer, String name) {
    mLayer = layer;
    mName = name;
  }

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SurfaceControl(a2w.Hidden hidden) { mReleased = true; }

  /** (hidden) another handle to the same layer */
  public SurfaceControl(SurfaceControl other, String callsite) {
    if (other == null) throw new IllegalArgumentException("Source SurfaceControl cannot be null");
    other.checkNotReleased();
    mLayer = other.mLayer;
    mName = other.mName;
  }

  /** (runtime) a layer a view owns: a SurfaceView's or a window's root */
  static SurfaceControl forView(View owner, a2w.ViewRoot root, String name) {
    Layer l = new Layer(name);
    l.ownerView = owner;
    l.ownerRoot = root;
    return new SurfaceControl(l, name);
  }

  void checkNotReleased() {
    if (mReleased || mLayer == null) {
      throw new NullPointerException("mNativeObject of " + this + " is null. Have you called release() already?");
    }
  }

  public boolean isValid() { return !mReleased && mLayer != null; }

  /**
   * Releases this handle. The layer stays on screen while its parent does; a transaction reparenting it to null
   * removes it.
   */
  public void release() {
    mReleased = true;
  }

  @Override protected void finalize() throws Throwable {
    try { mReleased = true; } finally { super.finalize(); }
  }

  @Override public String toString() {
    return "Surface(name=" + mName + ")/@0x" + Integer.toHexString(System.identityHashCode(this));
  }

  // ---- parcels: a registry number (the layer stays in the app)
  private static final HashMap<Integer, java.lang.ref.WeakReference<Layer>> sRegistry = new HashMap<>();

  @Override public int describeContents() { return 0; }

  @Override public void writeToParcel(Parcel dest, int flags) {
    if (mLayer == null || mReleased) {
      dest.writeInt(0);
    } else {
      synchronized (sRegistry) { sRegistry.put(mLayer.id, new java.lang.ref.WeakReference<>(mLayer)); }
      dest.writeInt(mLayer.id);
    }
    dest.writeString(mName);
    if ((flags & Parcelable.PARCELABLE_WRITE_RETURN_VALUE) != 0) release();
  }

  /** takes on the parceled handle's layer */
  public void readFromParcel(Parcel in) {
    if (in == null) throw new IllegalArgumentException("source must not be null");
    int id = in.readInt();
    mName = in.readString();
    Layer l = null;
    if (id != 0) synchronized (sRegistry) { java.lang.ref.WeakReference<Layer> w = sRegistry.get(id); l = w == null ? null : w.get(); }
    mLayer = l;
    mReleased = l == null;
  }

  public static final Parcelable.Creator<SurfaceControl> CREATOR = new Parcelable.Creator<SurfaceControl>() {
    @Override public SurfaceControl createFromParcel(Parcel in) {
      SurfaceControl sc = new SurfaceControl((Layer) null, null);
      sc.readFromParcel(in);
      return sc;
    }
    @Override public SurfaceControl[] newArray(int size) { return new SurfaceControl[size]; }
  };

  // ---------------------------------------------------------------- Builder

  public static class Builder {
    private String mName;
    private int mWidth, mHeight, mFormat = android.graphics.PixelFormat.OPAQUE;
    private boolean mHidden, mOpaque;
    private SurfaceControl mParent;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { }
    public Builder() { }

    /** a new layer: a child of the parent if one was set (shown, unless hidden, where it is) */
    public SurfaceControl build() {
      if (mWidth < 0 || mHeight < 0) throw new IllegalStateException("width and height must be positive or unset");
      if (mName == null) {
        android.util.Log.w("SurfaceControl", "Missing name for SurfaceControl", new Throwable());
        throw new IllegalArgumentException("name must not be null");
      }
      Layer l = new Layer(mName);
      l.bufferWidth = mWidth;
      l.bufferHeight = mHeight;
      l.format = mFormat;
      l.opaque = mOpaque;
      l.visible = !mHidden;
      if (mParent != null) {
        mParent.checkNotReleased();
        l.reparent(mParent.mLayer);
        changed();
      }
      return new SurfaceControl(l, mName);
    }

    public Builder setName(String name) { mName = name; return this; }
    public Builder setBufferSize(int width, int height) {
      if (width < 0 || height < 0) throw new IllegalArgumentException("width and height must be positive");
      mWidth = width;
      mHeight = height;
      return this;
    }
    public Builder setFormat(int format) { mFormat = format; return this; }
    public Builder setHidden(boolean hidden) { mHidden = hidden; return this; }
    public Builder setOpaque(boolean opaque) { mOpaque = opaque; return this; }
    public Builder setParent(SurfaceControl parent) { mParent = parent; return this; }
  }

  // ---------------------------------------------------------------- Transaction

  public interface TransactionCommittedListener {
    void onTransactionCommitted();
  }

  public static final class TransactionStats {
    private final long mLatchTimeNanos;
    private final SyncFence mPresentFence;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public TransactionStats(a2w.Hidden hidden) { this(0, SyncFence.createEmpty()); }
    TransactionStats(long latchTimeNanos, SyncFence presentFence) {
      mLatchTimeNanos = latchTimeNanos;
      mPresentFence = presentFence;
    }
    /** when the transaction's buffers were latched: the frame that drew them */
    public long getLatchTimeNanos() { return mLatchTimeNanos; }
    /** the fence of the frame's presentation (the page presents when it has drawn: an empty fence) */
    public SyncFence getPresentFence() { return mPresentFence; }
  }

  /** @deprecated (API 34's) see android.window.TrustedPresentationThresholds */
  @Deprecated
  public static final class TrustedPresentationThresholds {
    final float mMinAlpha;
    final float mMinFractionRendered;
    final int mStabilityRequirementMs;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public TrustedPresentationThresholds(a2w.Hidden hidden) { this(1, 1, 1); }
    public TrustedPresentationThresholds(float minAlpha, float minFractionRendered, int stabilityRequirementMs) {
      mMinAlpha = minAlpha;
      mMinFractionRendered = minFractionRendered;
      mStabilityRequirementMs = stabilityRequirementMs;
      if (mMinAlpha <= 0 || mMinFractionRendered <= 0 || mStabilityRequirementMs < 1) {
        throw new IllegalArgumentException("TrustedPresentationThresholds values are invalid");
      }
    }
  }

  /**
   * Changes to layers, applied together. Each change is recorded and done when the transaction is applied (then the
   * transaction is empty again); merging takes another transaction's changes. The page redraws the next frame.
   */
  public static class Transaction implements java.io.Closeable, Parcelable {
    private ArrayList<Runnable> mOps = new ArrayList<>();
    private ArrayList<Object[]> mCommitted = new ArrayList<>();
    private ArrayList<Object[]> mCompleted = new ArrayList<>();
    private long mDesiredPresentTimeNanos = -1;
    private long mFrameTimelineVsyncId = -1;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Transaction(a2w.Hidden hidden) { }
    public Transaction() { }

    private Transaction op(SurfaceControl sc, Consumer<Layer> change) {
      checkPreconditions(sc);
      final Layer l = sc.mLayer;
      mOps.add(() -> change.accept(l));
      return this;
    }

    /** (hidden) */
    protected void checkPreconditions(SurfaceControl sc) {
      sc.checkNotReleased();
    }

    /** applies the changes (at the desired present time, if one was set) and empties the transaction */
    public void apply() {
      final ArrayList<Runnable> ops = mOps;
      final ArrayList<Object[]> committed = mCommitted, completed = mCompleted;
      final long when = mDesiredPresentTimeNanos;
      mOps = new ArrayList<>();
      mCommitted = new ArrayList<>();
      mCompleted = new ArrayList<>();
      mDesiredPresentTimeNanos = -1;
      mFrameTimelineVsyncId = -1;
      Runnable doApply = () -> {
        for (Runnable r : ops) {
          try { r.run(); } catch (RuntimeException e) { a2w.Host.uncaught(e); }
        }
        changed();
        trustedPresentationChanged();
        for (Object[] c : committed) ((Executor) c[0]).execute(((TransactionCommittedListener) c[1])::onTransactionCommitted);
        if (!completed.isEmpty()) {
          a2w.Windows.afterNextFrame(() -> {
            TransactionStats stats = new TransactionStats(System.nanoTime(), SyncFence.createEmpty());
            for (Object[] c : completed) {
              @SuppressWarnings("unchecked") Consumer<TransactionStats> f = (Consumer<TransactionStats>) c[1];
              ((Executor) c[0]).execute(() -> f.accept(stats));
            }
          });
        }
      };
      long delayMs = when < 0 ? 0 : (when - System.nanoTime()) / 1000000L;
      if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper() && delayMs <= 0) doApply.run();
      else a2w.ViewRoot.mainHandler().postDelayed(doApply, Math.max(0, delayMs));
    }

    /** drops the changes without applying them */
    @Override public void close() {
      mOps.clear();
      mCommitted.clear();
      mCompleted.clear();
    }

    /** takes the other transaction's changes (and listeners); the other one is left empty */
    public Transaction merge(Transaction other) {
      if (this == other) return this;
      mOps.addAll(other.mOps);
      mCommitted.addAll(other.mCommitted);
      mCompleted.addAll(other.mCompleted);
      if (other.mDesiredPresentTimeNanos >= 0) mDesiredPresentTimeNanos = other.mDesiredPresentTimeNanos;
      other.mOps = new ArrayList<>();
      other.mCommitted = new ArrayList<>();
      other.mCompleted = new ArrayList<>();
      other.mDesiredPresentTimeNanos = -1;
      return this;
    }

    public Transaction addTransactionCommittedListener(Executor executor, TransactionCommittedListener listener) {
      mCommitted.add(new Object[] {java.util.Objects.requireNonNull(executor), java.util.Objects.requireNonNull(listener)});
      return this;
    }

    public Transaction addTransactionCompletedListener(Executor executor, Consumer<TransactionStats> listener) {
      mCompleted.add(new Object[] {java.util.Objects.requireNonNull(executor), java.util.Objects.requireNonNull(listener)});
      return this;
    }

    public Transaction setVisibility(SurfaceControl sc, boolean visible) { return op(sc, l -> l.visible = visible); }
    public Transaction setPosition(SurfaceControl sc, float x, float y) { return op(sc, l -> { l.x = x; l.y = y; }); }
    public Transaction setScale(SurfaceControl sc, float scaleX, float scaleY) { return op(sc, l -> { l.scaleX = scaleX; l.scaleY = scaleY; }); }
    public Transaction setLayer(SurfaceControl sc, int z) { return op(sc, l -> l.z = z); }
    public Transaction setAlpha(SurfaceControl sc, float alpha) { return op(sc, l -> l.alpha = Math.max(0, Math.min(1, alpha))); }
    public Transaction setOpaque(SurfaceControl sc, boolean isOpaque) { return op(sc, l -> l.opaque = isOpaque); }
    public Transaction setCrop(SurfaceControl sc, Rect crop) {
      final Rect c = crop == null ? null : new Rect(crop);
      return op(sc, l -> l.crop = c);
    }
    public Transaction setBufferSize(SurfaceControl sc, int w, int h) {
      return op(sc, l -> { l.bufferWidth = w; l.bufferHeight = h; });
    }
    public Transaction setBufferTransform(SurfaceControl sc, int transform) { return op(sc, l -> l.transform = transform); }
    /** the source crop, the frame the layer fills on its parent, and a rotation (Surface.ROTATION_*) */
    public Transaction setGeometry(SurfaceControl sc, Rect sourceCrop, Rect destFrame, int orientation) {
      final Rect src = sourceCrop == null ? null : new Rect(sourceCrop), dst = destFrame == null ? null : new Rect(destFrame);
      final int t = orientation == Surface.ROTATION_90 ? BUFFER_TRANSFORM_ROTATE_90 : orientation == Surface.ROTATION_180 ? BUFFER_TRANSFORM_ROTATE_180
          : orientation == Surface.ROTATION_270 ? BUFFER_TRANSFORM_ROTATE_270 : BUFFER_TRANSFORM_IDENTITY;
      return op(sc, l -> { l.crop = src; l.destFrame = dst; l.transform = t; });
    }
    public Transaction reparent(SurfaceControl sc, SurfaceControl newParent) {
      checkPreconditions(sc);
      if (newParent != null) newParent.checkNotReleased();
      final Layer l = sc.mLayer, p = newParent == null ? null : newParent.mLayer;
      mOps.add(() -> {
        // (a layer can't become its own ancestor)
        for (Layer a = p; a != null; a = a.parent) if (a == l) return;
        l.reparent(p);
        if (p == null && l.buffer != null) { /* off screen: the buffer stays the layer's until it is replaced */ }
      });
      return this;
    }

    public Transaction setBuffer(SurfaceControl sc, HardwareBuffer buffer) { return setBuffer(sc, buffer, null, null); }
    public Transaction setBuffer(SurfaceControl sc, HardwareBuffer buffer, SyncFence fence) { return setBuffer(sc, buffer, fence, null); }
    /** the buffer the layer shows (null clears it); the release callback hears when it is replaced */
    public Transaction setBuffer(SurfaceControl sc, HardwareBuffer buffer, SyncFence fence, Consumer<SyncFence> releaseCallback) {
      return op(sc, l -> {
        if (fence != null && fence.isValid()) fence.awaitForever();
        l.setBuffer(buffer, releaseCallback);
      });
    }

    public Transaction setDamageRegion(SurfaceControl sc, Region region) {
      final Region r = region == null ? null : new Region(region);
      return op(sc, l -> l.damage = r);
    }
    public Transaction setDataSpace(SurfaceControl sc, int dataspace) { return op(sc, l -> l.dataSpace = dataspace); }
    public Transaction setDesiredHdrHeadroom(SurfaceControl sc, float desiredRatio) {
      checkPreconditions(sc);
      if (!Float.isFinite(desiredRatio) || (desiredRatio != 0 && desiredRatio < 1.0f)) {
        throw new IllegalArgumentException("desiredRatio must be finite && >= 1.0f or 0; got " + desiredRatio);
      }
      return op(sc, l -> l.hdrHeadroom = desiredRatio);
    }
    public Transaction setExtendedRangeBrightness(SurfaceControl sc, float currentBufferRatio, float desiredRatio) {
      checkPreconditions(sc);
      if (!Float.isFinite(currentBufferRatio) || currentBufferRatio < 1.0f) {
        throw new IllegalArgumentException("currentBufferRatio must be finite && >= 1.0f; got " + currentBufferRatio);
      }
      if (!Float.isFinite(desiredRatio) || desiredRatio < 1.0f) {
        throw new IllegalArgumentException("desiredRatio must be finite && >= 1.0f; got " + desiredRatio);
      }
      return op(sc, l -> { l.currentBufferRatio = currentBufferRatio; l.desiredRatio = desiredRatio; });
    }
    public Transaction setFrameRate(SurfaceControl sc, float frameRate, int compatibility) {
      return setFrameRate(sc, frameRate, compatibility, Surface.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS);
    }
    public Transaction setFrameRate(SurfaceControl sc, float frameRate, int compatibility, int changeFrameRateStrategy) {
      checkPreconditions(sc);
      if (Float.isNaN(frameRate) || Float.isInfinite(frameRate) || frameRate < 0) {
        throw new IllegalArgumentException("Invalid argument to setFrameRate()");
      }
      if (compatibility != Surface.FRAME_RATE_COMPATIBILITY_DEFAULT && compatibility != Surface.FRAME_RATE_COMPATIBILITY_FIXED_SOURCE) {
        throw new IllegalArgumentException("Invalid compatibility value " + compatibility);
      }
      if (changeFrameRateStrategy != Surface.CHANGE_FRAME_RATE_ONLY_IF_SEAMLESS && changeFrameRateStrategy != Surface.CHANGE_FRAME_RATE_ALWAYS) {
        throw new IllegalArgumentException("Invalid changeFrameRateStrategy value " + changeFrameRateStrategy);
      }
      return op(sc, l -> { l.frameRate = frameRate; l.frameRateCompatibility = compatibility; l.changeFrameRateStrategy = changeFrameRateStrategy; });
    }
    public Transaction clearFrameRate(SurfaceControl sc) { return op(sc, l -> { l.frameRate = 0; l.frameRateCompatibility = 0; }); }
    /** the transaction applies at (not before) this time */
    public Transaction setDesiredPresentTimeNanos(long desiredPresentTimeNanos) {
      mDesiredPresentTimeNanos = desiredPresentTimeNanos;
      return this;
    }
    /** the frame the transaction belongs to (the page's frames have no timeline: kept) */
    public Transaction setFrameTimeline(long vsyncId) {
      mFrameTimelineVsyncId = vsyncId;
      return this;
    }

    /**
     * The listener hears true once the layer has been shown at the thresholds (alpha, the fraction of it within its
     * window's bounds) for the time they require, and false when it no longer is.
     */
    public Transaction setTrustedPresentationCallback(SurfaceControl sc, TrustedPresentationThresholds thresholds, Executor executor,
        Consumer<Boolean> listener) {
      java.util.Objects.requireNonNull(thresholds);
      java.util.Objects.requireNonNull(executor);
      java.util.Objects.requireNonNull(listener);
      return op(sc, l -> {
        l.tpThresholds = thresholds;
        l.tpExecutor = executor;
        l.tpListener = listener;
        l.tpInside = false;
        l.tpSince = -1;
        synchronized (TRUSTED) { if (!TRUSTED.contains(l)) TRUSTED.add(l); }
      });
    }
    public Transaction clearTrustedPresentationCallback(SurfaceControl sc) {
      return op(sc, l -> {
        l.tpListener = null;
        l.tpExecutor = null;
        l.tpThresholds = null;
        synchronized (TRUSTED) { TRUSTED.remove(l); }
      });
    }

    // ---- parcels: the changes stay in the app (a registry number)
    private static final HashMap<Integer, Transaction> sParceled = new HashMap<>();
    private static int sNextParcel = 1;

    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(Parcel dest, int flags) {
      Transaction copy = new Transaction();
      copy.mOps.addAll(mOps);
      copy.mCommitted.addAll(mCommitted);
      copy.mCompleted.addAll(mCompleted);
      copy.mDesiredPresentTimeNanos = mDesiredPresentTimeNanos;
      int id;
      synchronized (sParceled) { id = sNextParcel++; sParceled.put(id, copy); }
      dest.writeInt(id);
    }

    public static final Parcelable.Creator<Transaction> CREATOR = new Parcelable.Creator<Transaction>() {
      @Override public Transaction createFromParcel(Parcel in) {
        int id = in.readInt();
        Transaction t;
        synchronized (sParceled) { t = sParceled.remove(id); }
        Transaction out = new Transaction();
        if (t != null) out.merge(t);
        return out;
      }
      @Override public Transaction[] newArray(int size) { return new Transaction[size]; }
    };
  }

  // ---------------------------------------------------------------- trusted presentation

  private static final ArrayList<Layer> TRUSTED = new ArrayList<>();
  private static boolean sTrustedCheckPosted;

  /** checks the layers with trusted presentation callbacks again (after changes, and while one is waiting out its time) */
  static void trustedPresentationChanged() {
    synchronized (TRUSTED) {
      if (TRUSTED.isEmpty() || sTrustedCheckPosted) return;
      sTrustedCheckPosted = true;
    }
    a2w.Windows.afterNextFrame(SurfaceControl::checkTrusted);
  }

  private static void checkTrusted() {
    ArrayList<Layer> layers;
    synchronized (TRUSTED) { sTrustedCheckPosted = false; layers = new ArrayList<>(TRUSTED); }
    long now = android.os.SystemClock.uptimeMillis();
    long nextCheck = Long.MAX_VALUE;
    for (Layer l : layers) {
      TrustedPresentationThresholds t = l.tpThresholds;
      if (t == null || l.tpListener == null) continue;
      boolean meets = l.shown() && l.effectiveAlpha() >= t.mMinAlpha && fractionShown(l) >= t.mMinFractionRendered;
      if (!meets) {
        l.tpSince = -1;
        if (l.tpInside) { l.tpInside = false; notifyTrusted(l, false); }
        continue;
      }
      if (l.tpInside) continue;
      if (l.tpSince < 0) l.tpSince = now;
      long due = l.tpSince + t.mStabilityRequirementMs;
      if (now >= due) { l.tpInside = true; notifyTrusted(l, true); }
      else nextCheck = Math.min(nextCheck, due);
    }
    if (nextCheck != Long.MAX_VALUE) {
      a2w.ViewRoot.mainHandler().postAtTime(() -> { changed(); trustedPresentationChanged(); }, nextCheck);
    }
  }

  private static void notifyTrusted(Layer l, boolean inside) {
    final Consumer<Boolean> f = l.tpListener;
    Executor e = l.tpExecutor;
    if (f != null && e != null) e.execute(() -> f.accept(inside));
  }

  /** the fraction of the layer's area inside its root's bounds (the owning view's or window's) */
  private static float fractionShown(Layer l) {
    float w = l.width() * Math.abs(l.scaleX), h = l.height() * Math.abs(l.scaleY);
    if (w <= 0 || h <= 0) return 0;
    RectF r = new RectF(0, 0, l.width(), l.height());
    for (Layer a = l; a != null; a = a.parent) {
      if (a.crop != null && !a.crop.isEmpty() && !r.intersect(new RectF(a.crop))) return 0;
      r.set(r.left * a.scaleX + a.x, r.top * a.scaleY + a.y, r.right * a.scaleX + a.x, r.bottom * a.scaleY + a.y);
      if (a.parent == null) {
        int bw = a.ownerView != null ? a.ownerView.getWidth() : a.ownerRoot != null ? a.ownerRoot.windowWidth() : 0;
        int bh = a.ownerView != null ? a.ownerView.getHeight() : a.ownerRoot != null ? a.ownerRoot.windowHeight() : 0;
        if (!r.intersect(0, 0, bw, bh)) return 0;
      }
    }
    return Math.min(1, r.width() * r.height() / (w * h));
  }
}
