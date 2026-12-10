package a2w;

import android.content.ClipData;
import android.content.ClipDescription;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Point;
import android.graphics.drawable.BitmapDrawable;
import android.os.SystemClock;
import android.view.DragEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;
import java.util.IdentityHashMap;

/**
 * In-app drag and drop, in the role of Android's drag state in the window manager. A drag starts from a view while a
 * pointer is down; from then on the pointer's moves and its release are the drag's rather than the window's (the
 * window hears a cancel), and the shadow follows the pointer on the window's overlay.
 *
 * <p>The events follow Android 7's rules: every visible view of the app's windows hears ACTION_DRAG_STARTED, and those
 * that return true (or a group with such a view inside) take part. The frontmost taking-part view under the pointer is
 * the drag's target: it hears ACTION_DRAG_ENTERED when the pointer comes over it, ACTION_DRAG_LOCATION as the pointer
 * moves, ACTION_DRAG_EXITED when it leaves and ACTION_DROP when the pointer is released over it. Every view that took
 * part hears ACTION_DRAG_ENDED with the drop's result. A view attached during the drag hears the start when the pointer
 * first comes over it. Drags don't leave the app.
 */
public final class DragDrop {
  private DragDrop() {}

  private static final class Drag {
    ClipData data;
    ClipDescription description;
    Object localState;
    int flags;
    View.DragShadowBuilder shadow;
    final Point size = new Point(), touch = new Point();
    BitmapDrawable image;
    ViewRoot shadowRoot;
    boolean cancelSent;
    /** views told of the start, and whether each takes part (its own listener or onDragEvent said so) */
    final IdentityHashMap<View, Boolean> told = new IdentityHashMap<>();
    /** the told views in the order they heard the start: they hear the end in it */
    final ArrayList<View> order = new ArrayList<>();
    /** groups that take part through a view inside */
    final IdentityHashMap<View, Boolean> within = new IdentityHashMap<>();
    View over;
    float sx, sy;
  }

  private static Drag sDrag;

  public static boolean active() { return sDrag != null; }

  /** View.startDragAndDrop */
  public static boolean start(View source, ClipData data, View.DragShadowBuilder shadow, Object localState, int flags) {
    if (sDrag != null || source.getWindowToken() == null) return false;
    boolean down = Windows.pcount > 0 || Windows.injectedDown;
    if (!down && (flags & View.DRAG_FLAG_ACCESSIBILITY_ACTION) == 0) return false;
    if (shadow == null) shadow = new View.DragShadowBuilder(source);
    Drag d = new Drag();
    d.data = data;
    d.description = data != null ? data.getDescription() : null;
    d.localState = localState;
    d.flags = flags;
    d.shadow = shadow;
    shadow.onProvideShadowMetrics(d.size, d.touch);
    if (d.size.x < 0 || d.size.y < 0 || d.touch.x < 0 || d.touch.y < 0) throw new IllegalStateException("Drag shadow dimensions must not be negative");
    if (d.size.x == 0 || d.size.y == 0) {
      if (source.getContext().getApplicationInfo().targetSdkVersion >= 28) throw new IllegalStateException("Drag shadow dimensions must be positive");
      d.size.set(Math.max(1, d.size.x), Math.max(1, d.size.y));
    }
    if (Windows.pcount > 0) { d.sx = Windows.px[0]; d.sy = Windows.py[0]; }
    else if (Windows.injectedDown) { d.sx = Windows.injectedX; d.sy = Windows.injectedY; }
    else {
      int[] at = new int[2];
      source.getLocationOnScreen(at);
      d.sx = at[0] + source.getWidth() / 2f;
      d.sy = at[1] + source.getHeight() / 2f;
      d.cancelSent = true;
    }
    sDrag = d;
    drawShadow(d);
    for (ViewRoot r : new ArrayList<>(Windows.roots)) {
      int[] off = {r.x, r.y};
      tellStart(d, r.view, d.sx - off[0], d.sy - off[1]);
    }
    move(d, d.sx, d.sy);
    return true;
  }

