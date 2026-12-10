package android.icu.text;

import android.icu.util.ULocale;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;

/**
 * A numbering system: the digits of a decimal system (latn, arab, deva ...) or an algorithmic one (roman ...), from
 * CLDR's numberingSystems (a2w.IcuData). A locale's is its "numbers" keyword's, else latn.
 */
public class NumberingSystem {
  public static final NumberingSystem LATIN = lookupInstanceByName("latn");
  private int radix = 10;
  private boolean algorithmic;
  private String desc = "0123456789", name = "latn";

  public NumberingSystem() {}
  /** for the declared subclasses' own constructors (not part of the API) */
  public NumberingSystem(a2w.Hidden hidden) {}

  public static NumberingSystem getInstance(int radix_in, boolean isAlgorithmic_in, String desc_in) {
    return getInstance(null, radix_in, isAlgorithmic_in, desc_in);
  }
  private static NumberingSystem getInstance(String name_in, int radix_in, boolean isAlgorithmic_in, String desc_in) {
    if (radix_in < 2) throw new IllegalArgumentException("Invalid radix for numbering system");
    if (!isAlgorithmic_in && (desc_in.codePointCount(0, desc_in.length()) != radix_in || !isValidDigitString(desc_in))) {
      throw new IllegalArgumentException("Invalid digit string for numbering system");
    }
    NumberingSystem ns = new NumberingSystem();
    ns.radix = radix_in;
    ns.algorithmic = isAlgorithmic_in;
    ns.desc = desc_in;
    ns.name = name_in;
    return ns;
  }
  public static NumberingSystem getInstance(Locale inLocale) { return getInstance(ULocale.forLocale(inLocale)); }
  public static NumberingSystem getInstance(ULocale locale) {
    String numbers = locale.getKeywordValue("numbers");
    if (numbers != null && !numbers.equals("default") && !numbers.equals("native") && !numbers.equals("traditional") && !numbers.equals("finance")) {
      NumberingSystem ns = getInstanceByName(numbers);
      if (ns != null) return ns;
    }
    return LATIN;
  }
  public static NumberingSystem getInstance() { return getInstance(ULocale.getDefault(ULocale.Category.FORMAT)); }
  public static NumberingSystem getInstanceByName(String name) { return lookupInstanceByName(name); }
  private static NumberingSystem lookupInstanceByName(String name) {
    String v = a2w.LocaleTables.semicolonMap(a2w.IcuData.NUMBERING_SYSTEMS).get(name);
    if (v == null) return null;
    String[] f = v.split("\\|", 3);
    return getInstance(name, Integer.parseInt(f[0]), f[1].equals("1"), f[2]);
  }
  public static String[] getAvailableNames() {
    return new TreeSet<>(a2w.LocaleTables.semicolonMap(a2w.IcuData.NUMBERING_SYSTEMS).keySet()).toArray(new String[0]);
  }
  /** no surrogates outside pairs */
  public static boolean isValidDigitString(String str) {
    int i = 0, n = str.length();
    while (i < n) {
      char c = str.charAt(i);
      if (Character.isHighSurrogate(c)) { if (i + 1 >= n || !Character.isLowSurrogate(str.charAt(i + 1))) return false; i += 2; }
      else if (Character.isLowSurrogate(c)) return false;
      else i++;
    }
    return true;
  }
  public int getRadix() { return radix; }
  public String getDescription() { return desc; }
  public String getName() { return name; }
  public boolean isAlgorithmic() { return algorithmic; }
}
