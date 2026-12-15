// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/VignetteEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/VignetteFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class VignetteEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform float range;\n"
      + "uniform float inv_max_dist;\n"
      + "uniform float shade;\n"
      + "uniform vec2 scale;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  const float slope = 20.0;\n"
      + "  vec2 coord = v_texcoord - vec2(0.5, 0.5);\n"
      + "  float dist = length(coord * scale);\n"
      + "  float lumen = shade / (1.0 + exp((dist * inv_max_dist - range) * slope)) + (1.0 - shade);\n"
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  gl_FragColor = vec4(color.rgb * lumen, color.a);\n"
      + "}\n";
  private float mScale = 0f;

  public VignetteEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if ("scale".equals(key)) { mScale = floatValue(key, value); return true; }
    return tileSize(key, value);
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    float[] scale = aspect(width, height);
    float maxDist = ((float) Math.sqrt(scale[0] * scale[0] + scale[1] * scale[1])) * 0.5f;
    shader(SHADER).set("scale", scale).set("inv_max_dist", 1f / maxDist).set("shade", 0.85f)
        .set("range", 1.30f - (float) Math.sqrt(mScale) * 0.7f).draw(new int[] {input}, output, ow, oh);
  }
}
