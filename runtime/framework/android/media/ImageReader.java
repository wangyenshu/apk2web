// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.media;

import a2w.media.Images;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.Surface;
import java.util.ArrayDeque;

/**
 * A consumer of frames: its surface's frames (a canvas, a decoder's output, an ImageWriter's images) become images
 * in the reader's format (RGB formats as they are, YUV converted with BT.601 full range, JPEG compressed), queued until
 * acquired. As a buffer queue of maxImages, the oldest queued frame is dropped when every buffer is taken.
 */
public class ImageReader implements java.lang.AutoCloseable {
  private int mWidth, mHeight, mFormat, mMaxImages;
  private long mUsage;
  private int mHardwareBufferFormat, mDataSpace;
  private final ArrayDeque<Images.Planar> mQueue = new ArrayDeque<>();
  private int mAcquired;
  private boolean mClosed;
  private Surface mSurface;
  private OnImageAvailableListener mListener;
  private android.os.Handler mHandler;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ImageReader(a2w.Hidden hidden) { }

  private ImageReader(int width, int height, int format, int maxImages, long usage, int hardwareBufferFormat, int dataSpace) {
    if (width < 1 || height < 1) throw new IllegalArgumentException("The image dimensions must be positive");
    if (maxImages < 1) throw new IllegalArgumentException("Maximum outstanding image count must be at least 1");
    if (format == android.graphics.ImageFormat.NV21) throw new IllegalArgumentException("NV21 format is not supported");
    mWidth = width; mHeight = height; mFormat = format; mMaxImages = maxImages; mUsage = usage;
    mHardwareBufferFormat = hardwareBufferFormat; mDataSpace = dataSpace;
    mSurface = Surface.a2w$forConsumer(new Consumer(), "ImageReader");
  }

  public static android.media.ImageReader newInstance(int width, int height, int format, int maxImages) {
    return newInstance(width, height, format, maxImages, format == android.graphics.ImageFormat.PRIVATE ? 0 : android.hardware.HardwareBuffer.USAGE_CPU_READ_OFTEN);
  }
  public static android.media.ImageReader newInstance(int width, int height, int format, int maxImages, long usage) {
    return new ImageReader(width, height, format, maxImages, usage, Images.hardwareBufferFormat(format), Images.dataSpace(format));
  }

  public int getWidth() { return mWidth; }
  public int getHeight() { return mHeight; }
  public int getImageFormat() { return mFormat; }
  public int getMaxImages() { return mMaxImages; }
  public long getUsage() { return mUsage; }
  public int getHardwareBufferFormat() { return mHardwareBufferFormat; }
  public int getDataSpace() { return mDataSpace; }
  public android.view.Surface getSurface() { return mSurface; }

  public android.media.Image acquireLatestImage() {
    Images.Planar latest = null;
    synchronized (this) {
      check();
      if (mAcquired >= mMaxImages) throw new IllegalStateException("maxImages (" + mMaxImages + ") has already been acquired, call #close before acquiring more.");
      while (!mQueue.isEmpty()) {
        if (latest != null) { latest.a2w$discard(); }
        latest = mQueue.poll();
      }
      if (latest == null) return null;
      if (mAcquired >= mMaxImages) { mQueue.addFirst(latest); throw new IllegalStateException("maxImages (" + mMaxImages + ") has already been acquired, call #close before acquiring more."); }
      mAcquired++;
    }
    return latest;
  }
  public android.media.Image acquireNextImage() {
    synchronized (this) {
      check();
      // (a buffer slot first: all of them held is an error even with nothing new)
      if (mAcquired >= mMaxImages) throw new IllegalStateException("maxImages (" + mMaxImages + ") has already been acquired, call #close before acquiring more.");
      if (mQueue.isEmpty()) return null;
      mAcquired++;
      return mQueue.poll();
    }
  }
  private void check() { if (mClosed) throw new IllegalStateException("ImageReader is closed"); }

