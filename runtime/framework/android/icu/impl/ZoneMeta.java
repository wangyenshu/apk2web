package android.icu.impl;

import android.icu.util.SimpleTimeZone;
import android.icu.util.TimeZone;
import android.icu.util.TimeZone.SystemTimeZoneType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * (hidden; written for the runtime) Time zone metadata over the runtime's java.util.TimeZone zones and tzdata's zone
 * table and links (a2w.ZoneData): canonical (CLDR) and IANA ids, regions, available and equivalent ids, custom
 * "GMT+hh:mm" zones, and Windows ids for the zones in common use.
 */
public final class ZoneMeta {
  private ZoneMeta() {}
  /** ids CLDR keeps as canonical where IANA has renamed the zone */
  private static final String CLDR_CANONICAL = "Asia/Kolkata=Asia/Calcutta,Asia/Kathmandu=Asia/Katmandu,Asia/Yangon=Asia/Rangoon,"
      + "Asia/Ho_Chi_Minh=Asia/Saigon,Europe/Kyiv=Europe/Kiev,Atlantic/Faroe=Atlantic/Faeroe,Pacific/Chuuk=Pacific/Truk,"
      + "Pacific/Pohnpei=Pacific/Ponape,America/Argentina/Buenos_Aires=America/Buenos_Aires,America/Argentina/Catamarca=America/Catamarca,"
      + "America/Argentina/Cordoba=America/Cordoba,America/Argentina/Jujuy=America/Jujuy,America/Argentina/Mendoza=America/Mendoza,"
      + "America/Indiana/Indianapolis=America/Indianapolis,America/Kentucky/Louisville=America/Louisville,America/Nuuk=America/Godthab,"
      + "Asia/Qostanay=Asia/Qostanay,Africa/Asmara=Africa/Asmera,America/Atikokan=America/Coral_Harbour";
  private static Map<String, String> sRegions, sLinks, sCanonical;
  private static synchronized void tables() {
    if (sRegions != null) return;
    sRegions = map(a2w.ZoneData.REGIONS, false);
    sLinks = map(a2w.ZoneData.LINKS, false);
    sCanonical = map(CLDR_CANONICAL, false);
  }
  private static Map<String, String> map(String table, boolean reverse) {
    HashMap<String, String> m = new HashMap<>();
    for (String e : table.split(",")) {
      int i = e.lastIndexOf('=');
      if (i <= 0) continue;
      if (reverse) m.putIfAbsent(e.substring(i + 1), e.substring(0, i)); else m.put(e.substring(0, i), e.substring(i + 1));
    }
    return m;
  }
  private static boolean known(String id) {
    for (String z : java.util.TimeZone.getAvailableIDs()) if (z.equals(id)) return true;
    return false;
  }

