package android.icu.lang;

import android.icu.text.UnicodeSet;

/**
 * (hidden on Android; written for the runtime) The code points with a binary property, from UCharacter's answers
 * (found once per property by testing every code point).
 */
public final class CharacterProperties {
    private static final UnicodeSet[] sets = new UnicodeSet[UProperty.BINARY_LIMIT];

    private CharacterProperties() {}

    public static UnicodeSet getBinaryPropertySet(int property) {
        if (property < 0 || UProperty.BINARY_LIMIT <= property) {
            throw new IllegalArgumentException("" + property + " is not a constant for a UProperty binary property");
        }
        synchronized (sets) {
            UnicodeSet set = sets[property];
            if (set == null) {
                if (property == UProperty.CASE_SENSITIVE) {
                    set = android.icu.impl.UCaseProps.INSTANCE.caseSensitiveSet();
                } else {
                    set = new UnicodeSet();
                    int start = -1;
                    for (int c = 0; c <= 0x10FFFF; c++) {
                        if (UCharacter.hasBinaryProperty(c, property)) {
                            if (start < 0) start = c;
                        } else if (start >= 0) {
                            set.add(start, c - 1);
                            start = -1;
                        }
                    }
                    if (start >= 0) set.add(start, 0x10FFFF);
                    set.freeze();
                }
                sets[property] = set;
            }
            return set;
        }
    }
}
