package a2w.pdf;

import java.util.List;

/**
 * (not API) Colour spaces (ISO 32000-1 8.6): DeviceGray, DeviceRGB, DeviceCMYK, the CIE-based ones by their
 * component count (CalGray, CalRGB, Lab, ICCBased with its alternate), Indexed, Separation and DeviceN through their
 * tint transform, and Pattern. Colours become ARGB.
 */
abstract class ColorSpace {
  abstract int components();
  /** the colour of components in [0, 1] (Indexed: the index) */
  abstract int argb(double[] c);
  /** the components of the initial colour (8.6.5.2 etc.) */
  double[] initial() { return new double[components()]; }
  /** the Decode array default for images */
  double[] defaultDecode(int bpc) {
    double[] d = new double[components() * 2];
    for (int i = 0; i < components(); i++) d[2 * i + 1] = 1;
    return d;
  }

  static int pack(double r, double g, double b) {
    return 0xff000000 | (to8(r) << 16) | (to8(g) << 8) | to8(b);
  }
  static int to8(double v) { return v <= 0 ? 0 : v >= 1 ? 255 : (int) Math.round(v * 255); }

  static final ColorSpace GRAY = new ColorSpace() {
    int components() { return 1; }
    int argb(double[] c) { return pack(c[0], c[0], c[0]); }
  };
  static final ColorSpace RGB = new ColorSpace() {
    int components() { return 3; }
    int argb(double[] c) { return pack(c[0], c[1], c[2]); }
  };
  static final ColorSpace CMYK = new ColorSpace() {
    int components() { return 4; }
    double[] initial() { return new double[] {0, 0, 0, 1}; }
    int argb(double[] c) {
      double k = c[3];
      return pack((1 - c[0]) * (1 - k), (1 - c[1]) * (1 - k), (1 - c[2]) * (1 - k));
    }
  };
  static final ColorSpace LAB = new ColorSpace() {
    int components() { return 3; }
    double[] defaultDecode(int bpc) { return new double[] {0, 100, -100, 100, -100, 100}; }
    int argb(double[] c) {
      // L*a*b* (D50) to sRGB
      double l = c[0], a = c[1], b = c[2];
      double fy = (l + 16) / 116, fx = fy + a / 500, fz = fy - b / 200;
      double x = 0.9642 * lab(fx), y = lab(fy), z = 0.8249 * lab(fz);
      double r = 3.1338561 * x - 1.6168667 * y - 0.4906146 * z;
      double g = -0.9787684 * x + 1.9161415 * y + 0.0334540 * z;
      double bb = 0.0719453 * x - 0.2289914 * y + 1.4052427 * z;
      return pack(gamma(r), gamma(g), gamma(bb));
    }
  };
  private static double lab(double t) { return t > 6.0 / 29 ? t * t * t : 3 * (6.0 / 29) * (6.0 / 29) * (t - 4.0 / 29); }
  private static double gamma(double v) { return v <= 0.0031308 ? 12.92 * v : 1.055 * Math.pow(Math.max(0, v), 1 / 2.4) - 0.055; }
  static final ColorSpace PATTERN = new ColorSpace() {
    int components() { return 1; }
    int argb(double[] c) { return 0xff000000; }
  };

  static ColorSpace byComponents(int n) { return n == 1 ? GRAY : n == 4 ? CMYK : RGB; }

