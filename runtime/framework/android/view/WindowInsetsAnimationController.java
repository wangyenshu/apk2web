// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.view;

public interface WindowInsetsAnimationController {
  void finish(boolean p0);
  float getCurrentAlpha();
  float getCurrentFraction();
  android.graphics.Insets getCurrentInsets();
  android.graphics.Insets getHiddenStateInsets();
  android.graphics.Insets getShownStateInsets();
  int getTypes();
  boolean isCancelled();
  boolean isFinished();
  default boolean isReady() { return !isFinished() && !isCancelled(); }
  void setInsetsAndAlpha(android.graphics.Insets p0, float p1, float p2);
}
