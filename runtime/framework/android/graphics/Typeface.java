package android.graphics;

import android.content.res.AssetManager;
import java.util.HashMap;

public class Typeface {
  public static final int NORMAL = 0, BOLD = 1, ITALIC = 2, BOLD_ITALIC = 3;
  /** CSS font-family list */
  public final String family;
  final int style;
  /** the weight asked for (Typeface.create with a weight, a builder's font); else 400 or 700 by the style */
  final int weight;
  private static final HashMap<String, Typeface> assets = new HashMap<>();
  private static int nextFont;

  public static final Typeface DEFAULT = new Typeface("sans-serif", NORMAL);
  public static final Typeface DEFAULT_BOLD = new Typeface("sans-serif", BOLD);
  public static final Typeface SANS_SERIF = new Typeface("sans-serif", NORMAL);
  public static final Typeface SERIF = new Typeface("serif", NORMAL);
  public static final Typeface MONOSPACE = new Typeface("monospace", NORMAL);

  Typeface(String family, int style) { this(family, style, (style & BOLD) != 0 ? 700 : 400); }
  Typeface(String family, int style, int weight) { this.family = family; this.style = style; this.weight = weight; }
  public int getStyle() { return style; }
  public final boolean isBold() { return (style & BOLD) != 0; }
  public final boolean isItalic() { return (style & ITALIC) != 0; }

  public static Typeface create(String familyName, int style) {
    String f = familyName == null ? "sans-serif" : familyName;
    if (f.equals("sans-serif") || f.equals("serif") || f.equals("monospace")) return new Typeface(f, style);
    return new Typeface("\"" + f + "\", sans-serif", style);
  }
  public static Typeface create(Typeface family, int style) { return new Typeface(family == null ? "sans-serif" : family.family, style); }
  public static Typeface defaultFromStyle(int style) { return style == 0 ? DEFAULT : new Typeface("sans-serif", style); }

  public static Typeface createFromAsset(AssetManager mgr, String path) {
    synchronized (assets) {
      Typeface t = assets.get(path);
      if (t != null) return t;
      byte[] data = mgr.readAsset(path);
      if (data == null) throw new RuntimeException("native typeface cannot be made");
      String name = "hwfont" + (nextFont++);
      if (!a2w.Host.loadFont(name, data)) throw new RuntimeException("native typeface cannot be made");
      t = new Typeface("\"" + name + "\", sans-serif", NORMAL);
      assets.put(path, t);
      return t;
    }
  }
  public static Typeface createFromFile(String path) { return createFromFile(new java.io.File(path)); }
  public static Typeface createFromFile(java.io.File f) {
    String key = "file:" + f.getAbsolutePath();
    synchronized (assets) {
      Typeface t = assets.get(key);
      if (t != null) return t;
    }
    byte[] data;
    try (java.io.InputStream in = new java.io.FileInputStream(f)) {
      java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
      byte[] b = new byte[8192];
      for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
      data = o.toByteArray();
    } catch (java.io.IOException e) { throw new RuntimeException("Font asset not found " + f); }
    return fromBytes(key, data);
  }
  /** a font from its file's bytes (a font resource, a file), cached under key */
  public static Typeface fromBytes(String key, byte[] data) {
    synchronized (assets) {
      Typeface t = assets.get(key);
      if (t != null) return t;
      String name = "hwfont" + (nextFont++);
      if (data == null || !a2w.Host.loadFont(name, data)) throw new RuntimeException("native typeface cannot be made");
      t = new Typeface("\"" + name + "\", sans-serif", NORMAL);
      assets.put(key, t);
      return t;
    }
  }
  public static Typeface create(Typeface family, int weight, boolean italic) {
    if (weight < 1 || weight > 1000) throw new IllegalArgumentException("weight must be in [1, 1000]: " + weight);
    return new Typeface(family == null ? "sans-serif" : family.family, (weight >= 600 ? BOLD : 0) | (italic ? ITALIC : 0), weight);
  }
  /** (runtime) a font file's face, loaded with its weight and slant so the page doesn't make up bold or italic for it */
  public static Typeface a2w$fromFont(String key, byte[] data, int weight, boolean italic) {
    synchronized (assets) {
      Typeface t = assets.get(key);
      if (t != null) return t;
      String name = "hwfont" + (nextFont++);
      if (data == null || !a2w.Host.loadFont(name, data, weight, italic)) throw new RuntimeException("native typeface cannot be made");
      t = new Typeface("\"" + name + "\", sans-serif", (weight >= 600 ? BOLD : 0) | (italic ? ITALIC : 0), weight);
      assets.put(key, t);
      return t;
    }
  }
  /** the first family of a typeface's CSS list (a loaded face's quoted name) */
  static String primary(Typeface t) {
    String f = t.family;
    if (f.startsWith("\"")) { int e = f.indexOf('"', 1); return e > 0 ? f.substring(0, e + 1) : f; }
    int c = f.indexOf(',');
    return c > 0 ? f.substring(0, c).trim() : f;
  }

