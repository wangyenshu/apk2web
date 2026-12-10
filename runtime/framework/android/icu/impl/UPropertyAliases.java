package android.icu.impl;

import java.util.HashMap;
import java.util.Map;

import android.icu.lang.UProperty;

/**
 * (hidden; written for the runtime) The names of Unicode properties and their values (a2w.PropertyAliases, from
 * ICU's ppucd.txt). Names match loosely, as in ICU: case, white space, '-' and '_' are ignored.
 */
public final class UPropertyAliases {
    public static final UPropertyAliases INSTANCE = new UPropertyAliases();

    private final Map<Integer, String[]> propertyNames = new HashMap<>();
    private final Map<String, Integer> propertyEnums = new HashMap<>();
    private final Map<Integer, Map<Integer, String[]>> valueNames = new HashMap<>();
    private final Map<Integer, Map<String, Integer>> valueEnums = new HashMap<>();

    private UPropertyAliases() {
        for (String e : a2w.PropertyAliases.PROPERTIES.split(";")) {
            String[] f = e.split(":");
            int prop = Integer.parseInt(f[0]);
            String[] names = new String[f.length - 1];
            System.arraycopy(f, 1, names, 0, names.length);
            propertyNames.put(prop, names);
            for (String n : names) propertyEnums.put(loose(n), prop);
        }
        for (String p : a2w.PropertyAliases.VALUES.split("\\|")) {
            int eq = p.indexOf('=');
            int prop = Integer.parseInt(p.substring(0, eq));
            Map<Integer, String[]> names = new HashMap<>();
            Map<String, Integer> enums = new HashMap<>();
            for (String e : p.substring(eq + 1).split(";")) {
                String[] f = e.split(":");
                int value = Integer.parseInt(f[0]);
                String[] n = new String[f.length - 1];
                System.arraycopy(f, 1, n, 0, n.length);
                if (!names.containsKey(value)) names.put(value, n);
                for (String a : n) enums.put(loose(a), value);
            }
            valueNames.put(prop, names);
            valueEnums.put(prop, enums);
        }
    }

    /** the name without case, white space, '-' and '_' */
    private static String loose(CharSequence s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '-' || c == '_' || c == ' ' || (c >= 0x09 && c <= 0x0d)) continue;
            sb.append(c >= 'A' && c <= 'Z' ? (char) (c + 32) : c);
        }
        return sb.toString();
    }

    /** compares two names loosely, as ICU compares property names */
    public static int compare(String stra, String strb) {
        return loose(stra).compareTo(loose(strb));
    }

    public String getPropertyName(int property, int nameChoice) {
        String[] names = propertyNames.get(property);
        if (names == null) throw new IllegalArgumentException("Invalid property enum " + property + " (0x" + Integer.toHexString(property) + ")");
        return choose(names, nameChoice);
    }

    public String getPropertyValueName(int property, int value, int nameChoice) {
        Map<Integer, String[]> m = valueNames.get(property);
        if (m == null) {
            if (!propertyNames.containsKey(property)) throw new IllegalArgumentException("Invalid property enum " + property);
            throw new IllegalArgumentException("Property " + property + " does not have named values");
        }
        String[] names = m.get(value);
        if (names == null) throw new IllegalArgumentException("Property " + property + " (0x" + Integer.toHexString(property)
            + ") does not have named values");
        return choose(names, nameChoice);
    }

    private static String choose(String[] names, int nameChoice) {
        if (nameChoice < 0 || nameChoice >= names.length) {
            if (nameChoice >= 0 && nameChoice < 2) return null;
            throw new IllegalArgumentException("Invalid property (value) name choice");
        }
        String n = names[nameChoice];
        return n.isEmpty() ? null : n;
    }

    /** the property, or UProperty.UNDEFINED */
    public int getPropertyEnum(CharSequence alias) {
        Integer p = propertyEnums.get(loose(alias));
        return p == null ? UProperty.UNDEFINED : p;
    }

    /** the value, or UProperty.UNDEFINED; throws for a property without named values */
    public int getPropertyValueEnum(int property, CharSequence alias) {
        if (!valueEnums.containsKey(property)) {
            if (!propertyNames.containsKey(property)) throw new IllegalArgumentException("Invalid property enum " + property
                + " (0x" + Integer.toHexString(property) + ")");
            throw new IllegalArgumentException("Property " + property + " (0x" + Integer.toHexString(property)
                + ") does not have named values");
        }
        return getPropertyValueEnumNoThrow(property, alias);
    }

    /** the value, or UProperty.UNDEFINED */
    public int getPropertyValueEnumNoThrow(int property, CharSequence alias) {
        Map<String, Integer> m = valueEnums.get(property);
        if (m == null) return UProperty.UNDEFINED;
        Integer v = m.get(loose(alias));
        return v == null ? UProperty.UNDEFINED : v;
    }
}