  /** a colour space by name or array, the resources' ColorSpace entries looked up */
  static ColorSpace make(PdfFile f, Object o, Obj.Dict resources) {
    o = f.resolve(o);
    if (o instanceof Obj.Name) {
      String n = ((Obj.Name) o).name;
      switch (n) {
        case "DeviceGray": case "G": case "CalGray": return GRAY;
        case "DeviceRGB": case "RGB": case "CalRGB": return RGB;
        case "DeviceCMYK": case "CMYK": return CMYK;
        case "Pattern": return PATTERN;
        case "Indexed": case "I": return GRAY;
        default:
          if (resources != null) {
            Obj.Dict cs = f.dict(resources.get("ColorSpace"));
            if (cs != null && cs.containsKey(n)) return make(f, cs.get(n), null);
          }
          return RGB;
      }
    }
    if (!(o instanceof List) || ((List<?>) o).isEmpty()) return RGB;
    List<?> a = (List<?>) o;
    String fam = Obj.name(f.resolve(a.get(0)));
    if (fam == null) return RGB;
    switch (fam) {
      case "DeviceGray": case "CalGray": case "G": return GRAY;
      case "DeviceRGB": case "CalRGB": case "RGB": return RGB;
      case "DeviceCMYK": case "CMYK": return CMYK;
      case "Lab": return LAB;
      case "ICCBased": {
        Object s = a.size() > 1 ? f.resolve(a.get(1)) : null;
        if (s instanceof Obj.Stream) {
          Obj.Dict d = ((Obj.Stream) s).dict;
          Object alt = d.get("Alternate");
          if (alt != null) return make(f, alt, resources);
          return byComponents(Obj.integer(f.resolve(d.get("N")), 3));
        }
        return RGB;
      }
      case "Indexed": case "I": {
        ColorSpace base = a.size() > 1 ? make(f, a.get(1), resources) : RGB;
        int hival = a.size() > 2 ? Obj.integer(f.resolve(a.get(2)), 0) : 0;
        Object lookup = a.size() > 3 ? f.resolve(a.get(3)) : null;
        byte[] table = lookup instanceof Obj.Str ? ((Obj.Str) lookup).bytes : lookup instanceof Obj.Stream ? Filters.decode(f, (Obj.Stream) lookup, null) : new byte[0];
        return new Indexed(base, hival, table);
      }
      case "Separation": case "DeviceN": {
        int n = 1;
        if (fam.equals("DeviceN") && a.size() > 1 && f.resolve(a.get(1)) instanceof List) n = ((List<?>) f.resolve(a.get(1))).size();
        boolean none = fam.equals("Separation") && a.size() > 1 && "None".equals(Obj.name(f.resolve(a.get(1))));
        ColorSpace alt = a.size() > 2 ? make(f, a.get(2), resources) : GRAY;
        Function tint = a.size() > 3 ? Function.make(f, a.get(3)) : null;
        return new Tinted(n, alt, tint, none);
      }
      case "Pattern": return PATTERN;
      default: return RGB;
    }
  }

  static final class Indexed extends ColorSpace {
    final ColorSpace base;
    final int hival;
    final byte[] table;
    final int[] colors;
    Indexed(ColorSpace base, int hival, byte[] table) {
      this.base = base;
      this.hival = hival;
      this.table = table;
      int n = base.components();
      colors = new int[hival + 1];
      double[] c = new double[n];
      for (int i = 0; i <= hival; i++) {
        for (int k = 0; k < n; k++) {
          int at = i * n + k;
          c[k] = at < table.length ? (table[at] & 0xff) / 255.0 : 0;
        }
        if (base == LAB) { c[0] *= 100; c[1] = c[1] * 200 - 100; c[2] = c[2] * 200 - 100; }
        colors[i] = base.argb(c);
      }
    }
    int components() { return 1; }
    int argb(double[] c) {
      int i = (int) Math.round(c[0]);
      return colors[Math.max(0, Math.min(hival, i))];
    }
    double[] defaultDecode(int bpc) { return new double[] {0, (1 << bpc) - 1}; }
  }
  static final class Tinted extends ColorSpace {
    final int n;
    final ColorSpace alt;
    final Function tint;
    final boolean none;
    Tinted(int n, ColorSpace alt, Function tint, boolean none) { this.n = n; this.alt = alt; this.tint = tint; this.none = none; }
    int components() { return n; }
    double[] initial() { double[] d = new double[n]; java.util.Arrays.fill(d, 1); return d; }
    int argb(double[] c) {
      if (none) return 0;
      if (tint == null) return GRAY.argb(new double[] {1 - c[0]});
      double[] r;
      try { r = tint.eval(c); } catch (RuntimeException e) { return 0xff000000; }
      double[] full = new double[Math.max(alt.components(), r.length)];
      System.arraycopy(r, 0, full, 0, r.length);
      return alt.argb(full);
    }
  }
}