  /** A typeface from a font file: the font's style (the builder's, else its tables), with a system fallback after it. */
  public static final class Builder {
    public static final int NORMAL_WEIGHT = 400, BOLD_WEIGHT = 700;
    private static final int RESOLVE_BY_FONT_TABLE = -1;
    private android.graphics.fonts.Font.Builder mFontBuilder;
    private String mFallbackFamilyName;
    private int mWeight = RESOLVE_BY_FONT_TABLE, mItalic = RESOLVE_BY_FONT_TABLE;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { }
    public Builder(java.io.File path) { mFontBuilder = new android.graphics.fonts.Font.Builder(path); }
    public Builder(a2w.jdk.FileDescriptor fd) {
      try { mFontBuilder = new android.graphics.fonts.Font.Builder(android.os.ParcelFileDescriptor.dup(fd)); } catch (java.io.IOException e) { mFontBuilder = null; }
    }
    public Builder(String path) { this(new java.io.File(path)); }
    public Builder(AssetManager assetManager, String path) { mFontBuilder = new android.graphics.fonts.Font.Builder(assetManager, path); }
    public Builder setWeight(int weight) { mWeight = weight; if (mFontBuilder != null) mFontBuilder.setWeight(weight); return this; }
    public Builder setItalic(boolean italic) {
      mItalic = italic ? 1 : 0;
      if (mFontBuilder != null) mFontBuilder.setSlant(italic ? android.graphics.fonts.FontStyle.FONT_SLANT_ITALIC : android.graphics.fonts.FontStyle.FONT_SLANT_UPRIGHT);
      return this;
    }
    public Builder setTtcIndex(int ttcIndex) { if (mFontBuilder != null) mFontBuilder.setTtcIndex(ttcIndex); return this; }
    public Builder setFontVariationSettings(String variationSettings) {
      android.graphics.fonts.FontVariationAxis[] axes = android.graphics.fonts.FontVariationAxis.fromFontVariationSettings(variationSettings);
      if (mFontBuilder != null) mFontBuilder.setFontVariationSettings(axes);
      return this;
    }
    public Builder setFontVariationSettings(android.graphics.fonts.FontVariationAxis[] axes) {
      if (mFontBuilder != null) mFontBuilder.setFontVariationSettings(axes);
      return this;
    }
    public Builder setFallback(String familyName) { mFallbackFamilyName = familyName; return this; }

