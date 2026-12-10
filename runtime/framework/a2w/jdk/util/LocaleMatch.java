package a2w.jdk.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;

/**
 * java.util.Locale's language tag matching (RFC 4647): filtering (basic, section 3.3.1; extended, 3.3.2) and lookup
 * (3.4). Tags match case-insensitively and are returned as given; a range of weight 0 excludes the tags it matches.
 */
public final class LocaleMatch {
  private LocaleMatch() { }

  /** language and region subtags the IANA registry marks as the same (deprecated and preferred values) */
  private static final String[][] LANGUAGES = {{"he", "iw"}, {"id", "in"}, {"yi", "ji"}, {"jv", "jw"}, {"ro", "mo"}};
  private static final String[][] REGIONS = {{"mm", "bu"}, {"de", "dd"}, {"fr", "fx"}, {"tl", "tp"}, {"ye", "yd"}, {"cd", "zr"}};

  /** the ranges equivalent to range: its language or a region subtag replaced by its registry equivalent */
  static List<String> equivalents(String range) {
    List<String> out = new ArrayList<>();
    String[] t = range.split("-");
    for (String[] pair : LANGUAGES) {
      for (int k = 0; k < 2; k++) {
        if (!t[0].equals(pair[k])) continue;
        t[0] = pair[1 - k];
        out.add(String.join("-", t));
        t[0] = pair[k];
      }
    }
    int n = out.size();
    out.add(0, range);
    for (int i = 0; i <= n; i++) {
      String[] u = out.get(i).split("-");
      for (int j = 1; j < u.length; j++) {
        for (String[] pair : REGIONS) {
          for (int k = 0; k < 2; k++) {
            if (!u[j].equals(pair[k])) continue;
            String keep = u[j];
            u[j] = pair[1 - k];
            String e = String.join("-", u);
            if (!out.contains(e)) out.add(e);
            u[j] = keep;
          }
        }
      }
    }
    out.remove(0);
    return out;
  }

  private static boolean extended(String range) { return !range.equals("*") && range.contains("*"); }

  public static List<String> filterTags(List<Locale$LanguageRange> ranges, Collection<String> tags, Locale$FilteringMode mode) {
    List<Locale$LanguageRange> use = new ArrayList<>();
    boolean anyExtended = false;
    for (Locale$LanguageRange lr : ranges) if (extended(lr.getRange())) anyExtended = true;
    boolean ext = false;
    switch (mode) {
      case AUTOSELECT_FILTERING: ext = anyExtended; use.addAll(ranges); break;
      case EXTENDED_FILTERING: ext = true; use.addAll(ranges); break;
      case IGNORE_EXTENDED_RANGES:
        for (Locale$LanguageRange lr : ranges) if (!extended(lr.getRange())) use.add(lr);
        break;
      case MAP_EXTENDED_RANGES:
        for (Locale$LanguageRange lr : ranges) {
          String r = lr.getRange();
          if (extended(r)) {
            if (r.startsWith("*-")) r = "*";
            else r = r.replace("-*", "");
          }
          use.add(new Locale$LanguageRange(r, lr.getWeight()));
        }
        break;
      case REJECT_EXTENDED_RANGES:
        for (Locale$LanguageRange lr : ranges)
          if (extended(lr.getRange())) throw new IllegalArgumentException("An extended range \"" + lr.getRange() + "\" found in REJECT_EXTENDED_RANGES mode.");
        use.addAll(ranges);
        break;
    }
    List<String> excluding = new ArrayList<>();
    for (Locale$LanguageRange lr : use) if (lr.getWeight() == 0) excluding.add(lr.getRange());
    List<String> out = new ArrayList<>();
    List<String> lower = new ArrayList<>();
    for (Locale$LanguageRange lr : use) {
      if (lr.getWeight() == 0) continue;
      String r = lr.getRange();
      if (r.equals("*")) {
        // then every other tag not excluded
        for (String tag : tags) {
          String lt = tag.toLowerCase(Locale.ROOT);
          if (lower.contains(lt) || excluded(lt, excluding, ext)) continue;
          lower.add(lt);
          out.add(tag);
        }
        return out;
      }
      for (String tag : tags) {
        String lt = tag.toLowerCase(Locale.ROOT);
        if (!(ext ? extendedMatch(r, lt) : basicMatch(r, lt)) || lower.contains(lt) || excluded(lt, excluding, ext)) continue;
        lower.add(lt);
        out.add(tag);
      }
    }
    return out;
  }

