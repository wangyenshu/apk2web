package com.a2w.jnitest;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.fonts.Font;
import android.graphics.fonts.FontFamily;
import android.graphics.fonts.FontStyle;
import android.graphics.fonts.FontVariationAxis;
import android.graphics.fonts.SystemFonts;
import android.graphics.text.PositionedGlyphs;
import android.graphics.text.TextRunShaper;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextDirectionHeuristics;
import android.text.TextPaint;
import android.text.TextShaper;
import android.text.style.RelativeSizeSpan;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Fonts from files, families and fallbacks, typeface builders, variation settings, shaping and glyph drawing. */
final class FontChecks {
  private FontChecks() {}

  static final String TITLE = "fonts and shaping: Font, FontFamily, typeface builders, variation axes, TextRunShaper, TextShaper, drawGlyphs";

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok;
    try {
      // fonts from an asset; a missing one; families
      Font bold = new Font.Builder(t.getAssets(), "fonts/roboto-bold.woff2").setWeight(700).build();
      Font copy = new Font.Builder(bold).build();
      String missing;
      try { new Font.Builder(t.getAssets(), "fonts/none.ttf").build(); missing = "built"; } catch (IOException e) { missing = "refused"; }
      String dup;
      try { new FontFamily.Builder(bold).addFont(copy); dup = "added"; } catch (IllegalArgumentException e) { dup = "refused"; }
      FontFamily family = new FontFamily.Builder(bold).build();
      Paint.FontMetrics fm = new Paint.FontMetrics();
      Paint mp = new Paint();
      mp.setTextSize(20);
      bold.getMetrics(mp, fm);
      boolean fonts = bold.getStyle().getWeight() == 700 && bold.getBuffer().capacity() > 1000 && copy.equals(bold) && missing.equals("refused")
          && dup.equals("refused") && family.getSize() == 1 && family.getFont(0) == bold && fm.ascent < 0 && SystemFonts.getAvailableFonts().size() == 4;
      b.append(" fonts=").append(fonts);
      if (!fonts) b.append(" [").append(bold.getStyle()).append(' ').append(missing).append(' ').append(dup).append(" ascent=").append(fm.ascent).append(']');

      // typefaces: a custom fallback, builders with and without a fallback, weights
      Typeface custom = new Typeface.CustomFallbackBuilder(family).setStyle(new FontStyle(700, FontStyle.FONT_SLANT_UPRIGHT)).setSystemFallback("serif").build();
      Typeface built = new Typeface.Builder(t.getAssets(), "fonts/roboto-bold.woff2").setWeight(700).build();
      Typeface fallback = new Typeface.Builder(t.getAssets(), "fonts/none.ttf").setFallback("serif").setItalic(true).build();
      Typeface none = new Typeface.Builder(t.getAssets(), "fonts/none.ttf").build();
      boolean typefaces = custom.getWeight() == 700 && custom.isBold() && built != null && built.getWeight() == 700 && fallback != null && fallback.isItalic()
          && none == null && Typeface.create(Typeface.DEFAULT, 300, false).getWeight() == 300
          && Typeface.CustomFallbackBuilder.getMaxCustomFallbackCount() == 64;
      b.append(" typefaces=").append(typefaces);

      // variation settings
      FontVariationAxis[] axes = FontVariationAxis.fromFontVariationSettings("'wght' 700, \"wdth\" 50");
      String badTag;
      try { new FontVariationAxis("wg", 1); badTag = "taken"; } catch (IllegalArgumentException e) { badTag = "refused"; }
      boolean variation = axes.length == 2 && axes[0].getTag().equals("wght") && axes[1].getStyleValue() == 50
          && FontVariationAxis.toFontVariationSettings(axes).equals("'wght' 700.0,'wdth' 50.0") && badTag.equals("refused")
          && FontVariationAxis.fromFontVariationSettings("") == null;
      b.append(" variation=").append(variation);

      // shaping: glyphs per code point, right to left reversed, styled runs
      Paint p = new Paint();
      p.setTextSize(24);
      PositionedGlyphs g = TextRunShaper.shapeTextRun("abc", 0, 3, 0, 3, 10, 20, false, p);
      PositionedGlyphs r = TextRunShaper.shapeTextRun("abc", 0, 3, 0, 3, 0, 0, true, p);
      boolean shaped = g.glyphCount() == 3 && g.getGlyphId(0) == 'a' && g.getGlyphId(2) == 'c' && g.getGlyphX(0) == 10 && g.getGlyphX(1) > 10
          && g.getGlyphY(1) == 20 && Math.abs(g.getAdvance() - p.measureText("abc")) < 0.5f && g.getFont(0) != null && g.getAscent() < 0
          && r.getGlyphId(0) == 'c' && g.equals(TextRunShaper.shapeTextRun("abc".toCharArray(), 0, 3, 0, 3, 10, 20, false, p))
          && g.getWeightOverride(0) == PositionedGlyphs.NO_OVERRIDE;
      SpannableString styled = new SpannableString("abcdef");
      styled.setSpan(new RelativeSizeSpan(2), 3, 6, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
      List<String> runs = new ArrayList<>();
      TextPaint tp = new TextPaint();
      tp.setTextSize(10);
      TextShaper.shapeText(styled, 0, 6, TextDirectionHeuristics.LTR, tp, (start, count, glyphs, paint) ->
          runs.add(start + "+" + count + "@" + (int) paint.getTextSize() + "x" + (int) glyphs.getOffsetX()));
      boolean runsOk = runs.size() == 2 && runs.get(0).startsWith("0+3@10x0") && runs.get(1).startsWith("3+3@20x");
      b.append(" shaped=").append(shaped).append(" runs=").append(runsOk);
      if (!runsOk) b.append(' ').append(runs);

      // the shaped glyphs drawn back
      Bitmap bmp = Bitmap.createBitmap(80, 40, Bitmap.Config.ARGB_8888);
      int[] ids = new int[g.glyphCount()];
      float[] pos = new float[ids.length * 2];
      for (int i = 0; i < ids.length; i++) { ids[i] = g.getGlyphId(i); pos[2 * i] = g.getGlyphX(i); pos[2 * i + 1] = g.getGlyphY(i) + 10; }
      p.setColor(Color.BLACK);
      new Canvas(bmp).drawGlyphs(ids, 0, pos, 0, ids.length, g.getFont(0), p);
      int inked = 0;
      for (int y = 0; y < 40; y++) for (int x = 0; x < 80; x++) if (Color.alpha(bmp.getPixel(x, y)) > 128) inked++;
      boolean drawn = inked > 20;
      b.append(" drawn=").append(drawn);
      if (!drawn) b.append(" inked=").append(inked);
      ok = fonts && typefaces && variation && shaped && runsOk && drawn;
    } catch (Exception e) {
      android.util.Log.e("JNITEST", "fonts", e);
      ok = false;
      b.append(' ').append(e);
    }
    t.check(TITLE, ok, b.toString());
  }
}