  public void close() {
    synchronized (this) {
      if (mClosed) return;
      mClosed = true;
      for (Images.Planar p : mQueue) p.a2w$discard();
      mQueue.clear();
      mListener = null;
    }
    mSurface.release();
  }
  @Override protected void finalize() throws java.lang.Throwable { try { close(); } finally { super.finalize(); } }
  public void discardFreeBuffers() { synchronized (this) { check(); } }

  public void setOnImageAvailableListener(android.media.ImageReader.OnImageAvailableListener listener, android.os.Handler handler) {
    synchronized (this) {
      if (listener != null) {
        android.os.Looper looper = handler != null ? handler.getLooper() : android.os.Looper.myLooper();
        if (looper == null) throw new IllegalArgumentException("handler is null but the current thread is not a looper");
        mHandler = handler != null ? handler : new android.os.Handler(looper);
      } else mHandler = null;
      mListener = listener;
    }
  }

  /** @hide the listener runs on the executor (MultiResolutionImageReader's) */
  public void setOnImageAvailableListenerWithExecutor(OnImageAvailableListener listener, java.util.concurrent.Executor executor) {
    if (listener != null && executor == null) throw new IllegalArgumentException("executor must not be null when listener is set");
    synchronized (this) {
      mListener = listener;
      mHandler = listener == null ? null : new android.os.Handler(android.os.Looper.getMainLooper()) {
        @Override public boolean sendMessageAtTime(android.os.Message msg, long uptimeMillis) {
          Runnable r = msg.getCallback();
          if (r != null) { executor.execute(r); return true; }
          return super.sendMessageAtTime(msg, uptimeMillis);
        }
      };
    }
  }
  /** @hide the next image, or null (also when every image is acquired) */
  public android.media.Image acquireNextImageNoThrowISE() {
    try { return acquireNextImage(); } catch (IllegalStateException e) { return null; }
  }

  /** (runtime) a frame for the reader: kept as an image of its format */
  void a2w$queue(int[] argb, int w, int h, long timestamp, Bitmap source) {
    final Images.Planar[] holder = new Images.Planar[1];
    Images.Planar img = Images.fromPixels(mFormat, w, h, argb, timestamp, () -> released(holder[0]));
    if (img == null) img = Images.fromPixels(Images.RGBA_8888, w, h, argb, timestamp, () -> released(holder[0]));
    holder[0] = img;
    final int hbf = mHardwareBufferFormat;
    final long usage = mUsage;
    img.hardwareBuffer = () -> {
      android.hardware.HardwareBuffer hb = android.hardware.HardwareBuffer.create(w, h, hbf == 34 || hbf == 33 || hbf == 35 ? android.hardware.HardwareBuffer.RGBA_8888 : hbf, 1, usage == 0 ? android.hardware.HardwareBuffer.USAGE_CPU_READ_OFTEN : usage);
      Bitmap px = hb.a2w$pixels();
      if (px != null) px.setPixels(argb, 0, w, 0, 0, w, h);
      return hb;
    };
    if (mFormat == Images.PRIVATE) img.source = Bitmap.createBitmap(argb, w, h, Bitmap.Config.ARGB_8888);
    OnImageAvailableListener l; android.os.Handler hd;
    synchronized (this) {
      if (mClosed) { img.a2w$discard(); return; }
      // a full queue drops its oldest frame (the producer would wait for a buffer)
      while (mQueue.size() + mAcquired >= mMaxImages && !mQueue.isEmpty()) mQueue.poll().a2w$discard();
      if (mQueue.size() + mAcquired >= mMaxImages) { img.a2w$discard(); return; }
      mQueue.add(img);
      l = mListener; hd = mHandler;
    }
    if (l != null && hd != null) hd.post(() -> { if (!mClosed) l.onImageAvailable(this); });
  }
  private void released(Images.Planar img) {
    synchronized (this) { if (mAcquired > 0) mAcquired--; }
  }
  /** (runtime) the surface's consumer side, as ImageWriter hands images over directly */
  final class Consumer implements Surface.A2wConsumer {
    Bitmap frame;
    @Override public Canvas lock(int width, int height) {
      if (frame == null) frame = Bitmap.createBitmap(mWidth, mHeight, Bitmap.Config.ARGB_8888);
      return new Canvas(frame);
    }
    @Override public void post(Canvas c, long timestampNs) {
      if (frame == null) return;
      int[] px = new int[mWidth * mHeight];
      frame.getPixels(px, 0, mWidth, 0, 0, mWidth, mHeight);
      a2w$queue(px, mWidth, mHeight, timestampNs, frame);
    }
    @Override public boolean valid() { return !mClosed; }
    @Override public int[] info() {
      // (the HAL formats: JPEG is a blob; the private format is the implementation's)
      int hal = mFormat == android.graphics.ImageFormat.JPEG ? 0x21 : mFormat == android.graphics.ImageFormat.PRIVATE ? 0x22 : mFormat;
      return new int[] {mWidth, mHeight, hal, 3};
    }
    ImageReader reader() { return ImageReader.this; }
  }
  /** (runtime) the reader behind a surface, if it is one's */
  static ImageReader a2w$readerOf(Surface s) {
    Surface.A2wConsumer c = s == null ? null : s.a2w$consumer();
    return c instanceof Consumer ? ((Consumer) c).reader() : null;
  }

