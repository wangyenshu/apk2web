// Ported from AOSP platform/frameworks/base@cc8bb19595c6 media/mca/effect/java/android/media/effect/effects/RedEyeEffect.java
// and media/mca/filterpacks/java/android/filterpacks/imageproc/RedEyeFilter.java (Apache License 2.0): the filter's
// shaders and parameters, run by GlEffect in place of the filter framework.
package android.media.effect.effects;

import android.media.effect.EffectContext;
import android.media.effect.GlEffect;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;

/** @hide */
public class RedEyeEffect extends GlEffect {
  private static final String SHADER =
      "precision mediump float;\n"
      + "uniform sampler2D tex_sampler_0;\n"
      + "uniform sampler2D tex_sampler_1;\n"
      + "uniform float intensity;\n"
      + "varying vec2 v_texcoord;\n"
      + "void main() {\n"
      + "  vec4 color = texture2D(tex_sampler_0, v_texcoord);\n"
      + "  vec4 mask = texture2D(tex_sampler_1, v_texcoord);\n"
      + "  if (mask.a > 0.0) {\n"
      + "    float green_blue = color.g + color.b;\n"
      + "    float red_intensity = color.r / green_blue;\n"
      + "    if (red_intensity > intensity) {\n"
      + "      color.r = 0.5 * green_blue;\n"
      + "    }\n"
      + "  }\n"
      + "  gl_FragColor = color;\n"
      + "}\n";
  private static final float RADIUS_RATIO = 0.06f;
  private static final float MIN_RADIUS = 10.0f;
  private static final float DEFAULT_RED_INTENSITY = 1.30f;
  private float[] mCenters;

  public RedEyeEffect(EffectContext context, String name) { super(context, name); }

  @Override protected boolean onParameter(String key, Object value) {
    if ("centers".equals(key)) {
      if (value != null && !(value instanceof float[])) throw new IllegalArgumentException("Can not set [F field centers to " + value.getClass().getName());
      mCenters = (float[]) value;
      if (mCenters != null && mCenters.length % 2 == 1) throw new RuntimeException("The size of center array must be even.");
      return true;
    }
    return tileSize(key, value);
  }

  @Override protected void process(int input, int width, int height, int output, int ow, int oh) {
    int bw = width / 2, bh = height / 2;
    Bitmap mask = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
    Canvas canvas = new Canvas(mask);
    Paint paint = new Paint();
    paint.setColor(Color.WHITE);
    float radius = Math.max(MIN_RADIUS, RADIUS_RATIO * Math.min(bw, bh));
    float[] centers = mCenters != null ? mCenters : new float[0];
    for (int i = 0; i < centers.length; i += 2) canvas.drawCircle(centers[i] * bw, centers[i + 1] * bh, radius, paint);
    int tex = texture(mask);
    mask.recycle();
    try {
      shader(SHADER).set("intensity", DEFAULT_RED_INTENSITY).draw(new int[] {input, tex}, output, ow, oh);
    } finally {
      delete(tex);
    }
  }
}
