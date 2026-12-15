// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/CrossProcessEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/CrossProcessFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;

/** @hide */
public class CrossProcessEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  vec3 ncolor = vec3(0.0, 0.0, 0.0);\n"
      + "  float value;\n"
      + "  if (color.r < 0.5) {\n"
      + "    value = color.r;\n"
      + "  } else {\n"
      + "    value = 1.0 - color.r;\n"
      + "  }\n"
      + "  float red = 4.0 * value * value * value;\n"
      + "  if (color.r < 0.5) {\n"
      + "    ncolor.r = red;\n"
      + "  } else {\n"
      + "    ncolor.r = 1.0 - red;\n"
      + "  }\n"
      + "  if (color.g < 0.5) {\n"
      + "    value = color.g;\n"
      + "  } else {\n"
      + "    value = 1.0 - color.g;\n"
      + "  }\n"
      + "  float green = 2.0 * value * value;\n"
      + "  if (color.g < 0.5) {\n"
      + "    ncolor.g = green;\n"
      + "  } else {\n"
      + "    ncolor.g = 1.0 - green;\n"
      + "  }\n"
      + "  ncolor.b = color.b * 0.5 + 0.25;\n"
      + "  gl_FragColor = vec4(ncolor.rgb, color.a);\n"
      + "}\n";

  public CrossProcessEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) { return tileSize(key, value); }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    shader(SHADER).draw(new int[] {input}, output, ow, oh);
  }
}
