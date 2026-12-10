package a2w.jdk.awt.font;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * java.awt.font.NumericShaper, written for the runtime from its specification: converts ASCII digits ('0' to '9')
 * to another script's digits. A non-contextual shaper converts every digit to its one range; a contextual shaper
 * converts a digit to the range of the last strongly directional character before it when that character's script
 * is one of its ranges, and leaves it European otherwise (the start of the text counts as the default context).
 * Where ranges share a script, EASTERN_ARABIC wins over ARABIC, MYANMAR_SHAN over MYANMAR and TAI_THAM_THAM over
 * TAI_THAM_HORA. Ethiopic has no zero: '0' stays.
 */
public final class NumericShaper implements java.io.Serializable {
  private static final long serialVersionUID = -8022764705923730308L;

  public static final int EUROPEAN = 1 << 0, ARABIC = 1 << 1, EASTERN_ARABIC = 1 << 2, DEVANAGARI = 1 << 3, BENGALI = 1 << 4,
      GURMUKHI = 1 << 5, GUJARATI = 1 << 6, ORIYA = 1 << 7, TAMIL = 1 << 8, TELUGU = 1 << 9, KANNADA = 1 << 10, MALAYALAM = 1 << 11,
      THAI = 1 << 12, LAO = 1 << 13, TIBETAN = 1 << 14, MYANMAR = 1 << 15, ETHIOPIC = 1 << 16, KHMER = 1 << 17, MONGOLIAN = 1 << 18;
  public static final int ALL_RANGES = 0x7ffff;
  private static final int CONTEXTUAL_MASK = 1 << 31;

  /** a script's digits: the digit zero (or where it would be), the block of the script's letters */
  public enum Range {
    EUROPEAN(0x0030, 0x0000, 0x0300),
    ARABIC(0x0660, 0x0600, 0x0780),
    EASTERN_ARABIC(0x06f0, 0x0600, 0x0780),
    DEVANAGARI(0x0966, 0x0900, 0x0980),
    BENGALI(0x09e6, 0x0980, 0x0a00),
    GURMUKHI(0x0a66, 0x0a00, 0x0a80),
    GUJARATI(0x0ae6, 0x0a80, 0x0b00),
    ORIYA(0x0b66, 0x0b00, 0x0b80),
    TAMIL(0x0be6, 0x0b80, 0x0c00),
    TELUGU(0x0c66, 0x0c00, 0x0c80),
    KANNADA(0x0ce6, 0x0c80, 0x0d00),
    MALAYALAM(0x0d66, 0x0d00, 0x0d80),
    THAI(0x0e50, 0x0e00, 0x0e80),
    LAO(0x0ed0, 0x0e80, 0x0f00),
    TIBETAN(0x0f20, 0x0f00, 0x1000),
    MYANMAR(0x1040, 0x1000, 0x1080),
    ETHIOPIC(0x1368, 0x1200, 0x1380),
    KHMER(0x17e0, 0x1780, 0x1800),
    MONGOLIAN(0x1810, 0x1800, 0x1900),
    NKO(0x07c0, 0x07c0, 0x0800),
    MYANMAR_SHAN(0x1090, 0x1000, 0x10a0),
    LIMBU(0x1946, 0x1900, 0x1950),
    NEW_TAI_LUE(0x19d0, 0x1980, 0x19e0),
    BALINESE(0x1b50, 0x1b00, 0x1b80),
    SUNDANESE(0x1bb0, 0x1b80, 0x1bc0),
    LEPCHA(0x1c40, 0x1c00, 0x1c50),
    OL_CHIKI(0x1c50, 0x1c50, 0x1c80),
    VAI(0xa620, 0xa500, 0xa640),
    SAURASHTRA(0xa8d0, 0xa880, 0xa8e0),
    KAYAH_LI(0xa900, 0xa900, 0xa930),
    CHAM(0xaa50, 0xaa00, 0xaa60),
    TAI_THAM_HORA(0x1a80, 0x1a20, 0x1ab0),
    TAI_THAM_THAM(0x1a90, 0x1a20, 0x1ab0),
    JAVANESE(0xa9d0, 0xa980, 0xa9e0),
    MEETEI_MAYEK(0xabf0, 0xabc0, 0xac00);

