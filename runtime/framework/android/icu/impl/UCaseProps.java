package android.icu.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import android.icu.lang.UCharacter;
import android.icu.text.UnicodeSet;
import android.icu.util.ULocale;

/**
 * (hidden; written for the runtime) The case mappings UnicodeSet's case closure needs, from UCharacter's mappings: a
 * code point's full lower, title, upper and folded forms, and the code points that fold alike (found once by folding
 * every code point).
 */
public final class UCaseProps {
    public static final UCaseProps INSTANCE = new UCaseProps();
    /** results of the full mappings at most this are the lengths of string mappings */
    public static final int MAX_STRING_LENGTH = 0x1f;
    /** case types (ICU's), and the flag of getTypeOrIgnorable for a case-ignorable character */
    public static final int NONE = 0, LOWER = 1, UPPER = 2, TITLE = 3;
    static final int IGNORABLE = 4;
    public static final int LOC_ROOT = 1;
    public static final int LOC_TURKISH = 2;
    public static final int LOC_LITHUANIAN = 3;
    public static final int LOC_GREEK = 4;
    public static final int LOC_DUTCH = 5;
    public static final int LOC_ARMENIAN = 6;

    /** the locale's case mapping rules */
    public static int getCaseLocale(java.util.Locale locale) {
        return getCaseLocale(locale == null ? "" : locale.getLanguage());
    }
    public static int getCaseLocale(ULocale locale) {
        return getCaseLocale(locale == null ? "" : locale.getLanguage());
    }
    private static int getCaseLocale(String language) {
        switch (language) {
            case "tr": case "tur": case "az": case "aze": return LOC_TURKISH;
            case "lt": case "lit": return LOC_LITHUANIAN;
            case "el": case "ell": return LOC_GREEK;
            case "nl": case "nld": return LOC_DUTCH;
            case "hy": case "hye": return LOC_ARMENIAN;
            default: return LOC_ROOT;
        }
    }

    /** the context of a full case mapping (unused here: the mappings are the root locale's, without context) */
    public interface ContextIterator {
        void reset(int dir);
        int next();
    }

    private Map<String, List<Integer>> foldClasses, simpleFoldClasses;
    private UnicodeSet caseSensitive;

    private UCaseProps() {}

    private synchronized void build() {
        if (foldClasses != null) return;
        Map<String, List<Integer>> full = new HashMap<>(), simple = new HashMap<>();
        UnicodeSet sensitive = new UnicodeSet();
        for (int c = 0; c <= 0x10FFFF; c++) {
            int t = Character.getType(c);
            if (t == Character.UNASSIGNED || t == Character.PRIVATE_USE || t == Character.SURROGATE) continue;
            // cheap tests first: simple mappings, or a lowercase letter that may fold to a string
            if (UCharacter.foldCase(c, UCharacter.FOLD_CASE_DEFAULT) == c && Character.toLowerCase(c) == c && Character.toUpperCase(c) == c
                && Character.toTitleCase(c) == c && t != Character.LOWERCASE_LETTER && c != 0x130) continue;
            String s = new String(Character.toChars(c));
            String f = UCharacter.foldCase(s, UCharacter.FOLD_CASE_DEFAULT);
            int sf = UCharacter.foldCase(c, UCharacter.FOLD_CASE_DEFAULT);
            boolean changes = !f.equals(s) || sf != c || UCharacter.toLowerCase(c) != c || UCharacter.toUpperCase(c) != c
                || UCharacter.toTitleCase(c) != c || !UCharacter.toUpperCase(ULocale.ROOT, s).equals(s);
            if (!changes) continue;
            sensitive.add(c);
            full.computeIfAbsent(f, k -> new ArrayList<>()).add(c);
            simple.computeIfAbsent(new String(Character.toChars(sf)), k -> new ArrayList<>()).add(c);
            if (f.codePointCount(0, f.length()) == 1) sensitive.add(f.codePointAt(0));
            sensitive.add(sf);
        }
        // the targets of the foldings belong to their classes too
        for (Map<String, List<Integer>> m : java.util.Arrays.asList(full, simple)) {
            for (Map.Entry<String, List<Integer>> e : m.entrySet()) {
                String k = e.getKey();
                if (k.codePointCount(0, k.length()) == 1 && !e.getValue().contains(k.codePointAt(0))) e.getValue().add(k.codePointAt(0));
            }
        }
        simpleFoldClasses = simple;
        caseSensitive = sensitive.freeze();
        foldClasses = full;
    }

