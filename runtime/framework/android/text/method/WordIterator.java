package android.text.method;

import android.text.Selection;
import java.util.Locale;

/**
 * (hidden) Word boundaries for word movements and selection: a word is a run of letters, digits, combining marks
 * and apostrophes between other characters, as ICU's word break iterator splits Latin text (scripts without spaces
 * are not split into words).
 */
public class WordIterator implements Selection.PositionIterator {
  private CharSequence mCharSeq = "";
  private int mStart, mEnd;
  public WordIterator() { this(Locale.getDefault()); }
  public WordIterator(Locale locale) {}
  public void setCharSequence(CharSequence charSequence, int start, int end) {
    if (0 <= start && end <= charSequence.length()) {
      mCharSeq = charSequence;
      mStart = Math.max(0, start - 50);
      mEnd = Math.min(charSequence.length(), end + 50);
    } else {
      throw new IndexOutOfBoundsException("input indexes are outside the CharSequence");
    }
  }
  static boolean isWordChar(int c) {
    return Character.isLetterOrDigit(c) || c == '\'' || c == '’' || c == '_'
        || Character.getType(c) == Character.NON_SPACING_MARK || Character.getType(c) == Character.COMBINING_SPACING_MARK;
  }
  private boolean wordAt(int i) { return i >= mStart && i < mEnd && isWordChar(Character.codePointAt(mCharSeq, i)); }
  /** a boundary: between a word character and another kind of character (or the ends) */
  private boolean isBoundary(int offset) {
    if (offset <= mStart || offset >= mEnd) return true;
    return wordAt(offset - 1) != wordAt(offset) || !wordAt(offset - 1) && !Character.isWhitespace(mCharSeq.charAt(offset - 1));
  }
  @Override public int preceding(int offset) {
    checkOffsetIsValid(offset);
    for (int i = offset - 1; i >= mStart; i--) if (isBoundary(i)) return i;
    return DONE;
  }
  @Override public int following(int offset) {
    checkOffsetIsValid(offset);
    for (int i = offset + 1; i <= mEnd; i++) if (isBoundary(i)) return i;
    return DONE;
  }
  public boolean isBoundary(int offset, boolean unused) { checkOffsetIsValid(offset); return isBoundary(offset); }
  /** the start of the word the offset is in or after, or DONE */
  public int getBeginning(int offset) { return getBeginning(offset, false); }
  public int getEnd(int offset) { return getEnd(offset, false); }
  public int getPrevWordBeginningOnTwoWordsBoundary(int offset) { return getBeginning(offset, true); }
  public int getNextWordEndOnTwoWordsBoundary(int offset) { return getEnd(offset, true); }
  private int getBeginning(int offset, boolean getPrevWordBeginningOnTwoWordsBoundary) {
    checkOffsetIsValid(offset);
    if (wordAt(offset - 1)) {
      if (wordAt(offset) && !getPrevWordBeginningOnTwoWordsBoundary && isBoundary(offset)) return offset;
      int i = offset;
      while (i > mStart && wordAt(i - 1)) i--;
      return i;
    }
    if (wordAt(offset)) return offset;
    return DONE;
  }
  private int getEnd(int offset, boolean getNextWordEndOnTwoWordsBoundary) {
    checkOffsetIsValid(offset);
    if (wordAt(offset)) {
      if (wordAt(offset - 1) && !getNextWordEndOnTwoWordsBoundary && isBoundary(offset)) return offset;
      int i = offset;
      while (i < mEnd && wordAt(i)) i++;
      return i;
    }
    if (wordAt(offset - 1)) return offset;
    return DONE;
  }
  public int getPunctuationBeginning(int offset) {
    checkOffsetIsValid(offset);
    while (offset != DONE && !isPunctuationStartBoundary(offset)) offset = preceding(offset);
    return offset;
  }
  public int getPunctuationEnd(int offset) {
    checkOffsetIsValid(offset);
    while (offset != DONE && !isPunctuationEndBoundary(offset)) offset = following(offset);
    return offset;
  }
  public boolean isAfterPunctuation(int offset) { return offset > mStart && offset <= mEnd && isPunctuation(Character.codePointBefore(mCharSeq, offset)); }
  public boolean isOnPunctuation(int offset) { return offset >= mStart && offset < mEnd && isPunctuation(Character.codePointAt(mCharSeq, offset)); }
  private boolean isPunctuationStartBoundary(int offset) { return isOnPunctuation(offset) && !isAfterPunctuation(offset); }
  private boolean isPunctuationEndBoundary(int offset) { return !isOnPunctuation(offset) && isAfterPunctuation(offset); }
  private static boolean isPunctuation(int cp) {
    int type = Character.getType(cp);
    return type == Character.CONNECTOR_PUNCTUATION || type == Character.DASH_PUNCTUATION || type == Character.END_PUNCTUATION
        || type == Character.FINAL_QUOTE_PUNCTUATION || type == Character.INITIAL_QUOTE_PUNCTUATION || type == Character.OTHER_PUNCTUATION
        || type == Character.START_PUNCTUATION;
  }
  private void checkOffsetIsValid(int offset) {
    if (!(mStart <= offset && offset <= mEnd)) {
      throw new IllegalArgumentException("Invalid offset: " + offset + ". Valid range is [" + mStart + ", " + mEnd + "]");
    }
  }
}
