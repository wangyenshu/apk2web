// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/StraightenEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/StraightenFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class StraightenEffect extends GlEffect {
  private static final float DEGREE_TO_RADIAN = (float) Math.PI / 180.0f;
  private float mAngle = 0f, mMaxAngle = 45f;

  public StraightenEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if ("angle".equals(key)) { mAngle = floatValue(key, value); return true; }
    if ("maxAngle".equals(key)) { mMaxAngle = floatValue(key, value); return true; }
    return tileSize(key, value);
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    float cosTheta = (float) Math.cos(mAngle * DEGREE_TO_RADIAN);
    float sinTheta = (float) Math.sin(mAngle * DEGREE_TO_RADIAN);
    if (mMaxAngle <= 0) throw new RuntimeException("Max angle is out of range (0-180).");
    mMaxAngle = (mMaxAngle > 90) ? 90 : mMaxAngle;
    float[] p = {
        -cosTheta * width + sinTheta * height, -sinTheta * width - cosTheta * height,
        cosTheta * width + sinTheta * height, sinTheta * width - cosTheta * height,
        -cosTheta * width - sinTheta * height, -sinTheta * width + cosTheta * height,
        cosTheta * width - sinTheta * height, sinTheta * width + cosTheta * height};
    float maxWidth = Math.max(Math.abs(p[0]), Math.abs(p[2]));
    float maxHeight = Math.max(Math.abs(p[1]), Math.abs(p[3]));
    float scale = 0.5f * Math.min(width / maxWidth, height / maxHeight);
    for (int i = 0; i < 8; i += 2) {
      p[i] = scale * p[i] / width + 0.5f;
      p[i + 1] = scale * p[i + 1] / height + 0.5f;
    }
    if (mStraighten == null) mStraighten = newShader(null);
    mStraighten.setSourceRegion(p).draw(new int[] {input}, output, ow, oh);
  }
  private Shader mStraighten;
}
