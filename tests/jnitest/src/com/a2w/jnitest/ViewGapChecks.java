package com.a2w.jnitest;

import android.animation.Animator;
import android.content.ClipData;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Outline;
import android.graphics.Rect;
import android.hardware.Sensor;
import android.os.Parcel;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.util.Size;
import android.util.Xml;
import android.view.DisplayCutout;
import android.view.DragEvent;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.RoundedCorner;
import android.view.View;
import android.view.ViewAnimationUtils;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Arrays;
import org.xmlpull.v1.XmlPullParser;

/**
 * Display cutouts and insets' extras, an input device's services, inflating from a pull parser and an inflater's
 * onCreateView, in-app drag and drop, the circular reveal and clipping to an outline.
 */
final class ViewGapChecks {
  private ViewGapChecks() {}

  static final String TITLE = "view and widget gaps: cutouts, insets, input device services, parser inflation, drag and drop, circular reveal, outlines";

  /** an inflater whose own onCreateView makes the "Spark" tag */
  static final class SparkInflater extends LayoutInflater {
    SparkInflater(Context c) { super(c); }
    @Override public LayoutInflater cloneInContext(Context c) { return new SparkInflater(c); }
    @Override public View onCreateView(Context viewContext, View parent, String name, AttributeSet attrs) throws ClassNotFoundException {
      if (name.equals("Spark")) { View v = new View(viewContext, attrs); v.setTag("spark"); return v; }
      return super.onCreateView(viewContext, parent, name, attrs);
    }
  }

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    boolean ok;
    try {
      // cutouts and insets
      DisplayCutout dc = new DisplayCutout(Insets.of(0, 80, 0, 0), null, new Rect(400, 0, 680, 80), null, null, Insets.of(0, 0, 0, 10));
      boolean cut = dc.getSafeInsetTop() == 80 && dc.getBoundingRectTop().equals(new Rect(400, 0, 680, 80)) && dc.getBoundingRectLeft().isEmpty()
          && dc.getBoundingRects().size() == 1 && dc.getWaterfallInsets().equals(Insets.of(0, 0, 0, 10)) && dc.getCutoutPath() == null;
      WindowInsets wi = new WindowInsets.Builder().setFrame(1080, 2400)
          .setBoundingRects(WindowInsets.Type.captionBar(), Arrays.asList(new Rect(0, 0, 100, 40)))
          .setRoundedCorner(RoundedCorner.POSITION_TOP_LEFT, new RoundedCorner(RoundedCorner.POSITION_TOP_LEFT, 30, 30, 30))
          .setPrivacyIndicatorBounds(new Rect(1, 2, 3, 4)).build();
      boolean insets = wi.getFrame().equals(new Size(1080, 2400)) && wi.getBoundingRects(WindowInsets.Type.captionBar()).size() == 1
          && wi.getBoundingRects(WindowInsets.Type.statusBars()).isEmpty()
          && wi.getRoundedCorner(RoundedCorner.POSITION_TOP_LEFT).getRadius() == 30 && wi.getRoundedCorner(RoundedCorner.POSITION_BOTTOM_LEFT) == null
          && new WindowInsets(wi).getPrivacyIndicatorBounds().equals(new Rect(1, 2, 3, 4));
      b.append(" cutout=").append(cut).append(" insets=").append(insets);

      // an input device's services: none of them is there
      InputDevice dev = InputDevice.getDevice(InputDevice.getDeviceIds()[0]);
      int key = dev.getKeyCodeForKeyLocation(KeyEvent.KEYCODE_Q);
      boolean input = dev.getVibratorManager().getVibratorIds().length == 0 && !dev.getVibrator().hasVibrator()
          && !dev.getBatteryState().isPresent() && dev.getSensorManager().getSensorList(Sensor.TYPE_ALL).isEmpty()
          && dev.getLightsManager().getLights().isEmpty()
          && key == (dev.getKeyboardType() == InputDevice.KEYBOARD_TYPE_NONE ? KeyEvent.KEYCODE_UNKNOWN : KeyEvent.KEYCODE_Q);
      b.append(" input=").append(input);

      // inflating from a pull parser over text, and an inflater's own onCreateView
      XmlPullParser xp = Xml.newPullParser();
      xp.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, true);
      xp.setInput(new StringReader("<LinearLayout xmlns:android=\"http://schemas.android.com/apk/res/android\""
          + " android:orientation=\"vertical\" android:layout_width=\"match_parent\" android:layout_height=\"wrap_content\">"
          + "<TextView android:text=\"hello\" android:layout_width=\"wrap_content\" android:layout_height=\"wrap_content\"/>"
          + "<Spark android:layout_width=\"4dp\" android:layout_height=\"4dp\"/></LinearLayout>"));
      View root = new SparkInflater(t).inflate(xp, null);
      boolean parsed = root instanceof LinearLayout && ((LinearLayout) root).getOrientation() == LinearLayout.VERTICAL
          && ((LinearLayout) root).getChildCount() == 2 && ((ViewGroup) root).getChildAt(0) instanceof TextView
          && "hello".equals(((TextView) ((ViewGroup) root).getChildAt(0)).getText().toString())
          && "spark".equals(((ViewGroup) root).getChildAt(1).getTag());
      View made = LayoutInflater.from(t).createView(t, "Button", "android.widget.", null);
      boolean created = made instanceof android.widget.Button && made.getContext() == t;
      b.append(" parsed=").append(parsed).append(" created=").append(created);

