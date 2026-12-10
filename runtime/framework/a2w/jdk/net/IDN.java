package a2w.jdk.net;

import java.util.Locale;

/**
 * java.net.IDN: internationalized domain names (RFC 3490): labels with non-ASCII characters are mapped (case folded and
 * NFKC normalized) and Punycode encoded (RFC 3492) with the "xn--" prefix, and decoded back.
 */
public final class IDN {
  public static final int ALLOW_UNASSIGNED = 1;
  public static final int USE_STD3_ASCII_RULES = 2;
  private static final String ACE_PREFIX = "xn--";
  private static final int BASE = 36, TMIN = 1, TMAX = 26, SKEW = 38, DAMP = 700, INITIAL_BIAS = 72, INITIAL_N = 128;
  private IDN() {}

  public static String toASCII(String input) { return toASCII(input, 0); }
  public static String toASCII(String input, int flag) { return convert(input, flag, true); }
  public static String toUnicode(String input) { return toUnicode(input, 0); }
  public static String toUnicode(String input, int flag) { return convert(input, flag, false); }

  private static boolean isSeparator(char c) { return c == '.' || c == '。' || c == '．' || c == '｡'; }
  private static String convert(String input, int flag, boolean toAscii) {
    StringBuilder out = new StringBuilder();
    int start = 0;
    for (int i = 0; i <= input.length(); i++) {
      if (i == input.length() || isSeparator(input.charAt(i))) {
        String label = input.substring(start, i);
        boolean last = i == input.length();
        if (label.isEmpty() && toAscii && !last) throw new IllegalArgumentException("Empty label is not a legal name");
        out.append(toAscii ? labelToAscii(label, flag) : labelToUnicode(label, flag));
        if (!last) out.append('.');
        start = i + 1;
      }
    }
    return out.toString();
  }
  private static boolean isAscii(String s) {
    for (int i = 0; i < s.length(); i++) if (s.charAt(i) >= 0x80) return false;
    return true;
  }
  private static String labelToAscii(String label, int flag) {
    if (label.isEmpty()) return label;
    String dest = label;
    if (!isAscii(dest)) dest = a2w.jdk.text.Normalizer.normalize(dest.toLowerCase(Locale.ROOT), a2w.jdk.text.Normalizer.Form.NFKC);
    if ((flag & USE_STD3_ASCII_RULES) != 0) {
      for (int i = 0; i < dest.length(); i++) {
        char c = dest.charAt(i);
        if (c < 0x80 && !(Character.isLetterOrDigit(c) || c == '-')) throw new IllegalArgumentException("Contains non-LDH ASCII characters");
      }
      if (dest.startsWith("-") || dest.endsWith("-")) throw new IllegalArgumentException("Has leading or trailing hyphen");
    }
    if (!isAscii(dest)) {
      if (dest.regionMatches(true, 0, ACE_PREFIX, 0, ACE_PREFIX.length())) throw new IllegalArgumentException("The input starts with the ACE Prefix");
      dest = ACE_PREFIX + punycodeEncode(dest);
    }
    if (dest.length() > 63) throw new IllegalArgumentException("The label in the input is too long");
    return dest;
  }
  private static String labelToUnicode(String label, int flag) {
    if (!label.regionMatches(true, 0, ACE_PREFIX, 0, ACE_PREFIX.length()) || !isAscii(label)) return label;
    try {
      String decoded = punycodeDecode(label.substring(ACE_PREFIX.length()));
      // the round trip has to give the label back
      return labelToAscii(decoded, flag).equalsIgnoreCase(label) ? decoded : label;
    } catch (IllegalArgumentException e) {
      return label;
    }
  }

  // ---------------------------------------------------------------- Punycode (RFC 3492)
  private static int adapt(int delta, int numPoints, boolean first) {
    delta = first ? delta / DAMP : delta / 2;
    delta += delta / numPoints;
    int k = 0;
    while (delta > ((BASE - TMIN) * TMAX) / 2) { delta /= BASE - TMIN; k += BASE; }
    return k + (BASE - TMIN + 1) * delta / (delta + SKEW);
  }
  private static char digit(int d) { return (char) (d < 26 ? 'a' + d : '0' + d - 26); }
  private static String punycodeEncode(String input) {
    int[] cps = input.codePoints().toArray();
    StringBuilder out = new StringBuilder();
    for (int c : cps) if (c < 0x80) out.append((char) c);
    int b = out.length(), h = b;
    if (b > 0) out.append('-');
    int n = INITIAL_N, delta = 0, bias = INITIAL_BIAS;
    while (h < cps.length) {
      int m = Integer.MAX_VALUE;
      for (int c : cps) if (c >= n && c < m) m = c;
      if (m - n > (Integer.MAX_VALUE - delta) / (h + 1)) throw new IllegalArgumentException("overflow");
      delta += (m - n) * (h + 1);
      n = m;
      for (int c : cps) {
        if (c < n && ++delta == 0) throw new IllegalArgumentException("overflow");
        if (c == n) {
          int q = delta;
          for (int k = BASE; ; k += BASE) {
            int t = k <= bias ? TMIN : k >= bias + TMAX ? TMAX : k - bias;
            if (q < t) break;
            out.append(digit(t + (q - t) % (BASE - t)));
            q = (q - t) / (BASE - t);
          }
          out.append(digit(q));
          bias = adapt(delta, h + 1, h == b);
          delta = 0;
          h++;
        }
      }
      delta++;
      n++;
    }
    return out.toString();
  }
  private static String punycodeDecode(String input) {
    int n = INITIAL_N, i = 0, bias = INITIAL_BIAS;
    int b = input.lastIndexOf('-');
    java.util.ArrayList<Integer> out = new java.util.ArrayList<>();
    for (int j = 0; j < Math.max(b, 0); j++) {
      char c = input.charAt(j);
      if (c >= 0x80) throw new IllegalArgumentException("not basic");
      out.add((int) c);
    }
    for (int in = b > 0 ? b + 1 : 0; in < input.length(); ) {
      int oldi = i, w = 1;
      for (int k = BASE; ; k += BASE) {
        if (in >= input.length()) throw new IllegalArgumentException("bad input");
        char c = input.charAt(in++);
        int d = c >= '0' && c <= '9' ? c - '0' + 26 : c >= 'a' && c <= 'z' ? c - 'a' : c >= 'A' && c <= 'Z' ? c - 'A' : -1;
        if (d < 0) throw new IllegalArgumentException("bad input");
        if (d > (Integer.MAX_VALUE - i) / w) throw new IllegalArgumentException("overflow");
        i += d * w;
        int t = k <= bias ? TMIN : k >= bias + TMAX ? TMAX : k - bias;
        if (d < t) break;
        w *= BASE - t;
      }
      bias = adapt(i - oldi, out.size() + 1, oldi == 0);
      n += i / (out.size() + 1);
      i %= out.size() + 1;
      out.add(i++, n);
    }
    StringBuilder sb = new StringBuilder();
    for (int cp : out) sb.appendCodePoint(cp);
    return sb.toString();
  }
}
