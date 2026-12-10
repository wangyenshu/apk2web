package android.view.animation;
public class CycleInterpolator implements Interpolator {
  final float cycles;
  public CycleInterpolator(float c) { cycles = c; }
  public CycleInterpolator(android.content.Context context, android.util.AttributeSet attrs) {
    android.content.res.TypedArray a = context.obtainStyledAttributes(attrs, new int[] {android.R.attr.cycles});
    cycles = a.getFloat(0, 1.0f);
    a.recycle();
  }
  public float getInterpolation(float t) { return (float) Math.sin(2 * cycles * Math.PI * t); }
}
