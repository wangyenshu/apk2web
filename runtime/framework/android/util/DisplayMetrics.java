package android.util;

public class DisplayMetrics {
  public static final int DENSITY_140 = 140;
  public static final int DENSITY_180 = 180;
  public static final int DENSITY_200 = 200;
  public static final int DENSITY_220 = 220;
  public static final int DENSITY_260 = 260;
  public static final int DENSITY_280 = 280;
  public static final int DENSITY_300 = 300;
  public static final int DENSITY_340 = 340;
  public static final int DENSITY_360 = 360;
  public static final int DENSITY_390 = 390;
  public static final int DENSITY_400 = 400;
  public static final int DENSITY_420 = 420;
  public static final int DENSITY_440 = 440;
  public static final int DENSITY_450 = 450;
  public static final int DENSITY_520 = 520;
  public static final int DENSITY_560 = 560;
  public static final int DENSITY_600 = 600;
  public static final int DENSITY_XXXHIGH = 640;
  public static final int DENSITY_LOW = 120, DENSITY_MEDIUM = 160, DENSITY_TV = 213, DENSITY_HIGH = 240,
      DENSITY_XHIGH = 320, DENSITY_XXHIGH = 480, DENSITY_DEFAULT = DENSITY_MEDIUM;
  public static final int DENSITY_DEVICE = a2w.Screen.DPI;
  /** the device's density, whatever the display size setting (the page's) */
  public static final int DENSITY_DEVICE_STABLE = a2w.Screen.DPI;
  public int widthPixels, heightPixels, densityDpi;
  public float density, scaledDensity, xdpi, ydpi;
  public DisplayMetrics() {}
  /** whether two metrics are the same, field by field (the scaled density too) */
  public boolean equals(DisplayMetrics other) {
    return other != null && widthPixels == other.widthPixels && heightPixels == other.heightPixels && density == other.density
        && densityDpi == other.densityDpi && scaledDensity == other.scaledDensity && xdpi == other.xdpi && ydpi == other.ydpi;
  }
  @Override public boolean equals(Object o) { return o instanceof DisplayMetrics && equals((DisplayMetrics) o); }
  @Override public int hashCode() { return widthPixels * heightPixels * densityDpi; }
  public void setTo(DisplayMetrics o) { widthPixels = o.widthPixels; heightPixels = o.heightPixels; density = o.density; densityDpi = o.densityDpi; scaledDensity = o.scaledDensity; xdpi = o.xdpi; ydpi = o.ydpi; }
  public void setToDefaults() { widthPixels = a2w.Screen.W; heightPixels = a2w.Screen.H; density = a2w.Screen.DENSITY; densityDpi = a2w.Screen.DPI; scaledDensity = a2w.Screen.DENSITY; xdpi = ydpi = a2w.Screen.DPI; }
  public String toString() { return "DisplayMetrics{density=" + density + ", width=" + widthPixels + ", height=" + heightPixels + "}"; }
}
