package android.icu.text;

import java.text.CharacterIterator;

import android.icu.impl.RootCollation;
import android.icu.util.ULocale;
import android.icu.util.VersionInfo;

/**
 * android.icu.text.RuleBasedCollator, written for the runtime: the root ordering of android.icu.impl.RootCollation
 * with ICU's attributes. Rules are kept and their option settings ([strength 1], [alternate shifted], [backwards 2],
 * [caseLevel on], [caseFirst upper], [numericOrdering on], [reorder ...], [maxVariable ...]) applied; their
 * tailorings (&a < b) are not.
 */
public final class RuleBasedCollator extends Collator {
    private final String rules;
    private RootCollation.Settings settings = new RootCollation.Settings();
    private int decomposition = NO_DECOMPOSITION;
    private int[] reorderCodes = new int[0];
    private boolean frozen;

    /** the root collator for a locale (Collator.getInstance) */
    RuleBasedCollator(ULocale locale) {
        rules = "";
        ULocale root = ULocale.ROOT;
        setLocale(root, root);
    }

    public RuleBasedCollator(String rules) throws Exception {
        if (rules == null) throw new IllegalArgumentException("Collation rules can not be null");
        this.rules = rules;
        applyOptions(rules);
        setLocale(ULocale.ROOT, ULocale.ROOT);
    }

    private void applyOptions(String r) throws java.text.ParseException {
        int i = 0;
        while ((i = r.indexOf('[', i)) >= 0) {
            int j = r.indexOf(']', i);
            if (j < 0) throw new java.text.ParseException("unterminated option in rules", i);
            String[] f = r.substring(i + 1, j).trim().split("\\s+");
            i = j + 1;
            if (f.length < 2) continue;
            String opt = f[0], v = f[1];
            switch (opt) {
                case "strength":
                    settings.strength = v.equals("I") ? IDENTICAL : Integer.parseInt(v) - 1;
                    break;
                case "alternate": settings.shifted = v.equals("shifted"); break;
                case "backwards": settings.french = v.equals("2"); break;
                case "caseLevel": settings.caseLevel = v.equals("on"); break;
                case "caseFirst":
                    settings.upperFirst = v.equals("upper");
                    settings.lowerFirst = v.equals("lower");
                    break;
                case "numericOrdering": settings.numeric = v.equals("on"); break;
                case "maxVariable":
                    settings.maxVariable = v.equals("space") ? ReorderCodes.SPACE : v.equals("symbol") ? ReorderCodes.SYMBOL
                        : v.equals("currency") ? ReorderCodes.CURRENCY : ReorderCodes.PUNCTUATION;
                    break;
                case "reorder": {
                    int[] codes = new int[f.length - 1];
                    for (int k = 1; k < f.length; k++) {
                        String s = f[k];
                        codes[k - 1] = s.equals("space") ? ReorderCodes.SPACE : s.equals("punct") ? ReorderCodes.PUNCTUATION
                            : s.equals("symbol") ? ReorderCodes.SYMBOL : s.equals("currency") ? ReorderCodes.CURRENCY
                            : s.equals("digit") ? ReorderCodes.DIGIT : s.equals("others") || s.equals("Zzzz") ? ReorderCodes.OTHERS
                            : android.icu.lang.UScript.getCodeFromName(s);
                    }
                    reorderCodes = codes;
                    break;
                }
                default: break;
            }
        }
    }

    @Override
    public Object clone() throws CloneNotSupportedException {
        if (isFrozen()) return this;
        return cloneAsThawed();
    }

    private void checkNotFrozen() {
        if (isFrozen()) throw new UnsupportedOperationException("Attempt to modify frozen RuleBasedCollator");
    }

    private RootCollation.Settings copy() {
        RootCollation.Settings s = new RootCollation.Settings();
        s.strength = settings.strength; s.shifted = settings.shifted; s.caseLevel = settings.caseLevel;
        s.upperFirst = settings.upperFirst; s.lowerFirst = settings.lowerFirst; s.french = settings.french;
        s.numeric = settings.numeric; s.maxVariable = settings.maxVariable;
        return s;
    }

    @Override
    public RuleBasedCollator cloneAsThawed() {
        try {
            RuleBasedCollator c = (RuleBasedCollator) super.clone();
            c.settings = copy();
            c.reorderCodes = reorderCodes.clone();
            c.frozen = false;
            return c;
        } catch (CloneNotSupportedException e) {
            return null;
        }
    }

    public CollationElementIterator getCollationElementIterator(String source) {
        return new CollationElementIterator(source, this);
    }

    public CollationElementIterator getCollationElementIterator(CharacterIterator source) {
        StringBuilder b = new StringBuilder();
        for (char c = source.first(); c != CharacterIterator.DONE; c = source.next()) b.append(c);
        return new CollationElementIterator(b.toString(), this);
    }

