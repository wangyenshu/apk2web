// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/CropEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/CropRectFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class CropEffect extends GlEffect {
  private int mXorigin, mYorigin, mOutputWidth, mOutputHeight;

  public CropEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    switch (key) {
      case "xorigin": mXorigin = intValue(key, value); return true;
      case "yorigin": mYorigin = intValue(key, value); return true;
      case "width": mOutputWidth = intValue(key, value); return true;
      case "height": mOutputHeight = intValue(key, value); return true;
      case "tile_size": intValue(key, value); return true;
      default: return false;
    }
  }

  @Override protected int[] outputSize(int width, int height) { return new int[] {mOutputWidth, mOutputHeight}; }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    if (mCrop == null) mCrop = newShader(null);
    mCrop.setSourceRect((float) mXorigin / width, (float) mYorigin / height, (float) mOutputWidth / width, (float) mOutputHeight / height)
        .draw(new int[] {input}, output, ow, oh);
  }
  private Shader mCrop;
}