    private Typeface resolveFallbackTypeface() {
      if (mFallbackFamilyName == null) return null;
      Typeface base = Typeface.create(mFallbackFamilyName, NORMAL);
      if (mWeight == RESOLVE_BY_FONT_TABLE && mItalic == RESOLVE_BY_FONT_TABLE) return base;
      int w = mWeight == RESOLVE_BY_FONT_TABLE ? base.weight : mWeight;
      boolean it = mItalic == RESOLVE_BY_FONT_TABLE ? (base.style & ITALIC) != 0 : mItalic == 1;
      return Typeface.create(base, w, it);
    }
    /** the typeface, or the fallback (null without one) when the font can't be read */
    public Typeface build() {
      if (mFontBuilder == null) return resolveFallbackTypeface();
      try {
        android.graphics.fonts.Font font = mFontBuilder.build();
        android.graphics.fonts.FontFamily family = new android.graphics.fonts.FontFamily.Builder(font).build();
        CustomFallbackBuilder b = new CustomFallbackBuilder(family).setStyle(font.getStyle());
        if (mFallbackFamilyName != null) b.setSystemFallback(mFallbackFamilyName);
        return b.build();
      } catch (java.io.IOException | IllegalArgumentException e) {
        return resolveFallbackTypeface();
      }
    }
  }

  /** Font families tried in order, then a system family: each family gives its font closest to the style. */
  public static final class CustomFallbackBuilder {
    private static final int MAX_CUSTOM_FALLBACK = 64;
    private final java.util.ArrayList<android.graphics.fonts.FontFamily> mFamilies = new java.util.ArrayList<>();
    private String mFallbackName;
    private android.graphics.fonts.FontStyle mStyle;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public CustomFallbackBuilder(a2w.Hidden hidden) { }
    public static int getMaxCustomFallbackCount() { return MAX_CUSTOM_FALLBACK; }
    public CustomFallbackBuilder(android.graphics.fonts.FontFamily family) { java.util.Objects.requireNonNull(family); mFamilies.add(family); }
    public CustomFallbackBuilder setSystemFallback(String familyName) { java.util.Objects.requireNonNull(familyName); mFallbackName = familyName; return this; }
    public CustomFallbackBuilder setStyle(android.graphics.fonts.FontStyle style) { mStyle = style; return this; }
    public CustomFallbackBuilder addCustomFallback(android.graphics.fonts.FontFamily family) {
      java.util.Objects.requireNonNull(family);
      if (mFamilies.size() >= MAX_CUSTOM_FALLBACK) throw new IllegalArgumentException(String.format("Custom fallback limit exceeded(%d)", MAX_CUSTOM_FALLBACK));
      mFamilies.add(family);
      return this;
    }
    public Typeface build() {
      int w = mStyle == null ? 400 : mStyle.getWeight();
      boolean italic = mStyle != null && mStyle.getSlant() == android.graphics.fonts.FontStyle.FONT_SLANT_ITALIC;
      StringBuilder css = new StringBuilder();
      for (android.graphics.fonts.FontFamily f : mFamilies) {
        // the family's font nearest the style (weight, then slant)
        android.graphics.fonts.Font best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int i = 0; i < f.getSize(); i++) {
          android.graphics.fonts.Font c = f.getFont(i);
          int score = Math.abs(c.getStyle().getWeight() - w) * 2 + ((c.getStyle().getSlant() == android.graphics.fonts.FontStyle.FONT_SLANT_ITALIC) != italic ? 1 : 0);
          if (score < bestScore) { bestScore = score; best = c; }
        }
        if (best == null) continue;
        if (css.length() > 0) css.append(", ");
        css.append(primary(best.a2w$typeface()));
      }
      Typeface fallback = Typeface.create(mFallbackName == null ? "sans-serif" : mFallbackName, NORMAL);
      if (css.length() > 0) css.append(", ");
      css.append(fallback.family);
      return new Typeface(css.toString(), (w >= 600 ? BOLD : 0) | (italic ? ITALIC : 0), w);
    }
  }
  public int getWeight() { return weight; }
  public String getSystemFontFamilyName() { return family; }
  public boolean equals(Object o) {
    return o instanceof Typeface && ((Typeface) o).family.equals(family) && ((Typeface) o).style == style && ((Typeface) o).weight == weight;
  }
  public int hashCode() { return (family.hashCode() * 31 + style) * 31 + weight; }
}
