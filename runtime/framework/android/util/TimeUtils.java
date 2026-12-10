package android.util;

import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** android.util.TimeUtils: time zones by country (ICU's zone regions) and the time zone database's version */
public class TimeUtils {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public TimeUtils(a2w.Hidden hidden) { }

  public TimeUtils() { }

  /** a zone of the country with this offset and daylight state at that time, or null */
  public static TimeZone getTimeZone(int offset, boolean dst, long when, String country) {
    List<String> ids = getTimeZoneIdsForCountryCode(country == null ? "" : country);
    if (ids == null) return null;
    Date d = new Date(when);
    for (String id : ids) {
      TimeZone tz = TimeZone.getTimeZone(id);
      if (tz.getOffset(when) == offset && tz.inDaylightTime(d) == dst) return tz;
    }
    return null;
  }

  public static String getTimeZoneDatabaseVersion() { return android.icu.util.TimeZone.getTZDataVersion(); }

  /** the country's zone IDs (case-insensitive country code), or null for a country without zones */
  public static List<String> getTimeZoneIdsForCountryCode(String countryCode) {
    if (countryCode == null) throw new NullPointerException("countryCode == null");
    String[] ids = android.icu.util.TimeZone.getAvailableIDs(countryCode.toUpperCase(Locale.ROOT));
    if (ids == null || ids.length == 0) return null;
    return Collections.unmodifiableList(Arrays.asList(ids));
  }

  /** whether reference is in [start, end], an interval that wraps past midnight when end is before start */
  public static boolean isTimeBetween(LocalTime reference, LocalTime start, LocalTime end) {
    if (start.isBefore(end)) return !reference.isBefore(start) && !reference.isAfter(end);
    return !(reference.isBefore(start) && reference.isAfter(end));
  }
}
