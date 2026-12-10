// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.view;

public abstract class OrientationListener implements android.hardware.SensorListener {
  public static final int ORIENTATION_UNKNOWN = -1;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public OrientationListener(a2w.Hidden hidden) { }
  private OrientationEventListener mListener;
  public OrientationListener(android.content.Context context) { this(context, android.hardware.SensorManager.SENSOR_DELAY_NORMAL); }
  public OrientationListener(android.content.Context context, int rate) { this((a2w.Hidden) null); mListener = new OrientationEventListener(context, rate) { public void onOrientationChanged(int orientation) { OrientationListener.this.onOrientationChanged(orientation); } }; }
  public void disable() { mListener.disable(); }
  public void enable() { mListener.enable(); }
  public void onAccuracyChanged(int sensor, int accuracy) { }
  public abstract void onOrientationChanged(int p0);
  public void onSensorChanged(int sensor, float[] values) { }
}
