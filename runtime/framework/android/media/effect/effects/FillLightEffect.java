// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/FillLightEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/FillLightFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class FillLightEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform float mult;\n"
      + "uniform float igamma;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main()\n"
      + "{\n"
      + "  const vec3 color_weights = vec3(0.25, 0.5, 0.25);\n"
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  float lightmask = dot(color.rgb, color_weights);\n"
      + "  float backmask = (1.0 - lightmask);\n"
      + "  vec3 ones = vec3(1.0, 1.0, 1.0);\n"
      + "  vec3 diff = pow(mult * color.rgb, igamma * ones) - color.rgb;\n"
      + "  diff = min(diff, 1.0);\n"
      + "  vec3 new_color = min(color.rgb + diff * backmask, 1.0);\n"
      + "  gl_FragColor = vec4(new_color, color.a);\n"
      + "}\n";
  private float mBacklight = 0f;

  public FillLightEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if ("strength".equals(key)) { mBacklight = floatValue(key, value); return true; }
    return tileSize(key, value);
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    float fadeGamma = 0.3f;
    float amt = 1.0f - mBacklight;
    float mult = 1.0f / (amt * 0.7f + 0.3f);
    float faded = fadeGamma + (1.0f - fadeGamma) * mult;
    float igamma = 1.0f / faded;
    shader(SHADER).set("mult", mult).set("igamma", igamma).draw(new int[] {input}, output, ow, oh);
  }
}
