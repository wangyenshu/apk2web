package android.location;

/**
 * The hidden android.location.Country: a country's ISO code and where it came from.
 * @hide
 */
public class Country {
  public static final int COUNTRY_SOURCE_NETWORK = 0;
  public static final int COUNTRY_SOURCE_LOCATION = 1;
  public static final int COUNTRY_SOURCE_SIM = 2;
  public static final int COUNTRY_SOURCE_LOCALE = 3;
  private final String countryIso;
  private final int source;

  public Country(String countryIso, int source) {
    this.countryIso = countryIso.toUpperCase(java.util.Locale.ROOT);
    this.source = source;
  }
  public final String getCountryIso() { return countryIso; }
  public final int getSource() { return source; }
}
