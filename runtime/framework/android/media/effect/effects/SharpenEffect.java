// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/SharpenEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/SharpenFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class SharpenEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform float scale;\n"
      + "uniform float stepsizeX;\n"
      + "uniform float stepsizeY;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  vec3 nbr_color = vec3(0.0, 0.0, 0.0);\n"
      + "  vec2 coord;\n"
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  coord.x = v_texcoord.x - 0.5 * stepsizeX;\n"
      + "  coord.y = v_texcoord.y - stepsizeY;\n"
      + "  nbr_color += texture2D(tex_sampler_0, coord).rgb - color.rgb;\n"
      + "  coord.x = v_texcoord.x - stepsizeX;\n"
      + "  coord.y = v_texcoord.y + 0.5 * stepsizeY;\n"
      + "  nbr_color += texture2D(tex_sampler_0, coord).rgb - color.rgb;\n"
      + "  coord.x = v_texcoord.x + stepsizeX;\n"
      + "  coord.y = v_texcoord.y - 0.5 * stepsizeY;\n"
      + "  nbr_color += texture2D(tex_sampler_0, coord).rgb - color.rgb;\n"
      + "  coord.x = v_texcoord.x + stepsizeX;\n"
      + "  coord.y = v_texcoord.y + 0.5 * stepsizeY;\n"
      + "  nbr_color += texture2D(tex_sampler_0, coord).rgb - color.rgb;\n"
      + "  gl_FragColor = vec4(color.rgb - 2.0 * scale * nbr_color, color.a);\n"
      + "}\n";
  private float mScale = 0f;

  public SharpenEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if ("scale".equals(key)) { mScale = floatValue(key, value); return true; }
    return tileSize(key, value);
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    shader(SHADER).set("stepsizeX", 1.0f / width).set("stepsizeY", 1.0f / height).set("scale", mScale)
        .draw(new int[] {input}, output, ow, oh);
  }
}
