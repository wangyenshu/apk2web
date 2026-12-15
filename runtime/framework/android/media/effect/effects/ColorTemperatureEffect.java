// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/ColorTemperatureEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/ColorTemperatureFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class ColorTemperatureEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform float scale;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  vec3 new_color = color.rgb;\n"
      + "  new_color.r = color.r + color.r * ( 1.0 - color.r) * scale;\n"
      + "  new_color.b = color.b - color.b * ( 1.0 - color.b) * scale;\n"
      + "  if (scale > 0.0) { \n"
      + "    new_color.g = color.g + color.g * ( 1.0 - color.g) * scale * 0.25;\n"
      + "  }\n"
      + "  float max_value = max(new_color.r, max(new_color.g, new_color.b));\n"
      + "  if (max_value > 1.0) { \n"
      + "     new_color /= max_value;\n"
      + "  } \n"
      + "  gl_FragColor = vec4(new_color, color.a);\n"
      + "}\n";
  private float mScale = 0.5f;

  public ColorTemperatureEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if ("scale".equals(key)) { mScale = floatValue(key, value); return true; }
    return tileSize(key, value);
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    shader(SHADER).set("scale", 2.0f * mScale - 1.0f).draw(new int[] {input}, output, ow, oh);
  }
}