  /** View.updateDragShadow: the shadow is drawn again with the new builder */
  public static void updateShadow(View.DragShadowBuilder shadow) {
    Drag d = sDrag;
    if (d == null || shadow == null) return;
    d.shadow = shadow;
    drawShadow(d);
    placeShadow(d);
  }

  /** View.cancelDragAndDrop: the drag ends without a drop */
  public static void cancel() { if (sDrag != null) end(sDrag, false); }

  /**
   * Windows.touch: a pointer event while dragging (action 0 down, 1 up, 2 move, 3 cancel; screen coordinates). The
   * window the drag started from hears a cancel the first time.
   */
  static void touch(ViewRoot from, int action, float x, float y) {
    Drag d = sDrag;
    if (!d.cancelSent) {
      d.cancelSent = true;
      if (from != null && Windows.roots.contains(from)) {
        long t = SystemClock.uptimeMillis();
        MotionEvent c = MotionEvent.obtain(t, t, MotionEvent.ACTION_CANCEL, x - from.x, y - from.y, 0);
        try { from.view.dispatchTouchEvent(c); } catch (Throwable th) { Host.uncaught(th); }
        c.recycle();
      }
    }
    if (action == 3) { end(d, false); return; }
    if (action == 0) return;
    move(d, x, y);
    if (action == 1) {
      boolean result = false;
      View target = d.over;
      if (target != null) {
        float[] p = local(target, x, y);
        result = deliver(target, new DragEvent((Hidden) null, DragEvent.ACTION_DROP, p[0], p[1], d.description, d.data, d.localState, false));
      }
      end(d, result);
    }
  }

  // ---- the start: every visible view hears it

  private static boolean tellStart(Drag d, View v, float x, float y) {
    if (v.getVisibility() != View.VISIBLE || d.told.containsKey(v)) return d.told.get(v) == Boolean.TRUE || d.within.containsKey(v);
    boolean inside = false;
    if (v instanceof ViewGroup) {
      ViewGroup g = (ViewGroup) v;
      for (int i = 0; i < g.getChildCount(); i++) {
        View c = g.getChildAt(i);
        float[] p = toChild(g, c, x, y);
        if (tellStart(d, c, p[0], p[1])) inside = true;
      }
    }
    boolean self = deliver(v, new DragEvent((Hidden) null, DragEvent.ACTION_DRAG_STARTED, x, y, d.description, null, d.localState, false));
    d.told.put(v, self);
    d.order.add(v);
    if (inside) d.within.put(v, Boolean.TRUE);
    return self || inside;
  }

  private static boolean deliver(View v, DragEvent e) {
    try { return v.dispatchDragEvent(e); } catch (Throwable th) { Host.uncaught(th); return false; }
  }

  // ---- the pointer's moves

  private static void move(Drag d, float x, float y) {
    d.sx = x;
    d.sy = y;
    placeShadow(d);
    ViewRoot r = Windows.hitWindow(x, y);
    View target = r == null ? null : find(d, r.view, x - r.x, y - r.y);
    if (target != d.over) {
      if (d.over != null) deliver(d.over, new DragEvent((Hidden) null, DragEvent.ACTION_DRAG_EXITED, 0, 0, d.description, null, d.localState, false));
      d.over = target;
      if (target != null) deliver(target, new DragEvent((Hidden) null, DragEvent.ACTION_DRAG_ENTERED, 0, 0, d.description, null, d.localState, false));
    }
    if (target != null) {
      float[] p = local(target, x, y);
      deliver(target, new DragEvent((Hidden) null, DragEvent.ACTION_DRAG_LOCATION, p[0], p[1], d.description, null, d.localState, false));
    }
  }

