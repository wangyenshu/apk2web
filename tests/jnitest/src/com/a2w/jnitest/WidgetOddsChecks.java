package com.a2w.jnitest;

import android.content.Intent;
import android.graphics.Color;
import android.hardware.input.InputManager;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.FrameMetrics;
import android.view.InputDevice;
import android.view.Menu;
import android.view.MotionEvent;
import android.view.ScrollFeedbackProvider;
import android.view.SubMenu;
import android.view.View;
import android.view.ViewDebug;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.CalendarView;
import android.widget.FrameLayout;
import android.widget.Magnifier;
import android.widget.PopupMenu;
import android.widget.QuickContactBadge;
import android.widget.ShareActionProvider;
import android.widget.SimpleAdapter;
import android.widget.ZoomButtonsController;
import android.widget.ZoomControls;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Quick contact badges, magnifiers, zoom buttons, share providers, calendar styling, motion prediction, frame metrics. */
final class WidgetOddsChecks {
  private WidgetOddsChecks() {}

  static final String TITLE = "widget odds: QuickContactBadge, Magnifier, ZoomButtonsController, ShareActionProvider, MotionPredictor, frame metrics";

  /** whether the menu, or a submenu of it, has an item with this title */
  private static boolean hasTitle(Menu menu, String title) {
    for (int i = 0; i < menu.size(); i++) {
      android.view.MenuItem item = menu.getItem(i);
      if (title.contentEquals(item.getTitle())) return true;
      if (item.hasSubMenu() && hasTitle(item.getSubMenu(), title)) return true;
    }
    return false;
  }

  static void run(MainActivity t) {
    StringBuilder b = new StringBuilder();
    try {
      // a badge, a share provider, calendar styling, a themed adapter
      QuickContactBadge badge = new QuickContactBadge(t);
      badge.assignContactFromEmail("ann@example.com", false);
      badge.setMode(android.provider.ContactsContract.QuickContact.MODE_SMALL);
      badge.setImageToDefault();
      ShareActionProvider share = new ShareActionProvider(t);
      Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "hello");
      share.setShareIntent(send);
      share.setShareHistoryFileName(null);
      Menu menu = new PopupMenu(t, t.getWindow().getDecorView()).getMenu();
      SubMenu sub = menu.addSubMenu("share");
      share.onPrepareSubMenu(sub);
      CalendarView cal = new CalendarView(t);
      cal.setWeekNumberColor(Color.RED);
      cal.setShownWeekCount(4);
      List<Map<String, String>> rows = new ArrayList<>();
      rows.add(new HashMap<>());
      SimpleAdapter adapter = new SimpleAdapter(t, rows, android.R.layout.simple_list_item_1, new String[0], new int[0]);
      adapter.setDropDownViewTheme(t.getTheme());
      boolean widgets = badge.getDrawable() != null && share.hasSubMenu() && share.onCreateActionView() != null && sub.size() >= 1
          && hasTitle(sub, "Share") && (send.getFlags() & Intent.FLAG_ACTIVITY_NEW_DOCUMENT) != 0
          && cal.getWeekNumberColor() == Color.RED && cal.getShownWeekCount() == 4 && adapter.getDropDownViewTheme() == t.getTheme();
      b.append(" widgets=").append(widgets);

      // motion prediction, input verification, scroll feedback
      android.view.MotionPredictor predictor = new android.view.MotionPredictor(t);
      long t0 = SystemClock.uptimeMillis();
      MotionEvent down = MotionEvent.obtain(t0, t0, MotionEvent.ACTION_DOWN, 0, 0, 0);
      down.setSource(InputDevice.SOURCE_TOUCHSCREEN);
      MotionEvent move = MotionEvent.obtain(t0, t0 + 10, MotionEvent.ACTION_MOVE, 10, 0, 0);
      move.setSource(InputDevice.SOURCE_TOUCHSCREEN);
      predictor.record(down);
      predictor.record(move);
      MotionEvent predicted = predictor.predict((t0 + 20) * 1_000_000L);
      InputManager im = (InputManager) t.getSystemService(android.content.Context.INPUT_SERVICE);
      boolean input = predictor.isPredictionAvailable(0, InputDevice.SOURCE_TOUCHSCREEN) && predicted != null && Math.abs(predicted.getX() - 20) < 0.5f
          && im.verifyInputEvent(move) == null && im.getInputDeviceIds().length > 0 && ScrollFeedbackProvider.createProvider(cal) != null;
      ViewDebug.dumpCapturedView("JNITEST", cal);
      b.append(" input=").append(input);
      if (!input) b.append(" predicted=").append(predicted == null ? null : predicted.getX());

      // a magnifier and zoom buttons over a view in the window in front; that window's frame metrics
      android.app.Activity host = MainActivity.sResumed != null && !MainActivity.sResumed.isFinishing() ? MainActivity.sResumed : t;
      FrameLayout box = new FrameLayout(t);
      View target = new View(t);
      target.setBackgroundColor(Color.BLUE);
      box.addView(target, new FrameLayout.LayoutParams(200, 100));
      host.addContentView(box, new ViewGroup.LayoutParams(200, 100));
      List<String> heard = new ArrayList<>();
      long[] total = {-1};
      Window.OnFrameMetricsAvailableListener fml = (w, m, dropped) -> total[0] = m.getMetric(FrameMetrics.TOTAL_DURATION);
      host.getWindow().addOnFrameMetricsAvailableListener(fml, new Handler(Looper.getMainLooper()));
      new Handler(Looper.getMainLooper()).postDelayed(() -> {
        boolean ok = true;
        try {
          Magnifier mag = new Magnifier.Builder(target).setSize(80, 40).setInitialZoom(2f).setDefaultSourceToMagnifierOffset(0, -50).build();
          mag.show(100, 50);
          boolean shown = mag.getPosition() != null && mag.getSourcePosition() != null && mag.getSourceWidth() == 40 && mag.getWidth() == 80
              && mag.getDefaultVerticalSourceToMagnifierOffset() == -50;
          mag.dismiss();
          ZoomButtonsController zoom = new ZoomButtonsController(target);
          zoom.setOnZoomListener(new ZoomButtonsController.OnZoomListener() {
            @Override public void onVisibilityChanged(boolean visible) { heard.add("visible " + visible); }
            @Override public void onZoom(boolean zoomIn) { heard.add("zoom " + zoomIn); }
          });
          zoom.setVisible(true);
          boolean zoomShown = zoom.isVisible() && zoom.getZoomControls() instanceof ZoomControls && zoom.isAutoDismissed();
          zoom.setVisible(false);
          target.invalidate();
          boolean overlays = shown && mag.getPosition() == null && zoomShown && !zoom.isVisible() && heard.size() == 2 && heard.get(0).equals("visible true");
          b.append(" overlays=").append(overlays);
          if (!overlays) b.append(" shown=").append(shown).append(" zoom=").append(zoomShown).append(' ').append(heard);
          ok = widgets && input && overlays;
        } catch (Exception e) {
          android.util.Log.e("JNITEST", "widget odds", e);
          ok = false;
          b.append(' ').append(e);
        }
        final boolean before = ok;
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
          host.getWindow().removeOnFrameMetricsAvailableListener(fml);
          ((ViewGroup) box.getParent()).removeView(box);
          boolean metrics = total[0] >= 0;
          b.append(" metrics=").append(metrics);
          t.check(TITLE, before && metrics, b.toString());
        }, 300);
      }, 300);
    } catch (Exception e) {
      android.util.Log.e("JNITEST", "widget odds", e);
      b.append(' ').append(e);
      t.check(TITLE, false, b.toString());
    }
  }
}
