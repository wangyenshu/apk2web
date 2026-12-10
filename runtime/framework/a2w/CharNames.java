package a2w;

import java.util.HashMap;

/**
 * Unicode character names as ICU gives them (UCharacter's name methods, Character.getName): the names and correction
 * aliases of a2w.UnicodeNames, the ranges named PREFIX-<hex>, and the Hangul syllables. Tables are decoded on first
 * use; the reverse maps only when a name is looked up. Not part of the API.
 */
public final class CharNames {
  private CharNames() {}

  private static String[] words;
  private static String names;
  private static int[] cps, starts;
  private static int[] aliasCps;
  private static String[] aliasNames;
  private static HashMap<String, Integer> byName, byAlias, hangulByName;

  private static final String[] JAMO_L = {"G", "GG", "N", "D", "DD", "R", "M", "B", "BB", "S", "SS", "", "J", "JJ", "C", "K", "T", "P", "H"};
  private static final String[] JAMO_V = {"A", "AE", "YA", "YAE", "EO", "E", "YEO", "YE", "O", "WA", "WAE", "OE", "YO", "U", "WEO", "WE", "WI",
      "YU", "EU", "YI", "I"};
  private static final String[] JAMO_T = {"", "G", "GG", "GS", "N", "NJ", "NH", "D", "L", "LG", "LM", "LB", "LS", "LT", "LP", "LH", "M", "B",
      "BS", "S", "SS", "NG", "J", "C", "K", "T", "P", "H"};

  /** ICU's general category names for extended names, by ICU category, then noncharacter, lead and trail surrogate */
  private static final String[] TYPE_NAMES = {"unassigned", "uppercase letter", "lowercase letter", "titlecase letter", "modifier letter",
      "other letter", "non spacing mark", "enclosing mark", "combining spacing mark", "decimal digit number", "letter number", "other number",
      "space separator", "line separator", "paragraph separator", "control", "format", "private use area", "surrogate", "dash punctuation",
      "start punctuation", "end punctuation", "connector punctuation", "other punctuation", "math symbol", "currency symbol", "modifier symbol",
      "other symbol", "initial punctuation", "final punctuation", "noncharacter", "lead surrogate", "trail surrogate"};

  private static String join(String[] parts) {
    StringBuilder sb = new StringBuilder();
    for (String p : parts) sb.append(p);
    return sb.toString();
  }

  private static synchronized void load() {
    if (words != null) return;
    String w = join(UnicodeNames.WORDS);
    java.util.ArrayList<String> ws = new java.util.ArrayList<>();
    for (int i = 0, j; i <= w.length(); i = j + 1) {
      j = w.indexOf(' ', i);
      if (j < 0) j = w.length();
      ws.add(w.substring(i, j));
    }
    String n = join(UnicodeNames.NAMES), d = join(UnicodeNames.NAMED);
    int count = 0;
    for (int i = 0; i < n.length(); i++) if (n.charAt(i) == ' ') count++;
    int[] c = new int[count], s = new int[count + 1];
    for (int i = 0, k = 0, cp = -1; k < count; k++) {
      char x = d.charAt(i++);
      if (x == 0xFFFF) { cp = d.charAt(i) << 16 | d.charAt(i + 1); i += 2; } else cp += x;
      c[k] = cp;
    }
    for (int i = 0, k = 0; i < n.length(); i++) if (n.charAt(i) == ' ') s[++k] = i + 1;
    String a = join(UnicodeNames.ALIASES);
    java.util.ArrayList<Integer> ac = new java.util.ArrayList<>();
    java.util.ArrayList<String> an = new java.util.ArrayList<>();
    String[] wa = ws.toArray(new String[0]);
    for (int i = 0; i < a.length(); ) {
      ac.add(a.charAt(i) << 16 | a.charAt(i + 1));
      int e = a.indexOf(' ', i + 2);
      an.add(decode(wa, a, i + 2, e));
      i = e + 1;
    }
    aliasCps = new int[ac.size()];
    for (int i = 0; i < aliasCps.length; i++) aliasCps[i] = ac.get(i);
    aliasNames = an.toArray(new String[0]);
    cps = c;
    starts = s;
    names = n;
    words = wa;
  }

  private static String decode(String[] ws, String s, int from, int to) {
    StringBuilder sb = new StringBuilder();
    for (int i = from; i < to; i++) {
      if (i > from) sb.append(' ');
      sb.append(ws[s.charAt(i) - 0x21]);
    }
    return sb.toString();
  }

