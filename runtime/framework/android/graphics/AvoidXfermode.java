// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.graphics;

/** (removed in API 24; hardware rendering never supported it) Drawing with it draws normally. */
public class AvoidXfermode extends Xfermode {
  final int mOpColor, mTolerance;
  final Mode mMode;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AvoidXfermode(a2w.Hidden hidden) { mOpColor = 0; mTolerance = 0; mMode = Mode.AVOID; }
  public AvoidXfermode(int opColor, int tolerance, Mode mode) {
    if (tolerance < 0 || tolerance > 255) throw new IllegalArgumentException("tolerance must be 0..255");
    mOpColor = opColor;
    mTolerance = tolerance;
    mMode = mode;
  }
  public enum Mode {
    AVOID, TARGET;
  }
}
