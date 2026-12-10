package a2w;

/** The page's vibrators: one (id 1) on a device that can vibrate (Device.hasVibrator), else none. */
public final class VibratorManagerImpl extends android.os.VibratorManager {
  private android.os.Vibrator mVibrator;
  public VibratorManagerImpl() { super((Hidden) null); }
  private android.os.Vibrator vib() { if (mVibrator == null) mVibrator = new android.os.Vibrator((Hidden) null, 1); return mVibrator; }
  @Override public int[] getVibratorIds() { return Device.hasVibrator() ? new int[] {1} : new int[0]; }
  @Override public android.os.Vibrator getVibrator(int vibratorId) { return vib(); }
  @Override public android.os.Vibrator getDefaultVibrator() { return vib(); }
  @Override public void cancel() { vib().cancel(); }
}
