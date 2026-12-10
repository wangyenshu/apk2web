package android.icu.util;

import a2w.LocaleTables;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * An ICU locale ID: language_Script_COUNTRY_VARIANT@keyword=value;... ICU's ID syntax, its BCP 47 conversions (the
 * "u" extension's keys and types as ICU keywords), likely subtags and aliases are done here from CLDR data
 * (a2w.LocaleTables, for the languages, regions and scripts in common use). Display names come from the runtime's
 * java.util.Locale data, with English names for scripts, dialects and keywords. A java.util.Locale here carries no
 * script or extensions, so toLocale() keeps language, country and variant.
 */
public final class ULocale implements Serializable, Comparable<ULocale> {
  private static final long serialVersionUID = 3715177670352309217L;
  public static final char PRIVATE_USE_EXTENSION = 'x';
  public static final char UNICODE_LOCALE_EXTENSION = 'u';
  public static final ULocale ENGLISH = new ULocale("en");
  public static final ULocale FRENCH = new ULocale("fr");
  public static final ULocale GERMAN = new ULocale("de");
  public static final ULocale ITALIAN = new ULocale("it");
  public static final ULocale JAPANESE = new ULocale("ja");
  public static final ULocale KOREAN = new ULocale("ko");
  public static final ULocale CHINESE = new ULocale("zh");
  public static final ULocale SIMPLIFIED_CHINESE = new ULocale("zh_Hans");
  public static final ULocale TRADITIONAL_CHINESE = new ULocale("zh_Hant");
  public static final ULocale FRANCE = new ULocale("fr_FR");
  public static final ULocale GERMANY = new ULocale("de_DE");
  public static final ULocale ITALY = new ULocale("it_IT");
  public static final ULocale JAPAN = new ULocale("ja_JP");
  public static final ULocale KOREA = new ULocale("ko_KR");
  public static final ULocale CHINA = new ULocale("zh_Hans_CN");
  public static final ULocale PRC = CHINA;
  public static final ULocale TAIWAN = new ULocale("zh_Hant_TW");
  public static final ULocale UK = new ULocale("en_GB");
  public static final ULocale US = new ULocale("en_US");
  public static final ULocale CANADA = new ULocale("en_CA");
  public static final ULocale CANADA_FRENCH = new ULocale("fr_CA");
  public static final ULocale ROOT = new ULocale("");

  public enum Category { DISPLAY, FORMAT }
  public enum AvailableType { DEFAULT, ONLY_LEGACY_ALIASES, WITH_LEGACY_ALIASES }

  private final String localeID;
  private transient Parsed parsed;

  /** an ID's parts, normalized */
  private static final class Parsed {
    String language = "", script = "", country = "", variant = "";
    final TreeMap<String, String> keywords = new TreeMap<>();
    String base() {
      StringBuilder b = new StringBuilder(language);
      if (!script.isEmpty()) b.append('_').append(script);
      if (!country.isEmpty()) b.append('_').append(country);
      if (!variant.isEmpty()) {
        if (country.isEmpty()) b.append('_');
        b.append('_').append(variant);
      }
      return b.toString();
    }
    String name() {
      StringBuilder b = new StringBuilder(base());
      char sep = '@';
      for (Map.Entry<String, String> e : keywords.entrySet()) {
        b.append(sep).append(e.getKey()).append('=').append(e.getValue());
        sep = ';';
      }
      return b.toString();
    }
  }

  public ULocale(String localeID) { this.localeID = getName(localeID); }
  public ULocale(String a, String b) { this(a, b, null); }
  public ULocale(String a, String b, String c) { this(getName(lscvToID(a, b, c, ""))); }
  private ULocale(Parsed p) { this.localeID = p.name(); this.parsed = p; }

  private static String lscvToID(String lang, String script, String country, String variant) {
    StringBuilder buf = new StringBuilder();
    if (lang != null && !lang.isEmpty()) buf.append(lang);
    if (script != null && !script.isEmpty()) buf.append('_').append(script);
    if (country != null && !country.isEmpty()) buf.append('_').append(country);
    if (variant != null && !variant.isEmpty()) {
      if (country == null || country.isEmpty()) buf.append('_');
      buf.append('_').append(variant);
    }
    return buf.toString();
  }
  private Parsed p() {
    Parsed p = parsed;
    if (p == null) parsed = p = parse(localeID);
    return p;
  }

