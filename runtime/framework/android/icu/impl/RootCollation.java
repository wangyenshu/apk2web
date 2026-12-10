package android.icu.impl;

import android.icu.lang.UCharacter;

/**
 * (hidden; written for the runtime) The comparisons and sort keys of android.icu's RuleBasedCollator over the
 * runtime's root ordering (a2w.jdk.text.Collation: per code point of the compatibility decomposition a primary
 * weight, group << 21 | value, with groups 1 white space, 2 punctuation, 3 symbols, 4 numbers, 5 letters; a
 * secondary for accents and a tertiary for case and variants), with ICU's attributes: strength, alternate handling
 * (shifted variables), case level, case first, backwards secondaries and numeric ordering. Tailoring rules are not
 * applied.
 */
public final class RootCollation {
    private RootCollation() {}

    public static final int PRIMARY = 0, SECONDARY = 1, TERTIARY = 2, QUATERNARY = 3, IDENTICAL = 15;
    /** ICU's reorder codes of the variable groups */
    public static final int SPACE = 0x1000, PUNCTUATION = 0x1001, SYMBOL = 0x1002, CURRENCY = 0x1003;

    /** the attributes that change the order */
    public static final class Settings {
        public int strength = TERTIARY;
        public boolean shifted, caseLevel, upperFirst, lowerFirst, french, numeric;
        public int maxVariable = PUNCTUATION;
    }

    /** a string's collation elements: primaries, secondaries, tertiaries, and the code unit offset after each */
    public static final class Elements {
        public int[] p, s, t, end;
        public int n;
    }

    private static int variableGroup(int maxVariable) {
        switch (maxVariable) {
            case SPACE: return 1;
            case PUNCTUATION: return 2;
            default: return 3;
        }
    }

    /** the elements of each code point in turn (so each knows where it ends), digit runs numerically if asked */
    public static Elements elements(CharSequence text, boolean numeric) {
        String str = text.toString();
        Elements e = new Elements();
        int cap = str.length() + 8;
        e.p = new int[cap]; e.s = new int[cap]; e.t = new int[cap]; e.end = new int[cap];
        for (int i = 0; i < str.length();) {
            int c = str.codePointAt(i);
            int next = i + Character.charCount(c);
            if (c == 0xFDD0 || c == 0xFDD1) {   // ICU's boundary marks (AlphabeticIndex): ignorable
                i = next;
                continue;
            }
            if (numeric && UCharacter.getType(c) == UCharacter.DECIMAL_DIGIT_NUMBER) {
                // a run of digits: its significant digit count, then the digits
                int j = i;
                StringBuilder digits = new StringBuilder();
                while (j < str.length()) {
                    int d = str.codePointAt(j);
                    if (UCharacter.getType(d) != UCharacter.DECIMAL_DIGIT_NUMBER) break;
                    digits.append((char) ('0' + UCharacter.digit(d, 10)));
                    j += Character.charCount(d);
                }
                String sig = digits.toString().replaceFirst("^0+(?=.)", "");
                add(e, 4 << 21 | 1 << 20 | Math.min(sig.length(), 0xFFFF), a2w.jdk.text.Collation.COMMON, 1, j);
                for (int k = 0; k < sig.length(); k++) add(e, 4 << 21 | 1 << 20 | (sig.charAt(k) - '0'), a2w.jdk.text.Collation.COMMON, 1, j);
                i = j;
                continue;
            }
            int[][] w = a2w.jdk.text.Collation.elements(str.substring(i, next));
            for (int k = 0; k < w[0].length; k++) add(e, w[0][k], w[1][k], w[2][k], next);
            i = next;
        }
        return e;
    }

    private static void add(Elements e, int p, int s, int t, int end) {
        if (e.n == e.p.length) {
            int cap = e.n * 2 + 8;
            e.p = java.util.Arrays.copyOf(e.p, cap); e.s = java.util.Arrays.copyOf(e.s, cap);
            e.t = java.util.Arrays.copyOf(e.t, cap); e.end = java.util.Arrays.copyOf(e.end, cap);
        }
        e.p[e.n] = p; e.s[e.n] = s; e.t[e.n] = t; e.end[e.n] = end;
        e.n++;
    }