    final int zero, start, end;
    Range(int zero, int start, int end) { this.zero = zero; this.start = start; this.end = end; }
    /** the bit of the ranges with one (the first nineteen), else 0 */
    int bit() { return ordinal() < 19 ? 1 << ordinal() : 0; }
    boolean holds(int cp) { return cp >= start && cp < end; }
    char digit(char c) { return this == ETHIOPIC && c == '0' ? c : (char) (zero + (c - '0')); }
  }

  /** the ranges (a set), the single range or default context, whether contextual */
  private final EnumSet<Range> mRanges;
  private final Range mKey;
  private final boolean mContextual;
  private final int mMask;   // the bit mask form it was made from (with CONTEXTUAL_MASK), or -1 for the enum form
  private volatile transient Range mLast;   // the last context found, a cache as the platform keeps

  private NumericShaper(EnumSet<Range> ranges, Range key, boolean contextual, int mask) {
    mRanges = ranges;
    mKey = key;
    mContextual = contextual;
    mMask = mask;
  }
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public NumericShaper(a2w.Hidden hidden) { this(EnumSet.of(Range.EUROPEAN), Range.EUROPEAN, false, EUROPEAN); }

  private static EnumSet<Range> fromMask(int ranges) {
    EnumSet<Range> s = EnumSet.noneOf(Range.class);
    for (Range r : Range.values()) if ((r.bit() & ranges) != 0) s.add(r);
    return s;
  }
  private static Range single(int singleRange) {
    if (Integer.bitCount(singleRange & ALL_RANGES) != 1 || (singleRange & ~ALL_RANGES) != 0) {
      throw new IllegalArgumentException("illegal range: " + Integer.toHexString(singleRange));
    }
    return Range.values()[Integer.numberOfTrailingZeros(singleRange)];
  }

  public static NumericShaper getShaper(int singleRange) {
    Range r = single(singleRange);
    return new NumericShaper(EnumSet.of(r), r, false, singleRange);
  }
  public static NumericShaper getShaper(Range singleRange) {
    if (singleRange == null) throw new NullPointerException("range is null");
    return new NumericShaper(EnumSet.of(singleRange), singleRange, false, -1);
  }
  public static NumericShaper getContextualShaper(int ranges) {
    return new NumericShaper(fromMask(ranges), Range.EUROPEAN, true, (ranges & ALL_RANGES) | CONTEXTUAL_MASK);
  }
  public static NumericShaper getContextualShaper(int ranges, int defaultContext) {
    Range key = single(defaultContext);
    return new NumericShaper(fromMask(ranges), key, true, (ranges & ALL_RANGES) | CONTEXTUAL_MASK);
  }
  public static NumericShaper getContextualShaper(Set<Range> ranges) {
    return new NumericShaper(ranges.isEmpty() ? EnumSet.noneOf(Range.class) : EnumSet.copyOf(ranges), Range.EUROPEAN, true, -1);
  }
  public static NumericShaper getContextualShaper(Set<Range> ranges, Range defaultContext) {
    if (defaultContext == null) throw new NullPointerException("defaultContext is null");
    return new NumericShaper(ranges.isEmpty() ? EnumSet.noneOf(Range.class) : EnumSet.copyOf(ranges), defaultContext, true, -1);
  }

