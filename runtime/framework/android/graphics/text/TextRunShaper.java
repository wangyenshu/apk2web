// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics.text;

import android.graphics.Paint;
import android.graphics.fonts.Font;
import java.util.ArrayList;

/** Shapes a run into one glyph per code point with the paint's advances, in visual order (right to left reversed). */
public class TextRunShaper {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public TextRunShaper(a2w.Hidden hidden) { }

  public static PositionedGlyphs shapeTextRun(char[] text, int start, int count, int contextStart, int contextCount, float xOffset, float yOffset,
      boolean isRtl, Paint paint) {
    java.util.Objects.requireNonNull(text);
    java.util.Objects.requireNonNull(paint);
    if (start < 0 || count < 0 || start + count > text.length || contextStart < 0 || contextCount < 0 || contextStart > start
        || contextStart + contextCount < start + count || contextStart + contextCount > text.length) {
      throw new IndexOutOfBoundsException("start=" + start + " count=" + count + " contextStart=" + contextStart + " contextCount=" + contextCount + " length=" + text.length);
    }
    float[] adv = new float[count];
    paint.getTextRunAdvances(text, start, count, contextStart, contextCount, isRtl, adv, 0);
    ArrayList<int[]> cps = new ArrayList<>();   // code point, first unit
    for (int i = start; i < start + count; ) {
      int cp = Character.codePointAt(text, i, start + count);
      cps.add(new int[] {cp, i - start});
      i += Character.charCount(cp);
    }
    if (isRtl) java.util.Collections.reverse(cps);
    int n = cps.size();
    int[] glyphs = new int[n];
    float[] x = new float[n], y = new float[n];
    float pen = 0;
    for (int g = 0; g < n; g++) {
      int[] c = cps.get(g);
      glyphs[g] = c[0];
      x[g] = pen;
      float a = adv[c[1]];
      if (Character.charCount(c[0]) == 2 && c[1] + 1 < count) a += adv[c[1] + 1];
      pen += a;
    }
    Font font = Font.a2w$forTypeface(paint.getTypeface());
    ArrayList<Font> fonts = new ArrayList<>(n);
    for (int g = 0; g < n; g++) fonts.add(font);
    Paint.FontMetrics fm = paint.getFontMetrics();
    android.graphics.Typeface tf = paint.getTypeface();
    boolean fakeBold = paint.isFakeBoldText() || (tf != null && tf.isBold() && font != null && font.getStyle().getWeight() < 600);
    boolean fakeItalic = tf != null && tf.isItalic() && font != null && font.getStyle().getSlant() == android.graphics.fonts.FontStyle.FONT_SLANT_UPRIGHT;
    return new PositionedGlyphs(glyphs, x, y, fonts, xOffset, yOffset, pen, fm.ascent, fm.descent, fakeBold, fakeItalic);
  }

  public static PositionedGlyphs shapeTextRun(CharSequence text, int start, int count, int contextStart, int contextCount, float xOffset, float yOffset,
      boolean isRtl, Paint paint) {
    java.util.Objects.requireNonNull(text);
    char[] chars = new char[text.length()];
    android.text.TextUtils.getChars(text, 0, text.length(), chars, 0);
    return shapeTextRun(chars, start, count, contextStart, contextCount, xOffset, yOffset, isRtl, paint);
  }
}