  // ---- ICU locale IDs
  private static boolean alpha(String s) {
    for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z')) return false; }
    return true;
  }
  private static boolean digits(String s) {
    for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (c < '0' || c > '9') return false; }
    return true;
  }
  private static boolean alnum(String s) {
    for (int i = 0; i < s.length(); i++) { char c = s.charAt(i); if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9')) return false; }
    return true;
  }
  private static String lower(String s) { return s.toLowerCase(Locale.ROOT); }
  private static String upper(String s) { return s.toUpperCase(Locale.ROOT); }
  private static String title(String s) { return s.isEmpty() ? s : upper(s.substring(0, 1)) + lower(s.substring(1)); }
  private static Map<String, String> threeToTwo(boolean language) {
    Map<String, String> m = language ? sLang3 : sCountry3;
    if (m == null) {
      m = new HashMap<>();
      for (Map.Entry<String, String> e : (language ? a2w.LocaleData.languages() : a2w.LocaleData.countries()).entrySet()) {
        if (!m.containsKey(e.getValue())) m.put(e.getValue(), e.getKey());
      }
      if (language) { m.put("heb", "he"); m.put("ind", "id"); m.put("yid", "yi"); sLang3 = m; } else sCountry3 = m;
    }
    return m;
  }
  private static Map<String, String> sLang3, sCountry3;
  /** the shortest subtag of an ID (a single letter: a BCP 47 extension or private use) */
  private static int shortestSubtag(String id) {
    int min = Integer.MAX_VALUE, len = 0;
    for (int i = 0; i <= id.length(); i++) {
      if (i == id.length() || id.charAt(i) == '-' || id.charAt(i) == '_') {
        if (len > 0) min = Math.min(min, len);
        len = 0;
      } else len++;
    }
    return min;
  }
  private static Parsed parse(String id) {
    if (id == null) id = "";
    if (id.indexOf('@') < 0 && shortestSubtag(id) == 1) {   // a language tag with extensions
      Parsed t = fromTag(id, false);
      if (t != null && !t.name().isEmpty()) return t;
    }
    Parsed p = new Parsed();
    int at = id.indexOf('@');
    String base = at >= 0 ? id.substring(0, at) : id, kw = at >= 0 ? id.substring(at + 1) : "";
    int dot = base.indexOf('.');
    if (dot >= 0) base = base.substring(0, dot);   // a POSIX ID's charset
    String[] parts = base.split("[_-]", -1);
    int n = parts.length, i = 0;
    String lang = n > 0 ? parts[0] : "";
    i = 1;
    if ((lang.equalsIgnoreCase("i") || lang.equalsIgnoreCase("x")) && n > 1) { lang = lang + "-" + parts[1]; i = 2; }
    lang = lower(lang);
    if (lang.length() == 3 && alpha(lang)) { String two = threeToTwo(true).get(lang); if (two != null) lang = two; }
    if (lang.equals("und") || lang.equals("root")) lang = "";
    p.language = lang;
    if (i < n && parts[i].length() == 4 && alpha(parts[i])) p.script = title(parts[i++]);
    if (i < n && (parts[i].length() == 2 && alpha(parts[i]) || parts[i].length() == 3 && (digits(parts[i]) || alpha(parts[i])))) {
      String c = upper(parts[i++]);
      if (c.length() == 3 && alpha(c)) { String two = threeToTwo(false).get(c); if (two != null) c = two; }
      p.country = c;
    } else if (i < n && parts[i].isEmpty()) {
      i++;
    }
    StringBuilder v = new StringBuilder();
    for (; i < n; i++) {
      if (parts[i].isEmpty()) continue;
      if (v.length() > 0) v.append('_');
      v.append(upper(parts[i]));
    }
    p.variant = v.toString();
    for (String e : kw.split(";")) {
      int eq = e.indexOf('=');
      if (eq <= 0) continue;
      String k = lower(e.substring(0, eq).trim()), val = e.substring(eq + 1).trim();
      if (k.isEmpty() || val.isEmpty() || p.keywords.containsKey(k)) continue;
      p.keywords.put(k, val);
    }
    return p;
  }

  public static String getName(String localeID) { return localeID == null ? "" : parse(localeID).name(); }
  public String getName() { return localeID; }
  public static String getBaseName(String localeID) { return localeID.indexOf('@') < 0 ? localeID : parse(localeID).base(); }
  public String getBaseName() { return p().base(); }
  public static String getLanguage(String localeID) { return parse(localeID).language; }
  public String getLanguage() { return p().language; }
  public static String getScript(String localeID) { return parse(localeID).script; }
  public String getScript() { return p().script; }
  public static String getCountry(String localeID) { return parse(localeID).country; }
  public String getCountry() { return p().country; }
  public static String getVariant(String localeID) { return parse(localeID).variant; }
  public String getVariant() { return p().variant; }
  public static Iterator<String> getKeywords(String localeID) {
    Parsed p = parse(localeID);
    return p.keywords.isEmpty() ? null : Collections.unmodifiableSet(p.keywords.keySet()).iterator();
  }
  public Iterator<String> getKeywords() {
    return p().keywords.isEmpty() ? null : Collections.unmodifiableSet(p().keywords.keySet()).iterator();
  }
  public static String getKeywordValue(String localeID, String keywordName) {
    return keywordName == null ? null : parse(localeID).keywords.get(lower(keywordName.trim()));
  }
  public String getKeywordValue(String keywordName) {
    return keywordName == null ? null : p().keywords.get(lower(keywordName.trim()));
  }
  public ULocale setKeywordValue(String keyword, String value) { return new ULocale(setKeywordValue(localeID, keyword, value)); }
  public static String setKeywordValue(String localeID, String keyword, String value) {
    if (keyword == null || keyword.trim().isEmpty() || !alnum(keyword.trim())) throw new IllegalArgumentException("Invalid keyword: " + keyword);
    Parsed p = parse(localeID);
    String k = lower(keyword.trim());
    if (value == null || value.trim().isEmpty()) p.keywords.remove(k);
    else p.keywords.put(k, value.trim());
    return p.name();
  }
  public static String getFallback(String localeID) { return fallbackString(getName(localeID)); }
  public ULocale getFallback() {
    if (localeID.isEmpty() || localeID.charAt(0) == '@') return null;
    return new ULocale(fallbackString(localeID));
  }
  private static String fallbackString(String fallback) {
    int extStart = fallback.indexOf('@');
    if (extStart == -1) extStart = fallback.length();
    int last = fallback.lastIndexOf('_', extStart);
    if (last == -1) last = 0;
    else while (last > 0 && fallback.charAt(last - 1) == '_') last--;
    return fallback.substring(0, last) + fallback.substring(extStart);
  }

  // ---- canonical IDs: CLDR aliases
  public static String canonicalize(String localeID) {
    if (localeID == null || localeID.isEmpty()) return "";
    Parsed p = parse(localeID);
    String alias = LocaleTables.languageAliases().get(p.language.isEmpty() ? localeID : p.language);
    if (alias != null) {
      Parsed a = parse(alias);
      p.language = a.language;
      if (p.script.isEmpty()) p.script = a.script;
      if (p.country.isEmpty()) p.country = a.country;
      if (p.variant.isEmpty()) p.variant = a.variant;
    }
    String region = LocaleTables.regionAliases().get(p.country);
    if (region != null) p.country = region.split(" ")[0];
    String script = LocaleTables.scriptAliases().get(p.script);
    if (script != null) p.script = script;
    if (p.language.equals("nb") && p.variant.equals("NY")) { p.language = "nn"; p.variant = ""; }
    return p.name();
  }
  public static ULocale createCanonical(String nonCanonicalID) { return new ULocale(canonicalize(nonCanonicalID)); }
  public static ULocale createCanonical(ULocale locale) { return createCanonical(locale.getName()); }

  // ---- java.util.Locale
  public static ULocale forLocale(Locale loc) {
    if (loc == null) return null;
    String lang = loc.getLanguage(), country = loc.getCountry(), variant = loc.getVariant();
    // the JDK's special locales
    if (lang.equals("ja") && country.equals("JP") && variant.equals("JP")) return new ULocale("ja_JP@calendar=japanese");
    if (lang.equals("th") && country.equals("TH") && variant.equals("TH")) return new ULocale("th_TH@numbers=thai");
    if (lang.equals("no") && country.equals("NO") && variant.equals("NY")) return new ULocale("nn_NO");
    return new ULocale(lscvToID(lang, null, country, variant));
  }
  public Locale toLocale() {
    Parsed p = p();
    String variant = p.variant;
    if (p.language.equals("ja") && p.country.equals("JP") && "japanese".equals(p.keywords.get("calendar")) && variant.isEmpty()) variant = "JP";
    if (p.language.equals("th") && p.country.equals("TH") && "thai".equals(p.keywords.get("numbers")) && variant.isEmpty()) variant = "TH";
    return new Locale(p.language, p.country, variant);
  }
  private static final Map<Locale, ULocale> sDefaults = new HashMap<>();
  private static final Map<Category, ULocale> sCategoryDefaults = new HashMap<>();
  public static ULocale getDefault() {
    Locale l = Locale.getDefault();
    synchronized (sDefaults) {
      ULocale u = sDefaults.get(l);
      if (u == null) sDefaults.put(l, u = forLocale(l));
      return u;
    }
  }
  public static ULocale getDefault(Category category) {
    synchronized (sDefaults) {
      ULocale u = sCategoryDefaults.get(category);
      if (u != null) return u;
    }
    return getDefault();
  }
  public static ULocale[] getAvailableLocales() {
    Locale[] l = Locale.getAvailableLocales();
    LinkedHashSet<ULocale> r = new LinkedHashSet<>();
    for (Locale x : l) r.add(forLocale(x));
    return r.toArray(new ULocale[0]);
  }
  public static Collection<ULocale> getAvailableLocalesByType(AvailableType type) {
    if (type == null) throw new IllegalArgumentException();
    ArrayList<ULocale> r = new ArrayList<>();
    if (type != AvailableType.ONLY_LEGACY_ALIASES) r.addAll(Arrays.asList(getAvailableLocales()));
    if (type != AvailableType.DEFAULT) for (String a : LocaleTables.legacyAliases()) r.add(new ULocale(a));
    return Collections.unmodifiableList(r);
  }
  public static String[] getISOCountries() { return new TreeSet<>(a2w.LocaleData.countries().keySet()).toArray(new String[0]); }
  public static String[] getISOLanguages() { return new TreeSet<>(a2w.LocaleData.languages().keySet()).toArray(new String[0]); }
  public static String getISO3Language(String localeID) { return iso3(getLanguage(localeID), true); }
  public String getISO3Language() { return iso3(getLanguage(), true); }
  public static String getISO3Country(String localeID) { return iso3(getCountry(localeID), false); }
  public String getISO3Country() { return iso3(getCountry(), false); }
  private static String iso3(String code, boolean language) {
    if (code.length() == 3) return code;
    String r = (language ? a2w.LocaleData.languages() : a2w.LocaleData.countries()).get(code);
    return r == null ? "" : r;
  }

  /** (hidden) the region for supplemental data: the "rg" keyword's, the country, else (inferring) the likely one */
  public static String getRegionForSupplementalData(ULocale locale, boolean inferRegion) {
    String rg = locale.getKeywordValue("rg");
    if (rg != null && rg.length() == 6) {
      String r = upper(rg);
      if (r.endsWith("ZZZZ")) return r.substring(0, 2);
    }
    String region = locale.getCountry();
    if (region.isEmpty() && inferRegion) region = addLikelySubtags(locale).getCountry();
    return region;
  }
  /** (hidden, deprecated in ICU) which locale a service object reports */
  public static final class Type {
    private Type() {}
  }
  public static final Type ACTUAL_LOCALE = new Type();
  public static final Type VALID_LOCALE = new Type();

  // ---- layout
  public boolean isRightToLeft() {
    String script = getScript();
    if (script.isEmpty()) {
      String lang = getLanguage();
      if (lang.isEmpty()) return false;
      script = addLikelySubtags(new ULocale(lscvToID(lang, null, getCountry(), null))).getScript();
      if (script.isEmpty()) return ",ar,he,iw,fa,ur,ps,yi,ji,dv,sd,ug,ckb,syr,".contains("," + lang + ",");
    }
    return LocaleTables.rtlScript(script);
  }
  public String getCharacterOrientation() { return isRightToLeft() ? "right-to-left" : "left-to-right"; }
  public String getLineOrientation() { return "top-to-bottom"; }

  // ---- likely subtags (CLDR's algorithm, on its data for the languages, regions and scripts in common use)
  /** the language, script and region filled in; null: nothing is known */
  private static String[] maximize(String lang, String script, String region) {
    String l = lang, s = script, r = region;
    if (l.isEmpty()) {
      if (!r.isEmpty() && LocaleTables.likelyRegion().containsKey(r)) l = LocaleTables.likelyRegion().get(r);
      else if (!s.isEmpty() && LocaleTables.likelyScript().containsKey(s)) {
        String[] lr = LocaleTables.likelyScript().get(s).split("_");
        l = lr[0];
        if (r.isEmpty()) r = lr[1];
      } else if (s.isEmpty() && r.isEmpty()) l = "en";
      else return null;
    }
    String likely = LocaleTables.likelyLanguage().get(l);
    if (likely == null) return null;
    String[] sr = likely.split("_");
    if (s.isEmpty()) {
      String byRegion = r.isEmpty() ? null : LocaleTables.likelyLanguageRegion().get(l + "_" + r);
      s = byRegion != null ? byRegion : sr[0];
    }
    if (r.isEmpty()) {
      String byScript = LocaleTables.likelyLanguageScript().get(l + "_" + s);
      r = byScript != null ? byScript : sr[1];
    }
    return new String[] {l, s, r};
  }
  private static ULocale with(ULocale loc, String l, String s, String r) {
    Parsed p = parse(loc.localeID);
    p.language = l;
    p.script = s;
    p.country = r;
    return new ULocale(p);
  }
  public static ULocale addLikelySubtags(ULocale loc) {
    String[] m = maximize(loc.getLanguage(), loc.getScript(), loc.getCountry());
    return m == null ? loc : with(loc, m[0], m[1], m[2]);
  }
  /** (hidden in ICU) which subtag minimizeSubtags keeps when either would do */
  public enum Minimize { FAVOR_SCRIPT, FAVOR_REGION }
  public static ULocale minimizeSubtags(ULocale loc) { return minimizeSubtags(loc, Minimize.FAVOR_REGION); }
  public static ULocale minimizeSubtags(ULocale loc, Minimize fieldToFavor) {
    String[] max = maximize(loc.getLanguage(), loc.getScript(), loc.getCountry());
    if (max == null) return loc;
    String[][] trials = fieldToFavor == Minimize.FAVOR_SCRIPT
        ? new String[][] {{max[0], "", ""}, {max[0], max[1], ""}, {max[0], "", max[2]}}
        : new String[][] {{max[0], "", ""}, {max[0], "", max[2]}, {max[0], max[1], ""}};
    for (String[] t : trials) {
      String[] m = maximize(t[0], t[1], t[2]);
      if (m != null && Arrays.equals(m, max)) return with(loc, t[0], t[1], t[2]);
    }
    return with(loc, max[0], max[1], max[2]);
  }

  // ---- accept-language lists
  public static ULocale acceptLanguage(String acceptLanguageList, ULocale[] availableLocales, boolean[] fallback) {
    if (acceptLanguageList == null) throw new NullPointerException();
    return acceptLanguage(parseAcceptLanguage(acceptLanguageList), availableLocales, fallback);
  }
  public static ULocale acceptLanguage(String acceptLanguageList, boolean[] fallback) {
    return acceptLanguage(acceptLanguageList, getAvailableLocales(), fallback);
  }
  public static ULocale acceptLanguage(ULocale[] acceptLanguageList, boolean[] fallback) {
    return acceptLanguage(acceptLanguageList, getAvailableLocales(), fallback);
  }
  public static ULocale acceptLanguage(ULocale[] acceptLanguageList, ULocale[] availableLocales, boolean[] fallback) {
    if (fallback != null) fallback[0] = true;
    if (acceptLanguageList == null) return null;
    for (ULocale wanted : acceptLanguageList) {
      ULocale l = wanted;
      boolean exact = true;
      while (l != null) {
        for (ULocale a : availableLocales) {
          if (a.equals(l) || a.getLanguage().equals(l.getLanguage()) && a.getCountry().equals(l.getCountry())
              && a.getVariant().equals(l.getVariant()) && minimizeSubtags(a).getScript().isEmpty() && l.getScript().isEmpty()) {
            if (fallback != null) fallback[0] = !exact;
            return a;
          }
        }
        l = l.getFallback();
        if (l != null && l.getBaseName().isEmpty()) l = null;
        exact = false;
      }
    }
    return null;
  }
  /** an HTTP Accept-Language list, best first */
  private static ULocale[] parseAcceptLanguage(String list) {
    ArrayList<Object[]> items = new ArrayList<>();
    int n = 0;
    for (String item : list.split(",")) {
      item = item.trim();
      if (item.isEmpty()) continue;
      double q = 1;
      int semi = item.indexOf(';');
      String tag = (semi >= 0 ? item.substring(0, semi) : item).trim();
      if (semi >= 0) {
        String par = item.substring(semi + 1).trim();
        if (par.startsWith("q=")) {
          try { q = Double.parseDouble(par.substring(2).trim()); } catch (NumberFormatException e) { q = 0; }
        }
      }
      if (tag.equals("*") || q <= 0) continue;
      items.add(new Object[] {tag, q, n++});
    }
    items.sort((a, b) -> {
      int c = Double.compare((Double) b[1], (Double) a[1]);
      return c != 0 ? c : Integer.compare((Integer) a[2], (Integer) b[2]);
    });
    ULocale[] r = new ULocale[items.size()];
    for (int i = 0; i < r.length; i++) r[i] = new ULocale(((String) items.get(i)[0]).replace('-', '_'));
    return r;
  }

  // ---- BCP 47 and the "u" extension
  public static String toUnicodeLocaleKey(String keyword) {
    String k = LocaleTables.legacyToBcpKey().get(lower(keyword));
    if (k != null && !k.equals("attribute")) return k;
    return keyword.length() == 2 && alnum(keyword) && Character.isLetter(keyword.charAt(1)) ? lower(keyword) : null;
  }
  public static String toUnicodeLocaleType(String keyword, String value) {
    String key = toUnicodeLocaleKey(keyword);
    if (key != null) {
      String t = LocaleTables.bcpType(key, value);
      if (t != null) return t;
      if (key.equals("cu") && value.length() == 3 && alpha(value)) return lower(value);
    }
    return isTypeSyntax(value) ? lower(value) : null;
  }
  public static String toLegacyKey(String keyword) {
    String k = LocaleTables.bcpToLegacyKey().get(lower(keyword));
    if (k != null) return k;
    return !keyword.isEmpty() && alnum(keyword) ? lower(keyword) : null;
  }
  public static String toLegacyType(String keyword, String value) {
    String key = toUnicodeLocaleKey(keyword);
    if (key != null) {
      String t = LocaleTables.legacyType(key, value);
      if (t != null) return t;
      if (key.equals("cu")) return upper(value);
    }
    return value.matches("[0-9a-zA-Z]+([_/\\-][0-9a-zA-Z]+)*") ? lower(value) : null;
  }
  private static boolean isTypeSyntax(String v) {
    if (v.isEmpty()) return false;
    for (String s : v.split("[-_]", -1)) if (s.length() < 3 || s.length() > 8 || !alnum(s)) return false;
    return true;
  }
  private static boolean isLegacyUnicodeKeyword(String k) { return k.length() > 1 && !k.equals("attribute") && toUnicodeLocaleKey(k) != null; }
  public Set<String> getUnicodeLocaleAttributes() {
    String a = p().keywords.get("attribute");
    TreeSet<String> s = new TreeSet<>();
    if (a != null) for (String x : a.split("-")) if (!x.isEmpty()) s.add(lower(x));
    return Collections.unmodifiableSet(s);
  }
  public Set<String> getUnicodeLocaleKeys() {
    TreeSet<String> s = new TreeSet<>();
    for (String k : p().keywords.keySet()) if (isLegacyUnicodeKeyword(k)) s.add(toUnicodeLocaleKey(k));
    if (getVariant().equals("POSIX")) s.add("va");
    return Collections.unmodifiableSet(s);
  }
  public String getUnicodeLocaleType(String key) {
    if (key == null || key.length() != 2 || !alnum(key)) throw new IllegalArgumentException("Invalid Unicode locale key: " + key);
    String bcp = lower(key);
    if (bcp.equals("va") && getVariant().equals("POSIX")) return "posix";
    for (Map.Entry<String, String> e : p().keywords.entrySet()) {
      if (!isLegacyUnicodeKeyword(e.getKey()) || !bcp.equals(toUnicodeLocaleKey(e.getKey()))) continue;
      String t = toUnicodeLocaleType(e.getKey(), e.getValue());
      return t == null || t.equals("true") || t.equals("yes") ? "" : t;
    }
    return null;
  }
  public String getExtension(char key) {
    if (!alnum(String.valueOf(key))) throw new IllegalArgumentException("Invalid extension key: " + key);
    key = Character.toLowerCase(key);
    if (key == UNICODE_LOCALE_EXTENSION) {
      String u = unicodeExtension(p(), getVariant().equals("POSIX"));
      return u.isEmpty() ? null : u;
    }
    return p().keywords.get(String.valueOf(key));
  }
  public Set<Character> getExtensionKeys() {
    TreeSet<Character> s = new TreeSet<>();
    for (String k : p().keywords.keySet()) {
      if (k.length() == 1) s.add(k.charAt(0));
      else if (k.equals("attribute") || isLegacyUnicodeKeyword(k)) s.add(UNICODE_LOCALE_EXTENSION);
    }
    return Collections.unmodifiableSet(s);
  }
  /** the "u" extension of an ID's keywords: attributes, then keys and their types */
  private static String unicodeExtension(Parsed p, boolean posix) {
    StringBuilder b = new StringBuilder();
    String attrs = p.keywords.get("attribute");
    if (attrs != null) {
      for (String a : new TreeSet<>(Arrays.asList(lower(attrs).split("-")))) {
        if (a.length() >= 3 && a.length() <= 8 && alnum(a)) b.append(b.length() > 0 ? "-" : "").append(a);
      }
    }
    TreeMap<String, String> keys = new TreeMap<>();
    for (Map.Entry<String, String> e : p.keywords.entrySet()) {
      if (!isLegacyUnicodeKeyword(e.getKey())) continue;
      String k = toUnicodeLocaleKey(e.getKey()), t = toUnicodeLocaleType(e.getKey(), e.getValue());
      if (k != null && t != null) keys.put(k, t);
    }
    if (posix && !keys.containsKey("va")) keys.put("va", "posix");
    for (Map.Entry<String, String> e : keys.entrySet()) {
      b.append(b.length() > 0 ? "-" : "").append(e.getKey());
      if (!e.getValue().equals("true") && !e.getValue().equals("yes")) b.append('-').append(e.getValue());
    }
    return b.toString();
  }
  private static boolean variantSubtag(String s) {
    return alnum(s) && (s.length() >= 5 && s.length() <= 8 || s.length() == 4 && Character.isDigit(s.charAt(0)));
  }
  public String toLanguageTag() {
    Parsed p = p();
    String lang = p.language;
    if (lang.equals("iw")) lang = "he";
    else if (lang.equals("ji")) lang = "yi";
    else if (lang.equals("in")) lang = "id";
    StringBuilder b = new StringBuilder(lang.length() >= 2 && lang.length() <= 8 && alpha(lang) ? lang : "und");
    if (p.script.length() == 4 && alpha(p.script)) b.append('-').append(p.script);
    if (p.country.length() == 2 && alpha(p.country) || p.country.length() == 3 && digits(p.country)) b.append('-').append(p.country);
    boolean posix = p.variant.equals("POSIX");
    ArrayList<String> privateVariants = new ArrayList<>();
    if (!posix && !p.variant.isEmpty()) {
      boolean valid = true;
      for (String v : p.variant.split("_")) {
        if (valid && variantSubtag(v)) b.append('-').append(lower(v));
        else { valid = false; privateVariants.add(lower(v)); }
      }
    }
    TreeMap<Character, String> ext = new TreeMap<>();
    for (Map.Entry<String, String> e : p.keywords.entrySet()) {
      String k = e.getKey();
      if (k.length() == 1 && alnum(k) && k.charAt(0) != 'x' && k.charAt(0) != 'u') ext.put(k.charAt(0), lower(e.getValue()));
    }
    String u = unicodeExtension(p, posix);
    if (!u.isEmpty()) ext.put('u', u);
    for (Map.Entry<Character, String> e : ext.entrySet()) b.append('-').append(e.getKey()).append('-').append(e.getValue());
    String x = p.keywords.get("x");
    if (x != null || !privateVariants.isEmpty()) {
      b.append("-x");
      if (x != null) b.append('-').append(lower(x));
      if (!privateVariants.isEmpty()) b.append("-lvariant-").append(String.join("-", privateVariants));
    }
    return b.toString();
  }
  private static final String GRANDFATHERED = "art-lojban=jbo,cel-gaulish=xtg-x-cel-gaulish,en-gb-oed=en-GB-oxendict,i-ami=ami,"
      + "i-bnn=bnn,i-default=en-x-i-default,i-enochian=und-x-i-enochian,i-hak=hak,i-klingon=tlh,i-lux=lb,i-mingo=see-x-i-mingo,"
      + "i-navajo=nv,i-pwn=pwn,i-tao=tao,i-tay=tay,i-tsu=tsu,no-bok=nb,no-nyn=nn,sgn-be-fr=sfb,sgn-be-nl=vgt,sgn-ch-de=sgg,"
      + "zh-guoyu=cmn,zh-hakka=hak,zh-min=nan-x-zh-min,zh-min-nan=nan,zh-xiang=hsn";
  /**
   * A language tag's parts as an ICU ID's. Lenient: parsing stops at the first ill-formed subtag (strict: null, with
   * the index of the subtag in TAG_ERROR).
   */
  private static Parsed fromTag(String tag, boolean strict) {
    sTagError = -1;
    String t = tag.replace('_', '-');
    String gf = LocaleTables.map(GRANDFATHERED, false).get(lower(t));
    if (gf != null) t = gf;
    String[] s = t.split("-", -1);
    Parsed p = new Parsed();
    int i = 0, n = s.length, pos = 0;
    if (n == 0 || s[0].isEmpty()) return strict ? error(0) : p;
    // language and extended languages, or private use alone
    if (s[0].length() >= 2 && s[0].length() <= 8 && alpha(s[0])) {
      p.language = lower(s[0]);
      pos += s[0].length() + 1;
      i = 1;
      int ext = 0;
      while (i < n && ext < 3 && s[i].length() == 3 && alpha(s[i]) && p.language.length() <= 3) {
        if (ext == 0) p.language = lower(s[i]);
        pos += s[i++].length() + 1;
        ext++;
      }
    } else if (!lower(s[0]).equals("x")) {
      return strict ? error(0) : p;
    }
    if (p.language.equals("und")) p.language = "";
    if (i < n && s[i].length() == 4 && alpha(s[i])) { p.script = title(s[i]); pos += s[i++].length() + 1; }
    if (i < n && (s[i].length() == 2 && alpha(s[i]) || s[i].length() == 3 && digits(s[i]))) { p.country = upper(s[i]); pos += s[i++].length() + 1; }
    ArrayList<String> variants = new ArrayList<>();
    while (i < n && variantSubtag(s[i])) {
      String v = upper(s[i]);
      if (variants.contains(v)) return strict ? error(pos) : finish(p, variants);
      variants.add(v);
      pos += s[i++].length() + 1;
    }
    TreeSet<Character> seen = new TreeSet<>();
    while (i < n) {
      String single = lower(s[i]);
      if (single.length() != 1 || !alnum(single)) return strict ? error(pos) : finish(p, variants);
      char c = single.charAt(0);
      int start = i;
      ArrayList<String> sub = new ArrayList<>();
      i++;
      int subPos = pos + 2;
      while (i < n && (c == 'x' ? s[i].length() >= 1 && s[i].length() <= 8 : s[i].length() >= 2 && s[i].length() <= 8) && alnum(s[i])
          && !(c != 'x' && s[i].length() == 1)) {
        sub.add(lower(s[i]));
        subPos += s[i++].length() + 1;
      }
      if (sub.isEmpty() || seen.contains(c)) { i = start; return strict ? error(pos) : finish(p, variants); }
      seen.add(c);
      if (c == 'x') {
        int lv = sub.indexOf("lvariant");
        if (lv >= 0) {
          for (String v : sub.subList(lv + 1, sub.size())) variants.add(upper(v));
          sub = new ArrayList<>(sub.subList(0, lv));
        }
        if (!sub.isEmpty()) p.keywords.put("x", String.join("-", sub));
        pos = subPos;
        if (i < n) return strict ? error(pos) : finish(p, variants);
        break;
      }
      if (c == 'u') unicodeToKeywords(sub, p);
      else p.keywords.put(single, String.join("-", sub));
      pos = subPos;
    }
    return finish(p, variants);
  }
  private static int sTagError = -1;
  private static Parsed error(int index) { sTagError = index; return null; }
  private static Parsed finish(Parsed p, List<String> variants) {
    if (!variants.isEmpty()) p.variant = String.join("_", variants);
    return p;
  }
  private static void unicodeToKeywords(List<String> sub, Parsed p) {
    int j = 0;
    TreeSet<String> attrs = new TreeSet<>();
    while (j < sub.size() && sub.get(j).length() >= 3) attrs.add(sub.get(j++));
    if (!attrs.isEmpty()) p.keywords.put("attribute", String.join("-", attrs));
    while (j < sub.size()) {
      String key = sub.get(j++);
      ArrayList<String> type = new ArrayList<>();
      while (j < sub.size() && sub.get(j).length() >= 3) type.add(sub.get(j++));
      String bcpType = type.isEmpty() ? "yes" : String.join("-", type);
      if (key.equals("va") && bcpType.equals("posix") && p.variant.isEmpty()) { p.variant = "POSIX"; continue; }
      String legacyKey = toLegacyKey(key), legacyType = legacyKey == null ? null : toLegacyType(key, bcpType);
      if (legacyKey != null && legacyType != null && !p.keywords.containsKey(legacyKey)) p.keywords.put(legacyKey, legacyType);
    }
  }
  public static ULocale forLanguageTag(String languageTag) {
    Parsed p = fromTag(languageTag, false);
    return p == null ? ROOT : new ULocale(p);
  }

  // ---- display names
  private static Locale display(ULocale l) { return l == null ? Locale.getDefault() : l.toLocale(); }
  private static String languageName(String lang, ULocale in) {
    if (lang.isEmpty()) return "";
    String name = new Locale(lang).getDisplayLanguage(display(in));
    return name == null || name.isEmpty() ? lang : name;
  }
  private static String scriptName(String script) {
    if (script.isEmpty()) return "";
    String n = LocaleTables.scriptNames().get(script);
    return n != null ? n : script;
  }
  private static String countryName(String country, ULocale in) {
    if (country.isEmpty()) return "";
    String name = new Locale("", country).getDisplayCountry(display(in));
    return name == null || name.isEmpty() ? country : name;
  }
  public String getDisplayLanguage() { return getDisplayLanguage(getDefault(Category.DISPLAY)); }
  public String getDisplayLanguage(ULocale displayLocale) { return languageName(getLanguage(), displayLocale); }
  public static String getDisplayLanguage(String localeID, String displayLocaleID) { return languageName(getLanguage(localeID), new ULocale(displayLocaleID)); }
  public static String getDisplayLanguage(String localeID, ULocale displayLocale) { return languageName(getLanguage(localeID), displayLocale); }
  public String getDisplayLanguageWithDialect() { return getDisplayLanguageWithDialect(getDefault(Category.DISPLAY)); }
  public String getDisplayLanguageWithDialect(ULocale displayLocale) { return dialectName(p(), displayLocale)[0]; }
  public static String getDisplayLanguageWithDialect(String localeID, String displayLocaleID) { return new ULocale(localeID).getDisplayLanguageWithDialect(new ULocale(displayLocaleID)); }
  public static String getDisplayLanguageWithDialect(String localeID, ULocale displayLocale) { return new ULocale(localeID).getDisplayLanguageWithDialect(displayLocale); }
  public String getDisplayScript() { return getDisplayScript(getDefault(Category.DISPLAY)); }
  public String getDisplayScript(ULocale displayLocale) { return scriptName(getScript()); }
  public static String getDisplayScript(String localeID, String displayLocaleID) { return scriptName(getScript(localeID)); }
  public static String getDisplayScript(String localeID, ULocale displayLocale) { return scriptName(getScript(localeID)); }
  public String getDisplayCountry() { return getDisplayCountry(getDefault(Category.DISPLAY)); }
  public String getDisplayCountry(ULocale displayLocale) { return countryName(getCountry(), displayLocale); }
  public static String getDisplayCountry(String localeID, String displayLocaleID) { return countryName(getCountry(localeID), new ULocale(displayLocaleID)); }
  public static String getDisplayCountry(String localeID, ULocale displayLocale) { return countryName(getCountry(localeID), displayLocale); }
  public String getDisplayVariant() { return getDisplayVariant(getDefault(Category.DISPLAY)); }
  public String getDisplayVariant(ULocale displayLocale) { return variantName(getVariant()); }
  public static String getDisplayVariant(String localeID, String displayLocaleID) { return variantName(getVariant(localeID)); }
  public static String getDisplayVariant(String localeID, ULocale displayLocale) { return variantName(getVariant(localeID)); }
  private static String variantName(String v) { return v.equals("POSIX") ? "Computer" : v; }
  public static String getDisplayKeyword(String keyword) { return getDisplayKeyword(keyword, getDefault(Category.DISPLAY)); }
  public static String getDisplayKeyword(String keyword, String displayLocaleID) { return getDisplayKeyword(keyword, new ULocale(displayLocaleID)); }
  public static String getDisplayKeyword(String keyword, ULocale displayLocale) {
    String n = LocaleTables.keyNames().get(lower(keyword));
    return n != null ? n : keyword;
  }
  public String getDisplayKeywordValue(String keyword) { return getDisplayKeywordValue(keyword, getDefault(Category.DISPLAY)); }
  public String getDisplayKeywordValue(String keyword, ULocale displayLocale) { return keywordValueName(keyword, getKeywordValue(keyword), displayLocale); }
  public static String getDisplayKeywordValue(String localeID, String keyword, String displayLocaleID) {
    return keywordValueName(keyword, getKeywordValue(localeID, keyword), new ULocale(displayLocaleID));
  }
  public static String getDisplayKeywordValue(String localeID, String keyword, ULocale displayLocale) {
    return keywordValueName(keyword, getKeywordValue(localeID, keyword), displayLocale);
  }
  private static String keywordValueName(String keyword, String value, ULocale in) {
    if (value == null) return "";
    String key = lower(keyword);
    if (key.equals("currency")) {
      try { return java.util.Currency.getInstance(upper(value)).getDisplayName(display(in)); } catch (RuntimeException e) { return value; }
    }
    String n = LocaleTables.typeNames().get(key + ":" + lower(value));
    return n != null ? n : value;
  }
  public String getDisplayName() { return getDisplayName(getDefault(Category.DISPLAY)); }
  public String getDisplayName(ULocale displayLocale) { return displayName(p(), displayLocale, false); }
  public static String getDisplayName(String localeID, String displayLocaleID) { return displayName(parse(localeID), new ULocale(displayLocaleID), false); }
  public static String getDisplayName(String localeID, ULocale displayLocale) { return displayName(parse(localeID), displayLocale, false); }
  public String getDisplayNameWithDialect() { return getDisplayNameWithDialect(getDefault(Category.DISPLAY)); }
  public String getDisplayNameWithDialect(ULocale displayLocale) { return displayName(p(), displayLocale, true); }
  public static String getDisplayNameWithDialect(String localeID, String displayLocaleID) { return displayName(parse(localeID), new ULocale(displayLocaleID), true); }
  public static String getDisplayNameWithDialect(String localeID, ULocale displayLocale) { return displayName(parse(localeID), displayLocale, true); }
  /** the language's dialect name (English), and which of script (s) and region (r) it names */
  private static String[] dialectName(Parsed p, ULocale in) {
    String lang = p.language;
    if (!lang.isEmpty() && (in == null || in.getLanguage().equals("en") || in.getLanguage().isEmpty())) {
      String n;
      if (!p.country.isEmpty() && (n = LocaleTables.dialectNames().get(lang + "_" + p.country)) != null) return new String[] {n, "r"};
      if (!p.script.isEmpty() && (n = LocaleTables.dialectNames().get(lang + "_" + p.script)) != null) return new String[] {n, "s"};
    }
    return new String[] {languageName(lang, in), ""};
  }
  private static String displayName(Parsed p, ULocale in, boolean dialect) {
    String[] lang = dialect ? dialectName(p, in) : new String[] {languageName(p.language, in), ""};
    String name = lang[0].isEmpty() ? (p.base().isEmpty() && p.keywords.isEmpty() ? "" : "Unknown language") : lang[0];
    ArrayList<String> details = new ArrayList<>();
    if (!p.script.isEmpty() && !lang[1].equals("s")) details.add(scriptName(p.script));
    if (!p.country.isEmpty() && !lang[1].equals("r")) details.add(countryName(p.country, in));
    if (!p.variant.isEmpty()) for (String v : p.variant.split("_")) details.add(variantName(v));
    for (Map.Entry<String, String> e : p.keywords.entrySet()) {
      String keyName = getDisplayKeyword(e.getKey(), in), valueName = keywordValueName(e.getKey(), e.getValue(), in);
      if (!valueName.equals(e.getValue())) details.add(valueName);
      else if (!keyName.equals(e.getKey())) details.add(keyName + ": " + valueName);
      else details.add(e.getKey() + "=" + e.getValue());
    }
    if (details.isEmpty()) return name;
    return name.isEmpty() ? String.join(", ", details) : name + " (" + String.join(", ", details) + ")";
  }

  // ---- Object
  @Override public Object clone() { return this; }
  @Override public int hashCode() { return localeID.hashCode(); }
  @Override public boolean equals(Object obj) {
    return this == obj || obj instanceof ULocale && localeID.equals(((ULocale) obj).localeID);
  }
  @Override public String toString() { return localeID; }
  @Override public int compareTo(ULocale other) {
    if (this == other) return 0;
    int cmp = getLanguage().compareTo(other.getLanguage());
    if (cmp == 0) cmp = getScript().compareTo(other.getScript());
    if (cmp == 0) cmp = getCountry().compareTo(other.getCountry());
    if (cmp == 0) cmp = getVariant().compareTo(other.getVariant());
    if (cmp == 0) {
      Iterator<String> a = getKeywords(), b = other.getKeywords();
      if (a == null) cmp = b == null ? 0 : -1;
      else if (b == null) cmp = 1;
      else {
        while (cmp == 0 && a.hasNext()) {
          if (!b.hasNext()) { cmp = 1; break; }
          String ka = a.next(), kb = b.next();
          cmp = ka.compareTo(kb);
          if (cmp == 0) cmp = getKeywordValue(ka).compareTo(other.getKeywordValue(kb));
        }
        if (cmp == 0 && b.hasNext()) cmp = -1;
      }
    }
    return cmp < 0 ? -1 : cmp > 0 ? 1 : 0;
  }
  private Object readResolve() { return new ULocale(localeID); }

  /** Builds locales from BCP 47 parts, checking each. */
  public static final class Builder {
    private String language = "", script = "", region = "", variant = "";
    private final TreeMap<Character, String> extensions = new TreeMap<>();
    private final TreeSet<String> attributes = new TreeSet<>();
    private final TreeMap<String, String> keywords = new TreeMap<>();

    public Builder() {}
    private static IllformedLocaleException ill(String what, String value, int index) {
      return new IllformedLocaleException("Ill-formed " + what + ": " + value, index);
    }
    public Builder setLocale(ULocale locale) {
      Builder b = new Builder();
      if (locale != null) {
        b.setLanguage(locale.getLanguage()).setScript(locale.getScript()).setRegion(locale.getCountry());
        String v = locale.getVariant();
        if (v.equals("POSIX")) b.keywords.put("va", "posix");
        else b.setVariant(v);
        for (Map.Entry<String, String> e : locale.p().keywords.entrySet()) {
          String k = e.getKey();
          if (k.equals("attribute")) {
            for (String a : e.getValue().split("-")) b.addUnicodeLocaleAttribute(a);
          } else if (k.length() == 1) {
            b.setExtension(k.charAt(0), e.getValue());
          } else {
            String bk = toUnicodeLocaleKey(k), bt = toUnicodeLocaleType(k, e.getValue());
            if (bk == null || bt == null) throw ill("locale keyword", k + "=" + e.getValue(), 0);
            b.keywords.put(bk, bt.equals("yes") || bt.equals("true") ? "" : bt);
          }
        }
      }
      copy(b);
      return this;
    }
    private void copy(Builder b) {
      language = b.language; script = b.script; region = b.region; variant = b.variant;
      extensions.clear(); extensions.putAll(b.extensions);
      attributes.clear(); attributes.addAll(b.attributes);
      keywords.clear(); keywords.putAll(b.keywords);
    }
    public Builder setLanguageTag(String languageTag) {
      if (languageTag == null || languageTag.isEmpty()) return clear();
      Parsed p = fromTag(languageTag, true);
      if (p == null) throw new IllformedLocaleException("Ill-formed tag: " + languageTag, Math.max(0, sTagError));
      return setLocale(new ULocale(p));
    }
    public Builder setLanguage(String language) {
      if (language == null || language.isEmpty()) { this.language = ""; return this; }
      if (language.length() < 2 || language.length() > 8 || !alpha(language)) throw ill("language", language, 0);
      this.language = lower(language);
      return this;
    }
    public Builder setScript(String script) {
      if (script == null || script.isEmpty()) { this.script = ""; return this; }
      if (script.length() != 4 || !alpha(script)) throw ill("script", script, 0);
      this.script = title(script);
      return this;
    }
    public Builder setRegion(String region) {
      if (region == null || region.isEmpty()) { this.region = ""; return this; }
      if (!(region.length() == 2 && alpha(region) || region.length() == 3 && digits(region))) throw ill("region", region, 0);
      this.region = upper(region);
      return this;
    }
    public Builder setVariant(String variant) {
      if (variant == null || variant.isEmpty()) { this.variant = ""; return this; }
      int pos = 0;
      ArrayList<String> vs = new ArrayList<>();
      for (String v : variant.split("[-_]", -1)) {
        if (!variantSubtag(v)) throw ill("variant", variant, pos);
        vs.add(upper(v));
        pos += v.length() + 1;
      }
      this.variant = String.join("_", vs);
      return this;
    }
    public Builder setExtension(char key, String value) {
      if (!alnum(String.valueOf(key))) throw ill("extension key", String.valueOf(key), 0);
      char k = Character.toLowerCase(key);
      if (value == null || value.isEmpty()) {
        if (k == UNICODE_LOCALE_EXTENSION) { attributes.clear(); keywords.clear(); }
        else extensions.remove(k);
        return this;
      }
      String[] sub = lower(value.replace('_', '-')).split("-", -1);
      int pos = 0;
      for (String s : sub) {
        boolean ok = alnum(s) && s.length() <= 8 && (k == PRIVATE_USE_EXTENSION ? s.length() >= 1 : s.length() >= 2);
        if (!ok) throw ill("extension value", value, pos);
        pos += s.length() + 1;
      }
      if (k == UNICODE_LOCALE_EXTENSION) {
        attributes.clear();
        keywords.clear();
        int j = 0;
        while (j < sub.length && sub[j].length() >= 3) attributes.add(sub[j++]);
        while (j < sub.length) {
          String key2 = sub[j++];
          if (key2.length() != 2) throw ill("Unicode locale key", key2, 0);
          ArrayList<String> type = new ArrayList<>();
          while (j < sub.length && sub[j].length() >= 3) type.add(sub[j++]);
          if (!keywords.containsKey(key2)) keywords.put(key2, String.join("-", type));
        }
      } else {
        extensions.put(k, String.join("-", sub));
      }
      return this;
    }
    public Builder setUnicodeLocaleKeyword(String key, String type) {
      if (key == null) throw new NullPointerException("key");
      if (key.length() != 2 || !alnum(key)) throw ill("Unicode locale keyword key", key, 0);
      String k = lower(key);
      if (type == null) { keywords.remove(k); return this; }
      if (!type.isEmpty() && !isTypeSyntax(type)) throw ill("Unicode locale keyword type", type, 0);
      keywords.put(k, lower(type.replace('_', '-')));
      return this;
    }
    public Builder addUnicodeLocaleAttribute(String attribute) {
      if (attribute == null) throw new NullPointerException("attribute");
      if (attribute.length() < 3 || attribute.length() > 8 || !alnum(attribute)) throw ill("Unicode locale attribute", attribute, 0);
      attributes.add(lower(attribute));
      return this;
    }
    public Builder removeUnicodeLocaleAttribute(String attribute) {
      if (attribute == null) throw new NullPointerException("attribute");
      if (attribute.length() < 3 || attribute.length() > 8 || !alnum(attribute)) throw ill("Unicode locale attribute", attribute, 0);
      attributes.remove(lower(attribute));
      return this;
    }
    public Builder clear() {
      language = script = region = variant = "";
      clearExtensions();
      return this;
    }
    public Builder clearExtensions() {
      extensions.clear();
      attributes.clear();
      keywords.clear();
      return this;
    }
    public ULocale build() {
      Parsed p = new Parsed();
      p.language = language;
      p.script = script;
      p.country = region;
      p.variant = variant;
      ArrayList<String> u = new ArrayList<>(attributes);
      for (Map.Entry<String, String> e : keywords.entrySet()) {
        u.add(e.getKey());
        if (!e.getValue().isEmpty()) u.add(e.getValue());
      }
      if (!u.isEmpty()) unicodeToKeywords(Arrays.asList(String.join("-", u).split("-")), p);
      for (Map.Entry<Character, String> e : extensions.entrySet()) {
        String v = e.getValue();
        if (e.getKey() == PRIVATE_USE_EXTENSION) {
          int lv = v.indexOf("lvariant-");
          if (lv == 0 || lv > 0 && v.charAt(lv - 1) == '-') {
            String vs = upper(v.substring(lv + 9)).replace('-', '_');
            p.variant = p.variant.isEmpty() ? vs : p.variant + "_" + vs;
            v = lv == 0 ? "" : v.substring(0, lv - 1);
          }
          if (v.isEmpty()) continue;
        }
        p.keywords.put(String.valueOf(e.getKey()), v);
      }
      return new ULocale(p);
    }
  }
}