  public void shape(char[] text, int start, int count) {
    check(text, start, count);
    if (mContextual) shapeContextually(text, start, count, mKey);
    else shapeWith(text, start, count, mKey);
  }
  public void shape(char[] text, int start, int count, int context) {
    check(text, start, count);
    if (mContextual) shapeContextually(text, start, count, single(context));
    else shapeWith(text, start, count, mKey);
  }
  public void shape(char[] text, int start, int count, Range context) {
    check(text, start, count);
    if (context == null) throw new NullPointerException("context is null");
    if (mContextual) shapeContextually(text, start, count, context);
    else shapeWith(text, start, count, mKey);
  }
  private static void check(char[] text, int start, int count) {
    if (text == null) throw new NullPointerException("text is null");
    if (start < 0 || count < 0 || start > text.length - count) {
      throw new IndexOutOfBoundsException("bad start or count for text of length " + text.length);
    }
  }
  private static void shapeWith(char[] text, int start, int count, Range r) {
    if (r == Range.EUROPEAN) return;
    for (int i = start; i < start + count; i++) {
      char c = text[i];
      if (c >= '0' && c <= '9') text[i] = r.digit(c);
    }
  }
  /** the shaper's range for a strong character: one of its ranges holding the character, else European */
  private Range contextFor(int cp) {
    Range last = mLast;
    if (last != null && last.holds(cp) && mRanges.contains(last)) return last;
    Range found = null;
    for (Range r : mRanges) {
      if (!r.holds(cp)) continue;
      if (found == null || prefer(r, found)) found = r;
    }
    if (found == null) return Range.EUROPEAN;
    mLast = found;
    return found;
  }
  /** of two ranges over the same script, the one that wins */
  private static boolean prefer(Range a, Range b) {
    return (a == Range.EASTERN_ARABIC && b == Range.ARABIC) || (a == Range.MYANMAR_SHAN && b == Range.MYANMAR)
        || (a == Range.TAI_THAM_THAM && b == Range.TAI_THAM_HORA);
  }
  private static boolean strong(int cp) {
    byte d = a2w.jdk.Compat.Character_getDirectionality(cp);
    return d == Character.DIRECTIONALITY_LEFT_TO_RIGHT || d == Character.DIRECTIONALITY_RIGHT_TO_LEFT
        || d == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC;
  }
  private void shapeContextually(char[] text, int start, int count, Range context) {
    Range ctx = mRanges.contains(context) ? context : Range.EUROPEAN;
    for (int i = start; i < start + count; i++) {
      char c = text[i];
      if (c >= '0' && c <= '9') {
        if (ctx != Range.EUROPEAN) text[i] = ctx.digit(c);
        continue;
      }
      int cp = c;
      if (Character.isHighSurrogate(c) && i + 1 < start + count && Character.isLowSurrogate(text[i + 1])) cp = Character.toCodePoint(c, text[i + 1]);
      if (strong(cp)) ctx = contextFor(cp);
      if (cp > 0xffff) i++;
    }
  }

  public boolean isContextual() { return mContextual; }
  public int getRanges() {
    int m = 0;
    for (Range r : mRanges) m |= r.bit();
    return m;
  }
  public Set<Range> getRangeSet() { return Collections.unmodifiableSet(EnumSet.copyOf(mRanges.isEmpty() ? EnumSet.noneOf(Range.class) : mRanges)); }

  @Override public int hashCode() {
    int h = mRanges.hashCode();
    return mContextual ? h ^ (mKey.ordinal() * 31) ^ 0x55555555 : h;
  }
  @Override public boolean equals(Object o) {
    if (!(o instanceof NumericShaper)) return false;
    NumericShaper s = (NumericShaper) o;
    return mContextual == s.mContextual && mRanges.equals(s.mRanges) && (!mContextual || mKey == s.mKey);
  }
  @Override public String toString() {
    StringBuilder b = new StringBuilder(super.toString()).append('[');
    if (mContextual) b.append("contextual:").append(mKey);
    else b.append("non-contextual:").append(mKey);
    b.append(", ranges:").append(mRanges).append(']');
    return b.toString();
  }
}
