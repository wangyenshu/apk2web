package android.provider;

/**
 * (system API) Server-pushed device configuration flags, by namespace. The page has no configuration service, so
 * no property is set: lookups give their defaults (written for the runtime).
 */
public final class DeviceConfig {
  private DeviceConfig() {}
  public static final String NAMESPACE_TETHERING = "tethering";
  public static final String NAMESPACE_CONNECTIVITY = "connectivity";
  public static final String NAMESPACE_IPSEC = "ipsec";
  /** (hidden) content capture's properties */
  public static final String NAMESPACE_CONTENT_CAPTURE = "content_capture";
  public static final String NAMESPACE_DEVICE_POLICY_MANAGER = "device_policy_manager";

  public static String getProperty(String namespace, String name) { return null; }
  public static String getString(String namespace, String name, String defaultValue) {
    String v = getProperty(namespace, name);
    return v != null ? v : defaultValue;
  }
  public static boolean getBoolean(String namespace, String name, boolean defaultValue) {
    String v = getProperty(namespace, name);
    return v != null ? Boolean.parseBoolean(v) : defaultValue;
  }
  public static int getInt(String namespace, String name, int defaultValue) {
    String v = getProperty(namespace, name);
    try { return v != null ? Integer.parseInt(v) : defaultValue; } catch (NumberFormatException e) { return defaultValue; }
  }
  public static long getLong(String namespace, String name, long defaultValue) {
    String v = getProperty(namespace, name);
    try { return v != null ? Long.parseLong(v) : defaultValue; } catch (NumberFormatException e) { return defaultValue; }
  }
  public static float getFloat(String namespace, String name, float defaultValue) {
    String v = getProperty(namespace, name);
    try { return v != null ? Float.parseFloat(v) : defaultValue; } catch (NumberFormatException e) { return defaultValue; }
  }
}
