package a2w;

import android.hardware.BatteryState;
import android.hardware.HardwareBuffer;
import android.hardware.Sensor;
import android.hardware.SensorAdditionalInfo;
import android.hardware.SensorDirectChannel;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.TriggerEventListener;
import android.hardware.lights.Light;
import android.hardware.lights.LightState;
import android.hardware.lights.LightsManager;
import android.hardware.lights.LightsRequest;
import android.os.Handler;
import android.os.MemoryFile;
import android.os.Vibrator;
import android.os.VibratorManager;
import java.util.Collections;
import java.util.List;

/**
 * The services of an input device the page can't reach into: a keyboard's or a pointer's battery, lights, sensors and
 * vibrators. Each is the empty service Android gives a device that has none of them, so callers see "not present"
 * rather than null.
 */
public final class NoDeviceServices {
  private NoDeviceServices() {}

  /** a battery that isn't present: unknown status, capacity NaN */
  public static final BatteryState BATTERY = new BatteryState() {
    @Override public float getCapacity() { return Float.NaN; }
    @Override public int getStatus() { return STATUS_UNKNOWN; }
    @Override public boolean isPresent() { return false; }
  };

  /** a vibrator that isn't there: it says so and ignores vibrations */
  public static final Vibrator VIBRATOR = new Vibrator((Hidden) null, Integer.MIN_VALUE);

  public static final VibratorManager VIBRATORS = new VibratorManager((Hidden) null) {
    @Override public int[] getVibratorIds() { return new int[0]; }
    @Override public Vibrator getVibrator(int vibratorId) { return VIBRATOR; }
    @Override public Vibrator getDefaultVibrator() { return VIBRATOR; }
    @Override public void cancel() { }
  };

  public static final LightsManager LIGHTS = new LightsManager((Hidden) null) {
    @Override public List<Light> getLights() { return Collections.emptyList(); }
    @Override public LightState getLightState(Light light) {
      throw new IllegalArgumentException("Light " + light + " is not one of this device's lights");
    }
    @Override public LightsSession openSession() {
      return new LightsSession((Hidden) null) {
        @Override public void requestLights(LightsRequest request) { }
        @Override public void close() { }
      };
    }
  };

  /** a sensor manager with no sensors */
  public static final SensorManager SENSORS = new SensorManager() {
    @Override protected List<Sensor> getFullSensorList() { return Collections.emptyList(); }
    @Override protected List<Sensor> getFullDynamicSensorList() { return Collections.emptyList(); }
    @Override protected boolean registerListenerImpl(SensorEventListener listener, Sensor sensor, int delayUs, Handler handler,
        int maxReportLatencyUs, int reservedFlags) { return false; }
    @Override protected void unregisterListenerImpl(SensorEventListener listener, Sensor sensor) { }
    @Override protected boolean flushImpl(SensorEventListener listener) { return false; }
    @Override protected boolean requestTriggerSensorImpl(TriggerEventListener listener, Sensor sensor) { return false; }
    @Override protected boolean cancelTriggerSensorImpl(TriggerEventListener listener, Sensor sensor, boolean disable) { return false; }
    @Override protected SensorDirectChannel createDirectChannelImpl(MemoryFile memoryFile, HardwareBuffer hardwareBuffer) {
      throw new java.io.UncheckedIOException(new java.io.IOException("create direct channel failed: the device has no sensors"));
    }
    @Override protected void destroyDirectChannelImpl(SensorDirectChannel channel) { }
    @Override protected int configureDirectChannelImpl(SensorDirectChannel channel, Sensor s, int rate) { return 0; }
    @Override protected void registerDynamicSensorCallbackImpl(DynamicSensorCallback callback, Handler handler) { }
    @Override protected void unregisterDynamicSensorCallbackImpl(DynamicSensorCallback callback) { }
    @Override protected boolean initDataInjectionImpl(boolean enable, int mode) { return false; }
    @Override protected boolean injectSensorDataImpl(Sensor sensor, float[] values, int accuracy, long timestamp) { return false; }
    @Override protected boolean setOperationParameterImpl(SensorAdditionalInfo parameter) { return false; }
  };
}
