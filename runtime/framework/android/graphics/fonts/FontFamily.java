// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics.fonts;

import java.util.ArrayList;
import java.util.HashSet;

/** Fonts of one family, each of its own style. */
public final class FontFamily {
  private final ArrayList<Font> mFonts;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public FontFamily(a2w.Hidden hidden) { mFonts = new ArrayList<>(); }
  private FontFamily(ArrayList<Font> fonts) { mFonts = fonts; }

  public Font getFont(int index) { return mFonts.get(index); }
  public int getSize() { return mFonts.size(); }

  public static final class Builder {
    private final ArrayList<Font> mFonts = new ArrayList<>();
    private final HashSet<Integer> mStyles = new HashSet<>();
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Builder(a2w.Hidden hidden) { }
    public Builder(Font font) {
      java.util.Objects.requireNonNull(font, "font can not be null");
      addFont(font);
    }
    private static int key(Font font) { return font.getStyle().getWeight() * 2 + (font.getStyle().getSlant() == FontStyle.FONT_SLANT_ITALIC ? 1 : 0); }
    public Builder addFont(Font font) {
      java.util.Objects.requireNonNull(font, "font can not be null");
      if (!mStyles.add(key(font))) throw new IllegalArgumentException(font + " has already been added");
      mFonts.add(font);
      return this;
    }
    public FontFamily build() { return new FontFamily(new ArrayList<>(mFonts)); }
    /** a family of one variable font (one with variation axes), else null */
    public FontFamily buildVariableFamily() {
      if (mFonts.size() != 1) return null;
      Font f = mFonts.get(0);
      return Font.variable(f.getBuffer(), f.getTtcIndex()) ? build() : null;
    }
  }
}