  /** the frontmost taking-part view under a point (in v's coordinates), as ViewGroup.findFrontmostDroppableChildAt */
  private static View find(Drag d, View v, float x, float y) {
    if (v.getVisibility() != View.VISIBLE) return null;
    if (!d.told.containsKey(v)) tellStart(d, v, x, y);
    if (v instanceof ViewGroup) {
      ViewGroup g = (ViewGroup) v;
      for (int i = g.getChildCount() - 1; i >= 0; i--) {
        View c = g.getChildAt(i);
        if (c.getVisibility() != View.VISIBLE) continue;
        float[] p = toChild(g, c, x, y);
        if (!d.told.containsKey(c)) tellStart(d, c, p[0], p[1]);
        if (d.told.get(c) != Boolean.TRUE && !d.within.containsKey(c)) continue;
        if (p[0] >= 0 && p[1] >= 0 && p[0] < c.getWidth() && p[1] < c.getHeight()) return find(d, c, p[0], p[1]);
      }
    }
    return d.told.get(v) == Boolean.TRUE ? v : null;
  }

  private static float[] toChild(ViewGroup g, View c, float x, float y) {
    float[] p = {x + g.getScrollX() - c.getLeft(), y + g.getScrollY() - c.getTop()};
    Matrix m = c.getMatrix();
    if (!m.isIdentity()) {
      Matrix inv = new Matrix();
      if (m.invert(inv)) inv.mapPoints(p);
    }
    return p;
  }

  /** a screen point in a view's coordinates */
  private static float[] local(View v, float x, float y) {
    ArrayList<View> chain = new ArrayList<>();
    for (View k = v; k != null; k = k.getParent() instanceof View ? (View) k.getParent() : null) chain.add(0, k);
    ViewRoot r = Windows.find(chain.get(0));
    float[] p = {x - (r == null ? 0 : r.x), y - (r == null ? 0 : r.y)};
    for (int i = 1; i < chain.size(); i++) p = toChild((ViewGroup) chain.get(i - 1), chain.get(i), p[0], p[1]);
    return p;
  }

  // ---- the end: every view that took part hears it

  private static void end(Drag d, boolean result) {
    sDrag = null;
    if (d.image != null && d.shadowRoot != null) {
      d.shadowRoot.view.getOverlay().remove(d.image);
      d.shadowRoot.view.invalidate();
    }
    if (d.over != null && !result) deliver(d.over, new DragEvent((Hidden) null, DragEvent.ACTION_DRAG_EXITED, 0, 0, d.description, null, d.localState, false));
    for (View v : d.order)
      if (d.told.get(v) == Boolean.TRUE) deliver(v, new DragEvent((Hidden) null, DragEvent.ACTION_DRAG_ENDED, 0, 0, null, null, d.localState, result));
  }

  // ---- the shadow

  private static void drawShadow(Drag d) {
    d.shadow.onProvideShadowMetrics(d.size, d.touch);
    int w = Math.max(1, d.size.x), h = Math.max(1, d.size.y);
    Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
    try { d.shadow.onDrawShadow(new Canvas(b)); } catch (Throwable th) { Host.uncaught(th); }
    BitmapDrawable img = new BitmapDrawable(null, b);
    if ((d.flags & View.DRAG_FLAG_OPAQUE) == 0) img.setAlpha(178);
    if (d.image != null && d.shadowRoot != null) d.shadowRoot.view.getOverlay().remove(d.image);
    d.image = img;
    d.shadowRoot = null;
  }

  private static void placeShadow(Drag d) {
    if (d.image == null) return;
    // the shadow is drawn over the window under the pointer
    ViewRoot top = Windows.hitWindow(d.sx, d.sy);
    if (top == null) top = d.shadowRoot != null && Windows.roots.contains(d.shadowRoot) ? d.shadowRoot : null;
    if (top == null) return;
    if (d.shadowRoot != top) {
      if (d.shadowRoot != null) { d.shadowRoot.view.getOverlay().remove(d.image); d.shadowRoot.view.invalidate(); }
      d.shadowRoot = top;
      top.view.getOverlay().add(d.image);
    }
    int l = Math.round(d.sx - top.x - d.touch.x), t = Math.round(d.sy - top.y - d.touch.y);
    d.image.setBounds(l, t, l + d.image.getBitmap().getWidth(), t + d.image.getBitmap().getHeight());
    top.view.invalidate();
  }
}
