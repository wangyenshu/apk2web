// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics;

/** (removed in API 24; hardware rendering never supported it) Drawing with it draws normally. */
public class PixelXorXfermode extends Xfermode {
  final int mOpColor;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public PixelXorXfermode(a2w.Hidden hidden) { mOpColor = 0; }
  public PixelXorXfermode(int opColor) { mOpColor = opColor; }
}
