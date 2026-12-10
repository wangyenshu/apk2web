package android.os;

import java.util.Arrays;

/**
 * A vibration: an on/off waveform (amplitudes are not reproduced: the page's vibrator has no amplitude control).
 * Predefined effects and composition primitives become short pulses, as the platform's fallbacks do on vibrators
 * without them.
 */
public abstract class VibrationEffect implements Parcelable {
  public static final int DEFAULT_AMPLITUDE = -1;
  public static final int EFFECT_CLICK = 0, EFFECT_DOUBLE_CLICK = 1, EFFECT_TICK = 2, EFFECT_HEAVY_CLICK = 5;
  private static final int MAX_AMPLITUDE = 255;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public VibrationEffect(a2w.Hidden hidden) {}

  /** the waveform as Android patterns are: off, on, off, ... milliseconds (not part of the API) */
  public abstract long[] a2w$pattern();
  /** the index in a2w$pattern() to repeat from, or -1 (not part of the API) */
  public abstract int a2w$repeat();
  /** the length in milliseconds, Long.MAX_VALUE if it repeats (not part of the API; the platform's hidden getDuration) */
  public long getDuration() {
    if (a2w$repeat() >= 0) return Long.MAX_VALUE;
    long t = 0;
    for (long v : a2w$pattern()) t += v;
    return t;
  }

  public static VibrationEffect createOneShot(long milliseconds, int amplitude) {
    if (milliseconds <= 0) throw new IllegalArgumentException("timing must be positive, got " + milliseconds);
    if (amplitude != DEFAULT_AMPLITUDE && (amplitude < 1 || amplitude > MAX_AMPLITUDE)) {
      throw new IllegalArgumentException("amplitude must either be DEFAULT_AMPLITUDE, or between 1 and 255 inclusive (amplitude=" + amplitude + ")");
    }
    return new Waveform(new long[] {0, milliseconds}, -1);
  }
  public static VibrationEffect createWaveform(long[] timings, int repeat) {
    int[] amplitudes = new int[timings.length];
    for (int i = 0; i < amplitudes.length; i++) amplitudes[i] = i % 2 == 0 ? 0 : DEFAULT_AMPLITUDE;
    return createWaveform(timings, amplitudes, repeat);
  }
  public static VibrationEffect createWaveform(long[] timings, int[] amplitudes, int repeat) {
    if (timings.length != amplitudes.length) {
      throw new IllegalArgumentException("timing and amplitude arrays must be of equal length (timings.length=" + timings.length
          + ", amplitudes.length=" + amplitudes.length + ")");
    }
    if (repeat < -1 || repeat >= timings.length) throw new IllegalArgumentException("repeat index must be within the bounds of the timings array");
    long total = 0, loop = 0;
    for (int i = 0; i < timings.length; i++) {
      if (timings[i] < 0) throw new IllegalArgumentException("timings must all be >= 0 (timings=" + Arrays.toString(timings) + ")");
      if (amplitudes[i] < DEFAULT_AMPLITUDE || amplitudes[i] > MAX_AMPLITUDE) {
        throw new IllegalArgumentException("amplitudes must all be DEFAULT_AMPLITUDE or between 0 and 255 (amplitudes=" + Arrays.toString(amplitudes) + ")");
      }
      total += timings[i];
      if (repeat >= 0 && i >= repeat) loop += timings[i];
    }
    if (total == 0) throw new IllegalArgumentException("at least one timing must be > 0");
    if (repeat >= 0 && loop == 0) throw new IllegalArgumentException("the repeated part of the waveform must have a duration");
    // off/on slots (even indexes off), merging neighbours of one state, except across the repeat start
    ArrayList p = new ArrayList();
    int repeatAt = -1;
    for (int i = 0; i < timings.length; i++) {
      boolean on = amplitudes[i] != 0;
      boolean nextOn = p.size() % 2 == 1;   // the state of a new slot
      if (i == repeat) {
        if (nextOn != on) p.add(0);
        repeatAt = p.size();
        p.add(timings[i]);
      } else if (p.size() > 0 && ((p.size() - 1) % 2 == 1) == on) {
        p.addToLast(timings[i]);
      } else {
        if (nextOn != on) p.add(0);
        p.add(timings[i]);
      }
    }
    return new Waveform(p.toArray(), repeatAt);
  }

