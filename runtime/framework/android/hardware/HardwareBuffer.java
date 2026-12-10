// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.hardware;

import android.os.Parcel;
import android.os.Parcelable;

/**
 * A graphics buffer: its size, format, layers and usage, and for color formats an ARGB bitmap holding its pixels (a
 * bitmap wrapping the buffer shares them). Buffers cross parcels within the app by a registry number.
 */
public final class HardwareBuffer implements AutoCloseable, Parcelable {
  public static final int BLOB = 33;
  public static final int DS_24UI8 = 50;
  public static final int DS_FP32UI8 = 52;
  public static final int D_16 = 48;
  public static final int D_24 = 49;
  public static final int D_FP32 = 51;
  public static final int RGBA_10101010 = 59;
  public static final int RGBA_1010102 = 43;
  public static final int RGBA_8888 = 1;
  public static final int RGBA_FP16 = 22;
  public static final int RGBX_8888 = 2;
  public static final int RGB_565 = 4;
  public static final int RGB_888 = 3;
  public static final int RG_1616 = 58;
  public static final int R_16 = 57;
  public static final int R_8 = 56;
  public static final int S_UI8 = 53;
  public static final long USAGE_COMPOSER_OVERLAY = 2048L;
  public static final long USAGE_CPU_READ_OFTEN = 3L;
  public static final long USAGE_CPU_READ_RARELY = 2L;
  public static final long USAGE_CPU_WRITE_OFTEN = 48L;
  public static final long USAGE_CPU_WRITE_RARELY = 32L;
  public static final long USAGE_FRONT_BUFFER = 4294967296L;
  public static final long USAGE_GPU_COLOR_OUTPUT = 512L;
  public static final long USAGE_GPU_CUBE_MAP = 33554432L;
  public static final long USAGE_GPU_DATA_BUFFER = 16777216L;
  public static final long USAGE_GPU_MIPMAP_COMPLETE = 67108864L;
  public static final long USAGE_GPU_SAMPLED_IMAGE = 256L;
  public static final long USAGE_PROTECTED_CONTENT = 16384L;
  public static final long USAGE_SENSOR_DIRECT_DATA = 8388608L;
  public static final long USAGE_VIDEO_ENCODE = 65536L;
  public static final int YCBCR_420_888 = 35;
  public static final int YCBCR_P010 = 54;

  private int mWidth, mHeight, mFormat, mLayers;
  private long mUsage, mId;
  private boolean mClosed;
  private android.graphics.Bitmap mPixels;
  private static long sNextId = 1;
  private static final java.util.HashMap<Long, java.lang.ref.WeakReference<HardwareBuffer>> sRegistry = new java.util.HashMap<>();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public HardwareBuffer(a2w.Hidden hidden) { }

  private static boolean isSupportedFormat(int format) {
    switch (format) {
      case RGBA_8888: case RGBA_FP16: case RGBA_1010102: case RGBX_8888: case RGB_565: case RGB_888: case BLOB:
      case YCBCR_420_888: case D_16: case D_24: case DS_24UI8: case D_FP32: case DS_FP32UI8: case S_UI8: case YCBCR_P010:
      case R_8: case R_16: case RG_1616: case RGBA_10101010:
        return true;
      default:
        return false;
    }
  }
  /** (runtime) a color format, whose pixels a bitmap can hold */
  static boolean isColor(int format) {
    return format == RGBA_8888 || format == RGBA_FP16 || format == RGBA_1010102 || format == RGBX_8888 || format == RGB_565 || format == RGB_888 || format == RGBA_10101010;
  }

  public static HardwareBuffer create(int width, int height, int format, int layers, long usage) {
    if (!isSupportedFormat(format)) throw new IllegalArgumentException("Invalid pixel format " + format);
    if (width <= 0) throw new IllegalArgumentException("Invalid width " + width);
    if (height <= 0) throw new IllegalArgumentException("Invalid height " + height);
    if (layers <= 0) throw new IllegalArgumentException("Invalid layer count " + layers);
    if (format == BLOB && height != 1) throw new IllegalArgumentException("Height must be 1 when using the BLOB format");
    HardwareBuffer b = new HardwareBuffer((a2w.Hidden) null);
    b.mWidth = width;
    b.mHeight = height;
    b.mFormat = format;
    b.mLayers = layers;
    b.mUsage = usage;
    synchronized (sRegistry) { b.mId = sNextId++; sRegistry.put(b.mId, new java.lang.ref.WeakReference<>(b)); }
    return b;
  }

  public static boolean isSupported(int width, int height, int format, int layers, long usage) {
    if (!isSupportedFormat(format) || width <= 0 || height <= 0 || layers <= 0) return false;
    if (format == BLOB && height != 1) return false;
    // protected content and front buffers need a display pipeline the page doesn't have
    return (usage & (USAGE_PROTECTED_CONTENT | USAGE_FRONT_BUFFER)) == 0;
  }

  private void check(String what) {
    if (mClosed) throw new IllegalStateException("This HardwareBuffer has been closed and its " + what + " cannot be obtained.");
  }
  public int getWidth() { check("width"); return mWidth; }
  public int getHeight() { check("height"); return mHeight; }
  public int getFormat() { check("format"); return mFormat; }
  public int getLayers() { check("layer count"); return mLayers; }
  public long getUsage() { check("usage"); return mUsage; }
  public long getId() { check("id"); return mId; }

  public void close() {
    if (mClosed) return;
    mClosed = true;
    mPixels = null;
    synchronized (sRegistry) { sRegistry.remove(mId); }
  }
  public boolean isClosed() { return mClosed; }
  @Override protected void finalize() throws Throwable { try { close(); } finally { super.finalize(); } }

  /** (runtime) the pixels of a color buffer, transparent at first; null for other formats */
  public android.graphics.Bitmap a2w$pixels() {
    if (mClosed || !isColor(mFormat)) return null;
    if (mPixels == null) mPixels = android.graphics.Bitmap.createBitmap(mWidth, mHeight, android.graphics.Bitmap.Config.ARGB_8888);
    return mPixels;
  }

  public int describeContents() { return Parcelable.CONTENTS_FILE_DESCRIPTOR; }
  public void writeToParcel(Parcel dest, int flags) {
    if (mClosed) throw new IllegalStateException("This HardwareBuffer has been closed and cannot be written to a parcel.");
    dest.writeLong(mId);
  }
  public static final Parcelable.Creator<HardwareBuffer> CREATOR = new Parcelable.Creator<HardwareBuffer>() {
    public HardwareBuffer createFromParcel(Parcel in) {
      long id = in.readLong();
      synchronized (sRegistry) { java.lang.ref.WeakReference<HardwareBuffer> w = sRegistry.get(id); return w == null ? null : w.get(); }
    }
    public HardwareBuffer[] newArray(int size) { return new HardwareBuffer[size]; }
  };
}
