package android.icu.text;

import java.text.CharacterIterator;
import java.util.Locale;

import android.icu.util.ULocale;

/**
 * android.icu.text.StringSearch, written for the runtime: a match is a span of the target, between grapheme cluster
 * boundaries (and the boundaries of the break iterator, if one is set), that the collator finds equal to the
 * pattern; the shortest such span at the earliest start is taken.
 */
public final class StringSearch extends SearchIterator {
    private String pattern;
    private RuleBasedCollator collator;
    private int position;
    private String text = "";
    private int begin;
    private int[] graphemes = {0};

    public StringSearch(String pattern, CharacterIterator target, RuleBasedCollator collator, BreakIterator breakiter) {
        super(target, breakiter);
        if (collator.getNumericCollation()) throw new UnsupportedOperationException("Numeric collation is not supported by StringSearch");
        this.collator = collator;
        setPatternChecked(pattern);
        load();
    }

    public StringSearch(String pattern, CharacterIterator target, RuleBasedCollator collator) {
        this(pattern, target, collator, null);
    }

    public StringSearch(String pattern, CharacterIterator target, Locale locale) {
        this(pattern, target, ULocale.forLocale(locale));
    }

    public StringSearch(String pattern, CharacterIterator target, ULocale locale) {
        this(pattern, target, (RuleBasedCollator) Collator.getInstance(locale), null);
    }

    public StringSearch(String pattern, String target) {
        this(pattern, new a2w.jdk.text.StringCharacterIterator(target), (RuleBasedCollator) Collator.getInstance(), null);
    }

    private void setPatternChecked(String p) {
        if (p == null || p.length() <= 0) throw new IllegalArgumentException("Pattern to search for can not be null or of length 0");
        pattern = p;
    }

    private void load() {
        CharacterIterator t = search_.text();
        begin = t.getBeginIndex();
        StringBuilder sb = new StringBuilder(t.getEndIndex() - begin);
        for (char c = t.first(); c != CharacterIterator.DONE; c = t.next()) sb.append(c);
        text = sb.toString();
        BreakIterator g = BreakIterator.getCharacterInstance();
        g.setText(text);
        java.util.List<Integer> b = new java.util.ArrayList<>();
        for (int e = g.first(); e != BreakIterator.DONE; e = g.next()) b.add(e);
        graphemes = new int[b.size()];
        for (int i = 0; i < graphemes.length; i++) graphemes[i] = b.get(i);
        position = begin;
    }

    public RuleBasedCollator getCollator() { return collator; }

    public void setCollator(RuleBasedCollator collator) {
        if (collator == null) throw new IllegalArgumentException("Collator can not be null");
        this.collator = collator;
    }

    public String getPattern() { return pattern; }

    public void setPattern(String pattern) {
        setPatternChecked(pattern);
        reset();
    }

    public boolean isCanonical() { return search_.isCanonicalMatch_; }

    public void setCanonical(boolean allowCanonical) { search_.isCanonicalMatch_ = allowCanonical; }

    @Override
    public void setTarget(CharacterIterator text) {
        super.setTarget(text);
        load();
    }

    @Override
    public int getIndex() {
        return position < begin || position > begin + text.length() ? DONE : position;
    }

    @Override
    public void setIndex(int position) {
        super.setIndex(position);
        this.position = position;
    }

    @Override
    public void reset() {
        super.reset();
        search_.isCanonicalMatch_ = false;
        position = begin;
    }

    private boolean boundary(int offset) {
        if (java.util.Arrays.binarySearch(graphemes, offset) < 0) return false;
        BreakIterator b = search_.breakIter();
        return b == null || b.isBoundary(offset + begin);
    }

    /** the end of the shortest match starting at s (offsets in the text), or -1 */
    private int matchAt(int s) {
        if (!boundary(s)) return -1;
        int limit = Math.min(text.length(), s + pattern.length() * 4 + 8);
        for (int e = s + 1; e <= limit; e++) {
            if (!boundary(e)) continue;
            if (collator.compare(text.substring(s, e), pattern) == 0) return e;
        }
        return -1;
    }

    @Override
    protected int handleNext(int start) {
        search_.isForwardSearching_ = true;
        for (int s = Math.max(0, start - begin); s < text.length(); s++) {
            int e = matchAt(s);
            if (e >= 0) {
                search_.matchedIndex_ = s + begin;
                setMatchLength(e - s);
                position = s + begin;
                return s + begin;
            }
        }
        setMatchNotFound();
        position = begin + text.length();
        return DONE;
    }

    @Override
    protected int handlePrevious(int startAt) {
        search_.isForwardSearching_ = false;
        for (int s = Math.min(text.length(), startAt - begin) - 1; s >= 0; s--) {
            int e = matchAt(s);
            if (e >= 0 && (search_.isOverlap_ || e <= startAt - begin)) {
                search_.matchedIndex_ = s + begin;
                setMatchLength(e - s);
                position = s + begin;
                return s + begin;
            }
        }
        setMatchNotFound();
        position = begin;
        return DONE;
    }
}