  private static boolean excluded(String tag, List<String> excluding, boolean ext) {
    for (String r : excluding) if (ext ? extendedMatch(r, tag) : basicMatch(r, tag)) return true;
    return false;
  }

  /** the range is the tag, or a prefix of it ending at a subtag */
  static boolean basicMatch(String range, String tag) {
    if (range.equals("*")) return true;
    return tag.startsWith(range) && (tag.length() == range.length() || tag.charAt(range.length()) == '-');
  }

  /** the first subtags match ("*" matching any); each later range subtag ("*" matching nothing) is found further on
   *  in the tag, skipping tag subtags but not singletons */
  static boolean extendedMatch(String range, String tag) {
    String[] r = range.split("-"), t = tag.split("-");
    if (!r[0].equals("*") && !r[0].equals(t[0])) return false;
    int i = 1, j = 1;
    while (i < r.length) {
      if (r[i].equals("*")) { i++; continue; }
      if (j >= t.length) return false;
      if (r[i].equals(t[j])) { i++; j++; continue; }
      if (t[j].length() == 1) return false;
      j++;
    }
    return true;
  }

  public static List<Locale> filter(List<Locale$LanguageRange> ranges, Collection<Locale> locales, Locale$FilteringMode mode) {
    List<String> tags = new ArrayList<>();
    for (Locale l : locales) tags.add(a2w.jdk.Compat.Locale_toLanguageTag(l));
    List<Locale> out = new ArrayList<>();
    for (String t : filterTags(ranges, tags, mode)) out.add(a2w.jdk.Compat.Locale_forLanguageTag(t));
    return out;
  }

  /** the best tag for the highest-priority range, the range shortened a subtag at a time ("*" is skipped) */
  public static String lookupTag(List<Locale$LanguageRange> ranges, Collection<String> tags) {
    if (ranges.isEmpty() || tags.isEmpty()) return null;
    List<String> excluding = new ArrayList<>();
    for (Locale$LanguageRange lr : ranges) if (lr.getWeight() == 0 && !lr.getRange().equals("*")) excluding.add(lr.getRange());
    for (Locale$LanguageRange lr : ranges) {
      if (lr.getWeight() == 0 || lr.getRange().equals("*")) continue;
      String r = lr.getRange();
      while (!r.isEmpty()) {
        for (String tag : tags) {
          String lt = tag.toLowerCase(Locale.ROOT);
          if (!lookupMatch(r, lt)) continue;
          boolean skip = false;
          for (String x : excluding) if (lookupMatch(x, lt)) { skip = true; break; }
          if (!skip) return tag;
        }
        r = shorten(r);
      }
    }
    return null;
  }

  private static boolean lookupMatch(String range, String tag) {
    String[] r = range.split("-"), t = tag.split("-");
    if (r.length != t.length) return false;
    for (int i = 0; i < r.length; i++) if (!r[i].equals("*") && !r[i].equals(t[i])) return false;
    return true;
  }

  /** without its last subtag, and without a singleton that would then end it */
  private static String shorten(String r) {
    int d = r.lastIndexOf('-');
    if (d < 0) return "";
    r = r.substring(0, d);
    d = r.lastIndexOf('-');
    if (d >= 0 && r.length() - d == 2 && r.charAt(d + 1) != '*') r = r.substring(0, d);
    return r;
  }

  public static Locale lookup(List<Locale$LanguageRange> ranges, Collection<Locale> locales) {
    List<String> tags = new ArrayList<>();
    for (Locale l : locales) tags.add(a2w.jdk.Compat.Locale_toLanguageTag(l));
    String t = lookupTag(ranges, tags);
    return t == null ? null : a2w.jdk.Compat.Locale_forLanguageTag(t);
  }
}
