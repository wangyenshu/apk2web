package android.icu.lang;

/** android.icu.lang.UCharacterDirection: bidi class names as ICU writes them */
public final class UCharacterDirection implements android.icu.lang.UCharacterEnums.ECharacterDirection {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public UCharacterDirection(a2w.Hidden hidden) { }

  private static final String[] NAMES = {"Left-to-Right", "Right-to-Left", "European Number", "European Number Separator",
      "European Number Terminator", "Arabic Number", "Common Number Separator", "Paragraph Separator", "Segment Separator", "Whitespace",
      "Other Neutrals", "Left-to-Right Embedding", "Left-to-Right Override", "Right-to-Left Arabic", "Right-to-Left Embedding",
      "Right-to-Left Override", "Pop Directional Format", "Non-Spacing Mark", "Boundary Neutral", "First Strong Isolate",
      "Left-to-Right Isolate", "Right-to-Left Isolate", "Pop Directional Isolate"};

  public static String toString(int dir) {
    return dir >= 0 && dir < NAMES.length ? NAMES[dir] : "Unassigned";
  }
}
