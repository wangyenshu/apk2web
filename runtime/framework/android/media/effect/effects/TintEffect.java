// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/TintEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/TintFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;
import android.graphics.Color;

/** @hide */
public class TintEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform vec3 tint;\n"
      + "uniform vec3 color_ratio;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  float avg_color = dot(color_ratio, color.rgb);\n"
      + "  vec3 new_color = min(0.8 * avg_color + 0.2 * tint, 1.0);\n"
      + "  gl_FragColor = vec4(new_color.rgb, color.a);\n"
      + "}\n";
  private int mTint = 0xFF0000FF;

  public TintEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if ("tint".equals(key)) { mTint = intValue(key, value); return true; }
    return tileSize(key, value);
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    shader(SHADER).set("color_ratio", 0.21f, 0.71f, 0.07f)
        .set("tint", Color.red(mTint) / 255f, Color.green(mTint) / 255f, Color.blue(mTint) / 255f)
        .draw(new int[] {input}, output, ow, oh);
  }
}
