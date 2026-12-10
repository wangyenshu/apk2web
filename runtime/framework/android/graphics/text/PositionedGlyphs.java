// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics.text;

import android.graphics.fonts.Font;
import java.util.ArrayList;
import java.util.Objects;

/**
 * A shaped run: glyphs in visual order with their positions. Glyph ids in this runtime are code points (the page's
 * fonts don't expose glyph indices), which Canvas.drawGlyphs draws back as characters.
 */
public final class PositionedGlyphs {
  public static final float NO_OVERRIDE = Float.MIN_VALUE;
  private final int[] mGlyphs;
  private final float[] mX, mY;
  private final ArrayList<Font> mFonts;
  private final float mXOffset, mYOffset, mAdvance, mAscent, mDescent;
  private final boolean mFakeBold, mFakeItalic;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PositionedGlyphs(a2w.Hidden hidden) { this(new int[0], new float[0], new float[0], new ArrayList<>(), 0, 0, 0, 0, 0, false, false); }
  PositionedGlyphs(int[] glyphs, float[] x, float[] y, ArrayList<Font> fonts, float xOffset, float yOffset, float advance, float ascent, float descent,
      boolean fakeBold, boolean fakeItalic) {
    mGlyphs = glyphs; mX = x; mY = y; mFonts = fonts; mXOffset = xOffset; mYOffset = yOffset; mAdvance = advance; mAscent = ascent; mDescent = descent;
    mFakeBold = fakeBold; mFakeItalic = fakeItalic;
  }

  public float getAdvance() { return mAdvance; }
  public float getAscent() { return mAscent; }
  public float getDescent() { return mDescent; }
  public float getOffsetX() { return mXOffset; }
  public float getOffsetY() { return mYOffset; }
  public int glyphCount() { return mGlyphs.length; }
  private void check(int index) { Objects.checkIndex(index, mGlyphs.length); }
  public Font getFont(int index) { check(index); return mFonts.get(index); }
  public int getGlyphId(int index) { check(index); return mGlyphs[index]; }
  public float getGlyphX(int index) { check(index); return mX[index] + mXOffset; }
  public float getGlyphY(int index) { check(index); return mY[index] + mYOffset; }
  public boolean getFakeBold(int index) { check(index); return mFakeBold; }
  public boolean getFakeItalic(int index) { check(index); return mFakeItalic; }
  public float getWeightOverride(int index) { check(index); return NO_OVERRIDE; }
  public float getItalicOverride(int index) { check(index); return NO_OVERRIDE; }

  @Override public boolean equals(Object o) {
    if (this == o) return true;
    if (!(o instanceof PositionedGlyphs)) return false;
    PositionedGlyphs that = (PositionedGlyphs) o;
    if (mXOffset != that.mXOffset || mYOffset != that.mYOffset) return false;
    if (glyphCount() != that.glyphCount()) return false;
    for (int i = 0; i < glyphCount(); ++i) {
      if (getGlyphId(i) != that.getGlyphId(i)) return false;
      if (getGlyphX(i) != that.getGlyphX(i)) return false;
      if (getGlyphY(i) != that.getGlyphY(i)) return false;
      if (!Objects.equals(getFont(i), that.getFont(i))) return false;
    }
    return true;
  }
  @Override public int hashCode() {
    int hashCode = Objects.hash(mXOffset, mYOffset);
    for (int i = 0; i < glyphCount(); ++i) hashCode = Objects.hash(hashCode, getGlyphId(i), getGlyphX(i), getGlyphY(i), getFont(i));
    return hashCode;
  }
  @Override public String toString() {
    StringBuilder sb = new StringBuilder("[");
    for (int i = 0; i < glyphCount(); ++i) {
      if (i != 0) sb.append(", ");
      sb.append("[ ID = ").append(getGlyphId(i)).append(", pos = (").append(getGlyphX(i)).append(",").append(getGlyphY(i)).append("), font = ")
          .append(getFont(i)).append(" ]");
    }
    sb.append("]");
    return "PositionedGlyphs{glyphs = " + sb + ", mXOffset=" + mXOffset + ", mYOffset=" + mYOffset + '}';
  }
}
