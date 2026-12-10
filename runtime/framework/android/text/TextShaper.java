// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.text;

import android.graphics.text.PositionedGlyphs;
import android.graphics.text.TextRunShaper;

/**
 * Shapes styled text: each run of uniform style (its metric-affecting spans applied to a copy of the paint) in the
 * paragraph's direction, the glyphs placed one after another from the left.
 */
public class TextShaper {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public TextShaper(a2w.Hidden hidden) { }

  public static void shapeText(CharSequence text, int start, int count, TextDirectionHeuristic dir, TextPaint paint, GlyphsConsumer consumer) {
    java.util.Objects.requireNonNull(text);
    java.util.Objects.requireNonNull(paint);
    java.util.Objects.requireNonNull(consumer);
    boolean rtl = dir != null && dir.isRtl(text, start, count);
    Spanned sp = text instanceof Spanned ? (Spanned) text : null;
    float x = 0;
    for (int s = start; s < start + count; ) {
      int e = sp == null ? start + count : Math.min(start + count, sp.nextSpanTransition(s, start + count, android.text.style.MetricAffectingSpan.class));
      TextPaint p = new TextPaint();
      p.set(paint);
      if (sp != null) for (android.text.style.MetricAffectingSpan m : sp.getSpans(s, e, android.text.style.MetricAffectingSpan.class)) m.updateMeasureState(p);
      PositionedGlyphs g = TextRunShaper.shapeTextRun(text, s, e - s, start, count, x, 0, rtl, p);
      consumer.accept(s, e - s, g, p);
      x += g.getAdvance();
      s = e;
    }
  }

  public interface GlyphsConsumer {
    void accept(int start, int count, PositionedGlyphs glyphs, TextPaint paint);
  }
}
