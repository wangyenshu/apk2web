package a2w.media;

import android.graphics.Rect;
import android.media.Image;
import java.nio.ByteBuffer;

/** Images over plain buffers: one buffer per plane with its strides (YUV 4:2:0, RGBA, JPEG, ...). */
public final class Images {
  private Images() {}

  public static class Planar extends Image {
    private final int mFormat, mWidth, mHeight;
    private long mTimestamp;
    private final Plane[] mPlanes;
    private final Runnable mOnClose;
    /** (runtime) the pixels as a hardware buffer, made on first use */
    public java.util.function.Supplier<android.hardware.HardwareBuffer> hardwareBuffer;
    private android.hardware.HardwareBuffer mHardwareBuffer;
    /** (runtime) the frame these planes were made from, when there is one */
    public android.graphics.Bitmap source;

    public Planar(int format, int width, int height, long timestamp, ByteBuffer[] buffers, int[] rowStrides, int[] pixelStrides, Runnable onClose) {
      super((a2w.Hidden) null);
      mFormat = format; mWidth = width; mHeight = height; mTimestamp = timestamp; mOnClose = onClose;
      mPlanes = new Plane[buffers.length];
      for (int i = 0; i < buffers.length; i++) mPlanes[i] = new P(buffers[i], rowStrides[i], pixelStrides[i]);
      mIsImageValid = true;
    }
    @Override public int getFormat() { throwISEIfImageIsInvalid(); return mFormat; }
    @Override public int getWidth() { throwISEIfImageIsInvalid(); return mWidth; }
    @Override public int getHeight() { throwISEIfImageIsInvalid(); return mHeight; }
    @Override public long getTimestamp() { throwISEIfImageIsInvalid(); return mTimestamp; }
    @Override public int getTransform() { throwISEIfImageIsInvalid(); return 0; }
    @Override public int getScalingMode() { throwISEIfImageIsInvalid(); return 0; }
    @Override public void setTimestamp(long timestamp) { throwISEIfImageIsInvalid(); mTimestamp = timestamp; }
    @Override public Plane[] getPlanes() { throwISEIfImageIsInvalid(); return mPlanes.clone(); }
    @Override public android.hardware.HardwareBuffer getHardwareBuffer() {
      throwISEIfImageIsInvalid();
      if (mHardwareBuffer == null && hardwareBuffer != null) mHardwareBuffer = hardwareBuffer.get();
      return mHardwareBuffer;
    }
    @Override public void close() {
      if (!mIsImageValid) return;
      mIsImageValid = false;
      if (mOnClose != null) mOnClose.run();
    }
    public boolean a2w$valid() { return mIsImageValid; }
    /** (runtime) dropped unseen: closed without its owner hearing of it */
    public void a2w$discard() { mIsImageValid = false; }

    final class P extends Plane {
      private final ByteBuffer mBuffer; private final int mRow, mPixel;
      P(ByteBuffer b, int row, int pixel) { super((a2w.Hidden) null); mBuffer = b; mRow = row; mPixel = pixel; }
      @Override public int getRowStride() { throwISEIfImageIsInvalid(); return mRow; }
      @Override public int getPixelStride() { throwISEIfImageIsInvalid(); return mPixel; }
      @Override public ByteBuffer getBuffer() { throwISEIfImageIsInvalid(); return mBuffer; }
    }
  }

  /** an I420 frame's planes (Y, U, V) over one buffer */
  public static ByteBuffer[] i420(ByteBuffer b, int w, int h) {
    int cw = (w + 1) / 2, ch = (h + 1) / 2;
    return new ByteBuffer[] {slice(b, 0, w * h), slice(b, w * h, cw * ch), slice(b, w * h + cw * ch, cw * ch)};
  }
  static ByteBuffer slice(ByteBuffer b, int off, int len) {
    ByteBuffer d = b.duplicate();
    d.clear(); d.position(off); d.limit(Math.min(d.capacity(), off + len));
    return d.slice();
  }
  public static Rect full(int w, int h) { return new Rect(0, 0, w, h); }

  // ------------------------------------------------------------------ formats
  public static final int RGBA_8888 = 1, RGBX_8888 = 2, RGB_888 = 3, RGB_565 = 4, NV21 = 17, YUY2 = 20, PRIVATE = 34, YUV_420_888 = 35,
      FLEX_RGB_888 = 41, FLEX_RGBA_8888 = 42, JPEG = 256, Y8 = 538982489, YV12 = 842094169;

