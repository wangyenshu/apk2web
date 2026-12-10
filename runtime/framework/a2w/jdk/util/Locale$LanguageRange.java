package a2w.jdk.util;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/** java.util.Locale.LanguageRange: an RFC 4647 language range with its weight (q). */
public final class Locale$LanguageRange {
  public static final double MAX_WEIGHT = 1.0d;
  public static final double MIN_WEIGHT = 0.0d;
  private final String range;
  private final double weight;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Locale$LanguageRange(a2w.Hidden hidden) { range = "*"; weight = MAX_WEIGHT; }
  public Locale$LanguageRange(String range) { this(range, MAX_WEIGHT); }
  public Locale$LanguageRange(String range, double weight) {
    if (range == null) throw new NullPointerException();
    if (!(weight >= MIN_WEIGHT && weight <= MAX_WEIGHT)) throw new IllegalArgumentException("weight=" + weight);
    range = range.toLowerCase(Locale.ROOT);
    if (!wellFormed(range)) throw new IllegalArgumentException("range=" + range);
    this.range = range;
    this.weight = weight;
  }

  /** subtags of 1 to 8 characters, the first letters only, the rest letters and digits; any of them may be "*" */
  private static boolean wellFormed(String range) {
    if (range.isEmpty() || range.endsWith("-")) return false;
    String[] subtags = range.split("-", -1);
    for (int i = 0; i < subtags.length; i++) {
      String t = subtags[i];
      if (t.isEmpty() || t.length() > 8) return false;
      if (t.equals("*")) continue;
      for (int k = 0; k < t.length(); k++) {
        char c = t.charAt(k);
        if (!(c >= 'a' && c <= 'z' || i > 0 && c >= '0' && c <= '9')) return false;
      }
    }
    return true;
  }

  public String getRange() { return range; }
  public double getWeight() { return weight; }

  /**
   * An Accept-Language style list ("en-US;q=1.0, en;q=0.8, *;q=0.5", with or without the "Accept-Language:" prefix),
   * ordered by weight (stable), without repeated ranges, and with the IANA registry's equivalents of each range at the
   * same weight right after it.
   */
  public static List<Locale$LanguageRange> parse(String ranges) {
    String s = ranges.replace(" ", "").toLowerCase(Locale.ROOT);
    if (s.startsWith("accept-language:")) s = s.substring("accept-language:".length());
    List<Locale$LanguageRange> parsed = new ArrayList<>();
    for (String item : s.split(",")) {
      int q = item.indexOf(";q=");
      String r = q < 0 ? item : item.substring(0, q);
      double w = MAX_WEIGHT;
      if (q >= 0) {
        String ws = item.substring(q + 3);
        try {
          w = Double.parseDouble(ws);
        } catch (RuntimeException e) {
          throw new IllegalArgumentException("weight=\"" + ws + "\" for language range \"" + r + "\"");
        }
        if (!(w >= MIN_WEIGHT && w <= MAX_WEIGHT))
          throw new IllegalArgumentException("weight=" + w + " for language range \"" + r + "\". It must be between " + MIN_WEIGHT + " and " + MAX_WEIGHT + ".");
      }
      parsed.add(new Locale$LanguageRange(r, w));
    }
    // a stable sort by weight, highest first
    List<Locale$LanguageRange> sorted = new ArrayList<>(parsed);
    sorted.sort((a, b) -> Double.compare(b.weight, a.weight));
    List<Locale$LanguageRange> out = new ArrayList<>();
    List<String> seen = new ArrayList<>();
    for (Locale$LanguageRange lr : sorted) {
      if (seen.contains(lr.range)) continue;
      seen.add(lr.range);
      out.add(lr);
      for (String eq : LocaleMatch.equivalents(lr.range)) {
        if (seen.contains(eq)) continue;
        seen.add(eq);
        out.add(new Locale$LanguageRange(eq, lr.weight));
      }
    }
    return out;
  }

  public static List<Locale$LanguageRange> parse(String ranges, Map<String, List<String>> map) { return mapEquivalents(parse(ranges), map); }

  /**
   * Each range whose longest matching prefix (by subtags) is a key of map is replaced by the key's equivalents (with
   * the rest of the range after them, and the same weight); a key mapped to null or an empty list drops the range.
   */
  public static List<Locale$LanguageRange> mapEquivalents(List<Locale$LanguageRange> priorityList, Map<String, List<String>> map) {
    if (priorityList.isEmpty()) return new ArrayList<>();
    if (map == null || map.isEmpty()) return new ArrayList<>(priorityList);
    Map<String, String> keys = new HashMap<>();
    for (String k : map.keySet()) keys.put(k.toLowerCase(Locale.ROOT), k);
    List<Locale$LanguageRange> out = new ArrayList<>();
    for (Locale$LanguageRange lr : priorityList) {
      String prefix = lr.range;
      boolean mapped = false;
      while (!prefix.isEmpty()) {
        if (keys.containsKey(prefix)) {
          mapped = true;
          List<String> eqs = map.get(keys.get(prefix));
          if (eqs != null)
            for (String eq : eqs) out.add(new Locale$LanguageRange(eq.toLowerCase(Locale.ROOT) + lr.range.substring(prefix.length()), lr.weight));
          break;
        }
        int dash = prefix.lastIndexOf('-');
        if (dash < 0) break;
        prefix = prefix.substring(0, dash);
      }
      if (!mapped) out.add(lr);
    }
    return out;
  }

  @Override public boolean equals(Object obj) {
    if (this == obj) return true;
    if (!(obj instanceof Locale$LanguageRange)) return false;
    Locale$LanguageRange o = (Locale$LanguageRange) obj;
    return range.equals(o.range) && Double.compare(weight, o.weight) == 0;
  }
  @Override public int hashCode() { return Objects.hash(range, weight); }
  @Override public String toString() { return weight == MAX_WEIGHT ? range : range + ";q=" + weight; }
}
