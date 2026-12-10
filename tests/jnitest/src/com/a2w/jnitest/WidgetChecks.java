package com.a2w.jnitest;

import android.content.Intent;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.inputmethodservice.Keyboard;
import android.inputmethodservice.KeyboardView;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.widget.AdapterView;
import android.widget.AdapterViewFlipper;
import android.widget.ArrayAdapter;
import android.widget.FrameLayout;
import android.widget.Gallery;
import android.widget.ListView;
import android.widget.SimpleCursorTreeAdapter;
import android.widget.SlidingDrawer;
import android.widget.Spinner;
import android.widget.StackView;
import android.widget.TextView;

/** Framework widgets: Spinner, Gallery, AdapterViewFlipper, StackView, SlidingDrawer, KeyboardView, cursor trees, remote collections. */
final class WidgetChecks {
  private WidgetChecks() {}
  private static void layout(View v, int w, int h) {
    v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY));
    v.layout(0, 0, w, h);
  }
  private static String text(View v) { return v instanceof TextView ? ((TextView) v).getText().toString() : String.valueOf(v); }
  private static void tap(View v, float x, float y) {
    long now = SystemClock.uptimeMillis();
    MotionEvent down = MotionEvent.obtain(now, now, MotionEvent.ACTION_DOWN, x, y, 0);
    MotionEvent up = MotionEvent.obtain(now, now + 50, MotionEvent.ACTION_UP, x, y, 0);
    v.dispatchTouchEvent(down);
    v.dispatchTouchEvent(up);
    down.recycle();
    up.recycle();
  }

  static void run(final MainActivity t) {
    final StringBuilder log = new StringBuilder();
    try {
      String[] letters = {"a", "b", "c"};
      // Spinner (AbsSpinner keeps the selection; the listener hears after layout)
      final int[] spinnerSel = {-1};
      final Spinner sp = new Spinner(t);
      sp.setAdapter(new ArrayAdapter<>(t, android.R.layout.simple_spinner_item, letters));
      sp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
        @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) { spinnerSel[0] = position; }
        @Override public void onNothingSelected(AdapterView<?> parent) { spinnerSel[0] = -2; }
      });
      sp.setSelection(2);
      layout(sp, 300, 100);
      log.append("spinner:").append(sp.getSelectedItemPosition()).append(text(sp.getSelectedView()));
      sp.setDropDownWidth(123);
      log.append(sp.getDropDownWidth());
      ((android.view.ViewGroup) t.findViewById(android.R.id.content)).addView(sp, new FrameLayout.LayoutParams(300, 100));

      // Gallery: items laid out across, the selected one centered; keys move the selection
      String[] items = new String[10];
      for (int i = 0; i < items.length; i++) items[i] = "item" + i;
      final android.view.ViewGroup content0 = t.findViewById(android.R.id.content);
      Gallery g = new Gallery(t);
      g.setAdapter(new ArrayAdapter<>(t, android.R.layout.simple_gallery_item, items));
      g.setSelection(3);
      layout(g, 400, 100);
      log.append(" gallery:").append(g.getSelectedItemPosition()).append(text(g.getSelectedView())).append(g.getChildCount() > 1);
      log.append(">").append(g.onKeyDown(KeyEvent.KEYCODE_DPAD_RIGHT, new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_RIGHT)));
      content0.addView(g, new FrameLayout.LayoutParams(400, 100));
      final Gallery gallery = g;

      // AdapterViewFlipper and StackView
      AdapterViewFlipper f = new AdapterViewFlipper(t);
      f.setAdapter(new ArrayAdapter<>(t, android.R.layout.simple_list_item_1, letters));
      layout(f, 200, 100);
      f.showNext();
      int afterNext = f.getDisplayedChild();
      f.setDisplayedChild(2);
      f.showNext();
      log.append(" flipper:").append(afterNext).append(f.getDisplayedChild()).append(text(((FrameLayout) f.getCurrentView()).getChildAt(0)));
      StackView st = new StackView(t);
      st.setAdapter(new ArrayAdapter<>(t, android.R.layout.simple_list_item_1, items));
      layout(st, 200, 200);
      st.setDisplayedChild(4);
      log.append(" stack:").append(st.getDisplayedChild());

      // SlidingDrawer from XML: open and close, with listeners
      final int[] drawer = new int[2];
      SlidingDrawer d = (SlidingDrawer) LayoutInflater.from(t).inflate(R.layout.sliding, new FrameLayout(t), false);
      d.setOnDrawerOpenListener(() -> drawer[0]++);
      d.setOnDrawerCloseListener(() -> drawer[1]++);
      layout(d, 200, 300);
      d.open();
      boolean opened = d.isOpened();
      d.close();
      log.append(" drawer:").append(opened).append(d.isOpened()).append(drawer[0]).append(drawer[1]).append(d.getHandle().getId() == R.id.drawer_handle);

      // Keyboard from XML, typed on through KeyboardView
      Keyboard kb = new Keyboard(t, R.xml.keys);
      Keyboard.Key first = kb.getKeys().get(0);
      log.append(" keys:").append(kb.getKeys().size()).append(first.label).append(first.codes[0]);
      final StringBuilder typed = new StringBuilder();
      final KeyboardView kv = new KeyboardView(t, null);
      kv.setPreviewEnabled(false);
      kv.setKeyboard(kb);
      kv.setOnKeyboardActionListener(new KeyboardView.OnKeyboardActionListener() {
        @Override public void onPress(int primaryCode) {}
        @Override public void onRelease(int primaryCode) {}
        @Override public void onKey(int primaryCode, int[] keyCodes) { typed.append(primaryCode < 0 ? "#" : String.valueOf((char) primaryCode)); }
        @Override public void onText(CharSequence text) {}
        @Override public void swipeLeft() {}
        @Override public void swipeRight() {}
        @Override public void swipeDown() {}
        @Override public void swipeUp() {}
      });
      final android.view.ViewGroup content = t.findViewById(android.R.id.content);
      content.addView(kv, new FrameLayout.LayoutParams(kb.getMinWidth(), kb.getHeight()));
      final Keyboard keyboard = kb;

      // a cursor tree: groups and their children
      MatrixCursor groups = new MatrixCursor(new String[] {"_id", "name"});
      groups.addRow(new Object[] {1, "fruit"});
      groups.addRow(new Object[] {2, "veg"});
      SimpleCursorTreeAdapter tree = new SimpleCursorTreeAdapter(t, groups, android.R.layout.simple_expandable_list_item_1,
          new String[] {"name"}, new int[] {android.R.id.text1}, android.R.layout.simple_list_item_1, new String[] {"name"}, new int[] {android.R.id.text1}) {
        @Override protected Cursor getChildrenCursor(Cursor groupCursor) {
          MatrixCursor c = new MatrixCursor(new String[] {"_id", "name"});
          if (groupCursor.getLong(0) == 1) { c.addRow(new Object[] {10, "apple"}); c.addRow(new Object[] {11, "pear"}); }
          else c.addRow(new Object[] {20, "leek"});
          return c;
        }
      };
      FrameLayout parent = new FrameLayout(t);
      log.append(" tree:").append(tree.getGroupCount()).append(tree.getChildrenCount(0)).append(tree.getChildrenCount(1)).append(tree.getChildId(0, 1))
          .append(text(tree.getChildView(0, 1, false, null, parent).findViewById(android.R.id.text1)))
          .append(text(tree.getGroupView(1, false, null, parent).findViewById(android.R.id.text1)));

      // a list fed by this app's RemoteViewsService (bound, then the factory's items)
      final ListView lv = new ListView(t);
      lv.setRemoteViewsAdapter(new Intent(t, TestViewsService.class).putExtra("count", 4));
      lv.postDelayed(() -> {
        try {
          Keyboard.Key b = keyboard.getKeys().get(1), space = keyboard.getKeys().get(5);
          tap(kv, b.x + b.width / 2f, b.y + b.height / 2f);
          tap(kv, space.x + space.width / 2f, space.y + space.height / 2f);
          kv.setShifted(true);
          log.append(" typed:").append(typed).append(keyboard.isShifted());
          content.removeView(kv);
          log.append(" galleryLater:").append(gallery.getSelectedItemPosition());
          content.removeView(gallery);
          android.widget.ListAdapter a = lv.getAdapter();
          log.append(" remote:").append(a == null ? "none" : a.getCount() + "," + a.getItemId(1) + "," + text(a.getView(2, null, lv)));
          log.append(" spinnerHeard:").append(spinnerSel[0]);
          content.removeView(sp);
          String l = log.toString();
          t.check("widgets: Spinner, Gallery, AdapterViewFlipper, StackView, SlidingDrawer, KeyboardView, cursor trees, RemoteViewsService",
              l.equals("spinner:2c123 gallery:3item3true>true flipper:12c stack:4 drawer:truefalse11true keys:6a97"
                  + " tree:22111pearveg typed:b true galleryLater:4 remote:4,101,row 2/1 spinnerHeard:2"), l);
        } catch (Throwable e) {
          t.check("widgets", false, log + " " + e);
          android.util.Log.e("JNITEST", "widgets", e);
        }
      }, 400);
    } catch (Throwable e) {
      t.check("widgets", false, log + " " + e);
      android.util.Log.e("JNITEST", "widgets", e);
    }
  }
}
