package a2w;

import android.content.res.Configuration;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A resource table's simple values (resources.arsc, or a fabricated overlay's entries) for resource loaders: each
 * resource id's values in their configurations, and the one the current configuration selects (locale, night mode,
 * orientation, screen sizes, SDK level, then the density closest to the screen's), as the platform's AssetManager
 * selects among the configurations its tables give. Bag values (styles, arrays, plurals) are not read.
 */
public final class ResTable {
  /** a value's configuration: the qualifiers loaders' tables use (0 or "" for any) */
  public static final class Config {
    public String language = "", country = "";
    public int night;        // 0 any, 1 notnight, 2 night (ResTable_config uiMode night bits >> 4)
    public int orientation;  // 0 any, 1 port, 2 land
    public int density;      // 0 any (default), dpi, 0xfffe anydpi, 0xffff nodpi
    public int sdk, smallestWidthDp, widthDp, heightDp;

    boolean matches(Configuration c, int sdkInt) {
      java.util.Locale l = c.getLocales().isEmpty() ? java.util.Locale.getDefault() : c.getLocales().get(0);
      if (!language.isEmpty() && !language.equals(l.getLanguage())) return false;
      if (!country.isEmpty() && !country.equals(l.getCountry())) return false;
      int n = (c.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES ? 2 : 1;
      if (night != 0 && night != n) return false;
      if (orientation != 0 && c.orientation != 0 && orientation != c.orientation) return false;
      if (sdk != 0 && sdk > sdkInt) return false;
      if (smallestWidthDp != 0 && smallestWidthDp > c.smallestScreenWidthDp) return false;
      if (widthDp != 0 && widthDp > c.screenWidthDp) return false;
      if (heightDp != 0 && heightDp > c.screenHeightDp) return false;
      return true;
    }
    /** whether this configuration is a better match than o for the device (both matching), in AOSP's order */
    boolean betterThan(Config o, int dpi) {
      if (language.isEmpty() != o.language.isEmpty()) return !language.isEmpty();
      if (country.isEmpty() != o.country.isEmpty()) return !country.isEmpty();
      if (smallestWidthDp != o.smallestWidthDp) return smallestWidthDp > o.smallestWidthDp;
      if (widthDp != o.widthDp) return widthDp > o.widthDp;
      if (heightDp != o.heightDp) return heightDp > o.heightDp;
      if (orientation != o.orientation) return orientation != 0;
      if (night != o.night) return night != 0;
      if (density != o.density) return densityScore(density, dpi) > densityScore(o.density, dpi);
      return sdk > o.sdk;
    }
    private static int densityScore(int d, int dpi) {
      if (d == 0xfffe) return Integer.MAX_VALUE;   // anydpi
      int v = d == 0 ? 160 : d == 0xffff ? 160 : d;
      // the closest density, a higher one (scaled down) before a lower one
      return v >= dpi ? 100000 - (v - dpi) : 50000 - (dpi - v);
    }
    /** a configuration's qualifiers (FabricatedOverlay's configuration strings: "en-rUS-night-land-hdpi-v31") */
    public static Config parse(String q) {
      Config c = new Config();
      if (q == null || q.isEmpty()) return c;
      for (String t : q.split("-")) {
        if (t.matches("[a-z]{2,3}") && c.language.isEmpty() && !t.equals("ldpi") ) c.language = t;
        else if (t.matches("r[A-Z]{2}")) c.country = t.substring(1);
        else if (t.equals("night")) c.night = 2;
        else if (t.equals("notnight")) c.night = 1;
        else if (t.equals("port")) c.orientation = 1;
        else if (t.equals("land")) c.orientation = 2;
        else if (t.equals("ldpi")) c.density = 120;
        else if (t.equals("mdpi")) c.density = 160;
        else if (t.equals("tvdpi")) c.density = 213;
        else if (t.equals("hdpi")) c.density = 240;
        else if (t.equals("xhdpi")) c.density = 320;
        else if (t.equals("xxhdpi")) c.density = 480;
        else if (t.equals("xxxhdpi")) c.density = 640;
        else if (t.equals("anydpi")) c.density = 0xfffe;
        else if (t.equals("nodpi")) c.density = 0xffff;
        else if (t.matches("\\d+dpi")) c.density = Integer.parseInt(t.substring(0, t.length() - 3));
        else if (t.matches("v\\d+")) c.sdk = Integer.parseInt(t.substring(1));
        else if (t.matches("sw\\d+dp")) c.smallestWidthDp = Integer.parseInt(t.substring(2, t.length() - 2));
        else if (t.matches("w\\d+dp")) c.widthDp = Integer.parseInt(t.substring(1, t.length() - 2));
        else if (t.matches("h\\d+dp")) c.heightDp = Integer.parseInt(t.substring(1, t.length() - 2));
      }
      return c;
    }
  }

  /** a value: TypedValue's type and data, the string for strings (a file's path for file resources) */
  public static final class Value {
    public final Config config;
    public final int type, data;
    public final String string;
    public Value(Config config, int type, int data, String string) {
      this.config = config;
      this.type = type;
      this.data = data;
      this.string = string;
    }
  }

