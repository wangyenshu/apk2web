// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/GrayscaleEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/ToGrayFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class GrayscaleEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  float y = dot(color, vec4(0.299, 0.587, 0.114, 0));\n"
      + "  gl_FragColor = vec4(y, y, y, color.a);\n"
      + "}\n";
  private boolean mInvertSource = false;

  public GrayscaleEffect(EffectContext context, String name) { super(context, name); }
  @Override protected String filterName() { return "ToGrayFilter"; }

  @Override protected boolean onParameter(String key, Object value) {
    if ("invertSource".equals(key)) { mInvertSource = boolValue(key, value); return true; }
    return tileSize(key, value);
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    Shader s = shader(SHADER);
    if (mInvertSource) s.setSourceRect(0.0f, 1.0f, 1.0f, -1.0f); else s.setSourceRect(0f, 0f, 1f, 1f);
    s.draw(new int[] {input}, output, ow, oh);
  }
}
