// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics.fonts;

import android.content.res.AssetManager;
import android.content.res.Resources;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.LocaleList;
import android.os.ParcelFileDescriptor;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Objects;

/**
 * A font file's face: its bytes, style (from the builder, else the file's OS/2 table), collection index, variation
 * axes and locales. Drawing with it loads it into the page as a font face (a2w$typeface). Glyph ids in this runtime
 * are code points (TextRunShaper's), so a glyph's bounds are its character's.
 */
public final class Font {
  private static final int NOT_SPECIFIED = -1;
  private final ByteBuffer mBuffer;
  private final File mFile;
  private final String mLocaleList;
  private final FontStyle mStyle;
  private final int mTtcIndex;
  private final FontVariationAxis[] mAxes;
  private final int mSourceId;
  private Typeface mTypeface;
  private static int sNextSource = 1;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Font(a2w.Hidden hidden) { this(ByteBuffer.allocateDirect(0), null, "", new FontStyle(), 0, null, 0, null); }
  private Font(ByteBuffer buffer, File file, String locales, FontStyle style, int ttcIndex, FontVariationAxis[] axes, int sourceId, Typeface typeface) {
    mBuffer = buffer;
    mFile = file;
    mLocaleList = locales == null ? "" : locales;
    mStyle = style;
    mTtcIndex = ttcIndex;
    mAxes = axes;
    mSourceId = sourceId;
    mTypeface = typeface;
  }
  /** (runtime) one of the page's own faces */
  public static Font a2w$system(String path, int weight, boolean italic, Typeface typeface) {
    return new Font(ByteBuffer.allocateDirect(0).asReadOnlyBuffer(), new File(path), "", new FontStyle(weight, italic ? FontStyle.FONT_SLANT_ITALIC : FontStyle.FONT_SLANT_UPRIGHT),
        0, null, path.hashCode(), typeface);
  }

  public ByteBuffer getBuffer() { return mBuffer.asReadOnlyBuffer(); }
  public File getFile() { return mFile; }
  public FontStyle getStyle() { return mStyle; }
  public int getTtcIndex() { return mTtcIndex; }
  public FontVariationAxis[] getAxes() { return mAxes == null ? null : mAxes.clone(); }
  public LocaleList getLocaleList() { return LocaleList.forLanguageTags(mLocaleList); }
  public int getSourceIdentifier() { return mSourceId; }

  private static final java.util.WeakHashMap<Typeface, Font> sByTypeface = new java.util.WeakHashMap<>();
  /** (runtime) the font a typeface draws with: the builder's font it was made from, else the page's face for its style */
  public static Font a2w$forTypeface(Typeface t) {
    if (t == null) t = Typeface.DEFAULT;
    synchronized (sByTypeface) { Font f = sByTypeface.get(t); if (f != null) return f; }
    String path = t.isBold() ? (t.isItalic() ? "/system/fonts/Roboto-BoldItalic.ttf" : "/system/fonts/Roboto-Bold.ttf")
        : t.isItalic() ? "/system/fonts/Roboto-Italic.ttf" : "/system/fonts/Roboto-Regular.ttf";
    for (Font f : SystemFonts.getAvailableFonts()) if (f.mFile.getPath().equals(path)) return f;
    return null;
  }
  /** (runtime) the typeface that draws with this font: the face as it is (no synthetic bold or italic) */
  public synchronized Typeface a2w$typeface() {
    if (mTypeface == null) {
      byte[] data = new byte[mBuffer.capacity()];
      ByteBuffer b = mBuffer.duplicate();
      b.clear();
      b.get(data);
      try { mTypeface = Typeface.a2w$fromFont("font:" + mSourceId, data, mStyle.getWeight(), mStyle.getSlant() == FontStyle.FONT_SLANT_ITALIC); }
      catch (RuntimeException e) { mTypeface = Typeface.DEFAULT; }
      if (mTypeface != Typeface.DEFAULT) synchronized (sByTypeface) { sByTypeface.put(mTypeface, this); }
    }
    return mTypeface;
  }

  private Paint paintWith(Paint paint) {
    Paint p = new Paint(paint);
    p.setTypeface(a2w$typeface());
    return p;
  }
  /** a glyph's (a code point's) bounds with the paint's size and scale; its advance */
  public float getGlyphBounds(int glyphId, Paint paint, RectF outBoundingBox) {
    Paint p = paintWith(paint);
    String s = new String(Character.toChars(glyphId));
    android.graphics.Rect r = new android.graphics.Rect();
    p.getTextBounds(s, 0, s.length(), r);
    if (outBoundingBox != null) outBoundingBox.set(r);
    return p.measureText(s);
  }
  public void getMetrics(Paint paint, Paint.FontMetrics outMetrics) { paintWith(paint).getFontMetrics(outMetrics); }

