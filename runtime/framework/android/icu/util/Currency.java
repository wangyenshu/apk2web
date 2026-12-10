package android.icu.util;

import java.text.ParsePosition;
import java.util.ArrayList;
import java.util.Date;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import android.icu.impl.ICUCache;
import android.icu.impl.SimpleCache;
import android.icu.impl.StaticUnicodeSets;
import android.icu.impl.TextTrieMap;
import android.icu.text.CurrencyDisplayNames;
import android.icu.text.UnicodeSet;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * An ISO 4217 currency, a unit of measure ("currency" type). Codes are any three letters (as in ICU); names, symbols,
 * fraction digits and numeric codes come from the runtime's java.util.Currency data, and a region's currency from
 * java.util.Currency.getInstance(Locale).
 */
public class Currency extends MeasureUnit {
  private static final long serialVersionUID = -5839973855554750484L;
  public static final int SYMBOL_NAME = 0, LONG_NAME = 1, PLURAL_LONG_NAME = 2, NARROW_SYMBOL_NAME = 3, FORMAL_SYMBOL_NAME = 4,
      VARIANT_SYMBOL_NAME = 5;
  public enum CurrencyUsage { STANDARD, CASH }
  private static final HashMap<String, Currency> CACHE = new HashMap<>();
  /** cash rounding where it differs from the standard (CLDR currencyData): code -> increment */
  private static final String CASH_ROUNDING = "CHF=0.05,CAD=0.05,DKK=0.5,NOK=1,SEK=1,CZK=1,HUF=5,AUD=0.05,NZD=0.1,ZAR=0.1,TWD=1,"
      + "MXN=0.5,SGD=0.05,RUB=1,ARS=1,PKR=1,IDR=1000,ISK=1";

  protected Currency(String theISOCode) { super("currency", theISOCode); }
  /** for the declared subclasses' own constructors (not part of the API) */
  public Currency(a2w.Hidden hidden) { super("currency", "XXX"); }

  private static boolean isAlpha3Code(String code) {
    if (code.length() != 3) return false;
    for (int i = 0; i < 3; i++) {
      char c = code.charAt(i);
      if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z')) return false;
    }
    return true;
  }
  public static Currency getInstance(String theISOCode) {
    if (theISOCode == null) throw new NullPointerException("The input currency code is null.");
    if (!isAlpha3Code(theISOCode)) throw new IllegalArgumentException("The input currency code is not 3-letter alphabetic code.");
    String code = theISOCode.toUpperCase(Locale.ENGLISH);
    synchronized (CACHE) {
      Currency c = CACHE.get(code);
      if (c == null) CACHE.put(code, c = new Currency(code));
      return c;
    }
  }
  public static Currency getInstance(Locale locale) { return getInstance(ULocale.forLocale(locale)); }
  /** the "currency" keyword's, else the region's currency ("rg" keyword, else the country); null: none */
  public static Currency getInstance(ULocale locale) {
    String currency = locale.getKeywordValue("currency");
    if (currency != null) return getInstance(currency);
    if ("EURO".equals(locale.getVariant())) return getInstance("EUR");
    String region = locale.getKeywordValue("rg");
    region = region != null && region.length() >= 2 ? region.substring(0, 2).toUpperCase(Locale.ROOT) : locale.getCountry();
    if (region.isEmpty()) return null;
    try {
      java.util.Currency jc = java.util.Currency.getInstance(new Locale("", region));
      return jc == null ? null : getInstance(jc.getCurrencyCode());
    } catch (RuntimeException e) {
      return null;
    }
  }
  public static Currency fromJavaCurrency(java.util.Currency currency) { return getInstance(currency.getCurrencyCode()); }
  public java.util.Currency toJavaCurrency() { return java.util.Currency.getInstance(getCurrencyCode()); }
  private java.util.Currency java() {
    try { return java.util.Currency.getInstance(getCurrencyCode()); } catch (RuntimeException e) { return null; }
  }
  public static Set<Currency> getAvailableCurrencies() {
    LinkedHashSet<Currency> s = new LinkedHashSet<>();
    for (java.util.Currency c : java.util.Currency.getAvailableCurrencies()) s.add(getInstance(c.getCurrencyCode()));
    return s;
  }
  public static String[] getAvailableCurrencyCodes(ULocale loc, Date d) {
    Currency c = getInstance(loc);
    return c == null ? null : new String[] {c.getCurrencyCode()};
  }
  public static String[] getAvailableCurrencyCodes(Locale loc, Date d) { return getAvailableCurrencyCodes(ULocale.forLocale(loc), d); }
  public static Locale[] getAvailableLocales() { return Locale.getAvailableLocales(); }
  public static ULocale[] getAvailableULocales() { return ULocale.getAvailableLocales(); }
  public static String[] getKeywordValuesForLocale(String key, ULocale locale, boolean commonlyUsed) {
    if (!"currency".equals(key)) return new String[0];
    if (!commonlyUsed) {
      java.util.TreeSet<String> all = new java.util.TreeSet<>();
      for (java.util.Currency c : java.util.Currency.getAvailableCurrencies()) all.add(c.getCurrencyCode());
      return all.toArray(new String[0]);
    }
    Currency c = getInstance(locale);
    return c == null ? new String[0] : new String[] {c.getCurrencyCode()};
  }
  public static boolean isAvailable(String code, Date from, Date to) {
    if (code == null || !isAlpha3Code(code)) return false;
    if (from != null && to != null && from.after(to)) throw new IllegalArgumentException("To is before from");
    String c = code.toUpperCase(Locale.ENGLISH);
    for (java.util.Currency jc : java.util.Currency.getAvailableCurrencies()) if (jc.getCurrencyCode().equals(c)) return true;
    return false;
  }

