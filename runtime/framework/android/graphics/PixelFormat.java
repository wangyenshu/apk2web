package android.graphics;
public class PixelFormat {
  public static final int JPEG = 256;
  public static final int LA_88 = 10;
  public static final int L_8 = 9;
  public static final int RGBA_1010102 = 43;
  public static final int RGBA_4444 = 7;
  public static final int RGBA_5551 = 6;
  public static final int RGBA_F16 = 22;
  public static final int RGB_332 = 11;
  public static final int YCbCr_420_SP = 17;
  public static final int YCbCr_422_I = 20;
  public static final int YCbCr_422_SP = 16;
  /** @hide whether the format is one an app may name (PixelFormat.isPublicFormat) */
  public static boolean isPublicFormat(int format) {
    switch (format) {
      case RGBA_8888: case RGBX_8888: case RGB_888: case RGB_565: case RGBA_F16: case RGBA_1010102: return true;
    }
    return false;
  }
  public static final int UNKNOWN = 0, TRANSLUCENT = -3, TRANSPARENT = -2, OPAQUE = -1, RGBA_8888 = 1, RGBX_8888 = 2, RGB_888 = 3, RGB_565 = 4, A_8 = 8;
  public int bitsPerPixel, bytesPerPixel;
  public static void getPixelFormatInfo(int f, PixelFormat info) { info.bitsPerPixel = 32; info.bytesPerPixel = 4; }
  public static boolean formatHasAlpha(int f) { return f != OPAQUE && f != RGBX_8888 && f != RGB_565 && f != RGB_888; }
}
