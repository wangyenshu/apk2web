// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/FlipEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/FlipFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class FlipEffect extends GlEffect {
  private boolean mVertical = false, mHorizontal = false;

  public FlipEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if ("vertical".equals(key)) { mVertical = boolValue(key, value); return true; }
    if ("horizontal".equals(key)) { mHorizontal = boolValue(key, value); return true; }
    return tileSize(key, value);
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    float xOrigin = mHorizontal ? 1.0f : 0.0f, yOrigin = mVertical ? 1.0f : 0.0f;
    float w = mHorizontal ? -1.0f : 1.0f, h = mVertical ? -1.0f : 1.0f;
    // (the filter's identity program, with its source rectangle)
    if (mFlip == null) mFlip = newShader(null);
    mFlip.setSourceRect(xOrigin, yOrigin, w, h).draw(new int[] {input}, output, ow, oh);
  }
  private Shader mFlip;
}
