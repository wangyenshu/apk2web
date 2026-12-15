// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/SepiaEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/SepiaFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class SepiaEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform mat3 matrix;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  vec3 new_color = min(matrix * color.rgb, 1.0);\n"
      + "  gl_FragColor = vec4(new_color.rgb, color.a);\n"
      + "}\n";

  public SepiaEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) { return tileSize(key, value); }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    shader(SHADER).set("matrix", 805.0f / 2048.0f, 715.0f / 2048.0f, 557.0f / 2048.0f,
        1575.0f / 2048.0f, 1405.0f / 2048.0f, 1097.0f / 2048.0f,
        387.0f / 2048.0f, 344.0f / 2048.0f, 268.0f / 2048.0f).draw(new int[] {input}, output, ow, oh);
  }
}