  private boolean isSameSource(Font other) {
    if (mBuffer == other.mBuffer) return true;
    if (mBuffer.capacity() != other.mBuffer.capacity()) return false;
    if (mSourceId == other.mSourceId && mBuffer.position() == other.mBuffer.position()) return true;
    return mBuffer.equals(other.mBuffer);
  }
  public boolean equals(Object o) {
    if (o == this) return true;
    if (!(o instanceof Font)) return false;
    Font f = (Font) o;
    return f.mStyle.equals(mStyle) && f.mTtcIndex == mTtcIndex && Arrays.equals(f.mAxes, mAxes) && Objects.equals(f.mLocaleList, mLocaleList)
        && Objects.equals(mFile, f.mFile) && isSameSource(f);
  }
  public int hashCode() { return Objects.hash(mStyle, mTtcIndex, Arrays.hashCode(mAxes), getLocaleList()); }
  public String toString() {
    return "Font {path=" + mFile + ", style=" + mStyle + ", ttcIndex=" + mTtcIndex + ", axes=" + FontVariationAxis.toFontVariationSettings(mAxes)
        + ", localeList=" + getLocaleList() + ", buffer=" + mBuffer + "}";
  }

  // ---- the file's tables

  /** the OS/2 weight and italic bit of a font file (TrueType, OpenType or a collection's face), or null */
  static int[] os2(ByteBuffer data, int ttcIndex) {
    try {
      ByteBuffer b = data.duplicate().order(java.nio.ByteOrder.BIG_ENDIAN);
      b.clear();
      int base = 0;
      if (b.getInt(0) == 0x74746366) {   // 'ttcf'
        int n = b.getInt(8);
        if (ttcIndex < 0 || ttcIndex >= n) return null;
        base = b.getInt(12 + 4 * ttcIndex);
      }
      int tables = b.getShort(base + 4) & 0xffff;
      for (int i = 0; i < tables; i++) {
        int rec = base + 12 + 16 * i;
        if (b.getInt(rec) == 0x4f532f32) {   // 'OS/2'
          int off = b.getInt(rec + 8);
          return new int[] {b.getShort(off + 4) & 0xffff, (b.getShort(off + 62) & 1) != 0 ? 1 : 0};
        }
      }
    } catch (RuntimeException e) { }
    return null;
  }
  /** whether a font file has variation axes ('fvar') */
  static boolean variable(ByteBuffer data, int ttcIndex) {
    try {
      ByteBuffer b = data.duplicate().order(java.nio.ByteOrder.BIG_ENDIAN);
      b.clear();
      int base = b.getInt(0) == 0x74746366 ? b.getInt(12 + 4 * ttcIndex) : 0;
      int tables = b.getShort(base + 4) & 0xffff;
      for (int i = 0; i < tables; i++) if (b.getInt(base + 12 + 16 * i) == 0x66766172) return true;
    } catch (RuntimeException e) { }
    return false;
  }
  private static boolean knownFormat(ByteBuffer data) {
    if (data.capacity() < 12) return false;
    int magic = data.duplicate().order(java.nio.ByteOrder.BIG_ENDIAN).getInt(0);
    return magic == 0x00010000 || magic == 0x4f54544f || magic == 0x74727565 || magic == 0x74746366 || magic == 0x774f4646 || magic == 0x774f4632;
  }

