package android.location;

/**
 * The hidden android.location.CountryDetector (Context.COUNTRY_DETECTOR): the page has no network or SIM country, so
 * the country is the default locale's.
 * @hide
 */
public class CountryDetector {
  public CountryDetector() { }
  public Country detectCountry() {
    String c = java.util.Locale.getDefault().getCountry();
    return c == null || c.isEmpty() ? null : new Country(c, Country.COUNTRY_SOURCE_LOCALE);
  }
}
