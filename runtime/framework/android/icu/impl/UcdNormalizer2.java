package android.icu.impl;

import java.io.IOException;

import android.icu.lang.UCharacter;
import android.icu.text.Normalizer;
import android.icu.text.Normalizer2;
import android.icu.util.ICUUncheckedIOException;

/**
 * (hidden; written for the runtime) Normalizer2 over the runtime's normalization (a2w.jdk.text.Normalizer, from the
 * decompositions, combining classes and composition exclusions of a2w.UcdData): NFC, NFD, NFKC, NFKD and
 * NFKC_Casefold (approximated as NFKC of the case folding of NFKC, without default ignorables), composing or
 * decomposing, and FCD (the text left as it is where it is FCD, the segments around a violation decomposed; FCC is
 * treated as NFC), and ICU's uts46 (NFC over the UTS #46 mappings of a2w.Uts46Data). Quick checks are exact: they
 * normalize and compare.
 */
public final class UcdNormalizer2 extends Normalizer2 {
    public static final int NFC = 0, NFD = 1, NFKC = 2, NFKD = 3, NFKC_CF = 4, FCD = 5, UTS46 = 6;
    private static final UcdNormalizer2[] INSTANCES = new UcdNormalizer2[7];

    private final int form;

    private UcdNormalizer2(int form) {
        super();
        this.form = form;
    }

    public static synchronized UcdNormalizer2 get(int form) {
        if (INSTANCES[form] == null) INSTANCES[form] = new UcdNormalizer2(form);
        return INSTANCES[form];
    }

    private boolean compat() { return form == NFKC || form == NFKD || form == NFKC_CF; }
    private boolean composing() { return form == NFC || form == NFKC || form == NFKC_CF || form == UTS46; }

    private String norm(CharSequence src) {
        switch (form) {
            case NFC: return a2w.jdk.text.Normalizer.normalize(src, a2w.jdk.text.Normalizer.Form.NFC);
            case NFD: return a2w.jdk.text.Normalizer.normalize(src, a2w.jdk.text.Normalizer.Form.NFD);
            case NFKC: return a2w.jdk.text.Normalizer.normalize(src, a2w.jdk.text.Normalizer.Form.NFKC);
            case NFKD: return a2w.jdk.text.Normalizer.normalize(src, a2w.jdk.text.Normalizer.Form.NFKD);
            case FCD: return fcd(src);
            case UTS46: {
                StringBuilder sb = null;
                for (int i = 0; i < src.length();) {
                    int c = Character.codePointAt(src, i);
                    String m = a2w.Uts46Data.mapping(c);
                    if (m != null && sb == null) sb = new StringBuilder(src.length() + 8).append(src, 0, i);
                    if (sb != null) { if (m != null) sb.append(m); else sb.appendCodePoint(c); }
                    i += Character.charCount(c);
                }
                return a2w.jdk.text.Normalizer.normalize(sb != null ? sb : src, a2w.jdk.text.Normalizer.Form.NFC);
            }
            default: {
                String k = a2w.jdk.text.Normalizer.normalize(src, a2w.jdk.text.Normalizer.Form.NFKC);
                String f = UCharacter.foldCase(k, UCharacter.FOLD_CASE_DEFAULT);
                StringBuilder sb = new StringBuilder(f.length());
                for (int i = 0; i < f.length();) {
                    int c = f.codePointAt(i);
                    i += Character.charCount(c);
                    if (!UCharacter.hasBinaryProperty(c, android.icu.lang.UProperty.DEFAULT_IGNORABLE_CODE_POINT)) sb.appendCodePoint(c);
                }
                return a2w.jdk.text.Normalizer.normalize(sb, a2w.jdk.text.Normalizer.Form.NFKC);
            }
        }
    }

    /** lead and trail combining classes of c's canonical decomposition (ICU's FCD values) */
    private static int lccc(int c) {
        String d = a2w.jdk.text.Normalizer.fullDecomposition(c, false);
        return a2w.UcdData.combiningClass(d == null ? c : d.codePointAt(0));
    }

    private static int tccc(int c) {
        String d = a2w.jdk.text.Normalizer.fullDecomposition(c, false);
        return a2w.UcdData.combiningClass(d == null ? c : d.codePointBefore(d.length()));
    }

    /** the FCD form: unchanged where the text is FCD; around a violation, from the previous character with lead
     *  class 0 to the next one, decomposed and reordered (NFD) */
    private static String fcd(CharSequence src) {
        String s = src.toString();
        StringBuilder out = null;
        int boundary = 0, copied = 0, prevT = 0;
        for (int i = 0; i < s.length();) {
            int c = s.codePointAt(i);
            int l = lccc(c);
            if (l == 0) boundary = i;
            else if (l < prevT) {
                int end = i + Character.charCount(c);
                while (end < s.length() && lccc(s.codePointAt(end)) != 0) end += Character.charCount(s.codePointAt(end));
                if (out == null) out = new StringBuilder(s.length() + 8);
                out.append(s, copied, boundary);
                out.append(a2w.jdk.text.Normalizer.normalize(s.substring(boundary, end), a2w.jdk.text.Normalizer.Form.NFD));
                copied = end;
                i = end;
                prevT = 0;
                if (end < s.length()) { boundary = end; }
                // the decomposed segment ends in its last character's class
                if (end > 0) prevT = tccc(s.codePointBefore(end));
                continue;
            }
            prevT = tccc(c);
            i += Character.charCount(c);
        }
        if (out == null) return s;
        return out.append(s, copied, s.length()).toString();
    }

