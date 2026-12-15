package android.media.effect;

/** An effect applied to GL textures (AOSP's: what EffectFactory creates, and what apps may write themselves). */
public abstract class Effect {
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public Effect(a2w.Hidden hidden) { }
  public Effect() { }

  public abstract String getName();
  public abstract void apply(int inputTexId, int width, int height, int outputTexId);
  public abstract void setParameter(String parameterKey, Object value);
  /** effects report updates only when they have something to report (AOSP's default ignores the listener) */
  public void setUpdateListener(EffectUpdateListener listener) { }
  public abstract void release();
}