  private static String hex(int cp) {
    String h = Integer.toHexString(cp).toUpperCase(java.util.Locale.ROOT);
    while (h.length() < 4) h = "0" + h;
    return h;
  }

  private static int range(int cp) {
    int[][] r = UnicodeNames.RANGES;
    for (int i = 0; i < r.length; i++) if (cp >= r[i][0] && cp < r[i][1]) return i;
    return -1;
  }

  /** the character's name (ICU's U_UNICODE_CHAR_NAME), or null */
  public static String name(int cp) {
    if (cp < 0 || cp > 0x10FFFF) return null;
    if (cp >= UnicodeNames.HANGUL_START && cp < UnicodeNames.HANGUL_END) {
      int s = cp - UnicodeNames.HANGUL_START;
      return "HANGUL SYLLABLE " + JAMO_L[s / (21 * 28)] + JAMO_V[s % (21 * 28) / 28] + JAMO_T[s % 28];
    }
    int r = range(cp);
    if (r >= 0) return UnicodeNames.RANGE_PREFIXES[r] + hex(cp);
    load();
    int k = java.util.Arrays.binarySearch(cps, cp);
    return k < 0 ? null : decode(words, names, starts[k], starts[k + 1] - 1);
  }

  /** the character's correction alias (ICU's U_CHAR_NAME_ALIAS), or null */
  public static String alias(int cp) {
    load();
    int k = java.util.Arrays.binarySearch(aliasCps, cp);
    return k < 0 ? null : aliasNames[k];
  }

  /** ICU's extended name type: the general category, or noncharacter, lead or trail surrogate */
  private static int type(int cp) {
    if ((cp & 0xFFFE) == 0xFFFE || (cp >= 0xFDD0 && cp <= 0xFDEF)) return 30;
    int t = android.icu.lang.UCharacter.getType(cp);
    if (t == 18) return cp <= 0xDBFF ? 31 : 32;
    return t;
  }

  /** the name, else &lt;type-XXXX&gt; (ICU's U_EXTENDED_CHAR_NAME) */
  public static String extendedName(int cp) {
    String n = name(cp);
    return n != null ? n : "<" + TYPE_NAMES[type(cp)] + "-" + hex(cp) + ">";
  }

  private static synchronized void loadReverse() {
    if (byName != null) return;
    load();
    HashMap<String, Integer> m = new HashMap<>(cps.length * 2);
    for (int k = 0; k < cps.length; k++) m.put(decode(words, names, starts[k], starts[k + 1] - 1), cps[k]);
    HashMap<String, Integer> a = new HashMap<>();
    for (int k = 0; k < aliasCps.length; k++) a.put(aliasNames[k], aliasCps[k]);
    HashMap<String, Integer> h = new HashMap<>(11172 * 2);
    for (int cp = UnicodeNames.HANGUL_START; cp < UnicodeNames.HANGUL_END; cp++) h.put(name(cp), cp);
    hangulByName = h;
    byAlias = a;
    byName = m;
  }

  private static int fromRange(String upper) {
    int[][] r = UnicodeNames.RANGES;
    for (int i = 0; i < r.length; i++) {
      String p = UnicodeNames.RANGE_PREFIXES[i];
      if (!upper.startsWith(p) || upper.length() == p.length()) continue;
      String digits = upper.substring(p.length());
      int cp;
      if (r[i][2] != 0) {   // ICU parses the digits
        if (digits.length() > 8) continue;
        cp = 0;
        boolean ok = true;
        for (int k = 0; k < digits.length(); k++) {
          int v = Character.digit(digits.charAt(k), 16);
          if (v < 0) { ok = false; break; }
          cp = cp * 16 + v;
        }
        if (!ok) continue;
      } else {
        try {
          cp = Integer.parseInt(digits, 16);
        } catch (NumberFormatException e) {
          continue;
        }
        if (!digits.equals(hex(cp))) continue;
      }
      if (cp >= r[i][0] && cp < r[i][1]) return cp;
    }
    return -1;
  }

  /** the code point named name (any case; ICU's U_UNICODE_CHAR_NAME), or -1 */
  public static int fromName(String name) {
    if (name == null || name.isEmpty() || name.charAt(0) == '<') return -1;
    String u = name.toUpperCase(java.util.Locale.ENGLISH);
    int cp = fromRange(u);
    if (cp >= 0) return cp;
    loadReverse();
    Integer v = u.startsWith("HANGUL SYLLABLE ") ? hangulByName.get(u) : null;
    if (v == null) v = byName.get(u);
    return v == null ? -1 : v;
  }