  public String getCurrencyCode() { return getSubtype(); }
  public int getNumericCode() { java.util.Currency c = java(); return c == null ? 0 : c.getNumericCode(); }
  public int getDefaultFractionDigits() { return getDefaultFractionDigits(CurrencyUsage.STANDARD); }
  public int getDefaultFractionDigits(CurrencyUsage usage) {
    java.util.Currency c = java();
    int digits = c == null ? 2 : c.getDefaultFractionDigits();
    return digits < 0 ? 0 : digits;
  }
  public double getRoundingIncrement() { return getRoundingIncrement(CurrencyUsage.STANDARD); }
  public double getRoundingIncrement(CurrencyUsage usage) {
    if (usage == CurrencyUsage.CASH) {
      String r = a2w.LocaleTables.map(CASH_ROUNDING, false).get(getCurrencyCode());
      if (r != null) return Double.parseDouble(r);
    }
    return 0.0;
  }
  public String getSymbol() { return getSymbol(ULocale.getDefault(ULocale.Category.DISPLAY)); }
  public String getSymbol(Locale loc) { return getSymbol(ULocale.forLocale(loc)); }
  public String getSymbol(ULocale uloc) { return getName(uloc, SYMBOL_NAME, null); }
  public String getDisplayName() { return getName(Locale.getDefault(), LONG_NAME, null); }
  public String getDisplayName(Locale locale) { return getName(locale, LONG_NAME, null); }
  public String getName(Locale locale, int nameStyle, boolean[] isChoiceFormat) { return getName(ULocale.forLocale(locale), nameStyle, isChoiceFormat); }
  public String getName(ULocale locale, int nameStyle, boolean[] isChoiceFormat) {
    if (isChoiceFormat != null) isChoiceFormat[0] = false;
    // CLDR's names (ICU's curr data, android.icu.text.CurrencyDisplayNames)
    android.icu.text.CurrencyDisplayNames names = android.icu.text.CurrencyDisplayNames.getInstance(locale == null ? ULocale.getDefault() : locale);
    String code = getCurrencyCode();
    switch (nameStyle) {
      case SYMBOL_NAME: return names.getSymbol(code);
      case NARROW_SYMBOL_NAME: return names.getNarrowSymbol(code);
      case FORMAL_SYMBOL_NAME: return names.getFormalSymbol(code);
      case VARIANT_SYMBOL_NAME: return names.getVariantSymbol(code);
      case LONG_NAME: return names.getName(code);
      default: throw new IllegalArgumentException("bad name style: " + nameStyle);
    }
  }
  public String getName(Locale locale, int nameStyle, String pluralCount, boolean[] isChoiceFormat) {
    return getName(ULocale.forLocale(locale), nameStyle, pluralCount, isChoiceFormat);
  }
  public String getName(ULocale locale, int nameStyle, String pluralCount, boolean[] isChoiceFormat) {
    if (nameStyle != PLURAL_LONG_NAME) return getName(locale, nameStyle, isChoiceFormat);
    if (isChoiceFormat != null) isChoiceFormat[0] = false;
    return android.icu.text.CurrencyDisplayNames.getInstance(locale == null ? ULocale.getDefault() : locale).getPluralName(getCurrencyCode(), pluralCount);
  }
  @Override public String toString() { return getCurrencyCode(); }
  // (a2w) ICU's parsing of currency names and symbols (from android.icu.util.Currency)
  private static ICUCache<ULocale, List<TextTrieMap<CurrencyStringInfo>>> CURRENCY_NAME_CACHE = new SimpleCache<>();

