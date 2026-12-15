// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/IdentityEffect.java
// (Apache License 2.0), over GlEffect.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class IdentityEffect extends GlEffect {
  public IdentityEffect(EffectContext context, String name) { super(context, name); }

  /** (AOSP's IdentityEffect takes no parameters) */
  @Override public void setParameter(String parameterKey, Object value) {
    throw new IllegalArgumentException("Identity effect does not support any parameters!");
  }
  @Override protected boolean onParameter(String key, Object value) { return false; }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    shader(null).draw(new int[] {input}, output, ow, oh);
  }
}
