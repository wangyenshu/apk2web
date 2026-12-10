// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.media;

import a2w.media.Images;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.Surface;

/**
 * A producer of images for a surface: dequeued images are buffers of the writer's format, queued ones go to the
 * surface's consumer (an ImageReader takes them as they are; other consumers get the frame drawn through the surface).
 * The consumer is done with each at once, so the released listener hears of every queued image.
 */
public class ImageWriter implements java.lang.AutoCloseable {
  private Surface mSurface;
  private int mWidth, mHeight, mFormat, mMaxImages, mHardwareBufferFormat, mDataSpace;
  private long mUsage;
  private int mDequeued;
  private boolean mClosed;
  private OnImageReleasedListener mListener;
  private android.os.Handler mHandler;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ImageWriter(a2w.Hidden hidden) { }

  private ImageWriter(Surface surface, int maxImages, int format, int width, int height, long usage, int hbf, int dataSpace) {
    if (surface == null || maxImages < 1) throw new IllegalArgumentException("Illegal input argument: surface " + surface + ", maxImages: " + maxImages);
    if (!surface.isValid()) throw new IllegalArgumentException("Surface is invalid");
    mSurface = surface; mMaxImages = maxImages; mUsage = usage;
    ImageReader r = ImageReader.a2w$readerOf(surface);
    mFormat = format != android.graphics.ImageFormat.UNKNOWN ? format : r != null ? r.getImageFormat() : android.graphics.ImageFormat.PRIVATE;
    mWidth = width > 0 ? width : r != null ? r.getWidth() : 1;
    mHeight = height > 0 ? height : r != null ? r.getHeight() : 1;
    mHardwareBufferFormat = hbf != -1 ? hbf : Images.hardwareBufferFormat(mFormat);
    mDataSpace = dataSpace != -1 ? dataSpace : Images.dataSpace(mFormat);
  }

  public static android.media.ImageWriter newInstance(android.view.Surface surface, int maxImages) {
    return new ImageWriter(surface, maxImages, android.graphics.ImageFormat.UNKNOWN, -1, -1, 0, -1, -1);
  }
  public static android.media.ImageWriter newInstance(android.view.Surface surface, int maxImages, int format) {
    if (!isPublic(format)) throw new IllegalArgumentException("Invalid format is specified: " + format);
    return new ImageWriter(surface, maxImages, format, -1, -1, 0, -1, -1);
  }

  /** ImageFormat.isPublicFormat or PixelFormat.isPublicFormat */
  static boolean isPublic(int f) {
    switch (f) {
      case 1: case 2: case 3: case 4: case 16: case 17: case 20: case 32: case 34: case 35: case 36: case 37: case 38: case 39: case 40: case 41: case 42:
      case 54: case 256: case 257: case 4101: case 0x20203859: case 0x32315659: case 0x44363159: case 1212500294: case 1768253795: case 0x1002:
        return true;
      default: return false;
    }
  }

  public int getWidth() { return mWidth; }
  public int getHeight() { return mHeight; }
  public int getFormat() { return mFormat; }
  public int getMaxImages() { return mMaxImages; }
  public long getUsage() { return mUsage; }
  public int getHardwareBufferFormat() { return mHardwareBufferFormat; }
  public int getDataSpace() { return mDataSpace; }

  public android.media.Image dequeueInputImage() {
    synchronized (this) {
      if (mClosed) throw new IllegalStateException("ImageWriter is closed");
      if (mDequeued >= mMaxImages) throw new IllegalStateException("Already dequeued max number of Images " + mMaxImages);
      mDequeued++;
    }
    int[] px = new int[mWidth * mHeight];
    final Images.Planar[] holder = new Images.Planar[1];
    Images.Planar img = Images.fromPixels(mFormat == android.graphics.ImageFormat.PRIVATE ? Images.RGBA_8888 : mFormat, mWidth, mHeight, px, 0, () -> {
      synchronized (this) { if (mDequeued > 0) mDequeued--; }
    });
    if (img == null) throw new IllegalStateException("format " + mFormat + " is not writable here");
    holder[0] = img;
    return img;
  }