  /** the IANA id of a zone or link (links followed) */
  public static String getIanaID(String id) {
    if (id == null) return null;
    tables();
    String z = id;
    for (int i = 0; i < 4 && sLinks.containsKey(z); i++) z = sLinks.get(z);
    if (sRegions.containsKey(z) || a2w.ZoneData.ZONES.contains(z) || known(z)) return z;
    return null;
  }
  /** the canonical CLDR id: the zone a link names, under CLDR's older name where CLDR keeps one */
  public static String getCanonicalCLDRID(String id) {
    String iana = getIanaID(id);
    if (iana == null) return null;
    tables();
    String c = sCanonical.get(iana);
    return c != null ? c : iana;
  }
  public static String getCanonicalCLDRID(TimeZone tz) { return getCanonicalCLDRID(tz.getID()); }
  /** a zone's region (ISO 3166), "001" for none */
  public static String getRegion(String id) {
    String iana = getIanaID(id);
    if (iana == null) return null;
    tables();
    String r = sRegions.get(iana);
    return r == null ? "001" : r;
  }
  public static TimeZone getSystemTimeZone(String id) {
    if (id == null) return null;
    String iana = getIanaID(id);
    if (iana == null && !known(id)) return null;
    JavaTimeZone z = JavaTimeZone.createTimeZone(known(id) ? id : iana);
    if (z == null) return null;
    if (!z.getID().equals(id)) z.setID(id);
    return z.freeze();
  }
  /** a custom zone: GMT[+-]hh[[:]mm[[:]ss]] */
  public static TimeZone getCustomTimeZone(String id) {
    int[] f = parseCustomID(id);
    if (f == null) return null;
    int offset = f[0] * ((f[1] * 60 + f[2]) * 60 + f[3]) * 1000;
    return new SimpleTimeZone(offset, formatCustomID(f[1], f[2], f[3], f[0] < 0)).freeze();
  }
  /** a custom zone at the offset (whole seconds) */
  public static SimpleTimeZone getCustomTimeZone(int offset) {
    boolean negative = offset < 0;
    int tmp = Math.abs(offset) / 1000;
    int sec = tmp % 60, min = (tmp / 60) % 60, hour = tmp / 3600;
    return new SimpleTimeZone(offset, formatCustomID(hour, min, sec, negative));
  }
  /** the zone's country, null for the world ("001") */
  public static String getCanonicalCountry(String tzid) {
    String country = getRegion(tzid);
    return country != null && country.equals("001") ? null : country;
  }
  /** the zone's country, and whether it is that country's only or primary zone (metaZones/primaryZones) */
  public static String getCanonicalCountry(String tzid, android.icu.util.Output<Boolean> isPrimary) {
    isPrimary.value = Boolean.FALSE;
    String country = getRegion(tzid);
    if (country == null || country.equals("001")) return null;
    Set<String> ids = getAvailableIDs(SystemTimeZoneType.CANONICAL_LOCATION, country, null);
    if (ids.size() <= 1) {
      isPrimary.value = Boolean.TRUE;
    } else {
      try {
        android.icu.util.UResourceBundle bundle = android.icu.util.UResourceBundle.getBundleInstance(ICUData.ICU_BASE_NAME, "metaZones");
        String primaryZone = bundle.get("primaryZones").getString(country);
        String canonicalID = getCanonicalCLDRID(tzid);
        if (tzid.equals(primaryZone) || (canonicalID != null && canonicalID.equals(primaryZone))) isPrimary.value = Boolean.TRUE;
      } catch (java.util.MissingResourceException e) {
        // no primary zone
      }
    }
    return country;
  }
  /** the zone's short (BCP 47) id, from timezoneTypes */
  public static String getShortID(TimeZone tz) { return getShortID(tz.getID()); }
  public static String getShortID(String id) {
    String canonicalID = getCanonicalCLDRID(id);
    if (canonicalID == null) return null;
    try {
      android.icu.util.UResourceBundle types = android.icu.util.UResourceBundle.getBundleInstance(ICUData.ICU_BASE_NAME,
          "timezoneTypes", ICUResourceBundle.ICU_DATA_CLASS_LOADER);
      return types.get("typeMap").get("timezone").getString(canonicalID.replace('/', ':'));
    } catch (java.util.MissingResourceException e) {
      return null;
    }
  }
  public static String getCustomID(String id) {
    int[] f = parseCustomID(id);
    return f == null ? null : formatCustomID(f[1], f[2], f[3], f[0] < 0);
  }
  private static int[] parseCustomID(String id) {
    if (id == null || id.length() < 5 || !id.regionMatches(true, 0, "GMT", 0, 3)) return null;
    char sign = id.charAt(3);
    if (sign != '+' && sign != '-') return null;
    String s = id.substring(4);
    int h, m = 0, sec = 0;
    try {
      if (s.indexOf(':') >= 0) {
        String[] p = s.split(":");
        if (p.length > 3) return null;
        h = Integer.parseInt(p[0]);
        if (p.length > 1) m = Integer.parseInt(p[1]);
        if (p.length > 2) sec = Integer.parseInt(p[2]);
      } else {
        int n = Integer.parseInt(s);
        if (s.length() <= 2) h = n;
        else if (s.length() <= 4) { h = n / 100; m = n % 100; }
        else { h = n / 10000; m = n / 100 % 100; sec = n % 100; }
      }
    } catch (NumberFormatException e) {
      return null;
    }
    if (h > 23 || m > 59 || sec > 59) return null;
    return new int[] {sign == '-' ? -1 : 1, h, m, sec};
  }
  private static String formatCustomID(int h, int m, int s, boolean negative) {
    StringBuilder b = new StringBuilder("GMT");
    if (h != 0 || m != 0 || s != 0) {
      b.append(negative ? '-' : '+');
      b.append(h < 10 ? "0" : "").append(h).append(':').append(m < 10 ? "0" : "").append(m);
      if (s != 0) b.append(':').append(s < 10 ? "0" : "").append(s);
    }
    return b.toString();
  }
  /** ids of a type (any, canonical, canonical with a location), in a region, with a raw offset */
  public static Set<String> getAvailableIDs(SystemTimeZoneType type, String region, Integer rawOffset) {
    tables();
    TreeSet<String> out = new TreeSet<>();
    for (String id : java.util.TimeZone.getAvailableIDs()) {
      String canonical = getCanonicalCLDRID(id);
      if (canonical == null) continue;
      if (type != SystemTimeZoneType.ANY && !id.equals(canonical) && !id.equals(getIanaID(id))) continue;
      if (type == SystemTimeZoneType.CANONICAL_LOCATION && (id.startsWith("Etc/") || "001".equals(getRegion(id)))) continue;
      if (region != null && !region.equals(getRegion(id))) continue;
      if (rawOffset != null && java.util.TimeZone.getTimeZone(id).getRawOffset() != rawOffset) continue;
      out.add(type == SystemTimeZoneType.ANY ? id : canonical);
    }
    return Collections.unmodifiableSet(out);
  }
  /** ids naming the same zone (its links) */
  private static ArrayList<String> equivalents(String id) {
    ArrayList<String> l = new ArrayList<>();
    String iana = getIanaID(id);
    if (iana == null) return l;
    l.add(iana);
    for (Map.Entry<String, String> e : sLinks.entrySet()) if (iana.equals(getIanaID(e.getKey())) && !l.contains(e.getKey())) l.add(e.getKey());
    Collections.sort(l);
    return l;
  }
  public static int countEquivalentIDs(String id) { tables(); return equivalents(id).size(); }
  public static String getEquivalentID(String id, int index) {
    tables();
    ArrayList<String> l = equivalents(id);
    return index >= 0 && index < l.size() ? l.get(index) : "";
  }
  /** a zone's Windows id (CLDR windowsZones, a2w.IcuData; null: none) */
  public static String getWindowsID(String id) {
    String canonical = getCanonicalCLDRID(id);
    if (canonical == null) return null;
    for (Map.Entry<String, String> e : a2w.LocaleTables.semicolonMap(a2w.IcuData.WINDOWS_ZONES).entrySet()) {
      for (String tz : e.getValue().split(" ")) {
        String zones = tz.substring(tz.indexOf(':') + 1);
        for (String z : zones.split("\\|")) if (z.equals(canonical)) return e.getKey();
      }
    }
    return null;
  }
  /** the zone of a Windows id, for a region (else its territory 001 zone) */
  public static String getIDForWindowsID(String winid, String region) {
    String v = a2w.LocaleTables.semicolonMap(a2w.IcuData.WINDOWS_ZONES).get(winid);
    if (v == null) return null;
    String world = null;
    for (String tz : v.split(" ")) {
      int c = tz.indexOf(':');
      String t = tz.substring(0, c), first = tz.substring(c + 1).split("\\|")[0];
      if (t.equals("001")) world = first;
      if (region != null && t.equals(region)) return first;
    }
    return world;
  }
}
