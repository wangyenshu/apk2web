// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.os;

public class HardwarePropertiesManager {
  public static final int DEVICE_TEMPERATURE_BATTERY = 2;
  public static final int DEVICE_TEMPERATURE_CPU = 0;
  public static final int DEVICE_TEMPERATURE_GPU = 1;
  public static final int DEVICE_TEMPERATURE_SKIN = 3;
  public static final int TEMPERATURE_CURRENT = 0;
  public static final int TEMPERATURE_SHUTDOWN = 2;
  public static final int TEMPERATURE_THROTTLING = 1;
  public static final int TEMPERATURE_THROTTLING_BELOW_VR_MIN = 3;
  public static final float UNDEFINED_TEMPERATURE = -3.4028235E38f;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public HardwarePropertiesManager(a2w.Hidden hidden) { }
  public android.os.CpuUsageInfo[] getCpuUsages() { return new android.os.CpuUsageInfo[0]; }
  public float[] getDeviceTemperatures(int type, int source) { if (type < DEVICE_TEMPERATURE_CPU || type > DEVICE_TEMPERATURE_SKIN) throw new IllegalArgumentException("Unknown device temperature type " + type);
    if (source < TEMPERATURE_CURRENT || source > TEMPERATURE_THROTTLING_BELOW_VR_MIN) throw new IllegalArgumentException("Unknown device temperature source " + source);
    return new float[0]; }
  public float[] getFanSpeeds() { return new float[0]; }
}