  public void queueInputImage(android.media.Image image) {
    if (image == null) throw new IllegalArgumentException("image shouldn't be null");
    synchronized (this) { if (mClosed) throw new IllegalStateException("ImageWriter is closed"); }
    int w = image.getWidth(), h = image.getHeight();
    long ts = image.getTimestamp();
    int[] px = Images.toPixels(image);
    ImageReader r = ImageReader.a2w$readerOf(mSurface);
    if (r != null) r.a2w$queue(px, w, h, ts, null);
    else {
      Canvas c = mSurface.a2w$lockCanvas(w, h);
      if (c != null) {
        c.drawBitmap(Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888), null, new android.graphics.Rect(0, 0, c.getWidth() > 0 ? c.getWidth() : w, c.getHeight() > 0 ? c.getHeight() : h), null);
        mSurface.a2w$setTimestamp(ts);
        mSurface.unlockCanvasAndPost(c);
      }
    }
    image.close();
    OnImageReleasedListener l; android.os.Handler hd;
    synchronized (this) { l = mListener; hd = mHandler; }
    if (l != null && hd != null) hd.post(() -> { if (!mClosed) l.onImageReleased(this); });
  }

  public void setOnImageReleasedListener(android.media.ImageWriter.OnImageReleasedListener listener, android.os.Handler handler) {
    synchronized (this) {
      if (listener != null) {
        android.os.Looper looper = handler != null ? handler.getLooper() : android.os.Looper.myLooper();
        if (looper == null) throw new IllegalArgumentException("handler is null but the current thread is not a looper");
        mHandler = handler != null ? handler : new android.os.Handler(looper);
      } else mHandler = null;
      mListener = listener;
    }
  }

  public void close() { synchronized (this) { mClosed = true; mListener = null; } }
  @Override protected void finalize() throws java.lang.Throwable { try { close(); } finally { super.finalize(); } }

  public static final class Builder {
    private final Surface mSurface;
    private int mWidth = -1, mHeight = -1, mMaxImages = 1, mImageFormat = android.graphics.ImageFormat.UNKNOWN;
    private int mHardwareBufferFormat = -1, mDataSpace = -1;
    private long mUsage = -1;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { mSurface = null; }
    public Builder(android.view.Surface surface) { this.mSurface = surface; }
    public android.media.ImageWriter.Builder setWidthAndHeight(int width, int height) { mWidth = width; mHeight = height; return this; }
    public android.media.ImageWriter.Builder setMaxImages(int maxImages) { mMaxImages = maxImages; return this; }
    public android.media.ImageWriter.Builder setImageFormat(int imageFormat) {
      if (!isPublic(imageFormat)) throw new IllegalArgumentException("Invalid imageFormat is specified: " + imageFormat);
      mImageFormat = imageFormat; return this;
    }
    public android.media.ImageWriter.Builder setHardwareBufferFormat(int hardwareBufferFormat) { mHardwareBufferFormat = hardwareBufferFormat; return this; }
    public android.media.ImageWriter.Builder setDataSpace(int dataSpace) { mDataSpace = dataSpace; return this; }
    public android.media.ImageWriter.Builder setUsage(long usage) { mUsage = usage; return this; }
    public android.media.ImageWriter build() {
      int format = mImageFormat != android.graphics.ImageFormat.UNKNOWN ? mImageFormat : mHardwareBufferFormat != -1 ? ImageReader.Builder.publicFormat(mHardwareBufferFormat, mDataSpace == -1 ? 0 : mDataSpace) : android.graphics.ImageFormat.UNKNOWN;
      return new ImageWriter(mSurface, mMaxImages, format, mWidth, mHeight, mUsage == -1 ? 0 : mUsage, mHardwareBufferFormat, mDataSpace);
    }
  }

  public interface OnImageReleasedListener {
    void onImageReleased(android.media.ImageWriter writer);
  }
}
