package android.icu.impl;

import java.text.CharacterIterator;
import a2w.jdk.text.StringCharacterIterator;  // (a2w) TeaVM has no java.text.StringCharacterIterator

import android.icu.lang.UCharacter;
import android.icu.lang.UProperty;
import android.icu.text.BreakIterator;
import android.icu.util.ULocale;

/**
 * (hidden; written for the runtime) Text boundaries by the rules of Unicode's UAX #29 (grapheme clusters, words,
 * sentences) and UAX #14 (line breaks), over the break properties of UCharacter (a2w.PropertyAliases, from ICU's
 * ppucd.txt). ICU's rule-based iterators and their compiled rules are not carried; there are no dictionaries, so
 * runs of ideographs or of Thai break at every character. The boundaries of the text are found at once when it is
 * set, with the rule status of the segment before each.
 */
public final class UnicodeBreakIterator extends BreakIterator {
    private final int kind;
    private CharacterIterator text = new StringCharacterIterator("");
    private String s = "";
    private int begin;
    private int[] bounds = {0};
    private int[] statuses = {0};
    private int pos;   // index into bounds

    public UnicodeBreakIterator(int kind, ULocale locale) {
        this.kind = kind;
        // the locale is not needed: the rules are the root locale's
    }

    @Override
    public Object clone() {
        UnicodeBreakIterator o = (UnicodeBreakIterator) super.clone();
        o.text = (CharacterIterator) text.clone();
        return o;
    }

    // -- the iterator

    @Override public int first() { pos = 0; return begin + bounds[0]; }
    @Override public int last() { pos = bounds.length - 1; return begin + bounds[pos]; }
    @Override public int current() { return begin + bounds[pos]; }

    @Override
    public int next() {
        if (pos >= bounds.length - 1) return DONE;
        return begin + bounds[++pos];
    }

    @Override
    public int next(int n) {
        int r = current();
        while (n > 0 && r != DONE) { r = next(); n--; }
        while (n < 0 && r != DONE) { r = previous(); n++; }
        return r;
    }

    @Override
    public int previous() {
        if (pos <= 0) return DONE;
        return begin + bounds[--pos];
    }

    private void check(int offset) {
        if (offset < begin || offset > begin + s.length()) throw new IllegalArgumentException("offset out of bounds");
    }

    @Override
    public int following(int offset) {
        check(offset);
        int o = offset - begin;
        int i = java.util.Arrays.binarySearch(bounds, o);
        i = i >= 0 ? i + 1 : -i - 1;
        if (i >= bounds.length) { pos = bounds.length - 1; return DONE; }
        pos = i;
        return begin + bounds[i];
    }

    @Override
    public int preceding(int offset) {
        check(offset);
        int o = offset - begin;
        int i = java.util.Arrays.binarySearch(bounds, o);
        i = i >= 0 ? i - 1 : -i - 2;
        if (i < 0) { pos = 0; return DONE; }
        pos = i;
        return begin + bounds[i];
    }

    @Override
    public boolean isBoundary(int offset) {
        check(offset);
        int i = java.util.Arrays.binarySearch(bounds, offset - begin);
        if (i >= 0) { pos = i; return true; }
        following(offset);
        return false;
    }

    @Override
    public int getRuleStatus() { return statuses[pos]; }

    @Override
    public int getRuleStatusVec(int[] fillInArray) {
        if (fillInArray != null && fillInArray.length > 0) fillInArray[0] = statuses[pos];
        return 1;
    }

    @Override public CharacterIterator getText() { return text; }

    @Override
    public void setText(CharacterIterator newText) {
        text = newText;
        begin = newText.getBeginIndex();
        StringBuilder sb = new StringBuilder(newText.getEndIndex() - begin);
        for (char c = newText.first(); c != CharacterIterator.DONE; c = newText.next()) sb.append(c);
        newText.first();
        s = sb.toString();
        compute();
        pos = 0;
    }

    // -- the rules

