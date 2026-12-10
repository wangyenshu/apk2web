package android.icu.text;

import java.util.Comparator;
import java.util.Locale;

import android.icu.lang.UScript;
import android.icu.util.Freezable;
import android.icu.util.ULocale;
import android.icu.util.ULocale.Category;
import android.icu.util.VersionInfo;

/**
 * android.icu.text.Collator, written for the runtime: every locale gets a RuleBasedCollator with the root ordering
 * of the runtime (android.icu.impl.RootCollation), with the attributes the locale's keywords set (colstrength,
 * colnumeric, colalternate, colcasefirst, colcaselevel, colbackwards, colreorder, kv).
 */
public abstract class Collator implements Comparator<Object>, Freezable<Collator>, Cloneable {
    public static final int PRIMARY = 0;
    public static final int SECONDARY = 1;
    public static final int TERTIARY = 2;
    public static final int QUATERNARY = 3;
    public static final int IDENTICAL = 15;
    public static final int FULL_DECOMPOSITION = IDENTICAL;
    public static final int NO_DECOMPOSITION = 16;
    public static final int CANONICAL_DECOMPOSITION = 17;

    public static interface ReorderCodes {
        public final static int DEFAULT = -1;
        public final static int NONE = UScript.UNKNOWN;
        public final static int OTHERS = UScript.UNKNOWN;
        public final static int SPACE = 0x1000;
        public final static int FIRST = SPACE;
        public final static int PUNCTUATION = 0x1001;
        public final static int SYMBOL = 0x1002;
        public final static int CURRENCY = 0x1003;
        public final static int DIGIT = 0x1004;
        @Deprecated
        public final static int LIMIT = 0x1005;
    }

    protected Collator() {}

    @Override
    public boolean equals(Object obj) {
        return this == obj || (obj != null && getClass() == obj.getClass());
    }

    @Override
    public int hashCode() {
        return 0;
    }

    private void checkNotFrozen() {
        if (isFrozen()) throw new UnsupportedOperationException("Attempt to modify frozen Collator");
    }

    public void setStrength(int newStrength) {
        checkNotFrozen();
    }

    @Deprecated
    public Collator setStrength2(int newStrength) {
        setStrength(newStrength);
        return this;
    }

    public void setDecomposition(int decomposition) {
        checkNotFrozen();
    }

    public void setReorderCodes(int... order) {
        throw new UnsupportedOperationException("Needs to be implemented by the subclass.");
    }

    public int[] getReorderCodes() {
        throw new UnsupportedOperationException("Needs to be implemented by the subclass.");
    }

    public static int[] getEquivalentReorderCodes(int reorderCode) {
        // scripts that sort together: Hiragana and Katakana; Han with its variants
        switch (reorderCode) {
            case UScript.HIRAGANA: case UScript.KATAKANA: case UScript.KATAKANA_OR_HIRAGANA:
                return new int[] {UScript.HIRAGANA, UScript.KATAKANA, UScript.KATAKANA_OR_HIRAGANA};
            case UScript.HAN: case UScript.SIMPLIFIED_HAN: case UScript.TRADITIONAL_HAN:
                return new int[] {UScript.HAN};
            default:
                if (reorderCode < 0 || reorderCode >= ReorderCodes.LIMIT || (reorderCode >= UScript.CODE_LIMIT && reorderCode < ReorderCodes.FIRST)) {
                    throw new IllegalArgumentException("illegal script code " + reorderCode);
                }
                return new int[] {reorderCode};
        }
    }

    public static final Collator getInstance() {
        return getInstance(ULocale.getDefault());
    }

    public static final Collator getInstance(ULocale locale) {
        if (locale == null) locale = ULocale.getDefault();
        RuleBasedCollator coll = new RuleBasedCollator(locale);
        setAttributesFromKeywords(locale, coll);
        return coll;
    }

    public static final Collator getInstance(Locale locale) {
        return getInstance(ULocale.forLocale(locale));
    }

