package android.icu.impl;

import android.icu.text.UnicodeSet;

/**
 * (hidden; written for the runtime) The code points where a property's value may change. The runtime has no
 * property tries to take them from: every code point is a candidate, and UnicodeSet tests each one.
 */
public final class CharacterPropertiesImpl {
    private static UnicodeSet all;

    private CharacterPropertiesImpl() {}

    /** forgets cached sets (none are kept per property) */
    public static synchronized void clear() {}

    public static synchronized UnicodeSet getInclusionsForProperty(int prop) {
        if (all == null) all = new UnicodeSet(0, 0x10FFFF).freeze();
        return all;
    }
}
