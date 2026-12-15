// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/FisheyeEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/FisheyeFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class FisheyeEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform vec2 scale;\n"
      + "uniform float alpha;\n"
      + "uniform float radius2;\n"
      + "uniform float factor;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  const float m_pi_2 = 1.570963;\n"
      + "  const float min_dist = 0.01;\n"
      + "  vec2 coord = v_texcoord - vec2(0.5, 0.5);\n"
      + "  float dist = length(coord * scale);\n"
      + "  dist = max(dist, min_dist);\n"
      + "  float radian = m_pi_2 - atan(alpha * sqrt(radius2 - dist * dist), dist);\n"
      + "  float scalar = radian * factor / dist;\n"
      + "  vec2 new_coord = coord * scalar + vec2(0.5, 0.5);\n"
      + "  gl_FragColor = texture2D(tex_sampler_0, new_coord);\n"
      + "}\n";
  private float mScale = 0f;

  public FisheyeEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if ("scale".equals(key)) { mScale = floatValue(key, value); return true; }
    return tileSize(key, value);
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    final float pi = 3.14159265f;
    float[] scale = aspect(width, height);
    float alpha = mScale * 2.0f + 0.75f;
    float bound2 = 0.25f * (scale[0] * scale[0] + scale[1] * scale[1]);
    float bound = (float) Math.sqrt(bound2);
    float radius = 1.15f * bound;
    float radius2 = radius * radius;
    float maxRadian = 0.5f * pi - (float) Math.atan(alpha / bound * (float) Math.sqrt(radius2 - bound2));
    float factor = bound / maxRadian;
    shader(SHADER).set("scale", scale).set("radius2", radius2).set("factor", factor).set("alpha", alpha)
        .draw(new int[] {input}, output, ow, oh);
  }
}
