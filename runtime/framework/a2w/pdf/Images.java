package a2w.pdf;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.util.List;

/**
 * (not API) Image XObjects and inline images (ISO 32000-1 8.9) as ARGB bitmaps: samples of 1 to 16 bits per component
 * in their colour space with the Decode array, image masks (stencils painted in the fill colour), soft masks and
 * colour-key or stencil masks as alpha, DCT (JPEG) data through BitmapFactory. JPEG 2000, CCITT and JBIG2 data
 * show as a grey area.
 */
final class Images {
  private Images() {}

  /** an image's bitmap; stencil (an image mask) is painted in the given colour */
  static Bitmap decode(PdfFile f, Obj.Dict d, byte[] encoded, Obj.Stream stream, Obj.Dict resources, int fill) {
    int w = Obj.integer(f.resolve(get(d, "Width", "W")), 0), h = Obj.integer(f.resolve(get(d, "Height", "H")), 0);
    if (w <= 0 || h <= 0 || (long) w * h > 40_000_000L) return null;
    boolean mask = Boolean.TRUE.equals(f.resolve(get(d, "ImageMask", "IM")));
    int bpc = mask ? 1 : Obj.integer(f.resolve(get(d, "BitsPerComponent", "BPC")), 8);
    String[] last = {null};
    byte[] data;
    if (stream != null) data = Filters.decode(f, stream, last);
    else data = inlineDecode(f, d, encoded, last);
    int[] px;
    if ("DCTDecode".equals(last[0]) || "DCT".equals(last[0])) {
      Bitmap jpeg = BitmapFactory.decodeByteArray(data, 0, data.length);
      if (jpeg == null) return grey(w, h);
      if (jpeg.getWidth() != w || jpeg.getHeight() != h) jpeg = Bitmap.createScaledBitmap(jpeg, w, h, true);
      px = new int[w * h];
      jpeg.getPixels(px, 0, w, 0, 0, w, h);
      if (invertedCmykJpeg(f, d)) for (int i = 0; i < px.length; i++) px[i] = (px[i] & 0xff000000) | (~px[i] & 0xffffff);
    } else if (last[0] != null) {
      return grey(w, h);
    } else if (mask) {
      double[] decode = Function.nums(f, get(d, "Decode", "D"));
      boolean paintOnes = decode != null && decode.length >= 2 && decode[0] == 1;
      px = new int[w * h];
      int row = (w + 7) / 8;
      for (int y = 0; y < h; y++) {
        for (int x = 0; x < w; x++) {
          int at = y * row + (x >> 3);
          int bit = at < data.length ? (data[at] >> (7 - (x & 7))) & 1 : 1;
          boolean paint = paintOnes ? bit == 1 : bit == 0;
          px[y * w + x] = paint ? fill : 0;
        }
      }
    } else {
      ColorSpace cs = ColorSpace.make(f, get(d, "ColorSpace", "CS"), resources);
      px = samples(f, d, data, w, h, bpc, cs);
    }
    // masks
    Object smask = f.resolve(d.get("SMask"));
    if (smask instanceof Obj.Stream) {
      Obj.Stream ms = (Obj.Stream) smask;
      Bitmap m = decode(f, ms.dict, null, ms, resources, 0xff000000);
      if (m != null) applyAlpha(px, w, h, m, true);
    } else {
      Object mk = f.resolve(d.get("Mask"));
      if (mk instanceof Obj.Stream) {
        Obj.Stream ms = (Obj.Stream) mk;
        Bitmap m = decode(f, ms.dict, null, ms, resources, 0xff000000);
        if (m != null) applyAlpha(px, w, h, m, false);
      } else if (mk instanceof List && !mask) {
        colorKey(f, d, data, (List<?>) mk, px, w, h, bpc);
      }
    }
    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    b.setPixels(px, 0, w, 0, 0, w, h);
    return b;
  }
  private static Object get(Obj.Dict d, String full, String abbr) { return d.containsKey(full) ? d.get(full) : d.get(abbr); }
  private static Bitmap grey(int w, int h) {
    int sw = Math.min(w, 64), sh = Math.min(h, 64);
    Bitmap b = Bitmap.createBitmap(sw, sh, Bitmap.Config.ARGB_8888);
    b.eraseColor(0xffc0c0c0);
    return b;
  }
  /** an Adobe CMYK JPEG with a Decode of [1 0 ...]: its samples are inverted */
  private static boolean invertedCmykJpeg(PdfFile f, Obj.Dict d) {
    double[] decode = Function.nums(f, get(d, "Decode", "D"));
    return decode != null && decode.length >= 2 && decode[0] == 1 && decode[1] == 0;
  }
  private static byte[] inlineDecode(PdfFile f, Obj.Dict d, byte[] data, String[] last) {
    Object filter = f.resolve(get(d, "Filter", "F"));
    Object parms = f.resolve(get(d, "DecodeParms", "DP"));
    if (filter == null) return data;
    List<?> filters = filter instanceof List ? (List<?>) filter : java.util.Collections.singletonList(filter);
    for (int i = 0; i < filters.size(); i++) {
      String n = Obj.name(f.resolve(filters.get(i)));
      Object p = parms instanceof List ? (i < ((List<?>) parms).size() ? ((List<?>) parms).get(i) : null) : parms;
      if (n == null) continue;
      if (Filters.IMAGE_FILTERS.contains(n)) { last[0] = n; return data; }
      data = Filters.apply(f, n, data, p instanceof Obj.Dict ? (Obj.Dict) p : null);
    }
    return data;
  }
  static int[] samples(PdfFile f, Obj.Dict d, byte[] data, int w, int h, int bpc, ColorSpace cs) {
    int n = cs.components();
    double[] decode = Function.nums(f, get(d, "Decode", "D"));
    if (decode == null || decode.length < 2 * n) decode = cs.defaultDecode(bpc);
    double max = (1L << bpc) - 1;
    int rowBits = w * n * bpc, rowBytes = (rowBits + 7) / 8;
    int[] px = new int[w * h];
    double[] c = new double[n];
    // an 8-bit DeviceRGB/Gray image with the default decode: the common case, without the general per-sample work
    boolean plain = bpc == 8 && (cs == ColorSpace.RGB || cs == ColorSpace.GRAY) && decode[0] == 0 && decode[1] == 1;
    java.util.HashMap<Integer, Integer> cache = n <= 4 && bpc <= 8 && !plain ? new java.util.HashMap<>() : null;
    for (int y = 0; y < h; y++) {
      int rowStart = y * rowBytes;
      for (int x = 0; x < w; x++) {
        if (plain) {
          int at = rowStart + x * n;
          if (n == 3) {
            int r = at < data.length ? data[at] & 0xff : 0, g = at + 1 < data.length ? data[at + 1] & 0xff : 0, b = at + 2 < data.length ? data[at + 2] & 0xff : 0;
            px[y * w + x] = 0xff000000 | (r << 16) | (g << 8) | b;
          } else {
            int v = at < data.length ? data[at] & 0xff : 0;
            px[y * w + x] = 0xff000000 | (v << 16) | (v << 8) | v;
          }
          continue;
        }
        int key = 0;
        for (int k = 0; k < n; k++) {
          long bit = (long) rowStart * 8 + ((long) x * n + k) * bpc;
          int v = bits(data, bit, bpc);
          if (cache != null) key = (key << bpc) | v;
          c[k] = decode[2 * k] + v * (decode[2 * k + 1] - decode[2 * k]) / max;
        }
        if (cache != null) {
          Integer cached = cache.get(key);
          if (cached == null) { cached = cs.argb(c); cache.put(key, cached); }
          px[y * w + x] = cached;
        } else {
          px[y * w + x] = cs.argb(c);
        }
      }
    }
    return px;
  }
  static int bits(byte[] data, long bit, int bpc) {
    if (bpc == 8) { int at = (int) (bit >> 3); return at < data.length ? data[at] & 0xff : 0; }
    if (bpc == 16) { int at = (int) (bit >> 3); return at + 1 < data.length ? ((data[at] & 0xff) << 8) | (data[at + 1] & 0xff) : 0; }
    int v = 0;
    for (int i = 0; i < bpc; i++) {
      long p = bit + i;
      int at = (int) (p >> 3);
      v = (v << 1) | (at < data.length ? (data[at] >> (7 - (int) (p & 7))) & 1 : 0);
    }
    return v;
  }
  /** a mask's luminosity (soft mask) or its paint (stencil mask: the samples it paints are where the image shows) as
   *  the image's alpha, scaled to the image */
  private static void applyAlpha(int[] px, int w, int h, Bitmap m, boolean soft) {
    int mw = m.getWidth(), mh = m.getHeight();
    int[] mp = new int[mw * mh];
    m.getPixels(mp, 0, mw, 0, 0, mw, mh);
    for (int y = 0; y < h; y++) {
      int my = Math.min(mh - 1, y * mh / h);
      for (int x = 0; x < w; x++) {
        int mx = Math.min(mw - 1, x * mw / w);
        int v = mp[my * mw + mx];
        int a = soft ? (v >> 16) & 0xff : ((v >>> 24) == 0 ? 0 : 255);
        int p = px[y * w + x];
        int na = ((p >>> 24) * a) / 255;
        px[y * w + x] = (na << 24) | (p & 0xffffff);
      }
    }
  }
  private static void colorKey(PdfFile f, Obj.Dict d, byte[] data, List<?> ranges, int[] px, int w, int h, int bpc) {
    ColorSpace cs = ColorSpace.make(f, get(d, "ColorSpace", "CS"), null);
    int n = cs.components();
    int rowBytes = (w * n * bpc + 7) / 8;
    for (int y = 0; y < h; y++) {
      for (int x = 0; x < w; x++) {
        boolean inside = true;
        for (int k = 0; k < n && 2 * k + 1 < ranges.size(); k++) {
          int v = bits(data, (long) y * rowBytes * 8 + ((long) x * n + k) * bpc, bpc);
          if (v < Obj.integer(f.resolve(ranges.get(2 * k)), 0) || v > Obj.integer(f.resolve(ranges.get(2 * k + 1)), 0)) { inside = false; break; }
        }
        if (inside) px[y * w + x] = 0;
      }
    }
  }
}
