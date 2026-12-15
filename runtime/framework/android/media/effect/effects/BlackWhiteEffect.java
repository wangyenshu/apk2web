// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/BlackWhiteEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/BlackWhiteFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;
import java.util.Date;
import java.util.Random;

/** @hide */
public class BlackWhiteEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform vec2 seed;\n"
      + "uniform float black;\n"
      + "uniform float scale;\n"
      + "uniform float stepsize;\n"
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
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  float dither = rand(v_texcoord + seed);\n"
      + "  vec3 xform = clamp((color.rgb - black) * scale, 0.0, 1.0);\n"
      + "  vec3 temp = clamp((color.rgb + stepsize - black) * scale, 0.0, 1.0);\n"
      + "  vec3 new_color = clamp(xform + (temp - xform) * (dither - 0.5), 0.0, 1.0);\n"
      + "  gl_FragColor = vec4(new_color, color.a);\n"
      + "}\n";
  private float mBlack = 0f, mWhite = 1f;
  private final Random mRandom = new Random(new Date().getTime());

  public BlackWhiteEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if ("black".equals(key)) { mBlack = floatValue(key, value); mSeedChanged = true; return true; }
    if ("white".equals(key)) { mWhite = floatValue(key, value); mSeedChanged = true; return true; }
    return tileSize(key, value);
  }
  private boolean mSeedChanged = true;
  private final float[] mSeed = new float[2];

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    // (a new dither seed when the parameters change, as the filter's updateParameters picks one)
    if (mSeedChanged) { mSeed[0] = mRandom.nextFloat(); mSeed[1] = mRandom.nextFloat(); mSeedChanged = false; }
    float scale = (mBlack != mWhite) ? 1.0f / (mWhite - mBlack) : 2000f;
    shader(SHADER).set("black", mBlack).set("scale", scale).set("stepsize", 1.0f / 255.0f).set("seed", mSeed)
        .draw(new int[] {input}, output, ow, oh);
  }
}
