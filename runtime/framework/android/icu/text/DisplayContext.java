package android.icu.text;

/** How a name or format is presented: dialect handling, capitalization, length, substitution. */
public enum DisplayContext {
  STANDARD_NAMES(Type.DIALECT_HANDLING, 0),
  DIALECT_NAMES(Type.DIALECT_HANDLING, 1),
  CAPITALIZATION_NONE(Type.CAPITALIZATION, 0x100),
  CAPITALIZATION_FOR_MIDDLE_OF_SENTENCE(Type.CAPITALIZATION, 0x101),
  CAPITALIZATION_FOR_BEGINNING_OF_SENTENCE(Type.CAPITALIZATION, 0x102),
  CAPITALIZATION_FOR_UI_LIST_OR_MENU(Type.CAPITALIZATION, 0x103),
  CAPITALIZATION_FOR_STANDALONE(Type.CAPITALIZATION, 0x104),
  LENGTH_FULL(Type.DISPLAY_LENGTH, 0x200),
  LENGTH_SHORT(Type.DISPLAY_LENGTH, 0x201),
  SUBSTITUTE(Type.SUBSTITUTE_HANDLING, 0x300),
  NO_SUBSTITUTE(Type.SUBSTITUTE_HANDLING, 0x301);

  public enum Type { DIALECT_HANDLING, CAPITALIZATION, DISPLAY_LENGTH, SUBSTITUTE_HANDLING }
  private final Type type;
  private final int value;
  DisplayContext(Type type, int value) { this.type = type; this.value = value; }
  public Type type() { return type; }
  public int value() { return value; }
}
