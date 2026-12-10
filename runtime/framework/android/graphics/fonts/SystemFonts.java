// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics.fonts;

import android.graphics.Typeface;
import java.util.LinkedHashSet;
import java.util.Set;

/** The page's own faces: Roboto in regular and bold, upright and italic (the system's sans-serif). */
public final class SystemFonts {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public SystemFonts(a2w.Hidden hidden) { }
  public static Set<Font> getAvailableFonts() {
    LinkedHashSet<Font> s = new LinkedHashSet<>();
    s.add(Font.a2w$system("/system/fonts/Roboto-Regular.ttf", 400, false, Typeface.DEFAULT));
    s.add(Font.a2w$system("/system/fonts/Roboto-Italic.ttf", 400, true, Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)));
    s.add(Font.a2w$system("/system/fonts/Roboto-Bold.ttf", 700, false, Typeface.DEFAULT_BOLD));
    s.add(Font.a2w$system("/system/fonts/Roboto-BoldItalic.ttf", 700, true, Typeface.create(Typeface.DEFAULT, Typeface.BOLD_ITALIC)));
    return s;
  }
}
