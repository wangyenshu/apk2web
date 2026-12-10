package com.a2w.jnitest;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BlendMode;
import android.graphics.BlendModeColorFilter;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.ColorSpace;
import android.graphics.ComposePathEffect;
import android.graphics.CornerPathEffect;
import android.graphics.DashPathEffect;
import android.graphics.DiscretePathEffect;
import android.graphics.ImageFormat;
import android.graphics.Interpolator;
import android.graphics.LightingColorFilter;
import android.graphics.Matrix44;
import android.graphics.Paint;
import android.graphics.ParcelableColorSpace;
import android.graphics.Path;
import android.graphics.PathDashPathEffect;
import android.graphics.PathMeasure;
import android.graphics.RectF;
import android.graphics.SumPathEffect;
import android.hardware.HardwareBuffer;
import android.os.Parcel;
import java.io.ByteArrayOutputStream;

/** Path effects, blend mode color filters, filter getters, hardware buffers, ParcelableColorSpace, Interpolator and more. */
final class GraphicsOddsChecks {
  private GraphicsOddsChecks() {}

  static final String TITLE = "graphics odds: path effects, blend mode filters, hardware buffers, ParcelableColorSpace, Interpolator";

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok;
    try {
      // a thick square outline: its corner pixel goes when the corners are rounded
      Paint stroke = new Paint();
      stroke.setStyle(Paint.Style.STROKE);
      stroke.setStrokeWidth(8);
      stroke.setColor(Color.BLACK);
      Bitmap plain = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
      new Canvas(plain).drawRect(10, 10, 90, 90, stroke);
      Bitmap rounded = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
      stroke.setPathEffect(new CornerPathEffect(30));
      new Canvas(rounded).drawRect(10, 10, 90, 90, stroke);
      boolean corner = Color.alpha(plain.getPixel(10, 10)) > 0 && Color.alpha(rounded.getPixel(10, 10)) == 0 && Color.alpha(rounded.getPixel(50, 10)) > 0;

      // stamps along a line, filled; dashes and jitter through getFillPath
      Path stamp = new Path();
      stamp.addRect(-3, -3, 3, 3, Path.Direction.CW);
      Paint stamps = new Paint();
      stamps.setStyle(Paint.Style.STROKE);
      stamps.setPathEffect(new PathDashPathEffect(stamp, 20, 0, PathDashPathEffect.Style.TRANSLATE));
      Bitmap dots = Bitmap.createBitmap(100, 20, Bitmap.Config.ARGB_8888);
      new Canvas(dots).drawLine(0, 10, 100, 10, stamps);
      boolean stamped = Color.alpha(dots.getPixel(20, 10)) > 0 && Color.alpha(dots.getPixel(20, 12)) > 0 && Color.alpha(dots.getPixel(30, 10)) == 0;
      Path line = new Path();
      line.moveTo(0, 0);
      line.lineTo(100, 0);
      Paint dashed = new Paint();
      dashed.setPathEffect(new DashPathEffect(new float[] {10, 10}, 0));
      Path dashes = new Path();
      dashed.getFillPath(line, dashes);
      int contours = 0;
      PathMeasure pm = new PathMeasure(dashes, false);
      do { if (pm.getLength() > 0) contours++; } while (pm.nextContour());
      Paint jitter = new Paint();
      jitter.setPathEffect(new DiscretePathEffect(5, 4));
      Path jittered = new Path();
      jitter.getFillPath(line, jittered);
      RectF jb = new RectF();
      jittered.computeBounds(jb, true);
      Paint both = new Paint();
      both.setPathEffect(new SumPathEffect(new CornerPathEffect(5), new ComposePathEffect(new CornerPathEffect(5), new DashPathEffect(new float[] {10, 10}, 0))));
      Path sum = new Path();
      both.getFillPath(line, sum);
      boolean effects = stamped && contours == 5 && jb.height() > 1 && !sum.isEmpty();
      b.append(" corner=").append(corner).append(" effects=").append(effects);
      if (!effects) b.append(" [stamped=").append(stamped).append(" contours=").append(contours).append(" jitter=").append(jb).append(']');

      // blend mode filters (a Porter-Duff one and a blend the page draws), filter getters
      Paint fill = new Paint();
      fill.setColor(Color.WHITE);
      fill.setColorFilter(new BlendModeColorFilter(Color.RED, BlendMode.DIFFERENCE));
      Bitmap blend = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888);
      new Canvas(blend).drawRect(0, 0, 4, 4, fill);
      fill.setColorFilter(new BlendModeColorFilter(Color.BLUE, BlendMode.SRC_IN));
      new Canvas(blend).drawRect(2, 0, 4, 4, fill);
      BlendModeColorFilter f = new BlendModeColorFilter(Color.GREEN, BlendMode.HARD_LIGHT);
      ColorMatrix cm = new ColorMatrix();
      new ColorMatrixColorFilter(new float[] {2, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 1, 0}).getColorMatrix(cm);
      LightingColorFilter lcf = new LightingColorFilter(0xff808080, 0x00102030);
      boolean filters = blend.getPixel(0, 0) == Color.CYAN && blend.getPixel(3, 0) == Color.BLUE && f.getColor() == Color.GREEN
          && f.getMode() == BlendMode.HARD_LIGHT && f.equals(new BlendModeColorFilter(Color.GREEN, BlendMode.HARD_LIGHT))
          && cm.getArray()[0] == 2 && lcf.getColorMultiply() == 0xff808080 && lcf.getColorAdd() == 0x00102030;
      b.append(" filters=").append(filters);
      if (!filters) b.append(" [").append(Integer.toHexString(blend.getPixel(0, 0))).append(' ').append(Integer.toHexString(blend.getPixel(3, 0))).append(']');

