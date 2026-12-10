package android.icu.impl;

import java.io.IOException;
import java.util.Locale;

import android.icu.lang.UCharacter;
import android.icu.text.BreakIterator;
import android.icu.text.Edits;
import android.icu.util.ICUUncheckedIOException;
import android.icu.util.ULocale;

/**
 * (hidden; written for the runtime) CaseMap's string case mappings, over UCharacter's: the whole string is mapped
 * at once (so context-dependent mappings such as Greek final sigma apply), and the edits are recorded per code point
 * when the per-code-point mappings add up to the same result, else as one change of the whole string.
 */
public final class CaseMapImpl {
    private CaseMapImpl() {}

    public static final int OMIT_UNCHANGED_TEXT = 0x4000;
    public static final int TITLECASE_WHOLE_STRING = 0x20;
    public static final int TITLECASE_SENTENCES = 0x40;
    private static final int TITLECASE_ITERATOR_MASK = 0xe0;
    public static final int TITLECASE_ADJUST_TO_CASED = 0x400;
    private static final int TITLECASE_ADJUSTMENT_MASK = 0x600;

    public static int addTitleAdjustmentOption(int options, int newOption) {
        int adjOptions = options & TITLECASE_ADJUSTMENT_MASK;
        if (adjOptions != 0 && adjOptions != newOption) {
            throw new IllegalArgumentException("multiple titlecasing index adjustment options");
        }
        return options | newOption;
    }

    public static int addTitleIteratorOption(int options, int newOption) {
        int iterOptions = options & TITLECASE_ITERATOR_MASK;
        if (iterOptions != 0 && iterOptions != newOption) {
            throw new IllegalArgumentException("multiple titlecasing iterator options");
        }
        return options | newOption;
    }

    /** the break iterator to use: the given one; whole-string and sentence titlecasing need none here */
    public static BreakIterator getTitleBreakIterator(Locale locale, int options, BreakIterator iter) {
        if ((options & TITLECASE_ITERATOR_MASK) != 0 && iter != null) {
            throw new IllegalArgumentException("titlecasing iterator option together with an explicit iterator");
        }
        return iter;
    }

    public static BreakIterator getTitleBreakIterator(ULocale locale, int options, BreakIterator iter) {
        return getTitleBreakIterator(locale == null ? null : locale.toLocale(), options, iter);
    }

    private static ULocale locale(int caseLocale) {
        switch (caseLocale) {
            case UCaseProps.LOC_TURKISH: return new ULocale("tr");
            case UCaseProps.LOC_LITHUANIAN: return new ULocale("lt");
            case UCaseProps.LOC_GREEK: return new ULocale("el");
            case UCaseProps.LOC_DUTCH: return new ULocale("nl");
            case UCaseProps.LOC_ARMENIAN: return new ULocale("hy");
            default: return ULocale.ROOT;
        }
    }

    private interface Mapping {
        String map(String s);
    }

    private static <A extends Appendable> A apply(Mapping m, int options, CharSequence src, A dest, Edits edits) {
        try {
            if (edits != null) edits.reset();
            String s = src.toString();
            String whole = m.map(s);
            // per code point
            StringBuilder parts = new StringBuilder();
            String[] mapped = new String[s.length()];
            for (int i = 0; i < s.length();) {
                int c = s.codePointAt(i);
                int n = Character.charCount(c);
                String one = m.map(s.substring(i, i + n));
                mapped[i] = one;
                parts.append(one);
                i += n;
            }
            boolean omit = (options & OMIT_UNCHANGED_TEXT) != 0;
            if (parts.toString().equals(whole)) {
                for (int i = 0; i < s.length();) {
                    int n = Character.charCount(s.codePointAt(i));
                    String orig = s.substring(i, i + n), one = mapped[i];
                    if (one.equals(orig)) {
                        if (edits != null) edits.addUnchanged(n);
                        if (!omit) dest.append(one);
                    } else {
                        if (edits != null) edits.addReplace(n, one.length());
                        dest.append(one);
                    }
                    i += n;
                }
            } else if (whole.equals(s)) {
                if (edits != null && s.length() > 0) edits.addUnchanged(s.length());
                if (!omit) dest.append(s);
            } else {
                if (edits != null) edits.addReplace(s.length(), whole.length());
                dest.append(whole);
            }
            return dest;
        } catch (IOException e) {
            throw new ICUUncheckedIOException(e);
        }
    }