    /**
     * Attempt to parse the given string as a currency, either as a
     * display name in the given locale, or as a 3-letter ISO 4217
     * code.  If multiple display names match, then the longest one is
     * selected.  If both a display name and a 3-letter ISO code
     * match, then the display name is preferred, unless it's length
     * is less than 3.
     *
     * @param locale the locale of the display names to match
     * @param text the text to parse
     * @param type parse against currency type: LONG_NAME only or not
     * @param pos input-output position; on input, the position within
     * text to match; must have 0 &lt;= pos.getIndex() &lt; text.length();
     * on output, the position after the last matched character. If
     * the parse fails, the position in unchanged upon output.
     * @return the ISO 4217 code, as a string, of the best match, or
     * null if there is no match
     *
     * @deprecated This API is ICU internal only.
     * @hide original deprecated declaration
     * @hide draft / provisional / internal are hidden on Android
     */
    @Deprecated
    public static String parse(ULocale locale, String text, int type, ParsePosition pos) {
        List<TextTrieMap<CurrencyStringInfo>> currencyTrieVec = getCurrencyTrieVec(locale);
        int maxLength = 0;
        String isoResult = null;

          // look for the names
        TextTrieMap<CurrencyStringInfo> currencyNameTrie = currencyTrieVec.get(1);
        CurrencyNameResultHandler handler = new CurrencyNameResultHandler();
        currencyNameTrie.find(text, pos.getIndex(), handler);
        isoResult = handler.getBestCurrencyISOCode();
        maxLength = handler.getBestMatchLength();

        if (type != Currency.LONG_NAME) {  // not long name only
            TextTrieMap<CurrencyStringInfo> currencySymbolTrie = currencyTrieVec.get(0);
            handler = new CurrencyNameResultHandler();
            currencySymbolTrie.find(text, pos.getIndex(), handler);
            if (handler.getBestMatchLength() > maxLength) {
                isoResult = handler.getBestCurrencyISOCode();
                maxLength = handler.getBestMatchLength();
            }
        }
        int start = pos.getIndex();
        pos.setIndex(start + maxLength);
        return isoResult;
    }

    /**
     * @deprecated This API is ICU internal only.
     * @hide draft / provisional / internal are hidden on Android
     */
    @Deprecated
    public static TextTrieMap<CurrencyStringInfo> getParsingTrie(ULocale locale, int type) {
        List<TextTrieMap<CurrencyStringInfo>> currencyTrieVec = getCurrencyTrieVec(locale);
        if (type == Currency.LONG_NAME) {
            return currencyTrieVec.get(1);
        } else {
            return currencyTrieVec.get(0);
        }
    }

