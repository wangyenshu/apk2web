package a2w.jdk.text;

import java.text.CharacterIterator;
import java.util.Locale;

/**
 * java.text.BreakIterator (TeaVM has none), over android.icu.text.BreakIterator: Unicode's boundaries of characters
 * (grapheme clusters), words, lines and sentences, as Android's java.text.BreakIterator gives them.
 */
public abstract class BreakIterator implements Cloneable {
    public static final int DONE = -1;

    protected BreakIterator() {}

    @Override
    public Object clone() {
        try {
            return super.clone();
        } catch (CloneNotSupportedException e) {
            throw new InternalError(e);
        }
    }

    public abstract int first();
    public abstract int last();
    public abstract int next(int n);
    public abstract int next();
    public abstract int previous();
    public abstract int following(int offset);

    public int preceding(int offset) {
        int pos = following(offset);
        while (pos >= offset && pos != DONE) pos = previous();
        return pos;
    }

    public boolean isBoundary(int offset) {
        if (offset == 0) return true;
        int boundary = following(offset - 1);
        if (boundary == DONE) throw new IllegalArgumentException();
        return boundary == offset;
    }

    public abstract int current();
    public abstract CharacterIterator getText();

    public void setText(String newText) {
        setText(new StringCharacterIterator(newText));
    }

    public abstract void setText(CharacterIterator newText);

    public static BreakIterator getWordInstance() { return getWordInstance(Locale.getDefault()); }
    public static BreakIterator getWordInstance(Locale locale) { return new IcuBreakIterator(android.icu.text.BreakIterator.getWordInstance(locale)); }
    public static BreakIterator getLineInstance() { return getLineInstance(Locale.getDefault()); }
    public static BreakIterator getLineInstance(Locale locale) { return new IcuBreakIterator(android.icu.text.BreakIterator.getLineInstance(locale)); }
    public static BreakIterator getCharacterInstance() { return getCharacterInstance(Locale.getDefault()); }
    public static BreakIterator getCharacterInstance(Locale locale) { return new IcuBreakIterator(android.icu.text.BreakIterator.getCharacterInstance(locale)); }
    public static BreakIterator getSentenceInstance() { return getSentenceInstance(Locale.getDefault()); }
    public static BreakIterator getSentenceInstance(Locale locale) { return new IcuBreakIterator(android.icu.text.BreakIterator.getSentenceInstance(locale)); }

    public static synchronized Locale[] getAvailableLocales() {
        return android.icu.text.BreakIterator.getAvailableLocales();
    }

    /** a java.text iterator over an ICU one (as libcore's IcuIteratorWrapper) */
    static final class IcuBreakIterator extends BreakIterator {
        private android.icu.text.BreakIterator wrapped;

        IcuBreakIterator(android.icu.text.BreakIterator iterator) { wrapped = iterator; }

        @Override
        public Object clone() {
            IcuBreakIterator c = (IcuBreakIterator) super.clone();
            c.wrapped = (android.icu.text.BreakIterator) wrapped.clone();
            return c;
        }

        @Override public int current() { return wrapped.current(); }
        @Override public int first() { return wrapped.first(); }
        @Override public int following(int offset) { check(offset); return wrapped.following(offset); }
        @Override public int preceding(int offset) { check(offset); return wrapped.preceding(offset); }
        @Override public boolean isBoundary(int offset) { check(offset); return wrapped.isBoundary(offset); }
        @Override public CharacterIterator getText() { return wrapped.getText(); }
        @Override public int last() { return wrapped.last(); }
        @Override public int next() { return wrapped.next(); }
        @Override public int next(int n) { return wrapped.next(n); }
        @Override public int previous() { return wrapped.previous(); }
        @Override public void setText(String newText) { wrapped.setText(newText); }
        @Override public void setText(CharacterIterator newText) { newText.current(); wrapped.setText(newText); }

        private void check(int offset) {
            CharacterIterator it = wrapped.getText();
            if (offset < it.getBeginIndex() || offset > it.getEndIndex()) {
                throw new IllegalArgumentException("Valid range is [" + it.getBeginIndex() + " " + it.getEndIndex() + "]");
            }
        }
    }

    /** big-endian values from a byte array (the data helpers BreakIterator subclasses were given) */
    protected static long getLong(byte[] buf, int offset) {
        long v = 0;
        for (int i = offset; i < offset + 8; i++) v = (v << 8) | (buf[i] & 0xff);
        return v;
    }

    protected static int getInt(byte[] buf, int offset) {
        int v = 0;
        for (int i = offset; i < offset + 4; i++) v = (v << 8) | (buf[i] & 0xff);
        return v;
    }

    protected static short getShort(byte[] buf, int offset) {
        return (short) (((buf[offset] & 0xff) << 8) | (buf[offset + 1] & 0xff));
    }
}
