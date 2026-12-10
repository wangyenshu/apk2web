package android.location;

/** Receives location fixes (LocationManager). The callbacks other than onLocationChanged have defaults (API 30, 31). */
public interface LocationListener {
  void onLocationChanged(Location location);
  default void onLocationChanged(java.util.List<Location> locations) {
    for (int i = 0, n = locations.size(); i < n; i++) onLocationChanged(locations.get(i));
  }
  default void onFlushComplete(int requestCode) {}
  @Deprecated default void onStatusChanged(String provider, int status, android.os.Bundle extras) {}
  default void onProviderEnabled(String provider) {}
  default void onProviderDisabled(String provider) {}
}