    private static final int GC_CR = UCharacter.GraphemeClusterBreak.CR, GC_LF = UCharacter.GraphemeClusterBreak.LF,
        GC_CONTROL = UCharacter.GraphemeClusterBreak.CONTROL, GC_EXTEND = UCharacter.GraphemeClusterBreak.EXTEND,
        GC_ZWJ = UCharacter.GraphemeClusterBreak.ZWJ, GC_SM = UCharacter.GraphemeClusterBreak.SPACING_MARK,
        GC_PREPEND = UCharacter.GraphemeClusterBreak.PREPEND, GC_RI = UCharacter.GraphemeClusterBreak.REGIONAL_INDICATOR,
        GC_L = UCharacter.GraphemeClusterBreak.L, GC_V = UCharacter.GraphemeClusterBreak.V, GC_T = UCharacter.GraphemeClusterBreak.T,
        GC_LV = UCharacter.GraphemeClusterBreak.LV, GC_LVT = UCharacter.GraphemeClusterBreak.LVT;

    private void compute() {
        int n = s.length();
        int[] cps = s.codePoints().toArray();
        int[] offs = new int[cps.length + 1];
        for (int i = 0, o = 0; i < cps.length; i++) { offs[i] = o; o += Character.charCount(cps[i]); }
        offs[cps.length] = n;
        boolean[] brk = new boolean[cps.length + 1];   // break before code point i
        int[] status = new int[cps.length + 1];
        switch (kind) {
            case KIND_WORD: case KIND_TITLE: words(cps, brk, status); break;
            case KIND_SENTENCE: sentences(cps, brk); break;
            case KIND_LINE: lines(cps, brk, status); break;
            default: graphemes(cps, brk); break;
        }
        brk[0] = true;
        brk[cps.length] = true;
        int count = 0;
        for (boolean b : brk) if (b) count++;
        bounds = new int[count];
        statuses = new int[count];
        int k = 0;
        for (int i = 0; i <= cps.length; i++) {
            if (brk[i]) { bounds[k] = offs[i]; statuses[k] = status[i]; k++; }
        }
    }

    private static int gcb(int c) { return UCharacter.getIntPropertyValue(c, UProperty.GRAPHEME_CLUSTER_BREAK); }
    private static boolean extPict(int c) { return UCharacter.hasBinaryProperty(c, UProperty.EXTENDED_PICTOGRAPHIC); }

    /** UAX #29 extended grapheme clusters (GB3 to GB13) */
    static void graphemes(int[] cps, boolean[] brk) {
        int riCount = 0;
        boolean pictSeq = false;   // ExtPict Extend* (ZWJ)? before the current position
        for (int i = 1; i < cps.length; i++) {
            int a = gcb(cps[i - 1]), b = gcb(cps[i]);
            if (a == GC_RI) riCount++; else riCount = 0;
            if (extPict(cps[i - 1])) pictSeq = true;
            else if (a != GC_EXTEND && a != GC_ZWJ) pictSeq = false;
            boolean br;
            if (a == GC_CR && b == GC_LF) br = false;
            else if (a == GC_CONTROL || a == GC_CR || a == GC_LF) br = true;
            else if (b == GC_CONTROL || b == GC_CR || b == GC_LF) br = true;
            else if (a == GC_L && (b == GC_L || b == GC_V || b == GC_LV || b == GC_LVT)) br = false;
            else if ((a == GC_LV || a == GC_V) && (b == GC_V || b == GC_T)) br = false;
            else if ((a == GC_LVT || a == GC_T) && b == GC_T) br = false;
            else if (b == GC_EXTEND || b == GC_ZWJ || b == GC_SM) br = false;
            else if (a == GC_PREPEND) br = false;
            else if (a == GC_ZWJ && pictSeq && extPict(cps[i])) br = false;
            else if (a == GC_RI && b == GC_RI) br = (riCount % 2) == 0;
            else br = true;
            brk[i] = br;
        }
    }

