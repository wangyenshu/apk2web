// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/PosterizeEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/PosterizeFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class PosterizeEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  vec3 pcolor;\n"
      + "  pcolor.r = (color.r >= 0.5) ? 0.75 : 0.25;\n"
      + "  pcolor.g = (color.g >= 0.5) ? 0.75 : 0.25;\n"
      + "  pcolor.b = (color.b >= 0.5) ? 0.75 : 0.25;\n"
      + "  gl_FragColor = vec4(pcolor, color.a);\n"
      + "}\n";

  public PosterizeEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) { return tileSize(key, value); }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    shader(SHADER).draw(new int[] {input}, output, ow, oh);
  }
}
