// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/BitmapOverlayEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/BitmapOverlayFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;
import android.graphics.Bitmap;

/** @hide */
public class BitmapOverlayEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform sampler2D tex_sampler_1;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  vec4 original = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  vec4 mask = texture2D(tex_sampler_1, v_texcoord);\n"
      + "  gl_FragColor = vec4(original.rgb * (1.0 - mask.a) + mask.rgb, 1.0);\n"
      + "}\n";
  private Bitmap mBitmap;

  public BitmapOverlayEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if ("bitmap".equals(key)) {
      if (value != null && !(value instanceof Bitmap)) throw new IllegalArgumentException("Can not set android.graphics.Bitmap field bitmap to " + value.getClass().getName());
      mBitmap = (Bitmap) value;
      return true;
    }
    return tileSize(key, value);
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    if (mBitmap == null) {
      shader(null).draw(new int[] {input}, output, ow, oh);
      return;
    }
    // (the filter uploads the bitmap once, and recycles it)
    int overlay = texture(mBitmap);
    mBitmap.recycle();
    mBitmap = null;
    try {
      shader(SHADER).draw(new int[] {input, overlay}, output, ow, oh);
    } finally {
      delete(overlay);
    }
  }
}