    public static String toLower(int caseLocale, int options, CharSequence src) {
        return UCharacter.toLowerCase(locale(caseLocale), src.toString());
    }

    public static <A extends Appendable> A toLower(int caseLocale, int options, CharSequence src, A dest, Edits edits) {
        ULocale l = locale(caseLocale);
        return apply(s -> UCharacter.toLowerCase(l, s), options, src, dest, edits);
    }

    public static String toUpper(int caseLocale, int options, CharSequence src) {
        return UCharacter.toUpperCase(locale(caseLocale), src.toString());
    }

    public static <A extends Appendable> A toUpper(int caseLocale, int options, CharSequence src, A dest, Edits edits) {
        ULocale l = locale(caseLocale);
        return apply(s -> UCharacter.toUpperCase(l, s), options, src, dest, edits);
    }

    private static String title(ULocale l, int options, BreakIterator iter, String s) {
        int iterOptions = options & TITLECASE_ITERATOR_MASK;
        int ucOptions = options & (UCharacter.TITLECASE_NO_LOWERCASE | UCharacter.TITLECASE_NO_BREAK_ADJUSTMENT);
        if (iterOptions == TITLECASE_WHOLE_STRING) return titleSegment(l, ucOptions, s);
        if (iterOptions == TITLECASE_SENTENCES) {
            // sentences end after '.', '!' or '?' and the spaces that follow
            StringBuilder sb = new StringBuilder();
            int start = 0;
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c == '.' || c == '!' || c == '?') {
                    int j = i + 1;
                    while (j < s.length() && Character.isWhitespace(s.charAt(j))) j++;
                    if (j > i + 1 || j == s.length()) {
                        sb.append(titleSegment(l, ucOptions, s.substring(start, j)));
                        start = j;
                        i = j - 1;
                    }
                }
            }
            sb.append(titleSegment(l, ucOptions, s.substring(start)));
            return sb.toString();
        }
        return UCharacter.toTitleCase(l, s, iter, ucOptions);
    }

    /** the first cased letter (or the first character, without break adjustment) titled, the rest lowered */
    private static String titleSegment(ULocale l, int ucOptions, String s) {
        int i = 0;
        if ((ucOptions & UCharacter.TITLECASE_NO_BREAK_ADJUSTMENT) == 0) {
            while (i < s.length() && !UCharacter.isLetter(s.codePointAt(i))) i += Character.charCount(s.codePointAt(i));
        }
        if (i >= s.length()) return (ucOptions & UCharacter.TITLECASE_NO_LOWERCASE) != 0 ? s : UCharacter.toLowerCase(l, s);
        int c = s.codePointAt(i), n = Character.charCount(c);
        String rest = s.substring(i + n);
        return s.substring(0, i) + new String(Character.toChars(UCharacter.toTitleCase(c)))
            + ((ucOptions & UCharacter.TITLECASE_NO_LOWERCASE) != 0 ? rest : UCharacter.toLowerCase(l, rest));
    }

    public static String toTitle(int caseLocale, int options, BreakIterator iter, CharSequence src) {
        return title(locale(caseLocale), options, iter, src.toString());
    }

    public static <A extends Appendable> A toTitle(int caseLocale, int options, BreakIterator iter, CharSequence src,
            A dest, Edits edits) {
        try {
            if (edits != null) edits.reset();
            String s = src.toString(), t = title(locale(caseLocale), options, iter, s);
            if (t.equals(s)) {
                if (edits != null && s.length() > 0) edits.addUnchanged(s.length());
                if ((options & OMIT_UNCHANGED_TEXT) == 0) dest.append(s);
            } else {
                if (edits != null) edits.addReplace(s.length(), t.length());
                dest.append(t);
            }
            return dest;
        } catch (IOException e) {
            throw new ICUUncheckedIOException(e);
        }
    }

    public static String fold(int options, CharSequence src) {
        return UCharacter.foldCase(src.toString(), options & UCharacter.FOLD_CASE_EXCLUDE_SPECIAL_I);
    }

    public static <A extends Appendable> A fold(int options, CharSequence src, A dest, Edits edits) {
        int o = options & UCharacter.FOLD_CASE_EXCLUDE_SPECIAL_I;
        return apply(s -> UCharacter.foldCase(s, o), options, src, dest, edits);
    }
}