    private static final int WB_CR = UCharacter.WordBreak.CR, WB_LF = UCharacter.WordBreak.LF, WB_NL = UCharacter.WordBreak.NEWLINE,
        WB_EXTEND = UCharacter.WordBreak.EXTEND, WB_FORMAT = UCharacter.WordBreak.FORMAT, WB_ZWJ = UCharacter.WordBreak.ZWJ,
        WB_ALETTER = UCharacter.WordBreak.ALETTER, WB_HL = UCharacter.WordBreak.HEBREW_LETTER, WB_ML = UCharacter.WordBreak.MIDLETTER,
        WB_MNL = UCharacter.WordBreak.MIDNUMLET, WB_SQ = UCharacter.WordBreak.SINGLE_QUOTE, WB_DQ = UCharacter.WordBreak.DOUBLE_QUOTE,
        WB_NUM = UCharacter.WordBreak.NUMERIC, WB_MN = UCharacter.WordBreak.MIDNUM, WB_KATA = UCharacter.WordBreak.KATAKANA,
        WB_ENL = UCharacter.WordBreak.EXTENDNUMLET, WB_RI = UCharacter.WordBreak.REGIONAL_INDICATOR, WB_WSEG = UCharacter.WordBreak.WSEGSPACE;

    private static int wb(int c) { return UCharacter.getIntPropertyValue(c, UProperty.WORD_BREAK); }
    private static boolean ah(int w) { return w == WB_ALETTER || w == WB_HL; }
    private static boolean midLetQ(int w) { return w == WB_ML || w == WB_MNL || w == WB_SQ; }
    private static boolean midNumQ(int w) { return w == WB_MN || w == WB_MNL || w == WB_SQ; }
    private static boolean ignorable(int w) { return w == WB_EXTEND || w == WB_FORMAT || w == WB_ZWJ; }

    /** UAX #29 words (WB3 to WB16), with ICU's rule statuses */
    static void words(int[] cps, boolean[] brk, int[] status) {
        int n = cps.length;
        int[] w = new int[n];
        for (int i = 0; i < n; i++) w[i] = wb(cps[i]);
        // the property of the nearest code point before i (after skipping WB4's ignorables), and after
        int riCount = 0;
        for (int i = 1; i < n; i++) {
            int a = w[i - 1], b = w[i];
            boolean br;
            if (a == WB_CR && b == WB_LF) br = false;
            else if (a == WB_NL || a == WB_CR || a == WB_LF) br = true;
            else if (b == WB_NL || b == WB_CR || b == WB_LF) br = true;
            else if (a == WB_ZWJ && extPict(cps[i])) br = false;
            else if (a == WB_WSEG && b == WB_WSEG) br = false;
            else if (ignorable(b)) br = false;
            else {
                // WB4: look through ignorables
                int pi = i - 1;
                while (pi > 0 && ignorable(w[pi])) pi--;
                int pa = w[pi];
                int ppi = pi - 1;
                while (ppi > 0 && ignorable(w[ppi])) ppi--;
                int ppa = ppi >= 0 ? w[ppi] : -1;
                int ni = i + 1;
                while (ni < n && ignorable(w[ni])) ni++;
                int nb = ni < n ? w[ni] : -1;
                if (ignorable(pa) && pi == 0) pa = -1;
                if (ah(pa) && ah(b)) br = false;
                else if (ah(pa) && (midLetQ(b)) && ah(nb)) br = false;
                else if (ah(ppa) && midLetQ(pa) && ah(b)) br = false;
                else if (pa == WB_HL && b == WB_SQ) br = false;
                else if (pa == WB_HL && b == WB_DQ && nb == WB_HL) br = false;
                else if (ppa == WB_HL && pa == WB_DQ && b == WB_HL) br = false;
                else if (pa == WB_NUM && b == WB_NUM) br = false;
                else if (ah(pa) && b == WB_NUM) br = false;
                else if (pa == WB_NUM && ah(b)) br = false;
                else if (ppa == WB_NUM && midNumQ(pa) && b == WB_NUM) br = false;
                else if (pa == WB_NUM && midNumQ(b) && nb == WB_NUM) br = false;
                else if (pa == WB_KATA && b == WB_KATA) br = false;
                else if ((ah(pa) || pa == WB_NUM || pa == WB_KATA || pa == WB_ENL) && b == WB_ENL) br = false;
                else if (pa == WB_ENL && (ah(b) || b == WB_NUM || b == WB_KATA)) br = false;
                else if (pa == WB_RI && b == WB_RI) {
                    int count = 0;
                    for (int k = pi; k >= 0 && (w[k] == WB_RI || ignorable(w[k])); k--) if (w[k] == WB_RI) count++;
                    br = count % 2 == 0;
                } else br = true;
            }
            brk[i] = br;
        }
        // statuses: of the segment before each boundary
        int start = 0;
        for (int i = 1; i <= n; i++) {
            if (i == n || brk[i]) {
                status[i] = wordStatus(cps, w, start, i);
                start = i;
            }
        }
    }