  private final Map<Integer, List<Value>> mValues = new HashMap<>();

  public void put(int id, Value v) { mValues.computeIfAbsent(id, k -> new ArrayList<>()).add(v); }
  public boolean has(int id) { return mValues.containsKey(id); }

  /** the value of the configuration that best matches the device's, or null */
  public Value best(int id, Configuration c, int dpi, int sdkInt) {
    List<Value> vs = mValues.get(id);
    if (vs == null) return null;
    Value best = null;
    for (Value v : vs) {
      if (!v.config.matches(c, sdkInt)) continue;
      if (best == null || v.config.betterThan(best.config, dpi)) best = v;
    }
    return best;
  }

  // ---------------------------------------------------------------- resources.arsc
  private static int u16(ByteBuffer b, int p) { return b.getShort(p) & 0xffff; }

  /** a compiled table's simple values (every package in it) */
  public static ResTable parse(byte[] a) {
    ResTable t = new ResTable();
    if (a == null || a.length < 12) return t;
    ByteBuffer b = ByteBuffer.wrap(a).order(ByteOrder.LITTLE_ENDIAN);
    if (u16(b, 0) != 0x0002) return t;
    try {
      String[] global = null;
      int p = u16(b, 2), end = Math.min(a.length, b.getInt(4));
      while (p + 8 <= end) {
        int type = u16(b, p), size = b.getInt(p + 4);
        if (size < 8) break;
        if (type == 0x0001) global = ApkArchive.stringPool(b, p);
        else if (type == 0x0200) readPackage(t, b, p, size, global);
        p += size;
      }
    } catch (RuntimeException e) {
      // a broken table: what was read
    }
    return t;
  }

  private static void readPackage(ResTable t, ByteBuffer b, int p, int size, String[] global) {
    int pkgId = b.getInt(p + 8), hs = u16(b, p + 2);
    int q = p + hs, pend = p + size;
    while (q + 8 <= pend) {
      int ty = u16(b, q), ths = u16(b, q + 2), tsize = b.getInt(q + 4);
      if (tsize < 8) break;
      if (ty == 0x0201) {
        int typeId = b.get(q + 8) & 0xff, flags = b.get(q + 9) & 0xff, count = b.getInt(q + 12), entriesStart = b.getInt(q + 16);
        Config cfg = config(b, q + 20);
        for (int i = 0; i < count; i++) {
          int entry, off;
          if ((flags & 0x01) != 0) {   // sparse: (index, offset / 4)
            entry = u16(b, q + ths + 4 * i);
            off = u16(b, q + ths + 4 * i + 2) * 4;
          } else if ((flags & 0x02) != 0) {
            int o = u16(b, q + ths + 2 * i);
            entry = i;
            off = o == 0xffff ? -1 : o * 4;
          } else {
            entry = i;
            off = b.getInt(q + ths + 4 * i);
          }
          if (off < 0) continue;
          int e = q + entriesStart + off;
          int eflags = u16(b, e + 2);
          int dataType, data;
          if ((eflags & 0x08) != 0) {   // compact
            dataType = (eflags >> 8) & 0xff;
            data = b.getInt(e + 4);
          } else if ((eflags & 0x01) == 0) {
            int v = e + u16(b, e);
            dataType = b.get(v + 3) & 0xff;
            data = b.getInt(v + 4);
          } else {
            continue;   // a bag
          }
          String s = dataType == 3 && global != null && data >= 0 && data < global.length ? global[data] : null;
          t.put((pkgId << 24) | (typeId << 16) | entry, new Value(cfg, dataType, data, s));
        }
      }
      q += tsize;
    }
  }

  private static Config config(ByteBuffer b, int c) {
    Config k = new Config();
    int size = b.getInt(c);
    k.language = locale(b.get(c + 8), b.get(c + 9), 'a');
    k.country = locale(b.get(c + 10), b.get(c + 11), '0');
    k.orientation = b.get(c + 12) & 0xff;
    k.density = u16(b, c + 14);
    if (size >= 28) k.sdk = u16(b, c + 24);
    if (size >= 32) {
      int uiMode = b.get(c + 29) & 0xff;
      k.night = (uiMode & 0x30) >> 4;
      k.smallestWidthDp = u16(b, c + 30);
    }
    if (size >= 36) {
      k.widthDp = u16(b, c + 32);
      k.heightDp = u16(b, c + 34);
    }
    return k;
  }
  /** a language or country code (two characters, or three packed in two bytes) */
  private static String locale(byte b0, byte b1, char base) {
    if (b0 == 0) return "";
    if ((b0 & 0x80) == 0) return "" + (char) b0 + (char) b1;
    int first = b1 & 0x1f, second = ((b1 & 0xe0) >> 5) | ((b0 & 0x03) << 3), third = (b0 & 0x7c) >> 2;
    return "" + (char) (base + first) + (char) (base + second) + (char) (base + third);
  }
}