    public CollationElementIterator getCollationElementIterator(UCharacterIterator source) {
        return new CollationElementIterator(source.getText(), this);
    }

    @Override public boolean isFrozen() { return frozen; }

    @Override
    public Collator freeze() {
        frozen = true;
        return this;
    }

    public void setUpperCaseFirst(boolean upperfirst) {
        checkNotFrozen();
        settings.upperFirst = upperfirst;
        if (upperfirst) settings.lowerFirst = false;
    }

    public void setLowerCaseFirst(boolean lowerfirst) {
        checkNotFrozen();
        settings.lowerFirst = lowerfirst;
        if (lowerfirst) settings.upperFirst = false;
    }

    public final void setCaseFirstDefault() {
        checkNotFrozen();
        settings.upperFirst = settings.lowerFirst = false;
    }

    public void setAlternateHandlingDefault() { checkNotFrozen(); settings.shifted = false; }
    public void setCaseLevelDefault() { checkNotFrozen(); settings.caseLevel = false; }
    public void setDecompositionDefault() { checkNotFrozen(); decomposition = NO_DECOMPOSITION; }
    public void setFrenchCollationDefault() { checkNotFrozen(); settings.french = false; }
    public void setStrengthDefault() { checkNotFrozen(); settings.strength = TERTIARY; }
    public void setNumericCollationDefault() { checkNotFrozen(); settings.numeric = false; }

    public void setFrenchCollation(boolean flag) { checkNotFrozen(); settings.french = flag; }
    public void setAlternateHandlingShifted(boolean shifted) { checkNotFrozen(); settings.shifted = shifted; }
    public void setCaseLevel(boolean flag) { checkNotFrozen(); settings.caseLevel = flag; }

    @Override
    public void setDecomposition(int decomposition) {
        checkNotFrozen();
        if (decomposition != NO_DECOMPOSITION && decomposition != CANONICAL_DECOMPOSITION) {
            throw new IllegalArgumentException("Wrong decomposition mode.");
        }
        this.decomposition = decomposition;
    }

    @Override
    public void setStrength(int newStrength) {
        checkNotFrozen();
        if (newStrength != PRIMARY && newStrength != SECONDARY && newStrength != TERTIARY && newStrength != QUATERNARY
                && newStrength != IDENTICAL) {
            throw new IllegalArgumentException("Incorrect comparison level.");
        }
        settings.strength = newStrength;
    }

    @Override
    public RuleBasedCollator setMaxVariable(int group) {
        checkNotFrozen();
        if (group == ReorderCodes.DEFAULT) group = ReorderCodes.PUNCTUATION;
        if (group < ReorderCodes.SPACE || group > ReorderCodes.CURRENCY) {
            throw new IllegalArgumentException("illegal max variable group " + group);
        }
        settings.maxVariable = group;
        return this;
    }

    @Override public int getMaxVariable() { return settings.maxVariable; }

    @Override
    @Deprecated
    public int setVariableTop(String varTop) {
        checkNotFrozen();
        if (varTop == null || varTop.length() == 0) throw new IllegalArgumentException("Variable top argument string can not be null or zero in length.");
        int[][] e = a2w.jdk.text.Collation.elements(varTop);
        int group = e[0].length == 0 ? 2 : e[0][e[0].length - 1] >>> 21;
        settings.maxVariable = group <= 1 ? ReorderCodes.SPACE : group == 2 ? ReorderCodes.PUNCTUATION : ReorderCodes.SYMBOL;
        return getVariableTop();
    }

    @Override
    @Deprecated
    public void setVariableTop(int varTop) {
        checkNotFrozen();
        int group = varTop >>> 21;
        settings.maxVariable = group <= 1 ? ReorderCodes.SPACE : group == 2 ? ReorderCodes.PUNCTUATION : ReorderCodes.SYMBOL;
    }

    public void setNumericCollation(boolean flag) { checkNotFrozen(); settings.numeric = flag; }

    @Override
    public void setReorderCodes(int... order) {
        checkNotFrozen();
        if (order == null || order.length == 0 || (order.length == 1 && (order[0] == ReorderCodes.NONE || order[0] == ReorderCodes.DEFAULT))) {
            reorderCodes = new int[0];
            return;
        }
        for (int code : order) {
            if (code == ReorderCodes.DEFAULT && order.length > 1) throw new IllegalArgumentException("DEFAULT must be the only reorder code");
        }
        reorderCodes = order.clone();
    }

    public String getRules() { return rules; }

    public String getRules(boolean fullrules) { return rules; }

    @Override
    public UnicodeSet getTailoredSet() {
        return new UnicodeSet();
    }

