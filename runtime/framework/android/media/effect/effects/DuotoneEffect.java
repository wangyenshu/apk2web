// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/DuotoneEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/DuotoneFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;
import android.graphics.Color;

/** @hide */
public class DuotoneEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform vec3 first;\n"
      + "uniform vec3 second;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  float energy = (color.r + color.g + color.b) * 0.3333;\n"
      + "  vec3 new_color = (1.0 - energy) * first + energy * second;\n"
      + "  gl_FragColor = vec4(new_color.rgb, color.a);\n"
      + "}\n";
  private int mFirstColor = 0xFFFF0000, mSecondColor = 0xFFFFFF00;

  public DuotoneEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if ("first_color".equals(key)) { mFirstColor = intValue(key, value); return true; }
    if ("second_color".equals(key)) { mSecondColor = intValue(key, value); return true; }
    return tileSize(key, value);
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    shader(SHADER).set("first", Color.red(mFirstColor) / 255f, Color.green(mFirstColor) / 255f, Color.blue(mFirstColor) / 255f)
        .set("second", Color.red(mSecondColor) / 255f, Color.green(mSecondColor) / 255f, Color.blue(mSecondColor) / 255f)
        .draw(new int[] {input}, output, ow, oh);
  }
}