    @Override
    public StringBuilder normalize(CharSequence src, StringBuilder dest) {
        if (src == dest) throw new IllegalArgumentException();
        dest.setLength(0);
        return dest.append(norm(src));
    }

    @Override
    public Appendable normalize(CharSequence src, Appendable dest) {
        if (src == dest) throw new IllegalArgumentException();
        try {
            return dest.append(norm(src));
        } catch (IOException e) {
            throw new ICUUncheckedIOException(e);
        }
    }

    @Override
    public StringBuilder normalizeSecondAndAppend(StringBuilder first, CharSequence second) {
        return append(first, second);
    }

    @Override
    public StringBuilder append(StringBuilder first, CharSequence second) {
        if (first == second) throw new IllegalArgumentException();
        String all = norm(first.toString() + second);
        first.setLength(0);
        return first.append(all);
    }

    @Override
    public String getDecomposition(int c) {
        if (form == UTS46) {
            String m = a2w.Uts46Data.mapping(c);
            if (m != null) return a2w.jdk.text.Normalizer.normalize(m, a2w.jdk.text.Normalizer.Form.NFD);
        }
        String d = a2w.jdk.text.Normalizer.fullDecomposition(c, compat());
        if (d == null) return null;
        // composing modes answer the decomposition their normalization would undo
        return d;
    }

    @Override
    public String getRawDecomposition(int c) {
        if (c >= 0xAC00 && c <= 0xD7A3) {
            int si = c - 0xAC00, t = si % 28;
            return t == 0 ? new String(new char[] {(char) (0x1100 + si / 588), (char) (0x1161 + (si % 588) / 28)})
                : new String(new char[] {(char) (c - t), (char) (0x11A7 + t)});
        }
        if (form == UTS46) {
            String m = a2w.Uts46Data.mapping(c);
            if (m != null) return m;
        }
        return c < 0xA0 ? null : a2w.UcdData.decomposition(c, compat());
    }

    @Override
    public int composePair(int a, int b) {
        return a2w.jdk.text.Normalizer.composePairOf(a, b);
    }

    @Override
    public int getCombiningClass(int c) {
        return a2w.UcdData.combiningClass(c);
    }

    @Override
    public boolean isNormalized(CharSequence s) {
        return norm(s).contentEquals(s);
    }

    @Override
    public Normalizer.QuickCheckResult quickCheck(CharSequence s) {
        return isNormalized(s) ? Normalizer.YES : Normalizer.NO;
    }

    @Override
    public int spanQuickCheckYes(CharSequence s) {
        String n = norm(s);
        int d = 0, len = Math.min(n.length(), s.length());
        while (d < len && n.charAt(d) == s.charAt(d)) d++;
        if (d == s.length() && d == n.length()) return d;
        // back to a code point with a boundary before it
        while (d > 0) {
            int c = Character.codePointBefore(s, d);
            int at = d - Character.charCount(c);
            if (hasBoundaryBefore(Character.codePointAt(s, d < s.length() ? d : at))) break;
            d = at;
        }
        return d;
    }

    @Override
    public boolean hasBoundaryBefore(int c) {
        if (form == FCD) return lccc(c) == 0;
        if (form == UTS46 && a2w.Uts46Data.mapping(c) != null) return false;
        if (getCombiningClass(c) != 0) return false;
        String d = a2w.jdk.text.Normalizer.fullDecomposition(c, compat());
        if (d != null && getCombiningClass(d.codePointAt(0)) != 0) return false;
        return !composing() || !a2w.jdk.text.Normalizer.combines(c, false);
    }

    @Override
    public boolean hasBoundaryAfter(int c) {
        if (form == FCD) return tccc(c) <= 1;
        if (form == UTS46 && a2w.Uts46Data.mapping(c) != null) return false;
        String d = a2w.jdk.text.Normalizer.fullDecomposition(c, compat());
        int last = d == null ? c : d.codePointBefore(d.length());
        if (getCombiningClass(last) != 0) return false;
        if (!composing()) return true;
        return !a2w.jdk.text.Normalizer.combines(last, true) && (d == null || d.codePointCount(0, d.length()) == 1 || getCombiningClass(last) == 0)
            && !a2w.jdk.text.Normalizer.combines(c, true);
    }

    @Override
    public boolean isInert(int c) {
        if (form == FCD) return lccc(c) == 0 && tccc(c) <= 1;
        if (form == UTS46 && a2w.Uts46Data.mapping(c) != null) return false;
        return getCombiningClass(c) == 0 && a2w.jdk.text.Normalizer.fullDecomposition(c, compat()) == null
            && (!composing() || (!a2w.jdk.text.Normalizer.combines(c, true) && !a2w.jdk.text.Normalizer.combines(c, false)));
    }
}
