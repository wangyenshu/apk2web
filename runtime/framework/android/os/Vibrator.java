package android.os;

import android.media.AudioAttributes;
import java.util.Arrays;

/**
 * The page's vibrator (navigator.vibrate, on touch devices whose browser has it). Waveforms play as on/off patterns
 * (no amplitude control); a repeating waveform is played again from its repeat index until cancel(). Browsers vibrate
 * only after the user has interacted with the page.
 */
public class Vibrator {
  public static final int VIBRATION_EFFECT_SUPPORT_UNKNOWN = 0, VIBRATION_EFFECT_SUPPORT_YES = 1, VIBRATION_EFFECT_SUPPORT_NO = 2;
  private static final String TAG = "Vibrator";
  /** every vibrator is the one of the page: what plays and its repeat schedule are shared */
  private static int sGeneration;
  private static Handler sHandler;
  private final int mId;

  public Vibrator() { this(-1); }
  /** not part of the API */
  public Vibrator(a2w.Hidden hidden, int id) { this(id); }
  private Vibrator(int id) { mId = id; }

  public int getId() { return mId; }
  /** (runtime) the id of a vibrator that isn't there: an input device's, which the page doesn't reach */
  static final int NONE = Integer.MIN_VALUE;
  public boolean hasVibrator() { return mId != NONE && a2w.Device.hasVibrator(); }
  public boolean hasAmplitudeControl() { return false; }
  public float getResonantFrequency() { return Float.NaN; }
  public float getQFactor() { return Float.NaN; }
  /** predefined effects play as fallback waveforms: whether the vibrator has them is unknown */
  public int[] areEffectsSupported(int... effectIds) {
    int[] r = new int[effectIds.length];
    Arrays.fill(r, hasVibrator() ? VIBRATION_EFFECT_SUPPORT_UNKNOWN : VIBRATION_EFFECT_SUPPORT_NO);
    return r;
  }
  public final int areAllEffectsSupported(int... effectIds) {
    int all = VIBRATION_EFFECT_SUPPORT_YES;
    for (int s : areEffectsSupported(effectIds)) {
      if (s == VIBRATION_EFFECT_SUPPORT_NO) return VIBRATION_EFFECT_SUPPORT_NO;
      if (s == VIBRATION_EFFECT_SUPPORT_UNKNOWN) all = VIBRATION_EFFECT_SUPPORT_UNKNOWN;
    }
    return all;
  }
  public boolean[] arePrimitivesSupported(int... primitiveIds) { return new boolean[primitiveIds.length]; }
  public final boolean areAllPrimitivesSupported(int... primitiveIds) {
    for (boolean b : arePrimitivesSupported(primitiveIds)) if (!b) return false;
    return true;
  }
  public int[] getPrimitiveDurations(int... primitiveIds) { return new int[primitiveIds.length]; }

  @Deprecated public void vibrate(long milliseconds) { vibrate(milliseconds, (AudioAttributes) null); }
  @Deprecated public void vibrate(long milliseconds, AudioAttributes attributes) {
    try {
      vibrate(VibrationEffect.createOneShot(milliseconds, VibrationEffect.DEFAULT_AMPLITUDE), attributes);
    } catch (IllegalArgumentException iae) {
      android.util.Log.e(TAG, "Failed to create VibrationEffect", iae);
    }
  }
  @Deprecated public void vibrate(long[] pattern, int repeat) { vibrate(pattern, repeat, null); }
  @Deprecated public void vibrate(long[] pattern, int repeat, AudioAttributes attributes) {
    if (repeat < -1 || repeat >= pattern.length) {
      android.util.Log.e(TAG, "vibrate called with repeat index out of bounds (pattern.length=" + pattern.length + ", index=" + repeat + ")");
      throw new ArrayIndexOutOfBoundsException();
    }
    try {
      vibrate(VibrationEffect.createWaveform(pattern, repeat), attributes);
    } catch (IllegalArgumentException iae) {
      android.util.Log.e(TAG, "Failed to create VibrationEffect", iae);
    }
  }
  public void vibrate(VibrationEffect vibe) { vibrate(vibe, (VibrationAttributes) null); }
  public void vibrate(VibrationEffect vibe, AudioAttributes attributes) { vibrate(vibe, (VibrationAttributes) null); }
  public void vibrate(VibrationEffect vibe, VibrationAttributes attributes) {
    if (vibe == null) {
      android.util.Log.e(TAG, "Tried to vibrate with null effect.");
      return;
    }
    if (mId != NONE) play(vibe.a2w$pattern(), vibe.a2w$repeat());
  }
  public void cancel() {
    if (mId == NONE) return;
    sGeneration++;
    a2w.Device.vibrate("");
  }

  private static void play(long[] pattern, int repeat) {
    int gen = ++sGeneration;
    a2w.Device.vibrate(join(pattern, 0));
    if (repeat < 0) return;
    if (sHandler == null) sHandler = new Handler(Looper.getMainLooper());
    long first = 0, loop = 0;
    for (long v : pattern) first += v;
    for (int i = repeat; i < pattern.length; i++) loop += pattern[i];
    long loopMs = loop;
    // the loop starts with an on time when its index is odd: an empty off time keeps the page's pattern in phase
    String again = (repeat % 2 == 1 ? "0," : "") + join(pattern, repeat);
    Runnable[] next = new Runnable[1];
    next[0] = () -> {
      if (gen != sGeneration) return;
      a2w.Device.vibrate(again);
      sHandler.postDelayed(next[0], Math.max(1, loopMs));
    };
    sHandler.postDelayed(next[0], Math.max(1, first));
  }
  private static String join(long[] p, int from) {
    StringBuilder b = new StringBuilder();
    for (int i = from; i < p.length; i++) {
      if (b.length() > 0) b.append(',');
      b.append(Math.min(p[i], Integer.MAX_VALUE));
    }
    return b.toString();
  }
}
