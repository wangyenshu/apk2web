package a2w;

import android.hardware.HardwareBuffer;
import android.hardware.Sensor;
import android.hardware.SensorAdditionalInfo;
import android.hardware.SensorDirectChannel;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorEventListener2;
import android.hardware.SensorManager;
import android.hardware.TriggerEventListener;
import android.os.Handler;
import android.os.Looper;
import android.os.MemoryFile;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * The SensorManager of the page, in the role of AOSP's SystemSensorManager: sensors made from the browser's
 * devicemotion and deviceorientation events (site/hw.js "device").
 *
 * <ul>
 * <li>Accelerometer: accelerationIncludingGravity. Linear acceleration: acceleration (else the accelerometer minus a
 * low-pass gravity estimate); gravity: their difference. Gyroscope: rotationRate in rad/s.</li>
 * <li>Game rotation vector: deviceorientation's Euler angles as a quaternion; rotation vector and geomagnetic rotation
 * vector: the absolute (compass-referenced) angles. Orientation (deprecated): azimuth, pitch and roll from the absolute
 * rotation, as the platform's orientation sensor computes them. Magnetic field: a nominal Earth field (north and
 * down) seen through the absolute rotation, so getRotationMatrix(gravity, geomagnetic) gives the compass heading.</li>
 * <li>Readings are turned into the frame of the converted app's display: the page shows the app upright whatever the
 * screen's rotation, so a device held in another orientation than the app's is rotated to the app's.</li>
 * <li>The accelerometer is always listed (as before: some apps use it without a null check); the others when the
 * page has the events (a touch device whose browser has them, or once readings arrived). No trigger, dynamic,
 * environment or direct-channel sensors.</li>
 * <li>Events go to the listener's Handler (else the main thread) at the requested period, rounded to the page's
 * event rate (about 60 Hz). Accuracy is SENSOR_STATUS_ACCURACY_HIGH (onAccuracyChanged before the first event).</li>
 * </ul>
 */
public final class SensorManagerImpl extends SensorManager {
  private static SensorManagerImpl sInstance;
  public static SensorManagerImpl get() {
    if (sInstance == null) sInstance = new SensorManagerImpl();
    return sInstance;
  }
  private SensorManagerImpl() {}

  private static final String VENDOR = "apk2web";
  private static final double D2R = Math.PI / 180;
  /** a typical Earth field at mid latitudes, in the world frame (east, north, up), microtesla */
  private static final float FIELD_NORTH = 22f, FIELD_DOWN = 42f;
  private List<Sensor> mSensors;
  private final LinkedHashMap<SensorEventListener, Queue> mQueues = new LinkedHashMap<>();
  private final LinkedHashMap<DynamicSensorCallback, Handler> mDynamicCallbacks = new LinkedHashMap<>();

  private static final class Reg {
    final Sensor sensor;
    final SensorEvent event;
    long periodNs, lastNs = Long.MIN_VALUE;
    int accuracy;   // as reported to the listener (AOSP starts at 0)
    Reg(Sensor s, long periodNs) {
      sensor = s;
      this.periodNs = periodNs;
      event = new SensorEvent(s, 0, 0, new float[Sensor.getMaxLengthValuesArray(s, targetSdk())]);
    }
  }
  private static final class Queue {
    final SensorEventListener listener;
    final Handler handler;   // null: called on the main thread as events arrive
    final LinkedHashMap<Sensor, Reg> regs = new LinkedHashMap<>();
    Queue(SensorEventListener l, Handler h) { listener = l; handler = h; }
  }
  private static int targetSdk() { int t = Res.targetSdk(); return t > 0 ? t : android.os.Build.VERSION.SDK_INT; }

