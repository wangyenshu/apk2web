// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/SaturateEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/SaturateFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class SaturateEffect extends GlEffect {
  private static final String BEN =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform float scale;\n"
      + "uniform float shift;\n"
      + "uniform vec3 weights;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  float kv = dot(color.rgb, weights) + shift;\n"
      + "  vec3 new_color = scale * color.rgb + (1.0 - scale) * kv;\n"
      + "  gl_FragColor = vec4(new_color, color.a);\n"
      + "}\n";
  private static final String HERF =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform vec3 weights;\n"
      + "uniform vec3 exponents;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  float de = dot(color.rgb, weights);\n"
      + "  float inv_de = 1.0 / de;\n"
      + "  vec3 new_color = de * pow(color.rgb * inv_de, exponents);\n"
      + "  float max_color = max(max(max(new_color.r, new_color.g), new_color.b), 1.0);\n"
      + "  gl_FragColor = vec4(new_color / max_color, color.a);\n"
      + "}\n";
  private float mScale = 0f;

  public SaturateEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if ("scale".equals(key)) { mScale = floatValue(key, value); return true; }
    return tileSize(key, value);
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    float[] weights = {2f / 8f, 5f / 8f, 1f / 8f};
    if (mScale > 0.0f) {
      shader(HERF).set("weights", weights)
          .set("exponents", (0.9f * mScale) + 1.0f, (2.1f * mScale) + 1.0f, (2.7f * mScale) + 1.0f)
          .draw(new int[] {input}, output, ow, oh);
    } else {
      shader(BEN).set("weights", weights).set("shift", 1.0f / 255.0f).set("scale", 1.0f + mScale)
          .draw(new int[] {input}, output, ow, oh);
    }
  }
}
