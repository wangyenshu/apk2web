package android.graphics;

/** Filters are applied as a 4x5 color matrix (premultiplication handled by the page). */
public class ColorFilter {
  /** 20 entries, or null when the filter can't be expressed as a matrix */
  float[] matrix;
  int pdColor; PorterDuff.Mode pdMode;
  /** a blend mode with no Porter-Duff equivalent: the page canvas's composite operation for it (BlendModeColorFilter) */
  String blend;
  public String key() {
    if (matrix != null) return java.util.Arrays.toString(matrix);
    return "pd" + pdColor + pdModeName();
  }
  /** apply to a plain color (used for shapes/text) */
  public int filter(int c) {
    if (blend != null) return blendColor(c);
    if (matrix != null) {
      float r = Color.red(c), g = Color.green(c), b = Color.blue(c), a = Color.alpha(c);
      float[] m = matrix;
      int R = clamp(m[0] * r + m[1] * g + m[2] * b + m[3] * a + m[4]);
      int G = clamp(m[5] * r + m[6] * g + m[7] * b + m[8] * a + m[9]);
      int B = clamp(m[10] * r + m[11] * g + m[12] * b + m[13] * a + m[14]);
      int A = clamp(m[15] * r + m[16] * g + m[17] * b + m[18] * a + m[19]);
      return Color.argb(A, R, G, B);
    }
    if (pdMode != null) {
      switch (pdMode) {
        case SRC: return pdColor;
        case SRC_ATOP: case SRC_IN: { int a = Color.alpha(c) * Color.alpha(pdColor) / 255; return (a << 24) | (pdColor & 0xffffff); }
        case MULTIPLY: return Color.argb(Color.alpha(c) * Color.alpha(pdColor) / 255, Color.red(c) * Color.red(pdColor) / 255, Color.green(c) * Color.green(pdColor) / 255, Color.blue(c) * Color.blue(pdColor) / 255);
        case CLEAR: return 0;
        default: return c;
      }
    }
    return c;
  }
  static int clamp(float v) { return v < 0 ? 0 : v > 255 ? 255 : (int) v; }
  public float[] matrix() { return matrix; }
  public int pdColor() { return pdColor; }
  public String pdModeName() { return pdMode != null ? pdMode.name() : blend != null ? "BLEND:" + blend : null; }

  /** the filter color blended over a color (W3C compositing's formulas), kept within the color's alpha (source-atop) */
  private int blendColor(int c) {
    float[] d = {Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f}, s = {Color.red(pdColor) / 255f, Color.green(pdColor) / 255f, Color.blue(pdColor) / 255f};
    float[] b = new float[3];
    switch (blend) {
      case "hue": b = setLum(setSat(s, sat(d)), lum(d)); break;
      case "saturation": b = setLum(setSat(d, sat(s)), lum(d)); break;
      case "color": b = setLum(s, lum(d)); break;
      case "luminosity": b = setLum(d, lum(s)); break;
      default: for (int i = 0; i < 3; i++) b[i] = separable(blend, d[i], s[i]);
    }
    float sa = Color.alpha(pdColor) / 255f;
    int[] o = new int[3];
    for (int i = 0; i < 3; i++) o[i] = clamp(((1 - sa) * d[i] + sa * b[i]) * 255 + 0.5f);
    return Color.argb(Color.alpha(c), o[0], o[1], o[2]);
  }
  private static float separable(String mode, float cb, float cs) {
    switch (mode) {
      case "hard-light": return cs <= 0.5f ? cb * 2 * cs : screen(cb, 2 * cs - 1);
      case "soft-light": {
        if (cs <= 0.5f) return cb - (1 - 2 * cs) * cb * (1 - cb);
        float dd = cb <= 0.25f ? ((16 * cb - 12) * cb + 4) * cb : (float) Math.sqrt(cb);
        return cb + (2 * cs - 1) * (dd - cb);
      }
      case "difference": return Math.abs(cb - cs);
      case "exclusion": return cb + cs - 2 * cb * cs;
      case "color-dodge": return cb == 0 ? 0 : cs >= 1 ? 1 : Math.min(1, cb / (1 - cs));
      case "color-burn": return cb >= 1 ? 1 : cs <= 0 ? 0 : 1 - Math.min(1, (1 - cb) / cs);
      default: return cs;
    }
  }
  private static float screen(float a, float b) { return a + b - a * b; }
  private static float lum(float[] c) { return 0.3f * c[0] + 0.59f * c[1] + 0.11f * c[2]; }
  private static float sat(float[] c) { return Math.max(c[0], Math.max(c[1], c[2])) - Math.min(c[0], Math.min(c[1], c[2])); }
  private static float[] setLum(float[] c, float l) {
    float d = l - lum(c);
    float[] r = {c[0] + d, c[1] + d, c[2] + d};
    float lo = lum(r), n = Math.min(r[0], Math.min(r[1], r[2])), x = Math.max(r[0], Math.max(r[1], r[2]));
    for (int i = 0; i < 3; i++) {
      if (n < 0) r[i] = lo + (r[i] - lo) * lo / (lo - n);
      if (x > 1) r[i] = lo + (r[i] - lo) * (1 - lo) / (x - lo);
    }
    return r;
  }
  private static float[] setSat(float[] c, float s) {
    int max = 0, min = 0;
    for (int i = 1; i < 3; i++) { if (c[i] > c[max]) max = i; if (c[i] < c[min]) min = i; }
    float[] r = new float[3];
    if (max == min) return r;
    int mid = 3 - max - min;
    r[mid] = (c[mid] - c[min]) * s / (c[max] - c[min]);
    r[max] = s;
    r[min] = 0;
    return r;
  }
}
