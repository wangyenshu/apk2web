// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/BrightnessEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/BrightnessFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class BrightnessEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform float brightness;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  gl_FragColor = brightness * color;\n"
      + "}\n";
  // (a SimpleImageFilter's program port: the shader's uniform)
  private float mBrightness = 1f;

  public BrightnessEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if (!"brightness".equals(key)) return false;
    mBrightness = floatValue(key, value);
    return true;
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    shader(SHADER).set("brightness", mBrightness).draw(new int[] {input}, output, ow, oh);
  }
}
