package android.location;

import android.location.provider.ProviderProperties;

/** A location provider's name and properties (LocationManager.getProvider). */
public class LocationProvider {
  public static final int OUT_OF_SERVICE = 0, TEMPORARILY_UNAVAILABLE = 1, AVAILABLE = 2;
  private final String mName;
  private final ProviderProperties mProperties;   // null for the passive provider

  /** not part of the API */
  public LocationProvider(a2w.Hidden hidden, String name, ProviderProperties properties) {
    mName = name;
    mProperties = properties;
  }
  public String getName() { return mName; }
  public boolean meetsCriteria(Criteria criteria) { return propertiesMeetCriteria(mName, mProperties, criteria); }

  /** LocationProvider.propertiesMeetCriteria: the passive provider meets none */
  static boolean propertiesMeetCriteria(String name, ProviderProperties p, Criteria c) {
    if (LocationManager.PASSIVE_PROVIDER.equals(name) || p == null) return false;
    if (c.getAccuracy() != Criteria.NO_REQUIREMENT && c.getAccuracy() < p.getAccuracy()) return false;
    if (c.getPowerRequirement() != Criteria.NO_REQUIREMENT && c.getPowerRequirement() < p.getPowerUsage()) return false;
    if (c.isAltitudeRequired() && !p.hasAltitudeSupport()) return false;
    if (c.isSpeedRequired() && !p.hasSpeedSupport()) return false;
    if (c.isBearingRequired() && !p.hasBearingSupport()) return false;
    return c.isCostAllowed() || !p.hasMonetaryCost();
  }
  public boolean requiresNetwork() { return mProperties != null && mProperties.hasNetworkRequirement(); }
  public boolean requiresSatellite() { return mProperties != null && mProperties.hasSatelliteRequirement(); }
  public boolean requiresCell() { return mProperties != null && mProperties.hasCellRequirement(); }
  public boolean hasMonetaryCost() { return mProperties != null && mProperties.hasMonetaryCost(); }
  public boolean supportsAltitude() { return mProperties != null && mProperties.hasAltitudeSupport(); }
  public boolean supportsSpeed() { return mProperties != null && mProperties.hasSpeedSupport(); }
  public boolean supportsBearing() { return mProperties != null && mProperties.hasBearingSupport(); }
  public int getPowerRequirement() { return mProperties != null ? mProperties.getPowerUsage() : ProviderProperties.POWER_USAGE_LOW; }
  public int getAccuracy() { return mProperties != null ? mProperties.getAccuracy() : ProviderProperties.ACCURACY_COARSE; }
}
