// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/RotateEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/RotateFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class RotateEffect extends GlEffect {
  private int mAngle;

  public RotateEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if ("angle".equals(key)) { mAngle = intValue(key, value); return true; }
    return tileSize(key, value);
  }

  @Override protected int[] outputSize(int width, int height) {
    if (mAngle % 90 != 0) throw new RuntimeException("degree has to be multiply of 90.");
    return mAngle % 180 == 0 ? new int[] {width, height} : new int[] {height, width};
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    float sinTheta, cosTheta;
    if (mAngle % 180 == 0) {
      sinTheta = 0f;
      cosTheta = (mAngle % 360 == 0) ? 1f : -1f;
    } else {
      cosTheta = 0f;
      sinTheta = ((mAngle + 90) % 360 == 0) ? -1f : 1f;
    }
    float[] quad = {
        0.5f * (-cosTheta + sinTheta + 1f), 0.5f * (-sinTheta - cosTheta + 1f),
        0.5f * (cosTheta + sinTheta + 1f), 0.5f * (sinTheta - cosTheta + 1f),
        0.5f * (-cosTheta - sinTheta + 1f), 0.5f * (-sinTheta + cosTheta + 1f),
        0.5f * (cosTheta - sinTheta + 1f), 0.5f * (sinTheta + cosTheta + 1f)};
    if (mRotate == null) mRotate = newShader(null);
    mRotate.setClearsOutput(true).setTargetRegion(quad).draw(new int[] {input}, output, ow, oh);
  }
  private Shader mRotate;
}