    private static int wordStatus(int[] cps, int[] w, int from, int to) {
        boolean letter = false, number = false, kana = false, ideo = false;
        for (int i = from; i < to; i++) {
            int c = cps[i];
            if (ah(w[i])) letter = true;
            else if (w[i] == WB_NUM) number = true;
            else if (w[i] == WB_KATA || UCharacter.getIntPropertyValue(c, UProperty.SCRIPT) == android.icu.lang.UScript.HIRAGANA) kana = true;
            else if (UCharacter.hasBinaryProperty(c, UProperty.IDEOGRAPHIC)) ideo = true;
            else if (Character.isLetter(c)) letter = true;
        }
        if (kana) return WORD_KANA;
        if (ideo) return WORD_IDEO;
        if (letter) return WORD_LETTER;
        if (number) return WORD_NUMBER;
        return WORD_NONE;
    }

    private static final int SB_CR = UCharacter.SentenceBreak.CR, SB_LF = UCharacter.SentenceBreak.LF, SB_SEP = UCharacter.SentenceBreak.SEP,
        SB_EXTEND = UCharacter.SentenceBreak.EXTEND, SB_FORMAT = UCharacter.SentenceBreak.FORMAT, SB_SP = UCharacter.SentenceBreak.SP,
        SB_LOWER = UCharacter.SentenceBreak.LOWER, SB_UPPER = UCharacter.SentenceBreak.UPPER, SB_OLETTER = UCharacter.SentenceBreak.OLETTER,
        SB_NUM = UCharacter.SentenceBreak.NUMERIC, SB_ATERM = UCharacter.SentenceBreak.ATERM, SB_STERM = UCharacter.SentenceBreak.STERM,
        SB_CLOSE = UCharacter.SentenceBreak.CLOSE, SB_SCONT = UCharacter.SentenceBreak.SCONTINUE;

    private static int sb(int c) { return UCharacter.getIntPropertyValue(c, UProperty.SENTENCE_BREAK); }

    /** UAX #29 sentences (SB3 to SB998) */
    static void sentences(int[] cps, boolean[] brk) {
        int n = cps.length;
        int[] t = new int[n];
        for (int i = 0; i < n; i++) t[i] = sb(cps[i]);
        for (int i = 1; i < n; i++) {
            int a = t[i - 1], b = t[i];
            boolean br;
            if (a == SB_CR && b == SB_LF) { brk[i] = false; continue; }
            if (a == SB_SEP || a == SB_CR || a == SB_LF) { brk[i] = true; continue; }
            if (b == SB_EXTEND || b == SB_FORMAT) { brk[i] = false; continue; }
            // look back through Extend/Format
            int pi = i - 1;
            while (pi > 0 && (t[pi] == SB_EXTEND || t[pi] == SB_FORMAT)) pi--;
            int pa = t[pi];
            // the context: SATerm Close* Sp* before i
            int k = pi;
            while (k >= 0 && (t[k] == SB_SP || t[k] == SB_EXTEND || t[k] == SB_FORMAT)) k--;
            boolean sawSp = k < pi;
            int kc = k;
            while (k >= 0 && (t[k] == SB_CLOSE || t[k] == SB_EXTEND || t[k] == SB_FORMAT)) k--;
            boolean sawClose = k < kc;
            int term = k >= 0 ? t[k] : -1;
            boolean sat = term == SB_ATERM || term == SB_STERM;
            if (pa == SB_ATERM && b == SB_NUM) br = false;
            else if (pa == SB_ATERM && b == SB_UPPER && pi > 0 && (prevNonIgnorable(t, pi) == SB_UPPER || prevNonIgnorable(t, pi) == SB_LOWER)) br = false;
            else if (term == SB_ATERM && sat) {
                // SB8: ATerm Close* Sp* x ( not (OLetter | Upper | Lower | ParaSep | SATerm) )* Lower
                int j = i;
                while (j < n && !(t[j] == SB_OLETTER || t[j] == SB_UPPER || t[j] == SB_LOWER || t[j] == SB_SEP || t[j] == SB_CR
                    || t[j] == SB_LF || t[j] == SB_ATERM || t[j] == SB_STERM)) j++;
                if (j < n && t[j] == SB_LOWER) br = false;
                else br = sentenceAfterTerm(b, sawSp);
            } else if (sat) br = sentenceAfterTerm(b, sawSp);
            else br = false;
            brk[i] = br;
        }
    }