  /** the code point whose correction alias is name (any case), or -1 */
  public static int fromAlias(String name) {
    if (name == null || name.isEmpty()) return -1;
    loadReverse();
    Integer v = byAlias.get(name.toUpperCase(java.util.Locale.ENGLISH));
    return v == null ? -1 : v;
  }

  /** a name, a correction alias or an extended &lt;type-XXXX&gt; name (ICU's U_EXTENDED_CHAR_NAME), or -1 */
  public static int fromExtendedName(String name) {
    if (name == null || name.isEmpty()) return -1;
    if (name.charAt(0) == '<') {
      String l = name.toLowerCase(java.util.Locale.ENGLISH);
      int end = l.length() - 1;
      if (l.charAt(end) != '>') return -1;
      int dash = l.lastIndexOf('-');
      if (dash < 0) return -1;
      int len = end - dash - 1;
      if (len < 1 || len > 8) return -1;
      int cp;
      try {
        cp = Integer.parseInt(l.substring(dash + 1, end), 16);
      } catch (NumberFormatException e) {
        return -1;
      }
      if (cp < 0 || cp > 0x10FFFF) return -1;
      String type = l.substring(1, dash);
      for (int i = 0; i < TYPE_NAMES.length; i++) if (TYPE_NAMES[i].equals(type)) return type(cp) == i ? cp : -1;
      return -1;
    }
    int cp = fromName(name);
    return cp >= 0 ? cp : fromAlias(name);
  }

  private static int maxLength = -1;

  /** the length of the longest character name (ICU's UCharacterName.getMaxCharNameLength) */
  public static synchronized int maxNameLength() {
    if (maxLength < 0) {
      load();
      int m = 0;
      for (int k = 0; k < cps.length; k++) m = Math.max(m, decode(words, names, starts[k], starts[k + 1] - 1).length());
      for (String alias : aliasNames) m = Math.max(m, alias.length());
      m = Math.max(m, "HANGUL SYLLABLE ".length() + longest(JAMO_L) + longest(JAMO_V) + longest(JAMO_T));
      for (int i = 0; i < UnicodeNames.RANGES.length; i++)
        m = Math.max(m, UnicodeNames.RANGE_PREFIXES[i].length() + hex(UnicodeNames.RANGES[i][1] - 1).length());
      maxLength = m;
    }
    return maxLength;
  }

  private static int longest(String[] a) {
    int m = 0;
    for (String s : a) m = Math.max(m, s.length());
    return m;
  }

  /** adds the characters names are written with (ICU's UCharacterName.getCharNameCharacters) */
  public static void addNameCharacters(android.icu.text.UnicodeSet set) {
    set.add(' ').add('-').add('0', '9').add('A', 'Z');
  }

  /** the first code point at or after from, below limit, that has a name; or -1 */
  public static int nextNamed(int from, int limit) {
    if (from >= limit) return -1;
    load();
    int best = -1;
    int k = java.util.Arrays.binarySearch(cps, from);
    if (k < 0) k = -k - 1;
    if (k < cps.length && cps[k] < limit) best = cps[k];
    int[][] r = UnicodeNames.RANGES;
    for (int[] x : r) {
      int c = Math.max(x[0], from);
      if (c < x[1] && c < limit && (best < 0 || c < best)) best = c;
    }
    int h = Math.max(UnicodeNames.HANGUL_START, from);
    if (h < UnicodeNames.HANGUL_END && h < limit && (best < 0 || h < best)) best = h;
    return best;
  }

  /** UCharacter's name iterators: every named code point, or (extended) every code point */
  public static final class Iterator implements android.icu.util.ValueIterator {
    private final boolean extended;
    private int start, limit = 0x110000, current;
    public Iterator(boolean extended) { this.extended = extended; }
    @Override public boolean next(android.icu.util.ValueIterator.Element element) {
      if (current >= limit) return false;
      int cp = extended ? current : nextNamed(current, limit);
      if (cp < 0) { current = limit; return false; }
      element.integer = cp;
      element.value = extended ? extendedName(cp) : name(cp);
      current = cp + 1;
      return true;
    }
    @Override public void reset() { current = start; }
    @Override public void setRange(int start, int limit) {
      if (start >= limit) throw new IllegalArgumentException("start or limit has to be valid Unicode codepoints and start < limit");
      this.start = Math.max(start, 0);
      this.limit = Math.min(limit, 0x110000);
      current = this.start;
    }
  }
}