    private static List<TextTrieMap<CurrencyStringInfo>> getCurrencyTrieVec(ULocale locale) {
        List<TextTrieMap<CurrencyStringInfo>> currencyTrieVec = CURRENCY_NAME_CACHE.get(locale);
        if (currencyTrieVec == null) {
            TextTrieMap<CurrencyStringInfo> currencyNameTrie =
                new TextTrieMap<>(true);
            TextTrieMap<CurrencyStringInfo> currencySymbolTrie =
                new TextTrieMap<>(false);
            currencyTrieVec = new ArrayList<>();
            currencyTrieVec.add(currencySymbolTrie);
            currencyTrieVec.add(currencyNameTrie);
            setupCurrencyTrieVec(locale, currencyTrieVec);
            CURRENCY_NAME_CACHE.put(locale, currencyTrieVec);
        }
        return currencyTrieVec;
    }

    private static void setupCurrencyTrieVec(ULocale locale,
            List<TextTrieMap<CurrencyStringInfo>> trieVec) {

        TextTrieMap<CurrencyStringInfo> symTrie = trieVec.get(0);
        TextTrieMap<CurrencyStringInfo> trie = trieVec.get(1);

        CurrencyDisplayNames names = CurrencyDisplayNames.getInstance(locale);
        for (Map.Entry<String, String> e : names.symbolMap().entrySet()) {
            String symbol = e.getKey();
            String isoCode = e.getValue();
            // Register under not just symbol, but under every equivalent symbol as well
            // e.g short width yen and long width yen.
            StaticUnicodeSets.Key key = StaticUnicodeSets.chooseCurrency(symbol);
            CurrencyStringInfo value = new CurrencyStringInfo(isoCode, symbol);
            if (key != null) {
                UnicodeSet equivalents = StaticUnicodeSets.get(key);
                // The symbol itself is included in the UnicodeSet
                for (String equivalentSymbol : equivalents) {
                    symTrie.put(equivalentSymbol, value);
                }
            } else {
                symTrie.put(symbol, value);
            }
        }
        for (Map.Entry<String, String> e : names.nameMap().entrySet()) {
            String name = e.getKey();
            String isoCode = e.getValue();
            trie.put(name, new CurrencyStringInfo(isoCode, name));
        }
    }

    /**
     * @deprecated This API is ICU internal only.
     * @hide Only a subset of ICU is exposed in Android
     * @hide draft / provisional / internal are hidden on Android
     */
    @Deprecated
    public static final class CurrencyStringInfo {
        private String isoCode;
        private String currencyString;

        /**
         * @deprecated This API is ICU internal only.
         * @hide draft / provisional / internal are hidden on Android
         */
        @Deprecated
        public CurrencyStringInfo(String isoCode, String currencyString) {
            this.isoCode = isoCode;
            this.currencyString = currencyString;
        }

        /**
         * @deprecated This API is ICU internal only.
         * @hide draft / provisional / internal are hidden on Android
         */
        @Deprecated
        public String getISOCode() {
            return isoCode;
        }

        /**
         * @deprecated This API is ICU internal only.
         * @hide draft / provisional / internal are hidden on Android
         */
        @Deprecated
        @SuppressWarnings("unused")
        public String getCurrencyString() {
            return currencyString;
        }
    }

    private static class CurrencyNameResultHandler
            implements TextTrieMap.ResultHandler<CurrencyStringInfo> {
        // The length of longest matching key
        private int bestMatchLength;
        // The currency ISO code of longest matching key
        private String bestCurrencyISOCode;

        // As the trie is traversed, handlePrefixMatch is called at each node. matchLength is the
        // length length of the key at the current node; values is the list of all the values mapped to
        // that key. matchLength increases with each call as trie is traversed.
        @Override
        public boolean handlePrefixMatch(int matchLength, Iterator<CurrencyStringInfo> values) {
            if (values.hasNext()) {
                // Since the best match criteria is only based on length of key in trie and since all the
                // values are mapped to the same key, we only need to examine the first value.
                bestCurrencyISOCode = values.next().getISOCode();
                bestMatchLength = matchLength;
            }
            return true;
        }

        public String getBestCurrencyISOCode() {
            return bestCurrencyISOCode;
        }

        public int getBestMatchLength() {
            return bestMatchLength;
        }
    }
}