    private static int prevNonIgnorable(int[] t, int i) {
        int k = i - 1;
        while (k >= 0 && (t[k] == SB_EXTEND || t[k] == SB_FORMAT)) k--;
        return k >= 0 ? t[k] : -1;
    }

    /** SB8a to SB11: after SATerm Close* Sp* */
    private static boolean sentenceAfterTerm(int b, boolean sawSp) {
        if (b == SB_SCONT || b == SB_ATERM || b == SB_STERM) return false;
        if (!sawSp && b == SB_CLOSE) return false;
        if (b == SB_SP || b == SB_SEP || b == SB_CR || b == SB_LF) return false;
        return true;
    }

    // line break classes (UCharacter.LineBreak)
    private static final int BK = 6, CR = 10, LF = 17, NL = 29, SP = 26, ZW = 28, ZWJ = 42, CM = 9, WJ = 30, GL = 12,
        BA = 4, HY = 13, CL = 8, CP = 36, EX = 11, IS = 16, SY = 27, OP = 20, QU = 23, NS = 18, B2 = 3, CB = 7, BB = 5,
        HL = 38, IN = 15, AL = 2, NU = 19, PR = 22, PO = 21, ID = 14, EB = 40, EM = 41, JL = 33, JV = 35, JT = 34, H2 = 31,
        H3 = 32, RI = 39, AI = 1, SG = 25, XX = 0, SA = 24, CJ = 37;

    private static int lb(int c) {
        int v = UCharacter.getIntPropertyValue(c, UProperty.LINE_BREAK);
        switch (v) {
            case AI: case SG: case XX: return AL;
            case SA: {
                int t = UCharacter.getType(c);
                return t == UCharacter.NON_SPACING_MARK || t == UCharacter.COMBINING_SPACING_MARK ? CM : AL;
            }
            case CJ: return NS;
            default: return v >= 43 ? AL : v;   // the Aksara classes, as letters
        }
    }