  // ------------------------------------------------------------ the sensor list
  @Override protected List<Sensor> getFullSensorList() {
    if (mSensors == null) {
      int caps = Device.sensorCaps();
      ArrayList<Sensor> l = new ArrayList<>();
      add(l, Sensor.TYPE_ACCELEROMETER, "Accelerometer", 78.4532f, 0.0023942017f, 0.18f, 10000);
      if ((caps & Device.MOTION) != 0) {
        add(l, Sensor.TYPE_GYROSCOPE, "Gyroscope", 34.906586f, 0.0010652645f, 0.9f, 10000);
        add(l, Sensor.TYPE_GRAVITY, "Gravity", 19.6133f, 0.0023942017f, 1.08f, 10000);
        add(l, Sensor.TYPE_LINEAR_ACCELERATION, "Linear Acceleration", 19.6133f, 0.0023942017f, 1.08f, 10000);
      }
      if ((caps & (Device.ORIENTATION | Device.ABSOLUTE)) != 0) {
        add(l, Sensor.TYPE_GAME_ROTATION_VECTOR, "Game Rotation Vector", 1f, 5.9604645e-8f, 1.08f, 10000);
      }
      if ((caps & Device.ABSOLUTE) != 0) {
        add(l, Sensor.TYPE_MAGNETIC_FIELD, "Magnetic Field", 4912f, 0.15f, 1.1f, 20000);
        add(l, Sensor.TYPE_ROTATION_VECTOR, "Rotation Vector", 1f, 5.9604645e-8f, 1.1f, 10000);
        add(l, Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR, "Geomagnetic Rotation Vector", 1f, 5.9604645e-8f, 1.1f, 20000);
        add(l, Sensor.TYPE_ORIENTATION, "Orientation", 360f, 0.00390625f, 1.1f, 10000);
      }
      mSensors = Collections.unmodifiableList(l);
    }
    return mSensors;
  }
  private static void add(List<Sensor> l, int type, String name, float range, float resolution, float power, int minDelayUs) {
    l.add(new Sensor((Hidden) null, type, l.size() + 1, "Web " + name, VENDOR, 1, range, resolution, power, minDelayUs, 1000000));
  }
  @Override protected List<Sensor> getFullDynamicSensorList() { return Collections.emptyList(); }

  // ------------------------------------------------------------ listeners
  @Override protected boolean registerListenerImpl(SensorEventListener listener, Sensor sensor, int delayUs, Handler handler,
      int maxReportLatencyUs, int reservedFlags) {
    if (listener == null || sensor == null) {
      android.util.Log.e(TAG, "sensor or listener is null");
      return false;
    }
    if (sensor.getReportingMode() == Sensor.REPORTING_MODE_ONE_SHOT) {
      android.util.Log.e(TAG, "Trigger Sensors should use the requestTriggerSensor.");
      return false;
    }
    if (maxReportLatencyUs < 0 || delayUs < 0) {
      android.util.Log.e(TAG, "maxBatchReportLatencyUs and delayUs should be non-negative");
      return false;
    }
    if (!getFullSensorList().contains(sensor)) return false;
    Queue q = mQueues.get(listener);
    if (q == null) {
      Handler h = handler != null && handler.getLooper() != Looper.getMainLooper() ? handler : null;
      q = new Queue(listener, h);
      mQueues.put(listener, q);
    }
    long periodNs = Math.max(delayUs, sensor.getMinDelay()) * 1000L;
    Reg r = q.regs.get(sensor);
    if (r == null) q.regs.put(sensor, new Reg(sensor, periodNs));
    else r.periodNs = periodNs;   // registering again changes the rate, as on a device
    updateActive();
    return true;
  }

  @Override protected void unregisterListenerImpl(SensorEventListener listener, Sensor sensor) {
    Queue q = mQueues.get(listener);
    if (q == null) return;
    if (sensor == null) q.regs.clear();
    else q.regs.remove(sensor);
    if (q.regs.isEmpty()) mQueues.remove(listener);
    updateActive();
  }

