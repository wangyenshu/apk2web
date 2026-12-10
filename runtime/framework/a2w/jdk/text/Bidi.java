package a2w.jdk.text;

/** java.text.Bidi over android.icu.text.Bidi, as Android's libcore does. */
public final class Bidi {
  public static final int DIRECTION_LEFT_TO_RIGHT = 0;
  public static final int DIRECTION_RIGHT_TO_LEFT = 1;
  public static final int DIRECTION_DEFAULT_LEFT_TO_RIGHT = -2;
  public static final int DIRECTION_DEFAULT_RIGHT_TO_LEFT = -1;
  private final android.icu.text.Bidi bidiBase;

  private static int toIcu(int flags) {
    switch (flags) {
      case DIRECTION_DEFAULT_RIGHT_TO_LEFT: return android.icu.text.Bidi.LEVEL_DEFAULT_RTL;
      case DIRECTION_LEFT_TO_RIGHT: return android.icu.text.Bidi.LTR;
      case DIRECTION_RIGHT_TO_LEFT: return android.icu.text.Bidi.RTL;
      default: return android.icu.text.Bidi.LEVEL_DEFAULT_LTR;
    }
  }
  public Bidi(String paragraph, int flags) {
    this(paragraph == null ? null : paragraph.toCharArray(), 0, null, 0, paragraph == null ? 0 : paragraph.length(), flags);
  }
  public Bidi(java.text.AttributedCharacterIterator paragraph) {
    if (paragraph == null) throw new IllegalArgumentException("paragraph is null");
    bidiBase = new android.icu.text.Bidi(paragraph);
  }
  public Bidi(char[] text, int textStart, byte[] embeddings, int embStart, int paragraphLength, int flags) {
    if (text == null) throw new IllegalArgumentException("text is null");
    if (paragraphLength < 0) throw new IllegalArgumentException("bad length: " + paragraphLength);
    if (textStart < 0 || paragraphLength > text.length - textStart) {
      throw new IllegalArgumentException("bad range: " + textStart + " length: " + paragraphLength + " for text of length: " + text.length);
    }
    if (embeddings != null && (embStart < 0 || paragraphLength > embeddings.length - embStart)) {
      throw new IllegalArgumentException("bad range: " + embStart + " length: " + paragraphLength + " for embeddings of length: " + embeddings.length);
    }
    bidiBase = new android.icu.text.Bidi(text, textStart, embeddings, embStart, paragraphLength, toIcu(flags));
  }
  private Bidi(android.icu.text.Bidi bidiBase) { this.bidiBase = bidiBase; }
  public Bidi createLineBidi(int lineStart, int lineLimit) {
    if (lineStart < 0 || lineLimit < 0 || lineStart > lineLimit || lineLimit > getLength()) {
      throw new IllegalArgumentException("Invalid ranges (start=" + lineStart + ", limit=" + lineLimit + ", length=" + getLength() + ")");
    }
    if (lineStart == lineLimit) return new Bidi(new android.icu.text.Bidi(new char[0], 0, new byte[0], 0, 0, toIcu(DIRECTION_LEFT_TO_RIGHT)));
    return new Bidi(bidiBase.createLineBidi(lineStart, lineLimit));
  }
  public boolean isMixed() { return bidiBase.isMixed(); }
  public boolean isLeftToRight() { return bidiBase.isLeftToRight(); }
  public boolean isRightToLeft() { return bidiBase.isRightToLeft(); }
  public int getLength() { return bidiBase.getLength(); }
  public boolean baseIsLeftToRight() { return bidiBase.baseIsLeftToRight(); }
  public int getBaseLevel() { return bidiBase.getParaLevel(); }
  public int getLevelAt(int offset) {
    try { return bidiBase.getLevelAt(offset); } catch (IllegalArgumentException e) { return getBaseLevel(); }
  }
  public int getRunCount() { return bidiBase.countRuns(); }
  public int getRunLevel(int run) { return bidiBase.getRunLevel(run); }
  public int getRunStart(int run) { return bidiBase.getRunStart(run); }
  public int getRunLimit(int run) { return bidiBase.getRunLimit(run); }
  public static boolean requiresBidi(char[] text, int start, int limit) { return android.icu.text.Bidi.requiresBidi(text, start, limit); }
  public static void reorderVisually(byte[] levels, int levelStart, Object[] objects, int objectStart, int count) {
    android.icu.text.Bidi.reorderVisually(levels, levelStart, objects, objectStart, count);
  }
  @Override public String toString() {
    return getClass().getName().replace("a2w.jdk.", "java.") + "[direction: " + bidiBase.getDirection() + " baseLevel: " + bidiBase.getParaLevel()
        + " length: " + bidiBase.getLength() + " runs: " + bidiBase.getRunCount() + "]";
  }
}