  public static final class Builder {
    private ByteBuffer mBuffer;
    private File mFile;
    private String mLocaleList = "";
    private int mWeight = NOT_SPECIFIED, mItalic = NOT_SPECIFIED, mTtcIndex;
    private FontVariationAxis[] mAxes;
    private IOException mException;
    private Font mFont;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { }
    public Builder(ByteBuffer buffer) {
      Objects.requireNonNull(buffer, "buffer can not be null");
      if (!buffer.isDirect()) throw new IllegalArgumentException("Only direct buffer can be used as the source of font data.");
      mBuffer = buffer;
    }
    public Builder(File path) {
      Objects.requireNonNull(path, "path can not be null");
      mFile = path;
      try { mBuffer = direct(java.nio.file.Files.readAllBytes(path.toPath())); } catch (IOException e) { mException = e; }
      catch (RuntimeException e) { mException = new IOException(e.getMessage()); }
    }
    public Builder(ParcelFileDescriptor fd) { this(fd, 0, -1); }
    public Builder(ParcelFileDescriptor fd, long offset, long size) {
      try (ParcelFileDescriptor.AutoCloseInputStream in = new ParcelFileDescriptor.AutoCloseInputStream(fd.dup())) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        long skip = offset;
        while (skip > 0) { long n = in.skip(skip); if (n <= 0) break; skip -= n; }
        long left = size < 0 ? Long.MAX_VALUE : size;
        for (int n; left > 0 && (n = in.read(buf, 0, (int) Math.min(buf.length, left))) > 0; left -= n) out.write(buf, 0, n);
        mBuffer = direct(out.toByteArray());
      } catch (IOException e) { mException = e; }
    }
    public Builder(AssetManager am, String path) {
      Objects.requireNonNull(am, "assetManager can not be null");
      Objects.requireNonNull(path, "path can not be null");
      try (java.io.InputStream in = am.open(path)) { mBuffer = direct(readAll(in)); } catch (IOException e) { mException = e; }
    }
    public Builder(Resources res, int resId) {
      android.util.TypedValue value = new android.util.TypedValue();
      try { res.getValue(resId, value, true); } catch (Resources.NotFoundException e) { mException = new FileNotFoundException(resId + " not found"); return; }
      if (value.string != null && value.string.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".xml")) {
        mException = new FileNotFoundException(resId + " must be font file.");
        return;
      }
      try (java.io.InputStream in = res.openRawResource(resId)) { mBuffer = direct(readAll(in)); } catch (IOException | RuntimeException e) {
        mException = e instanceof IOException ? (IOException) e : new FileNotFoundException(resId + " not found");
      }
    }
    public Builder(Font font) {
      mFont = font;
      mBuffer = font.mBuffer;
      mFile = font.mFile;
      mWeight = font.mStyle.getWeight();
      mItalic = font.mStyle.getSlant();
      mTtcIndex = font.mTtcIndex;
      mAxes = font.mAxes;
      mLocaleList = font.mLocaleList;
    }
    private static byte[] readAll(java.io.InputStream in) throws IOException {
      java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
      byte[] buf = new byte[8192];
      for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
      return out.toByteArray();
    }
    private static ByteBuffer direct(byte[] data) {
      ByteBuffer b = ByteBuffer.allocateDirect(data.length);
      b.put(data);
      b.flip();
      return b;
    }

    public Builder setWeight(int weight) {
      if (weight < FontStyle.FONT_WEIGHT_MIN || weight > FontStyle.FONT_WEIGHT_MAX) throw new IllegalArgumentException();
      mWeight = weight;
      return this;
    }
    public Builder setSlant(int slant) { mItalic = slant == FontStyle.FONT_SLANT_UPRIGHT ? FontStyle.FONT_SLANT_UPRIGHT : FontStyle.FONT_SLANT_ITALIC; return this; }
    public Builder setTtcIndex(int ttcIndex) { mTtcIndex = ttcIndex; return this; }
    public Builder setFontVariationSettings(String variationSettings) { mAxes = FontVariationAxis.fromFontVariationSettings(variationSettings); return this; }
    public Builder setFontVariationSettings(FontVariationAxis[] axes) { mAxes = axes == null ? null : axes.clone(); return this; }

    public Font build() throws IOException {
      if (mException != null) throw new IOException("Failed to read font contents", mException);
      if (mBuffer == null || !knownFormat(mBuffer)) throw new IOException("Failed to read font contents");
      int weight = mWeight, italic = mItalic;
      if (weight == NOT_SPECIFIED || italic == NOT_SPECIFIED) {
        int[] os2 = os2(mBuffer, mTtcIndex);
        if (weight == NOT_SPECIFIED) weight = os2 != null ? os2[0] : 400;
        if (italic == NOT_SPECIFIED) italic = os2 != null && os2[1] != 0 ? FontStyle.FONT_SLANT_ITALIC : FontStyle.FONT_SLANT_UPRIGHT;
      }
      weight = Math.max(FontStyle.FONT_WEIGHT_MIN, Math.min(FontStyle.FONT_WEIGHT_MAX, weight));
      int source;
      Typeface typeface = null;
      if (mFont != null && mFont.mBuffer == mBuffer) { source = mFont.mSourceId; typeface = mFont.mTypeface; }
      else synchronized (Font.class) { source = sNextSource++; }
      return new Font(mBuffer, mFile, mLocaleList, new FontStyle(weight, italic), mTtcIndex, mAxes, source, typeface);
    }
  }
}