    public void getContractionsAndExpansions(UnicodeSet contractions, UnicodeSet expansions, boolean addPrefixes) throws Exception {
        if (contractions != null) contractions.clear();
        if (expansions != null) {
            expansions.clear();
            expansions.add(0xDF).add(0x1E9E).add(0xE6).add(0xC6).add(0x153).add(0x152);
        }
    }

    @Override
    public CollationKey getCollationKey(String source) {
        if (source == null) return null;
        return new CollationKey(source, RootCollation.key(source, settings));
    }

    @Override public int getStrength() { return settings.strength; }
    @Override public int getDecomposition() { return decomposition; }
    public boolean isUpperCaseFirst() { return settings.upperFirst; }
    public boolean isLowerCaseFirst() { return settings.lowerFirst; }
    public boolean isAlternateHandlingShifted() { return settings.shifted; }
    public boolean isCaseLevel() { return settings.caseLevel; }
    public boolean isFrenchCollation() { return settings.french; }

    @Deprecated
    public boolean isHiraganaQuaternary() { return false; }

    @Override
    public int getVariableTop() {
        int group = settings.maxVariable == ReorderCodes.SPACE ? 1 : settings.maxVariable == ReorderCodes.PUNCTUATION ? 2 : 3;
        return ((group + 1) << 21) - 1;
    }

    public boolean getNumericCollation() { return settings.numeric; }

    @Override public int[] getReorderCodes() { return reorderCodes.clone(); }

    @Override
    public boolean equals(Object obj) {
        if (obj == this) return true;
        if (!super.equals(obj)) return false;
        RuleBasedCollator o = (RuleBasedCollator) obj;
        RootCollation.Settings a = settings, b = o.settings;
        return rules.equals(o.rules) && a.strength == b.strength && a.shifted == b.shifted && a.caseLevel == b.caseLevel
            && a.upperFirst == b.upperFirst && a.lowerFirst == b.lowerFirst && a.french == b.french && a.numeric == b.numeric
            && a.maxVariable == b.maxVariable && decomposition == o.decomposition && java.util.Arrays.equals(reorderCodes, o.reorderCodes);
    }

    @Override
    public int hashCode() {
        return rules.hashCode() ^ settings.strength * 31 ^ (settings.shifted ? 1 << 8 : 0) ^ (settings.numeric ? 1 << 9 : 0)
            ^ (settings.french ? 1 << 10 : 0) ^ (settings.caseLevel ? 1 << 11 : 0) ^ (settings.upperFirst ? 1 << 12 : 0);
    }

    @Override
    public int compare(String source, String target) {
        if (source == null || target == null) throw new NullPointerException();
        return RootCollation.compare(source, target, settings);
    }

    @Override
    @Deprecated
    protected int doCompare(CharSequence left, CharSequence right) {
        return compare(left.toString(), right.toString());
    }

    /** the root collation's version: CLDR 45's root, Unicode 15.1 */
    @Override public VersionInfo getVersion() { return VersionInfo.getInstance(10, 0x8a, 0, 0); }
    @Override public VersionInfo getUCAVersion() { return VersionInfo.getInstance(15, 1, 0, 0); }

    /** (hidden in ICU) the collation elements of a string as ICU's 64-bit CEs: the primary in the high 32 bits */
    @Deprecated
    public long[] internalGetCEs(CharSequence str) {
        RootCollation.Elements e = RootCollation.elements(str, settings.numeric);
        long[] ces = new long[e.n];
        for (int i = 0; i < e.n; i++) ces[i] = ((long) e.p[i] << 32) | ((long) (e.s[i] & 0xffff) << 16) | (e.t[i] & 0xffff);
        return ces;
    }

    /** (hidden in ICU) the root's script-first-primary contractions (U+FDD1 and a script's first letter), as
     * AlphabeticIndex reads them; no other contractions */
    @Deprecated
    public void internalAddContractions(int c, UnicodeSet set) {
        if (c != 0xFDD1) return;
        String firsts = "aαⲁаաאءܐހߊࠀࡀअঅਅઅଅஅఅಅഅඅกກༀကႠᄀሀᎠᐁᚁᚠᜀᜠᝀᝠកᠠᤀᥐᦀᨀᨠᬅᮃᰀᱚᳩꀀꓐꔀꚠꠀꡀꢂꤊꤰꥠꦄꨀꩠꪀꫠꯀ一";
        for (int i = 0; i < firsts.length();) {
            int cp = firsts.codePointAt(i);
            i += Character.charCount(cp);
            set.add(new StringBuilder().append('\uFDD1').appendCodePoint(cp).toString());
        }
    }

    /** for CollationElementIterator */
    RootCollation.Settings settings() { return settings; }
}