  public static final class Builder {
    private final int mWidth, mHeight;
    private int mMaxImages = 1, mImageFormat = android.graphics.ImageFormat.UNKNOWN, mHardwareBufferFormat = android.hardware.HardwareBuffer.RGBA_8888;
    private int mDataSpace = android.hardware.DataSpace.DATASPACE_UNKNOWN;
    private long mUsage = android.hardware.HardwareBuffer.USAGE_CPU_READ_OFTEN;
    private boolean mUseLegacyImageFormat;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { this(1, 1); }
    public Builder(int width, int height) { mWidth = width; mHeight = height; }
    public android.media.ImageReader.Builder setMaxImages(int maxImages) { mMaxImages = maxImages; return this; }
    public android.media.ImageReader.Builder setUsage(long usage) { mUsage = usage; return this; }
    public android.media.ImageReader.Builder setImageFormat(int imageFormat) { mImageFormat = imageFormat; mUseLegacyImageFormat = true; mHardwareBufferFormat = Images.hardwareBufferFormat(imageFormat); mDataSpace = Images.dataSpace(imageFormat); return this; }
    public android.media.ImageReader.Builder setDefaultHardwareBufferFormat(int hardwareBufferFormat) { mHardwareBufferFormat = hardwareBufferFormat; mUseLegacyImageFormat = false; mImageFormat = android.graphics.ImageFormat.UNKNOWN; return this; }
    public android.media.ImageReader.Builder setDefaultDataSpace(int dataSpace) { mDataSpace = dataSpace; mUseLegacyImageFormat = false; mImageFormat = android.graphics.ImageFormat.UNKNOWN; return this; }
    public android.media.ImageReader build() {
      int format = mUseLegacyImageFormat ? mImageFormat : publicFormat(mHardwareBufferFormat, mDataSpace);
      return new ImageReader(mWidth, mHeight, format, mMaxImages, mUsage, mHardwareBufferFormat, mDataSpace);
    }
    /** a hardware buffer format and data space as the public image format (PublicFormatUtils) */
    static int publicFormat(int hbf, int dataSpace) {
      if (hbf == 33) return dataSpace == 4096 ? 257 : dataSpace == 4100 ? 1212500294 : android.graphics.ImageFormat.JPEG;
      if (hbf == 35) return android.graphics.ImageFormat.YUV_420_888;
      return hbf;
    }
  }

  public interface OnImageAvailableListener {
    void onImageAvailable(android.media.ImageReader reader);
  }
}