    /** UAX #14 line breaks (LB4 to LB31, without the Aksara rules), with ICU's statuses (100 for hard breaks) */
    static void lines(int[] cps, boolean[] brk, int[] status) {
        int n = cps.length;
        int[] c = new int[n];
        for (int i = 0; i < n; i++) c[i] = lb(cps[i]);
        // LB9/LB10: combining marks take the class of their base; alone they are letters
        int[] e = new int[n];   // effective classes
        boolean[] attached = new boolean[n];
        for (int i = 0; i < n; i++) {
            e[i] = c[i];
            if ((c[i] == CM || c[i] == ZWJ) && i > 0) {
                int base = e[i - 1];
                if (base != BK && base != CR && base != LF && base != NL && base != SP && base != ZW) {
                    e[i] = base;
                    attached[i] = true;
                    continue;
                }
            }
            if (c[i] == CM || c[i] == ZWJ) e[i] = AL;
        }
        for (int i = 1; i < n; i++) {
            int a = e[i - 1], b = c[i], be = e[i];
            Boolean br = null;
            if (a == BK || (c[i - 1] == CR && b != LF) || a == LF || a == NL) { brk[i] = true; status[i] = 100; continue; }
            if (c[i - 1] == CR && b == LF) br = false;
            else if (b == BK || b == CR || b == LF || b == NL) br = false;
            else if (b == SP || b == ZW) br = false;
            else if (afterZwSp(c, i)) br = true;
            else if (c[i - 1] == ZWJ) br = false;
            else if (attached[i]) br = false;
            else {
                int pa = a;
                // the class before the spaces
                int k = i - 1;
                while (k >= 0 && c[k] == SP) k--;
                int beforeSp = k >= 0 ? e[k] : -1;
                boolean spaces = k < i - 1;
                if (b == WJ || pa == WJ) br = false;
                else if (pa == GL) br = false;
                else if (be == GL && pa != SP && pa != BA && pa != HY) br = false;
                else if (be == CL || be == CP || be == EX || be == IS || be == SY) br = false;
                else if (beforeSp == OP) br = false;
                else if (beforeSp == QU && be == OP) br = false;
                else if ((beforeSp == CL || beforeSp == CP) && be == NS) br = false;
                else if (beforeSp == B2 && be == B2) br = false;
                else if (pa == SP) br = true;
                else if (be == QU || pa == QU) br = false;
                else if (be == CB || pa == CB) br = true;
                else if (be == BA || be == HY || be == NS || pa == BB) br = false;
                else if ((pa == HY || pa == BA) && i >= 2 && e[i - 2] == HL) br = false;
                else if (pa == SY && be == HL) br = false;
                else if (be == IN) br = false;
                else if ((pa == AL || pa == HL) && be == NU) br = false;
                else if (pa == NU && (be == AL || be == HL)) br = false;
                else if (pa == PR && (be == ID || be == EB || be == EM)) br = false;
                else if ((pa == ID || pa == EB || pa == EM) && be == PO) br = false;
                else if ((pa == PR || pa == PO) && (be == AL || be == HL)) br = false;
                else if ((pa == AL || pa == HL) && (be == PR || be == PO)) br = false;
                else if (numeric(e, i)) br = false;
                else if (pa == JL && (be == JL || be == JV || be == H2 || be == H3)) br = false;
                else if ((pa == JV || pa == H2) && (be == JV || be == JT)) br = false;
                else if ((pa == JT || pa == H3) && be == JT) br = false;
                else if ((pa == JL || pa == JV || pa == JT || pa == H2 || pa == H3) && be == PO) br = false;
                else if (pa == PR && (be == JL || be == JV || be == JT || be == H2 || be == H3)) br = false;
                else if ((pa == AL || pa == HL) && (be == AL || be == HL)) br = false;
                else if (pa == IS && (be == AL || be == HL)) br = false;
                else if ((pa == AL || pa == HL || pa == NU) && be == OP && !wide(cps[i])) br = false;
                else if (pa == CP && !wide(cps[i - 1]) && (be == AL || be == HL || be == NU)) br = false;
                else if (pa == RI && be == RI) {
                    int count = 0;
                    for (int j = i - 1; j >= 0 && (e[j] == RI); j--) if (!attached[j]) count++;
                    br = count % 2 == 0;
                } else if (pa == EB && be == EM) br = false;
                else if (be == EM && extPict(cps[i - 1]) && UCharacter.getType(cps[i - 1]) == UCharacter.UNASSIGNED) br = false;
                else br = true;
            }
            brk[i] = br;
        }
    }

    /** LB8: a break after a zero width space and the spaces after it */
    private static boolean afterZwSp(int[] c, int i) {
        int k = i - 1;
        while (k >= 0 && c[k] == SP) k--;
        return k >= 0 && c[k] == ZW;
    }

    private static boolean wide(int cp) {
        int ea = UCharacter.getIntPropertyValue(cp, UProperty.EAST_ASIAN_WIDTH);
        return ea == UCharacter.EastAsianWidth.FULLWIDTH || ea == UCharacter.EastAsianWidth.WIDE || ea == UCharacter.EastAsianWidth.HALFWIDTH;
    }

    /** LB25's numbers: (PR | PO) x (OP | HY)? NU, (OP | HY) x NU, NU (NU | SY | IS)* x (NU | SY | IS | CL | CP),
     * NU (NU | SY | IS)* (CL | CP)? x (PO | PR) */
    private static boolean numeric(int[] e, int i) {
        int a = e[i - 1], b = e[i];
        if ((a == PR || a == PO) && b == NU) return true;
        if ((a == PR || a == PO) && (b == OP || b == HY) && i + 1 < e.length && e[i + 1] == NU) return true;
        if ((a == OP || a == HY) && b == NU) return true;
        int k = i - 1;
        boolean closed = false;
        if (e[k] == CL || e[k] == CP) { closed = true; k--; }
        boolean number = false;
        for (int j = k; j >= 0 && (e[j] == NU || e[j] == SY || e[j] == IS); j--) if (e[j] == NU) number = true;
        if (!number) return false;
        if (!closed && (b == NU || b == SY || b == IS || b == CL || b == CP)) return true;
        return b == PO || b == PR;
    }
}
