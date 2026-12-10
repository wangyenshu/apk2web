// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics;

public class ImageFormat {
  public static final int DEPTH16 = 1144402265;
  public static final int DEPTH_JPEG = 1768253795;
  public static final int DEPTH_POINT_CLOUD = 257;
  public static final int FLEX_RGBA_8888 = 42;
  public static final int FLEX_RGB_888 = 41;
  public static final int HEIC = 1212500294;
  public static final int JPEG = 256;
  public static final int JPEG_R = 4101;
  public static final int NV16 = 16;
  public static final int NV21 = 17;
  public static final int PRIVATE = 34;
  public static final int RAW10 = 37;
  public static final int RAW12 = 38;
  public static final int RAW_PRIVATE = 36;
  public static final int RAW_SENSOR = 32;
  public static final int RGB_565 = 4;
  public static final int UNKNOWN = 0;
  public static final int Y8 = 538982489;
  public static final int YCBCR_P010 = 54;
  public static final int YUV_420_888 = 35;
  public static final int YUV_422_888 = 39;
  public static final int YUV_444_888 = 40;
  public static final int YUY2 = 20;
  public static final int YV12 = 842094169;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public ImageFormat(a2w.Hidden hidden) { }
  public ImageFormat() { this((a2w.Hidden) null); }

  /** bits per pixel of a format, -1 when it has no fixed size (AOSP's table) */
  public static int getBitsPerPixel(int format) {
    switch (format) {
      case RGB_565: return 16;
      case NV16: return 16;
      case YUY2: return 16;
      case YV12: return 12;
      case Y8: return 8;
      case DEPTH16: return 16;
      case NV21: return 12;
      case YUV_420_888: return 12;
      case YUV_422_888: return 16;
      case YUV_444_888: return 24;
      case FLEX_RGB_888: return 24;
      case FLEX_RGBA_8888: return 32;
      case RAW_DEPTH: return 16;
      case RAW_DEPTH10: return 10;
      case RAW_SENSOR: return 16;
      case YCBCR_P010: return 24;
      case RAW10: return 10;
      case RAW12: return 12;
      default: return -1;
    }
  }
  // (hidden formats of AOSP's table)
  /** @hide */ public static final int RAW_DEPTH = 0x1002, RAW_DEPTH10 = 0x1003, Y16 = 0x20363159;
  /** @hide whether the format is one an app may name (ImageFormat.isPublicFormat) */
  public static boolean isPublicFormat(int format) {
    switch (format) {
      case RGB_565: case NV16: case YUY2: case YV12: case JPEG: case NV21: case YUV_420_888: case YUV_422_888: case YUV_444_888:
      case YCBCR_P010: case FLEX_RGB_888: case FLEX_RGBA_8888: case RAW_SENSOR: case RAW_PRIVATE: case RAW10: case RAW12:
      case DEPTH16: case DEPTH_POINT_CLOUD: case RAW_DEPTH: case RAW_DEPTH10: case PRIVATE: case DEPTH_JPEG: case HEIC: case JPEG_R: case Y8:
        return true;
    }
    return false;
  }
}