      // the reveal's clip and an outline's
      View red = new View(t);
      red.setBackgroundColor(Color.RED);
      red.measure(View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(100, View.MeasureSpec.EXACTLY));
      red.layout(0, 0, 100, 100);
      Animator reveal = ViewAnimationUtils.createCircularReveal(red, 50, 50, 20, 20);
      reveal.setDuration(5000);
      reveal.start();
      int[] during = pixels(red);
      reveal.cancel();
      int[] after = pixels(red);
      red.setOutlineProvider(new ViewOutlineProvider() {
        @Override public void getOutline(View view, Outline outline) { outline.setOval(0, 0, view.getWidth(), view.getHeight()); }
      });
      red.setClipToOutline(true);
      int[] oval = pixels(red);
      boolean clips = during[0] == Color.RED && during[1] == 0 && after[1] == Color.RED && oval[0] == Color.RED && oval[1] == 0
          && red.getClipToOutline() && red.getOutlineProvider() != ViewOutlineProvider.BACKGROUND;
      b.append(" clips=").append(clips);
      if (!clips) b.append(Arrays.toString(during)).append(Arrays.toString(after)).append(Arrays.toString(oval));
      ok = cut && insets && input && parsed && created && clips;
    } catch (Exception e) {
      android.util.Log.e("JNITEST", "view gaps", e);
      ok = false;
      b.append(' ').append(e);
    }
    drag(t, ok, b);
  }

  /** the view's center pixel and a corner one */
  private static int[] pixels(View v) {
    Bitmap bmp = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888);
    v.draw(new Canvas(bmp));
    return new int[] {bmp.getPixel(50, 50), bmp.getPixel(3, 3)};
  }

  /** a drag from one view to another, and a canceled one, through injected touches: in the window in front */
  private static void drag(MainActivity t, boolean before, StringBuilder b) {
    android.app.Activity host = MainActivity.sResumed != null && !MainActivity.sResumed.isFinishing() ? MainActivity.sResumed : t;
    FrameLayout box = new FrameLayout(t);
    View src = new View(t), dst = new View(t);
    box.addView(src, new FrameLayout.LayoutParams(100, 100));
    FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(100, 100);
    lp.leftMargin = 200;
    box.addView(dst, lp);
    host.addContentView(box, new ViewGroup.LayoutParams(400, 150));
    box.postDelayed(() -> {
      boolean ok = before;
      try {
        ArrayList<String> log = new ArrayList<>();
        DragEvent[] dropped = new DragEvent[1];
        src.setOnDragListener((v, e) -> {
          log.add("src" + e.getAction() + (e.getAction() == DragEvent.ACTION_DRAG_ENDED ? "=" + e.getResult() : ""));
          return true;
        });
        dst.setOnDragListener((v, e) -> {
          String s = "dst" + e.getAction();
          if (e.getAction() == DragEvent.ACTION_DROP) {
            dropped[0] = e;
            s += ":" + e.getClipData().getItemAt(0).getText() + "@" + (int) e.getX() + "," + (int) e.getY() + "/" + e.getLocalState();
          }
          if (e.getAction() == DragEvent.ACTION_DRAG_ENDED) s += "=" + e.getResult();
          log.add(s);
          return true;
        });
        int[] at = new int[2];
        box.getLocationInWindow(at);
        android.app.Instrumentation in = new android.app.Instrumentation();
        long t0 = SystemClock.uptimeMillis();
        boolean idle = src.startDragAndDrop(ClipData.newPlainText("l", "payload"), new View.DragShadowBuilder(src), "local", 0);
        in.sendPointerSync(MotionEvent.obtain(t0, t0, MotionEvent.ACTION_DOWN, at[0] + 50, at[1] + 50, 0));
        boolean started = src.startDragAndDrop(ClipData.newPlainText("l", "payload"), new View.DragShadowBuilder(src), "local", 0);
        in.sendPointerSync(MotionEvent.obtain(t0, t0 + 20, MotionEvent.ACTION_MOVE, at[0] + 250, at[1] + 50, 0));
        in.sendPointerSync(MotionEvent.obtain(t0, t0 + 40, MotionEvent.ACTION_UP, at[0] + 250, at[1] + 50, 0));
        String first = String.join(",", log);
        log.clear();
        in.sendPointerSync(MotionEvent.obtain(t0, t0 + 60, MotionEvent.ACTION_DOWN, at[0] + 250, at[1] + 50, 0));
        boolean again = dst.startDragAndDrop(ClipData.newPlainText("l", "x"), new View.DragShadowBuilder(dst), null, View.DRAG_FLAG_OPAQUE);
        dst.cancelDragAndDrop();
        in.sendPointerSync(MotionEvent.obtain(t0, t0 + 80, MotionEvent.ACTION_UP, at[0] + 250, at[1] + 50, 0));
        String second = String.join(",", log);
        Parcel p = Parcel.obtain();
        boolean parcel = false;
        if (dropped[0] != null) {
          dropped[0].writeToParcel(p, 0);
          p.setDataPosition(0);
          DragEvent back = DragEvent.CREATOR.createFromParcel(p);
          parcel = back.getAction() == DragEvent.ACTION_DROP && back.getX() == 50 && "payload".contentEquals(back.getClipData().getItemAt(0).getText());
        }
        p.recycle();
        boolean drag = !idle && started && again && parcel
            && first.equals("src1,dst1,src5,src2,src6,dst5,dst2,dst2,dst3:payload@50,50/local,src4=true,dst4=true")
            && second.equals("src1,dst1,dst5,dst2,dst6,src4=false,dst4=false");
        b.append(" drag=").append(drag);
        if (!drag) b.append(" idle=").append(idle).append(" started=").append(started).append(" again=").append(again).append(" parcel=").append(parcel)
            .append(" [").append(first).append("] [").append(second).append(']');
        ok &= drag;
      } catch (Exception e) {
        android.util.Log.e("JNITEST", "view gaps", e);
        ok = false;
        b.append(' ').append(e);
      } finally {
        ((ViewGroup) box.getParent()).removeView(box);
      }
      t.check(TITLE, ok, b.toString());
    }, 300);
  }
}