    private static boolean booleanValue(String v, String key) {
        if (v.equals("yes") || v.equals("true") || v.equals("on")) return true;
        if (v.equals("no") || v.equals("false") || v.equals("off")) return false;
        throw new IllegalArgumentException("illegal locale keyword=value: " + key + "=" + v);
    }

    private static void setAttributesFromKeywords(ULocale loc, RuleBasedCollator coll) {
        String v = loc.getKeywordValue("colstrength");
        if (v != null) {
            switch (v) {
                case "primary": case "level1": coll.setStrength(PRIMARY); break;
                case "secondary": case "level2": coll.setStrength(SECONDARY); break;
                case "tertiary": case "level3": coll.setStrength(TERTIARY); break;
                case "quaternary": case "level4": coll.setStrength(QUATERNARY); break;
                case "identical": case "identic": coll.setStrength(IDENTICAL); break;
                default: throw new IllegalArgumentException("illegal locale keyword=value: colstrength=" + v);
            }
        }
        if ((v = loc.getKeywordValue("colbackwards")) != null) coll.setFrenchCollation(booleanValue(v, "colbackwards"));
        if ((v = loc.getKeywordValue("colcaselevel")) != null) coll.setCaseLevel(booleanValue(v, "colcaselevel"));
        if ((v = loc.getKeywordValue("colcasefirst")) != null) {
            if (v.equals("upper")) coll.setUpperCaseFirst(true);
            else if (v.equals("lower")) coll.setLowerCaseFirst(true);
            else if (v.equals("no") || v.equals("false") || v.equals("off")) coll.setCaseFirstDefault();
            else throw new IllegalArgumentException("illegal locale keyword=value: colcasefirst=" + v);
        }
        if ((v = loc.getKeywordValue("colalternate")) != null) {
            if (v.equals("shifted")) coll.setAlternateHandlingShifted(true);
            else if (v.equals("non-ignorable") || v.equals("noignore")) coll.setAlternateHandlingShifted(false);
            else throw new IllegalArgumentException("illegal locale keyword=value: colalternate=" + v);
        }
        if ((v = loc.getKeywordValue("colnumeric")) != null) coll.setNumericCollation(booleanValue(v, "colnumeric"));
        if ((v = loc.getKeywordValue("kv")) != null) {
            switch (v) {
                case "space": coll.setMaxVariable(ReorderCodes.SPACE); break;
                case "punct": coll.setMaxVariable(ReorderCodes.PUNCTUATION); break;
                case "symbol": coll.setMaxVariable(ReorderCodes.SYMBOL); break;
                case "currency": coll.setMaxVariable(ReorderCodes.CURRENCY); break;
                default: throw new IllegalArgumentException("illegal locale keyword=value: kv=" + v);
            }
        }
        if ((v = loc.getKeywordValue("colreorder")) != null) {
            String[] parts = v.split("[-_]");
            int[] codes = new int[parts.length];
            for (int i = 0; i < parts.length; i++) {
                String p = parts[i];
                switch (p.toLowerCase(Locale.ROOT)) {
                    case "space": codes[i] = ReorderCodes.SPACE; break;
                    case "punct": codes[i] = ReorderCodes.PUNCTUATION; break;
                    case "symbol": codes[i] = ReorderCodes.SYMBOL; break;
                    case "currency": codes[i] = ReorderCodes.CURRENCY; break;
                    case "digit": codes[i] = ReorderCodes.DIGIT; break;
                    case "others": case "zzzz": codes[i] = ReorderCodes.OTHERS; break;
                    default:
                        codes[i] = UScript.getCodeFromName(p);
                        if (codes[i] < 0) throw new IllegalArgumentException("illegal script code " + p);
                }
            }
            coll.setReorderCodes(codes);
        }
    }

    public static Locale[] getAvailableLocales() {
        return ULocale.getAvailableLocales() == null ? new Locale[0] : toLocales(ULocale.getAvailableLocales());
    }

    private static Locale[] toLocales(ULocale[] u) {
        Locale[] l = new Locale[u.length];
        for (int i = 0; i < u.length; i++) l[i] = u[i].toLocale();
        return l;
    }