    /** NONE, LOWER, UPPER or TITLE: as ICU's data types a character (Lowercase, Uppercase, gc=Lt) */
    public int getType(int c) {
        if (UCharacter.getType(c) == UCharacter.TITLECASE_LETTER) return TITLE;
        if (UCharacter.hasBinaryProperty(c, android.icu.lang.UProperty.LOWERCASE)) return LOWER;
        if (UCharacter.hasBinaryProperty(c, android.icu.lang.UProperty.UPPERCASE)) return UPPER;
        return NONE;
    }

    /** like getType, with IGNORABLE set for a case-ignorable character (as ICU4J's) */
    public int getTypeOrIgnorable(int c) {
        return getType(c) | (UCharacter.hasBinaryProperty(c, android.icu.lang.UProperty.CASE_IGNORABLE) ? IGNORABLE : 0);
    }

    /** the code points whose case mappings or foldings are not themselves, and their foldings */
    public UnicodeSet caseSensitiveSet() {
        build();
        return caseSensitive;
    }

    /** adds the code points (and strings) that fold like c */
    public void addCaseClosure(int c, UnicodeSet set) {
        build();
        String s = new String(Character.toChars(c));
        String f = UCharacter.foldCase(s, UCharacter.FOLD_CASE_DEFAULT);
        List<Integer> cls = foldClasses.get(f);
        if (cls != null) for (int x : cls) set.add(x);
        if (f.codePointCount(0, f.length()) > 1) set.add(f);
        addSimple(c, set);
    }

    /** adds the code points that fold like c with simple foldings */
    public void addSimpleCaseClosure(int c, UnicodeSet set) {
        build();
        int sf = UCharacter.foldCase(c, UCharacter.FOLD_CASE_DEFAULT);
        List<Integer> cls = simpleFoldClasses.get(new String(Character.toChars(sf)));
        if (cls != null) for (int x : cls) set.add(x);
        addSimple(c, set);
    }

    private static void addSimple(int c, UnicodeSet set) {
        set.add(UCharacter.toLowerCase(c));
        set.add(UCharacter.toUpperCase(c));
        set.add(UCharacter.toTitleCase(c));
        set.add(UCharacter.foldCase(c, UCharacter.FOLD_CASE_DEFAULT));
    }

    /** adds the code points whose full folding is s (a folded string); false if there are none */
    public boolean addStringCaseClosure(String s, UnicodeSet set) {
        if (s == null || s.length() <= 1) return false;
        build();
        List<Integer> cls = foldClasses.get(s);
        if (cls == null) return false;
        for (int x : cls) addCaseClosure(x, set);
        return true;
    }

    private static int result(int c, String mapped, StringBuilder out) {
        if (mapped.codePointCount(0, mapped.length()) == 1) {
            int m = mapped.codePointAt(0);
            return m == c ? ~c : m;
        }
        out.setLength(0);
        out.append(mapped);
        return mapped.length();
    }

    public int toFullLower(int c, ContextIterator iter, StringBuilder out, int caseLocale) {
        return result(c, UCharacter.toLowerCase(ULocale.ROOT, new String(Character.toChars(c))), out);
    }

    public int toFullUpper(int c, ContextIterator iter, StringBuilder out, int caseLocale) {
        return result(c, UCharacter.toUpperCase(ULocale.ROOT, new String(Character.toChars(c))), out);
    }

    public int toFullTitle(int c, ContextIterator iter, StringBuilder out, int caseLocale) {
        String s = new String(Character.toChars(c));
        int t = UCharacter.toTitleCase(c);
        String u = UCharacter.toUpperCase(ULocale.ROOT, s);
        // a title case mapping to a string (e.g. U+00DF to "Ss") is the upper case string with the rest lowered
        String mapped = t != c || u.codePointCount(0, u.length()) == 1 ? new String(Character.toChars(t))
            : u.substring(0, Character.charCount(u.codePointAt(0))) + UCharacter.toLowerCase(ULocale.ROOT, u.substring(Character.charCount(u.codePointAt(0))));
        return result(c, mapped, out);
    }

    public int toFullFolding(int c, StringBuilder out, int options) {
        return result(c, UCharacter.foldCase(new String(Character.toChars(c)), options), out);
    }
}
