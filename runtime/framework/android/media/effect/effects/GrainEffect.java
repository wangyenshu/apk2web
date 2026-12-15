// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/GrainEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/GrainFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;
import java.util.Date;
import java.util.Random;

/** @hide */
public class GrainEffect extends GlEffect {
  private static final String NOISE =
      "precision mediump float;\n"
      + "uniform vec2 seed;\n"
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
      + "  gl_FragColor = vec4(rand(v_texcoord + seed), 0.0, 0.0, 1.0);\n"
      + "}\n";
  private static final String GRAIN =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform sampler2D tex_sampler_1;\n"
      + "uniform float scale;\n"
      + "uniform float stepX;\n"
      + "uniform float stepY;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  float noise = texture2D(tex_sampler_1, v_texcoord + vec2(-stepX, -stepY)).r * 0.224;\n"
      + "  noise += texture2D(tex_sampler_1, v_texcoord + vec2(-stepX, stepY)).r * 0.224;\n"
      + "  noise += texture2D(tex_sampler_1, v_texcoord + vec2(stepX, -stepY)).r * 0.224;\n"
      + "  noise += texture2D(tex_sampler_1, v_texcoord + vec2(stepX, stepY)).r * 0.224;\n"
      + "  noise += 0.4448;\n"
      + "  noise *= scale;\n"
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  float energy = 0.33333 * color.r + 0.33333 * color.g + 0.33333 * color.b;\n"
      + "  float mask = (1.0 - sqrt(energy));\n"
      + "  float weight = 1.0 - 1.333 * mask * noise;\n"
      + "  gl_FragColor = vec4(color.rgb * weight, color.a);\n"
      + "}\n";
  private float mScale = 0f;
  private final Random mRandom = new Random(new Date().getTime());
  private final float[] mSeed = new float[2];
  private boolean mSeedChanged = true;
  private int mNoise;

  public GrainEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if ("strength".equals(key)) { mScale = floatValue(key, value); mSeedChanged = true; return true; }
    return tileSize(key, value);
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    if (mSeedChanged) { mSeed[0] = mRandom.nextFloat(); mSeed[1] = mRandom.nextFloat(); mSeedChanged = false; }
    if (mNoise == 0) { int[] id = new int[1]; android.opengl.GLES20.glGenTextures(1, id, 0); mNoise = id[0]; }
    // the noise, the input's size (the filter makes its noise frame in the input's format)
    allocate(mNoise, width, height);
    shader(NOISE).set("seed", mSeed).draw(new int[0], mNoise, width, height);
    shader(GRAIN).set("stepX", 0.5f / width).set("stepY", 0.5f / height).set("scale", mScale)
        .draw(new int[] {input, mNoise}, output, ow, oh);
  }

  @Override protected void onRelease() { delete(mNoise); mNoise = 0; }
}
