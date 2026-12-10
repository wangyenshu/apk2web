package android.view.animation;
public class AnticipateInterpolator implements Interpolator {
  final float tension;
  public AnticipateInterpolator() { tension = 2; }
  public AnticipateInterpolator(float t) { tension = t; }
  public AnticipateInterpolator(android.content.Context context, android.util.AttributeSet attrs) {
    android.content.res.TypedArray a = context.obtainStyledAttributes(attrs, new int[] {android.R.attr.tension});
    tension = a.getFloat(0, 2.0f);
    a.recycle();
  }
  public float getInterpolation(float t) { return t * t * ((tension + 1) * t - tension); }
}