  @Override protected boolean flushImpl(SensorEventListener listener) {
    if (listener == null) throw new IllegalArgumentException("listener cannot be null");
    Queue q = mQueues.get(listener);
    if (q == null) return false;
    // nothing is batched: the flush completes at once, one callback per sensor
    if (listener instanceof SensorEventListener2) {
      for (Sensor s : new ArrayList<>(q.regs.keySet())) {
        Runnable r = () -> ((SensorEventListener2) listener).onFlushCompleted(s);
        if (q.handler != null) q.handler.post(r);
        else ViewRoot.mainHandler().post(r);
      }
    }
    return true;
  }

  /** the kinds of page readings the registered sensors need */
  private void updateActive() {
    int mask = 0;
    for (Queue q : mQueues.values()) {
      for (Sensor s : q.regs.keySet()) mask |= need(s.getType());
    }
    Device.sensorsActivate(mask);
  }
  private static int need(int type) {
    switch (type) {
      case Sensor.TYPE_ACCELEROMETER: case Sensor.TYPE_GYROSCOPE: case Sensor.TYPE_GRAVITY: case Sensor.TYPE_LINEAR_ACCELERATION:
        return Device.MOTION;
      case Sensor.TYPE_GAME_ROTATION_VECTOR:
        return Device.ORIENTATION | Device.ABSOLUTE;
      default:
        return Device.ABSOLUTE;
    }
  }

  // ------------------------------------------------------------ readings (hw.js -> Main -> Events -> here, on the main thread)
  private long mLastMotionNs, mLastRelativeNs;
  private final float[] mGravityLp = new float[3];
  private boolean mHaveGravityLp;

  /** the rotation (degrees) from the page device's frame to the app's: the screen's rotation less the app display's */
  private static int frameDelta(int screenAngle) {
    int app = Screen.landscape() ? 90 : 0;
    return ((screenAngle - app) % 360 + 360) % 360;
  }
  /** (x, y) rotated by the multiple of 90 degrees d, counter-clockwise */
  private static void rotate(int d, float[] v) {
    float x = v[0], y = v[1];
    switch (d) {
      case 90: v[0] = -y; v[1] = x; break;
      case 180: v[0] = -x; v[1] = -y; break;
      case 270: v[0] = y; v[1] = -x; break;
      default: break;
    }
  }

  public void onMotion(double ax, double ay, double az, double lx, double ly, double lz, double rx, double ry, double rz,
      double intervalMs, double timeMs, int screenAngle) {
    long ts = (long) (timeMs * 1e6);
    long intervalNs = intervalMs > 0 ? (long) (intervalMs * 1e6) : mLastMotionNs > 0 && ts > mLastMotionNs ? ts - mLastMotionNs : 16666667L;
    double dt = mLastMotionNs > 0 && ts > mLastMotionNs ? (ts - mLastMotionNs) / 1e9 : 0.016;
    mLastMotionNs = ts;
    int d = frameDelta(screenAngle);
    if (!Double.isNaN(ax) && !Double.isNaN(ay) && !Double.isNaN(az)) {
      float[] acc = {(float) ax, (float) ay, (float) az};
      rotate(d, acc);
      dispatch(Sensor.TYPE_ACCELEROMETER, acc, ts, intervalNs);
      float[] lin, grav;
      if (!Double.isNaN(lx) && !Double.isNaN(ly) && !Double.isNaN(lz)) {
        lin = new float[] {(float) lx, (float) ly, (float) lz};
        rotate(d, lin);
        grav = new float[] {acc[0] - lin[0], acc[1] - lin[1], acc[2] - lin[2]};
      } else {
        // no separate gravity from the page: a low-pass filter with a 0.2 s time constant
        float k = mHaveGravityLp ? (float) (dt / (0.2 + dt)) : 1f;
        for (int i = 0; i < 3; i++) mGravityLp[i] += k * (acc[i] - mGravityLp[i]);
        mHaveGravityLp = true;
        grav = mGravityLp.clone();
        lin = new float[] {acc[0] - grav[0], acc[1] - grav[1], acc[2] - grav[2]};
      }
      dispatch(Sensor.TYPE_GRAVITY, grav, ts, intervalNs);
      dispatch(Sensor.TYPE_LINEAR_ACCELERATION, lin, ts, intervalNs);
    }
    if (!Double.isNaN(rx) && !Double.isNaN(ry) && !Double.isNaN(rz)) {
      float[] gyro = {(float) (rx * D2R), (float) (ry * D2R), (float) (rz * D2R)};
      rotate(d, gyro);
      dispatch(Sensor.TYPE_GYROSCOPE, gyro, ts, intervalNs);
    }
  }