    /** the weights of each level, as the settings make them */
    private static int[][] levels(String text, Settings st) {
        Elements e = elements(text, st.numeric);
        int vg = variableGroup(st.maxVariable);
        int[] p = new int[e.n], s = new int[e.n], c = new int[e.n], t = new int[e.n], q = new int[e.n];
        int np = 0, ns = 0, nc = 0, nt = 0, nq = 0;
        boolean afterVariable = false;
        for (int i = 0; i < e.n; i++) {
            int pw = e.p[i];
            boolean variable = st.shifted && pw != 0 && (pw >>> 21) <= vg;
            if (variable) {
                q[nq++] = pw;
                afterVariable = true;
                continue;
            }
            if (pw == 0 && afterVariable && st.shifted) continue;   // marks on a shifted variable
            if (pw != 0) afterVariable = false;
            if (pw != 0) p[np++] = pw;
            s[ns++] = e.s[i];
            int tw = e.t[i];
            int tcase = tw & 3;
            if (st.upperFirst && tcase != 0) tw = (tw & ~3) | (3 - tcase);
            t[nt++] = tw;
            if (pw != 0) c[nc++] = st.upperFirst ? (tcase == 2 ? 1 : 2) : (tcase == 2 ? 2 : 1);
            if (st.shifted) q[nq++] = 0xFFFFFF;
        }
        int[] sec = java.util.Arrays.copyOf(s, ns);
        if (st.french) {
            for (int i = 0, j = ns - 1; i < j; i++, j--) { int x = sec[i]; sec[i] = sec[j]; sec[j] = x; }
        }
        return new int[][] {java.util.Arrays.copyOf(p, np), sec, java.util.Arrays.copyOf(c, nc), java.util.Arrays.copyOf(t, nt),
            java.util.Arrays.copyOf(q, nq)};
    }

    private static int compareLevel(int[] a, int[] b) {
        int n = Math.min(a.length, b.length);
        for (int i = 0; i < n; i++) if (a[i] != b[i]) return a[i] < b[i] ? -1 : 1;
        return Integer.compare(a.length, b.length);
    }

    public static int compare(String a, String b, Settings st) {
        if (a.equals(b)) return 0;
        int[][] x = levels(a, st), y = levels(b, st);
        int r = compareLevel(x[0], y[0]);
        if (r != 0 || st.strength == PRIMARY) return r;
        r = compareLevel(x[1], y[1]);
        if (r != 0) return r;
        if (st.caseLevel) {
            r = compareLevel(x[2], y[2]);
            if (r != 0) return r;
        }
        if (st.strength == SECONDARY) return 0;
        r = compareLevel(x[3], y[3]);
        if (r != 0 || st.strength == TERTIARY) return r;
        if (st.shifted) {
            r = compareLevel(x[4], y[4]);
            if (r != 0 || st.strength == QUATERNARY) return r;
        } else if (st.strength == QUATERNARY) {
            return 0;
        }
        String da = a2w.jdk.text.Normalizer.normalize(a, a2w.jdk.text.Normalizer.Form.NFD);
        String db = a2w.jdk.text.Normalizer.normalize(b, a2w.jdk.text.Normalizer.Form.NFD);
        int i = 0, j = 0;
        while (i < da.length() && j < db.length()) {
            int ca = da.codePointAt(i), cb = db.codePointAt(j);
            if (ca != cb) return ca < cb ? -1 : 1;
            i += Character.charCount(ca);
            j += Character.charCount(cb);
        }
        return i < da.length() ? 1 : j < db.length() ? -1 : 0;
    }

    /** an order-preserving byte encoding of non-negative weights, with bytes of 3 and above (0, 1 and 2 separate) */
    private static void put(java.io.ByteArrayOutputStream b, int w, int bytes) {
        for (int k = bytes - 1; k >= 0; k--) b.write(((w >>> (7 * k)) & 0x7F) + 3);
    }

    /** ICU's sort key layout: the levels separated by 1, terminated by 0 */
    public static byte[] key(String text, Settings st) {
        int[][] x = levels(text, st);
        java.io.ByteArrayOutputStream b = new java.io.ByteArrayOutputStream();
        for (int w : x[0]) put(b, w, 4);
        if (st.strength >= SECONDARY) {
            b.write(1);
            for (int w : x[1]) put(b, w, 2);
            if (st.caseLevel) {
                b.write(1);
                for (int w : x[2]) put(b, w, 1);
            }
        }
        if (st.strength >= TERTIARY) {
            b.write(1);
            for (int w : x[3]) put(b, w, 1);
        }
        if (st.strength >= QUATERNARY && st.shifted) {
            b.write(1);
            for (int w : x[4]) put(b, w, 4);
        }
        if (st.strength == IDENTICAL) {
            b.write(1);
            String d = a2w.jdk.text.Normalizer.normalize(text, a2w.jdk.text.Normalizer.Form.NFD);
            for (int i = 0; i < d.length();) {
                int c = d.codePointAt(i);
                put(b, c, 3);
                i += Character.charCount(c);
            }
        }
        b.write(0);
        return b.toByteArray();
    }
}
