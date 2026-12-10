package android.os;

import android.util.SparseArray;

/** Vibrations for several vibrators (API 31). The page has one vibrator: it plays the effect of the first. */
public abstract class CombinedVibration implements Parcelable {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public CombinedVibration(a2w.Hidden hidden) {}
  /** the effect the page's vibrator plays (not part of the API) */
  public abstract VibrationEffect a2w$effect();

  public static CombinedVibration createParallel(VibrationEffect effect) {
    if (effect == null) throw new NullPointerException("effect");
    return new Mono(effect);
  }
  public static ParallelCombination startParallel() { return new ParallelCombination((a2w.Hidden) null); }

  @Override public int describeContents() { return 0; }
  @Override public void writeToParcel(Parcel out, int flags) { out.writeParcelable(a2w$effect(), flags); }
  public static final Parcelable.Creator<CombinedVibration> CREATOR = new Parcelable.Creator<CombinedVibration>() {
    @Override public CombinedVibration createFromParcel(Parcel in) { return new Mono(VibrationEffect.CREATOR.createFromParcel(in)); }
    @Override public CombinedVibration[] newArray(int size) { return new CombinedVibration[size]; }
  };
  @Override public String toString() { return "CombinedVibration{" + a2w$effect() + "}"; }

  private static final class Mono extends CombinedVibration {
    private final VibrationEffect mEffect;
    Mono(VibrationEffect e) { super((a2w.Hidden) null); mEffect = e; }
    @Override public VibrationEffect a2w$effect() { return mEffect; }
    @Override public boolean equals(Object o) { return o instanceof Mono && mEffect.equals(((Mono) o).mEffect); }
    @Override public int hashCode() { return mEffect.hashCode(); }
  }

  public static final class ParallelCombination {
    private final SparseArray<VibrationEffect> mEffects = new SparseArray<>();
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public ParallelCombination(a2w.Hidden hidden) {}
    public ParallelCombination addVibrator(int vibratorId, VibrationEffect effect) {
      mEffects.put(vibratorId, effect);
      return this;
    }
    public CombinedVibration combine() {
      if (mEffects.size() == 0) throw new IllegalStateException("Combination must have at least one element to combine.");
      return new Mono(mEffects.valueAt(0));
    }
  }
}
