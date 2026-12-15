// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/ContrastEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/ContrastFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class ContrastEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform float contrast;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  color -= 0.5;\n"
      + "  color *= contrast;\n"
      + "  color += 0.5;\n"
      + "  gl_FragColor = color;\n"
      + "}\n";
  // (a SimpleImageFilter's program port: the shader's uniform)
  private float mContrast = 1f;

  public ContrastEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if (!"contrast".equals(key)) return false;
    mContrast = floatValue(key, value);
    return true;
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    shader(SHADER).set("contrast", mContrast).draw(new int[] {input}, output, ow, oh);
  }
}
