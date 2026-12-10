package android.icu.lang;

/** android.icu.lang.UCharacterCategory: general category names as ICU writes them */
public final class UCharacterCategory implements android.icu.lang.UCharacterEnums.ECharacterCategory {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public UCharacterCategory(a2w.Hidden hidden) { }

  private static final String[] NAMES = {"Unassigned", "Letter, Uppercase", "Letter, Lowercase", "Letter, Titlecase", "Letter, Modifier",
      "Letter, Other", "Mark, Non-Spacing", "Mark, Enclosing", "Mark, Spacing Combining", "Number, Decimal Digit", "Number, Letter",
      "Number, Other", "Separator, Space", "Separator, Line", "Separator, Paragraph", "Other, Control", "Other, Format",
      "Other, Private Use", "Other, Surrogate", "Punctuation, Dash", "Punctuation, Open", "Punctuation, Close", "Punctuation, Connector",
      "Punctuation, Other", "Symbol, Math", "Symbol, Currency", "Symbol, Modifier", "Symbol, Other", "Punctuation, Initial quote",
      "Punctuation, Final quote"};

  public static String toString(int category) {
    return category >= 0 && category < NAMES.length ? NAMES[category] : "Unassigned";
  }
}
