// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/LomoishEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/LomoishFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;
import java.util.Date;
import java.util.Random;

/** @hide */
public class LomoishEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform vec2 seed;\n"
      + "uniform float stepsizeX;\n"
      + "uniform float stepsizeY;\n"
      + "uniform float stepsize;\n"
      + "uniform vec2 scale;\n"
      + "uniform float inv_max_dist;\n"
      + "varying vec2 v_texcoord;\n"
      + "float rand(vec2 loc) {\n"
      + "  float theta1 = dot(loc, vec2(0.9898, 0.233));\n"
      + "  float theta2 = dot(loc, vec2(12.0, 78.0));\n"
      + "  float value = cos(theta1) * sin(theta2) + sin(theta1) * cos(theta2);\n"
      + "  float temp = mod(197.0 * value, 1.0) + value;\n"
      + "  float part1 = mod(220.0 * temp, 1.0) + temp;\n"
      + "  float part2 = value * 0.5453;\n"
      + "  float part3 = cos(theta1 + theta2) * 0.43758;\n"
      + "  return fract(part1 + part2 + part3);\n"
      + "}\n"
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
      + "  vec3 s_color = vec3(color.rgb + 0.3 * nbr_color);\n"
      + "  vec3 c_color = vec3(0.0, 0.0, 0.0);\n"
      + "  float value;\n"
      + "  if (s_color.r < 0.5) {\n"
      + "    value = s_color.r;\n"
      + "  } else {\n"
      + "    value = 1.0 - s_color.r;\n"
      + "  }\n"
      + "  float red = 4.0 * value * value * value;\n"
      + "  if (s_color.r < 0.5) {\n"
      + "    c_color.r = red;\n"
      + "  } else {\n"
      + "    c_color.r = 1.0 - red;\n"
      + "  }\n"
      + "  if (s_color.g < 0.5) {\n"
      + "    value = s_color.g;\n"
      + "  } else {\n"
      + "    value = 1.0 - s_color.g;\n"
      + "  }\n"
      + "  float green = 2.0 * value * value;\n"
      + "  if (s_color.g < 0.5) {\n"
      + "    c_color.g = green;\n"
      + "  } else {\n"
      + "    c_color.g = 1.0 - green;\n"
      + "  }\n"
      + "  c_color.b = s_color.b * 0.5 + 0.25;\n"
      + "  float dither = rand(v_texcoord + seed);\n"
      + "  vec3 xform = clamp((c_color.rgb - 0.15) * 1.53846, 0.0, 1.0);\n"
      + "  vec3 temp = clamp((color.rgb + stepsize - 0.15) * 1.53846, 0.0, 1.0);\n"
      + "  vec3 bw_color = clamp(xform + (temp - xform) * (dither - 0.5), 0.0, 1.0);\n"
      + "  coord = v_texcoord - vec2(0.5, 0.5);\n"
      + "  float dist = length(coord * scale);\n"
      + "  float lumen = 0.85 / (1.0 + exp((dist * inv_max_dist - 0.73) * 20.0)) + 0.15;\n"
      + "  gl_FragColor = vec4(bw_color * lumen, color.a);\n"
      + "}\n";
  private final Random mRandom = new Random(new Date().getTime());
  private int mWidth, mHeight;
  private final float[] mSeed = new float[2];

  public LomoishEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) { return tileSize(key, value); }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    // (a new dither seed for each new size, as the filter's initParameters picks one)
    if (width != mWidth || height != mHeight) {
      mWidth = width;
      mHeight = height;
      mSeed[0] = mRandom.nextFloat();
      mSeed[1] = mRandom.nextFloat();
    }
    float[] scale = aspect(width, height);
    float maxDist = ((float) Math.sqrt(scale[0] * scale[0] + scale[1] * scale[1])) * 0.5f;
    shader(SHADER).set("scale", scale).set("inv_max_dist", 1.0f / maxDist).set("stepsize", 1.0f / 255.0f).set("stepsizeX", 1.0f / width).set("stepsizeY", 1.0f / height).set("seed", mSeed)
        .draw(new int[] {input}, output, ow, oh);
  }
}