      // decode options, hardware buffers, image formats, color spaces in parcels
      ByteArrayOutputStream png = new ByteArrayOutputStream();
      Bitmap.createBitmap(3, 2, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, png);
      BitmapFactory.Options o = new BitmapFactory.Options();
      o.inJustDecodeBounds = true;
      BitmapFactory.decodeByteArray(png.toByteArray(), 0, png.size(), o);
      HardwareBuffer hb = HardwareBuffer.create(4, 4, HardwareBuffer.RGBA_8888, 1, HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE | HardwareBuffer.USAGE_CPU_READ_OFTEN);
      Bitmap wrapped = Bitmap.wrapHardwareBuffer(hb, null);
      Parcel p = Parcel.obtain();
      hb.writeToParcel(p, 0);
      p.setDataPosition(0);
      HardwareBuffer back = HardwareBuffer.CREATOR.createFromParcel(p);
      p.recycle();
      String badFormat;
      try { HardwareBuffer.create(4, 4, 12345, 1, 0); badFormat = "made"; } catch (IllegalArgumentException e) { badFormat = "refused"; }
      boolean hwOk = hb.getWidth() == 4 && hb.getFormat() == HardwareBuffer.RGBA_8888 && wrapped != null && wrapped.getConfig() == Bitmap.Config.HARDWARE
          && wrapped.getHardwareBuffer() == hb && back == hb && badFormat.equals("refused")
          && HardwareBuffer.isSupported(8, 1, HardwareBuffer.BLOB, 1, HardwareBuffer.USAGE_CPU_READ_OFTEN);
      hb.close();
      String closed;
      try { hb.getWidth(); closed = "open"; } catch (IllegalStateException e) { closed = "closed"; }
      ColorSpace custom = new ColorSpace.Rgb("mine", new float[] {0.64f, 0.33f, 0.3f, 0.6f, 0.15f, 0.06f}, new float[] {0.3127f, 0.329f},
          new ColorSpace.Rgb.TransferParameters(1 / 1.055, 0.055 / 1.055, 1 / 12.92, 0.04045, 2.4));
      Parcel q = Parcel.obtain();
      new ParcelableColorSpace(custom).writeToParcel(q, 0);
      new ParcelableColorSpace(ColorSpace.get(ColorSpace.Named.DISPLAY_P3)).writeToParcel(q, 0);
      q.setDataPosition(0);
      ColorSpace c1 = ParcelableColorSpace.CREATOR.createFromParcel(q).getColorSpace(), c2 = ParcelableColorSpace.CREATOR.createFromParcel(q).getColorSpace();
      q.recycle();
      boolean data = o.outConfig == Bitmap.Config.ARGB_8888 && o.outColorSpace == ColorSpace.get(ColorSpace.Named.SRGB) && hwOk && closed.equals("closed")
          && ImageFormat.getBitsPerPixel(ImageFormat.NV21) == 12 && ImageFormat.getBitsPerPixel(ImageFormat.JPEG) == -1
          && "mine".equals(c1.getName()) && c2 == ColorSpace.get(ColorSpace.Named.DISPLAY_P3)
          && ParcelableColorSpace.isParcelable(ColorSpace.get(ColorSpace.Named.CIE_LAB));
      b.append(" data=").append(data);
      if (!data) b.append(" [outConfig=").append(o.outConfig).append(" hw=").append(hwOk).append(' ').append(closed).append(" c1=").append(c1.getName()).append(']');

      // a keyframe interpolator, metrics, a 4x4 matrix
      Interpolator in = new Interpolator(1);
      in.setKeyFrame(0, 1000, new float[] {0}, new float[] {0, 0, 1, 1});
      in.setKeyFrame(1, 1100, new float[] {10});
      float[] v = new float[1];
      Interpolator.Result mid = in.timeToValues(1050, v);
      float half = v[0];
      Interpolator.Result early = in.timeToValues(900, v), late = in.timeToValues(1200, v);
      in.setRepeatMirror(2, true);
      in.timeToValues(1150, v);
      float mirrored = v[0];
      Paint.FontMetricsInt fmi = new Paint.FontMetricsInt();
      Paint.FontMetrics fm = new Paint.FontMetrics();
      fm.top = -10.2f; fm.ascent = -8.6f; fm.descent = 2.4f; fm.bottom = 3.1f;
      fmi.set(fm);
      Bitmap moved = Bitmap.createBitmap(20, 4, Bitmap.Config.ARGB_8888);
      Canvas mc = new Canvas(moved);
      mc.concat(new Matrix44().translate(10, 0, 0));
      Paint dot = new Paint();
      dot.setColor(Color.RED);
      mc.drawRect(0, 0, 2, 2, dot);
      boolean misc = mid == Interpolator.Result.NORMAL && Math.abs(half - 5) < 0.01f && early == Interpolator.Result.FREEZE_START
          && late == Interpolator.Result.FREEZE_END && Math.abs(mirrored - 5) < 0.01f && fmi.top == -11 && fmi.ascent == -9 && fmi.bottom == 4
          && moved.getPixel(11, 1) == Color.RED && moved.getPixel(1, 1) == 0;
      b.append(" misc=").append(misc);
      if (!misc) b.append(" [half=").append(half).append(" mirrored=").append(mirrored).append(' ').append(mid).append(early).append(late).append(" fmi=").append(fmi).append(']');
      ok = corner && effects && filters && data && misc;
    } catch (Exception e) {
      android.util.Log.e("JNITEST", "graphics odds", e);
      ok = false;
      b.append(' ').append(e);
    }
    t.check(TITLE, ok, b.toString());
  }
}
