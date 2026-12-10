// From the Android SDK's declaration (tools/genapi.sh), moved here so the runtime can create it as a system service.
package android.os;

public abstract class VibratorManager {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public VibratorManager(a2w.Hidden hidden) { }
  public abstract void cancel();
  public abstract android.os.Vibrator getDefaultVibrator();
  public abstract android.os.Vibrator getVibrator(int p0);
  public abstract int[] getVibratorIds();
  public final void vibrate(android.os.CombinedVibration effect) { vibrate(effect, null); }
  public final void vibrate(android.os.CombinedVibration effect, android.os.VibrationAttributes attributes) {
    if (effect == null) throw new NullPointerException("effect");
    getDefaultVibrator().vibrate(effect.a2w$effect(), attributes);
  }
}