  /**
   * deviceorientation's angles (degrees; alpha about z, beta about x, gamma about y, applied in that order: the
   * rotation from the device frame to east-north-up). Absolute: alpha is referenced to north.
   */
  public void onOrientation(double alpha, double beta, double gamma, boolean absolute, double headingAccuracy, double timeMs,
      int screenAngle) {
    long ts = (long) (timeMs * 1e6);
    if (!absolute) mLastRelativeNs = ts;
    double[] q = eulerToQuaternion(alpha * D2R, beta * D2R, gamma * D2R);
    // into the app's device frame: R_app = R_page * Rz(-delta)
    int d = frameDelta(screenAngle);
    if (d != 0) {
      double h = -d * D2R / 2;
      q = multiply(q, new double[] {Math.cos(h), 0, 0, Math.sin(h)});
    }
    if (q[0] < 0) for (int i = 0; i < 4; i++) q[i] = -q[i];   // the same rotation, with a non-negative scalar part
    float[] rv = {(float) q[1], (float) q[2], (float) q[3], (float) q[0], (float) headingAccuracy};
    long intervalNs = 16666667L;
    // the game rotation vector from relative angles; from absolute ones when the page sends no relative ones
    if (!absolute || ts - mLastRelativeNs > 500000000L) dispatch(Sensor.TYPE_GAME_ROTATION_VECTOR, rv, ts, intervalNs);
    if (!absolute) return;
    dispatch(Sensor.TYPE_ROTATION_VECTOR, rv, ts, intervalNs);
    dispatch(Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR, rv, ts, intervalNs);
    float[] m = new float[9];
    getRotationMatrixFromVector(m, rv);
    // the platform's orientation sensor: azimuth 0..360, pitch -180..180 (positive when the z axis moves toward
    // the y axis), roll -90..90 (positive when the x axis moves toward the z axis)
    float azimuth = (float) Math.toDegrees(Math.atan2(m[1], m[4]));
    if (azimuth < 0) azimuth += 360;
    float pitch = (float) Math.toDegrees(Math.atan2(-m[7], m[8]));
    float roll = (float) Math.toDegrees(Math.asin(Math.max(-1, Math.min(1, m[6]))));
    dispatch(Sensor.TYPE_ORIENTATION, new float[] {azimuth, pitch, roll}, ts, intervalNs);
    // the world field (0, north, -down) in device coordinates: R^T * B
    float[] b = new float[3];
    for (int i = 0; i < 3; i++) b[i] = m[3 + i] * FIELD_NORTH - m[6 + i] * FIELD_DOWN;
    dispatch(Sensor.TYPE_MAGNETIC_FIELD, b, ts, intervalNs);
  }

  /** q = qz(alpha) * qx(beta) * qy(gamma), as (w, x, y, z) */
  static double[] eulerToQuaternion(double alpha, double beta, double gamma) {
    double cx = Math.cos(beta / 2), cy = Math.cos(gamma / 2), cz = Math.cos(alpha / 2);
    double sx = Math.sin(beta / 2), sy = Math.sin(gamma / 2), sz = Math.sin(alpha / 2);
    return new double[] {cx * cy * cz - sx * sy * sz, sx * cy * cz - cx * sy * sz, cx * sy * cz + sx * cy * sz, cx * cy * sz + sx * sy * cz};
  }
  private static double[] multiply(double[] a, double[] b) {
    return new double[] {
        a[0] * b[0] - a[1] * b[1] - a[2] * b[2] - a[3] * b[3],
        a[0] * b[1] + a[1] * b[0] + a[2] * b[3] - a[3] * b[2],
        a[0] * b[2] - a[1] * b[3] + a[2] * b[0] + a[3] * b[1],
        a[0] * b[3] + a[1] * b[2] - a[2] * b[1] + a[3] * b[0]};
  }

