// Ported from AOSP platform/external/icu@cf305aeb6df4 android_icu4j/src/main/java/android/icu/impl/CalendarUtil.java (Unicode license (ICU)); annotations removed; calendar preferences from a2w.LocaleTables.
/* GENERATED SOURCE. DO NOT MODIFY. */
// © 2016 and later: Unicode, Inc. and others.
// License & terms of use: http://www.unicode.org/copyright.html
/*
 *******************************************************************************
 * Copyright (C) 2009,2016 International Business Machines Corporation and
 * others. All Rights Reserved.
 *******************************************************************************
 */
package android.icu.impl;

import java.util.Locale;
import java.util.Map;
import java.util.MissingResourceException;
import java.util.TreeMap;

import android.icu.util.ULocale;

/**
 * Calendar utilities.
 *
 * Date/time format service classes in android.icu.text packages
 * sometimes need to access calendar internal APIs.  But calendar
 * classes are in android.icu.util package, so the package local
 * cannot be used.  This class is added in android.icu.impl
 * package for sharing some calendar internal code for calendar
 * and date format.
 * @hide Only a subset of ICU is exposed in Android
 */
public final class CalendarUtil {
    private static final String CALKEY = "calendar";
    private static final String DEFCAL = "gregorian";

    /**
     * Returns a calendar type for the given locale.
     * When the given locale has calendar keyword, the
     * value of calendar keyword is returned.  Otherwise,
     * the default calendar type for the locale is returned.
     * @param loc The locale
     * @return Calendar type string, such as "gregorian"
     */
    public static String getCalendarType(ULocale loc) {
        String calType = loc.getKeywordValue(CALKEY);
        if (calType != null) {
            // Convert to lower case, because getKeywordValue does not
            // canonicalize keyword value.
            return calType.toLowerCase(Locale.ROOT);
        }

        // Canonicalize, so that an old-style variant will be transformed to keywords.
        ULocale canonical = ULocale.createCanonical(loc.toString());
        calType = canonical.getKeywordValue(CALKEY);
        if (calType != null) {
            return calType;
        }

        // When calendar keyword is not available, use the locale's
        // region to get the default calendar type
        String region = ULocale.getRegionForSupplementalData(canonical, true);
        return CalendarPreferences.INSTANCE.getCalendarTypeForRegion(region);
    }

    /** (a2w) CLDR's calendarPreferenceData (a2w.LocaleTables) */
    private static final class CalendarPreferences {
        private static final CalendarPreferences INSTANCE = new CalendarPreferences();
        String getCalendarTypeForRegion(String region) {
            return a2w.LocaleTables.calendarPreferences(region)[0];
        }
    }
}