  /** the planes a frame of these pixels has in the format, or null for a format this cannot make */
  public static Planar fromPixels(int format, int w, int h, int[] argb, long timestamp, Runnable onClose) {
    ByteBuffer[] bufs; int[] rows, pixels;
    switch (format) {
      case RGBA_8888: case RGBX_8888: case FLEX_RGBA_8888: {
        ByteBuffer b = ByteBuffer.allocateDirect(w * h * 4);
        for (int p : argb) { b.put((byte) (p >> 16)); b.put((byte) (p >> 8)); b.put((byte) p); b.put(format == RGBX_8888 ? (byte) 0xff : (byte) (p >>> 24)); }
        b.flip();
        bufs = new ByteBuffer[] {b}; rows = new int[] {w * 4}; pixels = new int[] {4};
        break;
      }
      case RGB_888: case FLEX_RGB_888: {
        ByteBuffer b = ByteBuffer.allocateDirect(w * h * 3);
        for (int p : argb) { b.put((byte) (p >> 16)); b.put((byte) (p >> 8)); b.put((byte) p); }
        b.flip();
        bufs = new ByteBuffer[] {b}; rows = new int[] {w * 3}; pixels = new int[] {3};
        break;
      }
      case RGB_565: {
        ByteBuffer b = ByteBuffer.allocateDirect(w * h * 2).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        for (int p : argb) b.putShort((short) (((p >> 19) & 0x1f) << 11 | ((p >> 10) & 0x3f) << 5 | (p >> 3) & 0x1f));
        b.flip();
        bufs = new ByteBuffer[] {b}; rows = new int[] {w * 2}; pixels = new int[] {2};
        break;
      }
      case YUV_420_888: case Y8: case YV12: case NV21: {
        int cw = (w + 1) / 2, ch = (h + 1) / 2;
        byte[] y = new byte[w * h], u = new byte[cw * ch], v = new byte[cw * ch];
        rgbToYuv(argb, w, h, y, u, v);
        if (format == Y8) { bufs = new ByteBuffer[] {direct(y)}; rows = new int[] {w}; pixels = new int[] {1}; break; }
        if (format == NV21) {   // one buffer: Y, then V and U interleaved
          ByteBuffer all = ByteBuffer.allocateDirect(w * h + 2 * cw * ch);
          all.put(y);
          for (int i = 0; i < cw * ch; i++) { all.put(v[i]); all.put(u[i]); }
          all.flip();
          bufs = new ByteBuffer[] {all}; rows = new int[] {w}; pixels = new int[] {1};
          break;
        }
        if (format == YV12) {
          bufs = new ByteBuffer[] {direct(y), direct(v), direct(u)};
        } else bufs = new ByteBuffer[] {direct(y), direct(u), direct(v)};
        rows = new int[] {w, cw, cw}; pixels = new int[] {1, 1, 1};
        break;
      }
      case JPEG: {
        android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(argb, w, h, android.graphics.Bitmap.Config.ARGB_8888);
        java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
        bm.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, o);
        bufs = new ByteBuffer[] {direct(o.toByteArray())}; rows = new int[] {0}; pixels = new int[] {0};
        break;
      }
      case PRIVATE:
        bufs = new ByteBuffer[0]; rows = new int[0]; pixels = new int[0];
        break;
      default: return null;
    }
    return new Planar(format, w, h, timestamp, bufs, rows, pixels, onClose);
  }
  static ByteBuffer direct(byte[] b) { ByteBuffer d = ByteBuffer.allocateDirect(b.length); d.put(b); d.flip(); return d; }

  /** BT.601 (JFIF, full range: as the platform's YUV from RGB) */
  public static void rgbToYuv(int[] argb, int w, int h, byte[] y, byte[] u, byte[] v) {
    int cw = (w + 1) / 2;
    int[] su = new int[u.length], sv = new int[v.length], n = new int[u.length];
    for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) {
      int p = argb[j * w + i], r = (p >> 16) & 0xff, g = (p >> 8) & 0xff, b = p & 0xff;
      y[j * w + i] = (byte) clamp((int) Math.round(0.299 * r + 0.587 * g + 0.114 * b));
      int k = (j / 2) * cw + i / 2;
      su[k] += (int) Math.round(-0.168736 * r - 0.331264 * g + 0.5 * b + 128);
      sv[k] += (int) Math.round(0.5 * r - 0.418688 * g - 0.081312 * b + 128);
      n[k]++;
    }
    for (int k = 0; k < u.length; k++) { u[k] = (byte) clamp(n[k] == 0 ? 128 : su[k] / n[k]); v[k] = (byte) clamp(n[k] == 0 ? 128 : sv[k] / n[k]); }
  }
  static int clamp(int x) { return x < 0 ? 0 : x > 255 ? 255 : x; }

  /** an image's pixels as ARGB (from any plane layout of its format) */
  public static int[] toPixels(Image img) {
    int w = img.getWidth(), h = img.getHeight(), f = img.getFormat();
    if (img instanceof Planar && ((Planar) img).source != null) {
      int[] px = new int[w * h];
      ((Planar) img).source.getPixels(px, 0, w, 0, 0, w, h);
      return px;
    }
    Image.Plane[] p = img.getPlanes();
    int[] out = new int[w * h];
    switch (f) {
      case RGBA_8888: case RGBX_8888: case FLEX_RGBA_8888: case RGB_888: case FLEX_RGB_888: {
        ByteBuffer b = p[0].getBuffer();
        int rs = p[0].getRowStride(), ps = p[0].getPixelStride();
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) {
          int o = j * rs + i * ps;
          int a = ps == 4 && f != RGBX_8888 ? b.get(o + 3) & 0xff : 0xff;
          out[j * w + i] = a << 24 | (b.get(o) & 0xff) << 16 | (b.get(o + 1) & 0xff) << 8 | b.get(o + 2) & 0xff;
        }
        return out;
      }
      case RGB_565: {
        ByteBuffer b = p[0].getBuffer();
        int rs = p[0].getRowStride();
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) {
          int v = (b.get(j * rs + i * 2) & 0xff) | (b.get(j * rs + i * 2 + 1) & 0xff) << 8;
          int r = (v >> 11) & 0x1f, g = (v >> 5) & 0x3f, bl = v & 0x1f;
          out[j * w + i] = 0xff000000 | (r << 3 | r >> 2) << 16 | (g << 2 | g >> 4) << 8 | (bl << 3 | bl >> 2);
        }
        return out;
      }
      case YUV_420_888: case Y8: case YV12: {
        ByteBuffer yb = p[0].getBuffer();
        int yr = p[0].getRowStride(), yp = p[0].getPixelStride();
        boolean gray = f == Y8 || p.length < 3;
        ByteBuffer ub = gray ? null : p[f == YV12 ? 2 : 1].getBuffer(), vb = gray ? null : p[f == YV12 ? 1 : 2].getBuffer();
        int ur = gray ? 0 : p[1].getRowStride(), up = gray ? 0 : p[1].getPixelStride();
        int vr = gray ? 0 : p[2].getRowStride(), vp = gray ? 0 : p[2].getPixelStride();
        for (int j = 0; j < h; j++) for (int i = 0; i < w; i++) {
          int Y = yb.get(j * yr + i * yp) & 0xff;
          int U = gray ? 128 : ub.get((j / 2) * ur + (i / 2) * up) & 0xff, V = gray ? 128 : vb.get((j / 2) * vr + (i / 2) * vp) & 0xff;
          int r = clamp((int) Math.round(Y + 1.402 * (V - 128))), g = clamp((int) Math.round(Y - 0.344136 * (U - 128) - 0.714136 * (V - 128))),
              b = clamp((int) Math.round(Y + 1.772 * (U - 128)));
          out[j * w + i] = 0xff000000 | r << 16 | g << 8 | b;
        }
        return out;
      }
      case JPEG: {
        ByteBuffer b = p[0].getBuffer().duplicate();
        byte[] d = new byte[b.remaining()]; b.get(d);
        android.graphics.Bitmap bm = android.graphics.BitmapFactory.decodeByteArray(d, 0, d.length);
        if (bm != null) bm.getPixels(out, 0, w, 0, 0, Math.min(w, bm.getWidth()), Math.min(h, bm.getHeight()));
        return out;
      }
      default: return out;
    }
  }

  /** the format's hardware buffer format (ImageReader's getHardwareBufferFormat) */
  public static int hardwareBufferFormat(int format) {
    switch (format) {
      case JPEG: case 257: case 1212500294: return 33;   // BLOB
      case YUV_420_888: return 35;
      case PRIVATE: return 34;
      default: return format;
    }
  }
  /** the format's data space (PublicFormatUtils.getHalDataspace) */
  public static int dataSpace(int format) {
    switch (format) {
      case JPEG: return 146931712;                                     // JFIF
      case 257: case 1144402265: case 0x1002: case 0x1003: return 4096; // depth
      case 1768253795: return 4098;                                    // dynamic depth
      case 1212500294: return 4100;                                    // HEIF
      case 4101: return 4101;                                          // JPEG/R
      default: return 0;
    }
  }
}