  /** the platform's fallback waveforms for vibrators without predefined effects */
  public static VibrationEffect createPredefined(int effectId) {
    switch (effectId) {
      case EFFECT_CLICK: return new Waveform(new long[] {0, 20}, -1);
      case EFFECT_DOUBLE_CLICK: return new Waveform(new long[] {0, 30, 100, 30}, -1);
      case EFFECT_TICK: return new Waveform(new long[] {0, 10}, -1);
      case EFFECT_HEAVY_CLICK: return new Waveform(new long[] {0, 40}, -1);
      default: throw new IllegalArgumentException("Unknown prebaked effect type (value=" + effectId + ")");
    }
  }

  public static Composition startComposition() { return new Composition((a2w.Hidden) null); }

  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel dest, int flags) {
    dest.writeLongArray(a2w$pattern());
    dest.writeInt(a2w$repeat());
  }
  public static final Parcelable.Creator<VibrationEffect> CREATOR = new Parcelable.Creator<VibrationEffect>() {
    @Override public VibrationEffect createFromParcel(Parcel in) { return new Waveform(in.createLongArray(), in.readInt()); }
    @Override public VibrationEffect[] newArray(int size) { return new VibrationEffect[size]; }
  };
  @Override public boolean equals(Object o) {
    if (!(o instanceof VibrationEffect)) return false;
    VibrationEffect e = (VibrationEffect) o;
    return a2w$repeat() == e.a2w$repeat() && Arrays.equals(a2w$pattern(), e.a2w$pattern());
  }
  @Override public int hashCode() { return Arrays.hashCode(a2w$pattern()) * 31 + a2w$repeat(); }
  @Override public String toString() { return "Waveform{pattern=" + Arrays.toString(a2w$pattern()) + ", repeat=" + a2w$repeat() + "}"; }

  private static final class Waveform extends VibrationEffect {
    private final long[] mPattern;
    private final int mRepeat;
    Waveform(long[] pattern, int repeat) {
      super((a2w.Hidden) null);
      mPattern = pattern;
      mRepeat = repeat;
    }
    @Override public long[] a2w$pattern() { return mPattern.clone(); }
    @Override public int a2w$repeat() { return mRepeat; }
  }

  /** a growable long array (no boxing) */
  private static final class ArrayList {
    private long[] a = new long[8];
    private int n;
    void add(long v) { if (n == a.length) a = Arrays.copyOf(a, n * 2); a[n++] = v; }
    void addToLast(long v) { a[n - 1] += v; }
    int size() { return n; }
    long[] toArray() { return Arrays.copyOf(a, n); }
  }

  /** composition primitives, played as short pulses (scale is not reproduced) */
  public static final class Composition {
    public static final int PRIMITIVE_CLICK = 1, PRIMITIVE_THUD = 2, PRIMITIVE_SPIN = 3, PRIMITIVE_QUICK_RISE = 4, PRIMITIVE_SLOW_RISE = 5,
        PRIMITIVE_QUICK_FALL = 6, PRIMITIVE_TICK = 7, PRIMITIVE_LOW_TICK = 8;
    private final ArrayList mPattern = new ArrayList();
    private long mOff;
    private int mCount;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public Composition(a2w.Hidden hidden) {}
    static int durationOf(int primitiveId) {
      switch (primitiveId) {
        case PRIMITIVE_CLICK: return 20;
        case PRIMITIVE_THUD: return 60;
        case PRIMITIVE_SPIN: return 80;
        case PRIMITIVE_QUICK_RISE: return 40;
        case PRIMITIVE_SLOW_RISE: return 120;
        case PRIMITIVE_QUICK_FALL: return 40;
        case PRIMITIVE_TICK: return 10;
        case PRIMITIVE_LOW_TICK: return 10;
        default: return 0;
      }
    }
    public Composition addPrimitive(int primitiveId) { return addPrimitive(primitiveId, 1f, 0); }
    public Composition addPrimitive(int primitiveId, float scale) { return addPrimitive(primitiveId, scale, 0); }
    public Composition addPrimitive(int primitiveId, float scale, int delay) {
      if (primitiveId < PRIMITIVE_CLICK || primitiveId > PRIMITIVE_LOW_TICK) throw new IllegalArgumentException("primitiveId is out of range");
      if (!(scale >= 0 && scale <= 1)) throw new IllegalArgumentException("scale must be between 0 and 1");
      if (delay < 0) throw new IllegalArgumentException("delay must be non-negative");
      mPattern.add(mOff + delay);
      mPattern.add(durationOf(primitiveId));
      mOff = 0;
      mCount++;
      return this;
    }
    public VibrationEffect compose() {
      if (mCount == 0) throw new IllegalStateException("Composition must have at least one element to compose.");
      return new Waveform(mPattern.toArray(), -1);
    }
  }
}