  /** delivers a reading to the listeners of sensors of this type whose period is due */
  private void dispatch(int type, float[] values, long ts, long intervalNs) {
    if (mQueues.isEmpty()) return;
    for (Queue q : new ArrayList<>(mQueues.values())) {
      for (Reg r : new ArrayList<>(q.regs.values())) {
        if (r.sensor.getType() != type) continue;
        // due when the period has passed, within half the page's event interval (so 20 ms gets every 16.7 ms event)
        if (r.lastNs != Long.MIN_VALUE && ts - r.lastNs + intervalNs / 2 < r.periodNs) continue;
        r.lastNs = ts;
        if (q.handler == null) deliver(q, r, values, ts);
        else {
          float[] copy = values.clone();
          q.handler.post(() -> { if (mQueues.get(q.listener) == q && q.regs.get(r.sensor) == r) deliver(q, r, copy, ts); });
        }
      }
    }
  }
  private static void deliver(Queue q, Reg r, float[] values, long ts) {
    SensorEvent e = r.event;
    System.arraycopy(values, 0, e.values, 0, Math.min(values.length, e.values.length));
    e.timestamp = ts;
    e.accuracy = SENSOR_STATUS_ACCURACY_HIGH;
    e.sensor = r.sensor;
    e.firstEventAfterDiscontinuity = false;
    if (r.accuracy != e.accuracy) {
      r.accuracy = e.accuracy;
      q.listener.onAccuracyChanged(r.sensor, e.accuracy);
    }
    q.listener.onSensorChanged(e);
  }

  // ------------------------------------------------------------ what the page does not have
  @Override protected boolean requestTriggerSensorImpl(TriggerEventListener listener, Sensor sensor) {
    if (sensor == null) throw new IllegalArgumentException("sensor cannot be null");
    if (listener == null) throw new IllegalArgumentException("listener cannot be null");
    return false;   // no one-shot sensors
  }
  @Override protected boolean cancelTriggerSensorImpl(TriggerEventListener listener, Sensor sensor, boolean disable) { return false; }
  @Override protected SensorDirectChannel createDirectChannelImpl(MemoryFile memoryFile, HardwareBuffer hardwareBuffer) {
    if (memoryFile == null && hardwareBuffer == null) throw new NullPointerException("shared memory object cannot be null");
    throw new java.io.UncheckedIOException(new java.io.IOException("create direct channel failed: no sensor supports direct reports"));
  }
  @Override protected void destroyDirectChannelImpl(SensorDirectChannel channel) {}
  @Override protected int configureDirectChannelImpl(SensorDirectChannel channel, Sensor s, int rate) { return 0; }
  @Override protected void registerDynamicSensorCallbackImpl(DynamicSensorCallback callback, Handler handler) {
    if (callback == null) throw new IllegalArgumentException("callback cannot be null");
    mDynamicCallbacks.put(callback, handler);   // no sensor ever connects
  }
  @Override protected void unregisterDynamicSensorCallbackImpl(DynamicSensorCallback callback) { mDynamicCallbacks.remove(callback); }
  @Override protected boolean initDataInjectionImpl(boolean enable, int mode) { return false; }
  @Override protected boolean injectSensorDataImpl(Sensor sensor, float[] values, int accuracy, long timestamp) { return false; }
  @Override protected boolean setOperationParameterImpl(SensorAdditionalInfo parameter) { return false; }
}
