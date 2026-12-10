package android.view.animation;
public class AlphaAnimation extends Animation {
  final float from, to;
  public AlphaAnimation(float from, float to) { this.from = from; this.to = to; }
  /** an <alpha> of XML: fromAlpha and toAlpha (1 by default) */
  public AlphaAnimation(android.content.Context context, android.util.AttributeSet attrs) {
    super(context, attrs);
    from = a2w$float(context, attrs, android.R.attr.fromAlpha, 1.0f);
    to = a2w$float(context, attrs, android.R.attr.toAlpha, 1.0f);
  }
  @Override protected void applyTransformation(float t, Transformation out) { out.setAlpha(from + ((to - from) * t)); }
  @Override public boolean willChangeTransformationMatrix() { return false; }
  @Override public boolean willChangeBounds() { return false; }
  @Override public boolean hasAlpha() { return true; }
}