    public static final ULocale[] getAvailableULocales() {
        return ULocale.getAvailableLocales();
    }

    private static final String[] KEYWORDS = { "collation" };
    private static final String[] VALUES = { "standard", "search", "emoji", "eor" };

    public static final String[] getKeywords() {
        return KEYWORDS.clone();
    }

    public static final String[] getKeywordValues(String keyword) {
        if (!keyword.equals(KEYWORDS[0])) throw new IllegalArgumentException("Invalid keyword: " + keyword);
        return VALUES.clone();
    }

    public static final String[] getKeywordValuesForLocale(String key, ULocale locale, boolean commonlyUsed) {
        return new String[] { "standard", "search" };
    }

    public static final ULocale getFunctionalEquivalent(String keyword, ULocale locID, boolean[] isAvailable) {
        if (isAvailable != null && isAvailable.length > 0) isAvailable[0] = true;
        // every locale sorts as root
        String co = locID == null ? null : locID.getKeywordValue("collation");
        return co == null || co.equals("standard") ? ULocale.ROOT : new ULocale("@collation=" + co);
    }

    public static final ULocale getFunctionalEquivalent(String keyword, ULocale locID) {
        return getFunctionalEquivalent(keyword, locID, null);
    }

    public static String getDisplayName(Locale objectLocale, Locale displayLocale) {
        return ULocale.forLocale(objectLocale).getDisplayName(ULocale.forLocale(displayLocale));
    }

    public static String getDisplayName(ULocale objectLocale, ULocale displayLocale) {
        return objectLocale.getDisplayName(displayLocale);
    }

    public static String getDisplayName(Locale objectLocale) {
        return getDisplayName(ULocale.forLocale(objectLocale), ULocale.getDefault(Category.DISPLAY));
    }

    public static String getDisplayName(ULocale objectLocale) {
        return getDisplayName(objectLocale, ULocale.getDefault(Category.DISPLAY));
    }

    public int getStrength() {
        return TERTIARY;
    }

    public int getDecomposition() {
        return NO_DECOMPOSITION;
    }

    public boolean equals(String source, String target) {
        return compare(source, target) == 0;
    }

    public UnicodeSet getTailoredSet() {
        return new UnicodeSet(0, 0x10FFFF);
    }

    public abstract int compare(String source, String target);

    @Override
    public int compare(Object source, Object target) {
        return doCompare((CharSequence) source, (CharSequence) target);
    }

    @Deprecated
    protected int doCompare(CharSequence left, CharSequence right) {
        return compare(left.toString(), right.toString());
    }

    public abstract CollationKey getCollationKey(String source);

    public Collator setMaxVariable(int group) {
        throw new UnsupportedOperationException("Needs to be implemented by the subclass.");
    }

    public int getMaxVariable() {
        return Collator.ReorderCodes.PUNCTUATION;
    }

    @Deprecated
    public abstract int setVariableTop(String varTop);

    public abstract int getVariableTop();

    @Deprecated
    public abstract void setVariableTop(int varTop);

    public abstract VersionInfo getVersion();

    public abstract VersionInfo getUCAVersion();

    @Override
    public boolean isFrozen() {
        return false;
    }

    @Override
    public Collator freeze() {
        throw new UnsupportedOperationException("Needs to be implemented by the subclass.");
    }

    @Override
    public Collator cloneAsThawed() {
        throw new UnsupportedOperationException("Needs to be implemented by the subclass.");
    }

    @Override
    public Object clone() throws CloneNotSupportedException {
        return super.clone();
    }

    public ULocale getLocale(ULocale.Type type) {
        return type == ULocale.ACTUAL_LOCALE ? actualLocale : validLocale;
    }

    void setLocale(ULocale valid, ULocale actual) {
        if ((valid == null) != (actual == null)) throw new IllegalArgumentException();
        validLocale = valid;
        actualLocale = actual;
    }

    private ULocale validLocale;
    private ULocale actualLocale;
}
