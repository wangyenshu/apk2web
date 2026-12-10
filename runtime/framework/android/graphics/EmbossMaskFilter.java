// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics;

/** (deprecated: hardware rendering doesn't support it) The light is kept; drawing ignores the filter. */
public class EmbossMaskFilter extends MaskFilter {
  final float[] mDirection;
  final float mAmbient, mSpecular, mBlurRadius;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public EmbossMaskFilter(a2w.Hidden hidden) { mDirection = new float[3]; mAmbient = 0; mSpecular = 0; mBlurRadius = 0; }
  public EmbossMaskFilter(float[] direction, float ambient, float specular, float blurRadius) {
    if (direction.length < 3) throw new ArrayIndexOutOfBoundsException();
    mDirection = java.util.Arrays.copyOf(direction, 3);
    mAmbient = ambient;
    mSpecular = specular;
    mBlurRadius = blurRadius;
  }
}
