package android.icu.text;

import android.icu.lang.UCharacter;

/**
 * android.icu.text.Normalizer, written for the runtime: the canonical-equivalence comparisons and the quick check
 * results that remain of ICU's old normalization API (Normalizer2 does the normalizing).
 */
public final class Normalizer implements Cloneable {
    public static final int COMPARE_CODE_POINT_ORDER = 0x8000;
    public static final int COMPARE_IGNORE_CASE = 0x10000;
    public static final int FOLD_CASE_DEFAULT = UCharacter.FOLD_CASE_DEFAULT;
    public static final int FOLD_CASE_EXCLUDE_SPECIAL_I = UCharacter.FOLD_CASE_EXCLUDE_SPECIAL_I;
    public static final int INPUT_IS_FCD = 0x20000;

    /** the result of a quick check: NO, YES or MAYBE */
    public static final class QuickCheckResult {
        private final int resultValue;
        private QuickCheckResult(int value) { resultValue = value; }
        @Override public String toString() { return resultValue == 0 ? "NO" : resultValue == 1 ? "YES" : "MAYBE"; }
    }
    public static final QuickCheckResult NO = new QuickCheckResult(0);
    public static final QuickCheckResult YES = new QuickCheckResult(1);
    public static final QuickCheckResult MAYBE = new QuickCheckResult(2);

    private Normalizer() {}

    @Override
    public Object clone() {
        try {
            return super.clone();
        } catch (CloneNotSupportedException e) {
            throw new android.icu.util.ICUCloneNotSupportedException(e);
        }
    }

    /** compares the NFD forms (case folded first with COMPARE_IGNORE_CASE), in code unit or code point order */
    private static int internalCompare(CharSequence s1, CharSequence s2, int options) {
        Normalizer2 nfd = Normalizer2.getNFDInstance();
        String a = nfd.normalize(s1), b = nfd.normalize(s2);
        if ((options & COMPARE_IGNORE_CASE) != 0) {
            int fold = options & FOLD_CASE_EXCLUDE_SPECIAL_I;
            a = nfd.normalize(UCharacter.foldCase(a, fold));
            b = nfd.normalize(UCharacter.foldCase(b, fold));
        }
        if ((options & COMPARE_CODE_POINT_ORDER) == 0) {
            int r = a.compareTo(b);
            return r < 0 ? -1 : r > 0 ? 1 : 0;
        }
        int i = 0, j = 0;
        while (i < a.length() && j < b.length()) {
            int ca = a.codePointAt(i), cb = b.codePointAt(j);
            if (ca != cb) return ca < cb ? -1 : 1;
            i += Character.charCount(ca);
            j += Character.charCount(cb);
        }
        return i < a.length() ? 1 : j < b.length() ? -1 : 0;
    }

    public static int compare(char[] s1, int s1Start, int s1Limit, char[] s2, int s2Start, int s2Limit, int options) {
        if (s1 == null || s1Start < 0 || s1Limit < 0 || s2 == null || s2Start < 0 || s2Limit < 0 || s1Limit < s1Start
                || s2Limit < s2Start) {
            throw new IllegalArgumentException();
        }
        return internalCompare(new String(s1, s1Start, s1Limit - s1Start), new String(s2, s2Start, s2Limit - s2Start), options);
    }

    public static int compare(String s1, String s2, int options) {
        return internalCompare(s1, s2, options);
    }

    public static int compare(char[] s1, char[] s2, int options) {
        return internalCompare(new String(s1), new String(s2), options);
    }

    public static int compare(int char32a, int char32b, int options) {
        return internalCompare(new String(Character.toChars(char32a)), new String(Character.toChars(char32b)), options | INPUT_IS_FCD);
    }

    public static int compare(int char32a, String str2, int options) {
        return internalCompare(new String(Character.toChars(char32a)), str2, options);
    }
}
