// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics;

/**
 * A color blended over what is drawn: as the Porter-Duff mode when the blend mode is one, else through the page
 * canvas's blend of the same name (hard light, soft light, difference, exclusion, dodge, burn, hue, saturation, color,
 * luminosity).
 */
public final class BlendModeColorFilter extends ColorFilter {
  private final int mColor;
  private final BlendMode mMode;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public BlendModeColorFilter(a2w.Hidden hidden) { mColor = 0; mMode = BlendMode.SRC_OVER; }
  public BlendModeColorFilter(int color, BlendMode mode) {
    if (mode == null) throw new IllegalArgumentException("mode must not be null");
    mColor = color;
    mMode = mode;
    pdColor = color;
    pdMode = a2w.BlendModes.toPorterDuff(mode);
    if (pdMode == null) blend = mode.name().toLowerCase(java.util.Locale.ROOT).replace('_', '-');
  }
  public int getColor() { return mColor; }
  public BlendMode getMode() { return mMode; }
  @Override public boolean equals(Object object) {
    if (this == object) return true;
    if (object == null || getClass() != object.getClass()) return false;
    BlendModeColorFilter that = (BlendModeColorFilter) object;
    return that.mMode == mMode && that.mColor == mColor;
  }
  @Override public int hashCode() { return 31 * mMode.hashCode() + mColor; }
}
