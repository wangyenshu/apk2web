package android.graphics;

import java.io.OutputStream;

/**
 * android.graphics.YuvImage: YUV data (NV21, YUY2, YUV_420_888 planes or 10-bit YCBCR_P010) compressed to JPEG through
 * the page's encoder, after a full-range BT.601 conversion (JPEG's own YCbCr), as Android's encoder feeds libjpeg.
 * compressToJpegR writes the SDR image as a plain JPEG: there is no gain map encoder here.
 */
public class YuvImage {
  private final byte[] mData;
  private final int mFormat, mWidth, mHeight;
  private final int[] mStrides;
  private final ColorSpace mColorSpace;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public YuvImage(a2w.Hidden hidden) { mData = null; mFormat = mWidth = mHeight = 0; mStrides = null; mColorSpace = null; }

  public YuvImage(byte[] yuv, int format, int width, int height, int[] strides) {
    this(yuv, format, width, height, strides, ColorSpace.get(ColorSpace.Named.SRGB));
  }

  public YuvImage(byte[] yuv, int format, int width, int height, int[] strides, ColorSpace colorSpace) {
    if (format != ImageFormat.NV21 && format != ImageFormat.YUY2 && format != ImageFormat.YCBCR_P010 && format != ImageFormat.YUV_420_888)
      throw new IllegalArgumentException("only supports the following ImageFormat:NV21, YUY2, YCBCR_P010 or YUV_420_888");
    if (width <= 0 || height <= 0) throw new IllegalArgumentException("width and height must large than 0");
    if (yuv == null) throw new IllegalArgumentException("yuv cannot be null");
    if (colorSpace == null) throw new IllegalArgumentException("ColorSpace cannot be null");
    mData = yuv;
    mFormat = format;
    mWidth = width;
    mHeight = height;
    mColorSpace = colorSpace;
    mStrides = strides != null ? strides : strides(width, format);
  }

  private static int[] strides(int width, int format) {
    switch (format) {
      case ImageFormat.NV21: return new int[] {width, width};
      case ImageFormat.YUY2: return new int[] {width * 2};
      case ImageFormat.YCBCR_P010: return new int[] {width * 2, width * 2};
      default: return new int[] {width, (width + 1) / 2, (width + 1) / 2};
    }
  }

  public byte[] getYuvData() { return mData; }

  public int getYuvFormat() { return mFormat; }

  public int[] getStrides() { return mStrides; }

  public int getWidth() { return mWidth; }

  public int getHeight() { return mHeight; }

  public ColorSpace getColorSpace() { return mColorSpace; }

  private static int clamp(double v) { return v < 0 ? 0 : v > 255 ? 255 : (int) Math.round(v); }

  private static int argb(int y, int u, int v) {
    double cb = u - 128, cr = v - 128;
    return 0xff000000 | clamp(y + 1.402 * cr) << 16 | clamp(y - 0.344136 * cb - 0.714136 * cr) << 8 | clamp(y + 1.772 * cb);
  }

  private int lum(int x, int y) {
    if (mFormat == ImageFormat.YUY2) return mData[y * mStrides[0] + x * 2] & 0xff;
    if (mFormat == ImageFormat.YCBCR_P010) {
      int i = y * mStrides[0] + x * 2;
      return ((mData[i] & 0xff) | (mData[i + 1] & 0xff) << 8) >>> 8;
    }
    return mData[y * mStrides[0] + x] & 0xff;
  }

  /** the pixel's {u, v} */
  private void chroma(int x, int y, int[] uv) {
    switch (mFormat) {
      case ImageFormat.NV21: {
        int i = mHeight * mStrides[0] + (y / 2) * mStrides[1] + (x / 2) * 2;
        uv[1] = mData[i] & 0xff;
        uv[0] = mData[i + 1] & 0xff;
        break;
      }
      case ImageFormat.YUY2: {
        int i = y * mStrides[0] + (x / 2) * 4;
        uv[0] = mData[i + 1] & 0xff;
        uv[1] = mData[i + 3] & 0xff;
        break;
      }
      case ImageFormat.YCBCR_P010: {
        int i = mHeight * mStrides[0] + (y / 2) * mStrides[1] + (x / 2) * 4;
        uv[0] = ((mData[i] & 0xff) | (mData[i + 1] & 0xff) << 8) >>> 8;
        uv[1] = ((mData[i + 2] & 0xff) | (mData[i + 3] & 0xff) << 8) >>> 8;
        break;
      }
      default: {
        int ySize = mHeight * mStrides[0], uSize = ((mHeight + 1) / 2) * mStrides[1];
        uv[0] = mData[ySize + (y / 2) * mStrides[1] + x / 2] & 0xff;
        uv[1] = mData[ySize + uSize + (y / 2) * mStrides[2] + x / 2] & 0xff;
        break;
      }
    }
  }

  /** the rectangle's chroma aligned with its luma: even edges for subsampled formats */
  private void adjust(Rect r) {
    int w = r.width(), h = r.height();
    if (mFormat != ImageFormat.YUY2) {
      w &= ~1;
      h &= ~1;
      r.top &= ~1;
      r.bottom = r.top + h;
    } else {
      w &= ~1;
    }
    r.left &= ~1;
    r.right = r.left + w;
  }

  public boolean compressToJpeg(Rect rectangle, int quality, OutputStream stream) {
    Rect whole = new Rect(0, 0, mWidth, mHeight);
    if (!whole.contains(rectangle)) throw new IllegalArgumentException("rectangle is not inside the image");
    if (quality < 0 || quality > 100) throw new IllegalArgumentException("quality must be 0..100");
    if (stream == null) throw new IllegalArgumentException("stream cannot be null");
    adjust(rectangle);
    int w = rectangle.width(), h = rectangle.height();
    if (w <= 0 || h <= 0) return false;
    int[] px = new int[w * h];
    int[] uv = new int[2];
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        int sx = rectangle.left + x, sy = rectangle.top + y;
        chroma(sx, sy, uv);
        px[y * w + x] = argb(lum(sx, sy), uv[0], uv[1]);
      }
    }
    Bitmap b = Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888);
    try {
      return b.compress(Bitmap.CompressFormat.JPEG, quality, stream);
    } finally {
      b.recycle();
    }
  }

  /** this HDR image with its SDR rendition: written as the SDR rendition's JPEG (no gain map) */
  public boolean compressToJpegR(YuvImage sdr, int quality, OutputStream stream) {
    if (sdr == null) throw new IllegalArgumentException("SDR input cannot be null");
    if (mFormat != ImageFormat.YCBCR_P010) throw new IllegalArgumentException("only support ImageFormat.YCBCR_P010 for HDR");
    if (sdr.mFormat != ImageFormat.YUV_420_888) throw new IllegalArgumentException("only support ImageFormat.YUV_420_888 for SDR");
    if (quality < 0 || quality > 100) throw new IllegalArgumentException("quality must be 0..100");
    if (stream == null) throw new IllegalArgumentException("stream cannot be null");
    return sdr.compressToJpeg(new Rect(0, 0, sdr.mWidth, sdr.mHeight), quality, stream);
  }
}
