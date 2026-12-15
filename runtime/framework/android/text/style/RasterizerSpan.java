// From the Android SDK's declaration (tools/genapi.sh), moved here: AOSP's span (API 1-25), which sets the paint's
// rasterizer (a no-op since API 21).
package android.text.style;

public class RasterizerSpan extends android.text.style.CharacterStyle implements android.text.style.UpdateAppearance {
  private android.graphics.Rasterizer mRasterizer;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public RasterizerSpan(a2w.Hidden hidden) { super(); }
  public RasterizerSpan(android.graphics.Rasterizer r) { this((a2w.Hidden) null); mRasterizer = r; }
  public android.graphics.Rasterizer getRasterizer() { return mRasterizer; }
  @Override public void updateDrawState(android.text.TextPaint ds) { ds.setRasterizer(mRasterizer); }
}
