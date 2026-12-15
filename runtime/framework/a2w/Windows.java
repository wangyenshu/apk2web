package a2w;

import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.*;
import java.util.ArrayList;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSObject;

/** The window manager: window stacking, the frame loop, and routing of input to windows. */
public final class Windows {
  private Windows() {}
  public static final int W = Screen.W, H = Screen.H;
  static final ArrayList<ViewRoot> roots = new ArrayList<>();
  static Canvas screen;
  static boolean frameScheduled, dirty = true, inFrame;
  static ViewRoot touchRoot;
  static ViewRoot focusRoot;
  /** views that need a frame callback every frame (GLSurfaceView) */
  public interface FrameClient { boolean onFrame(long now); boolean isShown(); }
  static final ArrayList<FrameClient> clients = new ArrayList<>();
  public static long frameTime;

  @JSBody(script = "return HW.screen();")
  static native JSObject screenCtx();
  @JSBody(script = "return HW.screen().canvas;")
  static native JSObject screenElement();
  @JSBody(script = "HW.requestFrame();")
  static native void requestFrameJS();
  @JSBody(script = "HW.clearScreen();")
  static native void clearScreen();
  @JSBody(params = {"on"}, script = "HW.showGL(on);")
  static native void showGL(boolean on);

  // ---------------------------------------------------------------- window manager
  static final WindowManager MANAGER = new WindowManager() {
    public void addView(View v, ViewGroup.LayoutParams p) { Windows.add(v, (WindowManager.LayoutParams) p, null); }
    public void updateViewLayout(View v, ViewGroup.LayoutParams p) { Windows.update(v, (WindowManager.LayoutParams) p); }
    public void removeView(View v) { Windows.remove(v); }
    public void removeViewImmediate(View v) { Windows.remove(v); }
    public Display getDefaultDisplay() { return Display.DEFAULT; }
    /** an embedded window's touch gesture goes to its host (SurfaceControlViewHost) */
    public boolean transferTouchGesture(android.window.InputTransferToken from, android.window.InputTransferToken to) {
      java.util.Objects.requireNonNull(from);
      java.util.Objects.requireNonNull(to);
      return android.view.SurfaceControlViewHost.a2w$transferGesture(from, to);
    }
  };
  public static WindowManager manager() { return MANAGER; }

  // ---------------------------------------------------------------- embedded windows (SurfaceControlViewHost)
  private static int sNextEmbedded = 1;
  /**
   * An embedded window: attached and laid out at its size each frame like the others, but not on the screen (each
   * has a display of its own); the surface that shows it draws it, and passes it its input. It has window focus
   * while the SurfaceView showing it is focused (ViewRoot.setEmbeddedWindowFocus).
   */
  public static ViewRoot addEmbedded(View v, WindowManager.LayoutParams p) {
    if (find(v) != null) throw new IllegalStateException("View " + v + " has already been added to the window manager.");
    WindowManager.LayoutParams lp = new WindowManager.LayoutParams();
    lp.copyFrom(p);
    lp.gravity = Gravity.TOP | Gravity.LEFT;
    ViewRoot r = new ViewRoot(v, lp);
    r.displayId = -1000 - sNextEmbedded++;
    r.embedded = true;
    r.group = r;
    roots.add(0, r);
    r.attach();
    scheduleFrame(true);
    return r;
  }

  // ---------------------------------------------------------------- after a frame
  private static final ArrayList<Runnable> afterFrame = new ArrayList<>();
  /** runs once the next frame has been drawn (a transaction's completion, a sync's) */
  public static void afterNextFrame(Runnable r) {
    synchronized (afterFrame) { afterFrame.add(r); }
    scheduleFrame(true);
  }
  private static void runAfterFrame() {
    ArrayList<Runnable> rs;
    synchronized (afterFrame) {
      if (afterFrame.isEmpty()) return;
      rs = new ArrayList<>(afterFrame);
      afterFrame.clear();
    }
    // (as messages: after the frame, in order)
    for (Runnable r : rs) ViewRoot.mainHandler().post(r);
  }
  /** the screen as it is drawn now (UiAutomation.takeScreenshot): the windows, not GL content */
  public static android.graphics.Bitmap screenshot() {
    android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(W, H, android.graphics.Bitmap.Config.ARGB_8888);
    JSObject e = screenElement();
    int ew = elementSize(e, true), eh = elementSize(e, false);
    new Canvas(b).drawBitmap(android.graphics.Bitmap.wrap(e, ew, eh), new android.graphics.Rect(0, 0, ew, eh), new android.graphics.Rect(0, 0, W, H),
        new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG));
    return b;
  }
  @JSBody(params = {"e", "w"}, script = "return w ? e.width : e.height;")
  static native int elementSize(JSObject e, boolean width);
  /** the window manager of a display: its windows go on that display (a2w.Displays) */
  public static WindowManager managerFor(final Display d) {
    if (d == null || d.getDisplayId() == Display.DEFAULT_DISPLAY) return MANAGER;
    return new WindowManager() {
      public void addView(View v, ViewGroup.LayoutParams p) {
        if (!d.isValid()) throw new WindowManager.InvalidDisplayException("Unable to add window " + v + " -- the specified display can not be found");
        Windows.add(v, (WindowManager.LayoutParams) p, null, d.getDisplayId());
      }
      public void updateViewLayout(View v, ViewGroup.LayoutParams p) { Windows.update(v, (WindowManager.LayoutParams) p); }
      public void removeView(View v) { Windows.remove(v); }
      public void removeViewImmediate(View v) { Windows.remove(v); }
      public Display getDefaultDisplay() { return d; }
    };
  }
  /** the display a context's windows go on */
  public static int displayOf(android.content.Context c) {
    try {
      Display d = c == null ? null : c.getDisplay();
      return d == null ? Display.DEFAULT_DISPLAY : d.getDisplayId();
    } catch (RuntimeException e) {
      return Display.DEFAULT_DISPLAY;
    }
  }
  /** a display changed its size: its windows lay out again */
  static void relayoutDisplay(int displayId) {
    for (ViewRoot r : roots) if (r.displayId == displayId) r.requestLayout();
    scheduleFrame(true);
  }
  /** a display went away: its windows go with it */
  static void removeDisplay(int displayId) {
    for (ViewRoot r : new ArrayList<>(roots)) if (r.displayId == displayId && find(r.view) != null) remove(r.view);
  }

  /** the root views of the windows, bottom to top */
  public static java.util.List<View> rootViews() {
    ArrayList<View> l = new ArrayList<>();
    for (ViewRoot r : roots) l.add(r.view);
    return l;
  }
  static ViewRoot find(View v) { for (ViewRoot r : roots) if (r.view == v) return r; return null; }

  /** the system's windows, above the app's (toasts, overlays); a quick settings tile's dialog is a dialog over the shade,
   *  and a dream's window takes focus over the app */
  static boolean systemLayer(int type) {
    // (the starting window covers the activity it is for until that one draws)
    return (type >= WindowManager.LayoutParams.FIRST_SYSTEM_WINDOW && type != WindowManager.LayoutParams.TYPE_QS_DIALOG
        && type != WindowManager.LayoutParams.TYPE_DREAM && type != WindowManager.LayoutParams.TYPE_WALLPAPER)
        || type == WindowManager.LayoutParams.TYPE_APPLICATION_STARTING;
  }
  /** group: the activity window this window belongs to (dialogs), or null for a new top-level window */
  public static ViewRoot add(View v, WindowManager.LayoutParams p, ViewRoot group) { return add(v, p, group, Display.DEFAULT_DISPLAY); }
  public static ViewRoot add(View v, WindowManager.LayoutParams p, ViewRoot group, int displayId) {
    if (find(v) != null) throw new IllegalStateException("View " + v + " has already been added to the window manager.");
    if (displayId != Display.DEFAULT_DISPLAY) {
      Displays.Virtual vd = Displays.byId(displayId);
      if (vd == null) throw new WindowManager.InvalidDisplayException("Unable to add window " + v + " -- the specified display can not be found");
      // (presentations go on presentation displays)
      int t = p.type;
      if ((t == WindowManager.LayoutParams.TYPE_PRESENTATION || t == WindowManager.LayoutParams.TYPE_PRIVATE_PRESENTATION)
          && (vd.display.getFlags() & Display.FLAG_PRESENTATION) == 0) {
        throw new WindowManager.InvalidDisplayException("Unable to add window " + v + " -- the specified display can not be found");
      }
    }
    if (p.type == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY && !A11yServices.isWindowToken(p.token)) {
      // only a connected accessibility service's token adds these
      throw new WindowManager.BadTokenException("Unable to add window -- token " + p.token + " is not valid; is your activity running?");
    }
    if (p.type == WindowManager.LayoutParams.TYPE_INPUT_METHOD && !Imes.isWindowToken(p.token)) {
      // only the bound input method's token adds these
      throw new WindowManager.BadTokenException("Unable to add window -- token " + p.token + " is not valid; is your activity running?");
    }
    if (p.type == WindowManager.LayoutParams.TYPE_DREAM && !Dreams.isWindowToken(p.token)) {
      // only the dream manager's token (the dream going on) adds these
      throw new WindowManager.BadTokenException("Unable to add window -- token " + p.token + " is not valid; is your activity running?");
    }
    if (p.type == WindowManager.LayoutParams.TYPE_WALLPAPER && !Wallpapers.isWindowToken(p.token)) {
      // only the wallpaper manager's tokens (the wallpaper going on, a preview) add these
      throw new WindowManager.BadTokenException("Unable to add window -- token " + p.token + " is not valid; is your activity running?");
    }
    if (p.type == WindowManager.LayoutParams.TYPE_QS_DIALOG && !Shade.isWindowToken(p.token)) {
      // only the shade's token (a tile's click) adds these
      throw new WindowManager.BadTokenException("Unable to add window -- token " + p.token + " is not valid; is your activity running?");
    }
    ViewRoot r = new ViewRoot(v, p);
    r.displayId = displayId;
    r.group = group == null ? r : group;
    int idx = roots.size();
    boolean toast = systemLayer(p.type);
    if (!toast) {
      // stay below system windows (toasts)
      while (idx > 0 && systemLayer(roots.get(idx - 1).lp.type)) idx--;
      if (group != null) {
        // right above the last window of the same group
        int last = -1;
        for (int i = 0; i < roots.size(); i++) if (roots.get(i).group == group) last = i;
        if (last >= 0) idx = Math.min(idx, last + 1);
      }
    }
    // the wallpaper is under every window (a preview of one is over the app)
    if (p.type == WindowManager.LayoutParams.TYPE_WALLPAPER && !Wallpapers.isPreviewToken(p.token)) idx = 0;
    roots.add(idx, r);
    r.attach();
    scheduleFrame(true);
    Wallpapers.windowsChanged();
    return r;
  }
  public static void update(View v, WindowManager.LayoutParams p) {
    ViewRoot r = find(v);
    if (r == null) throw new IllegalArgumentException("View not attached to window manager");
    r.lp.copyFrom(p);
    r.requestLayout();
    Wallpapers.windowsChanged();
  }
  /** the windows added with a token that is no longer valid (a disconnected accessibility service's) go away */
  public static void removeToken(android.os.IBinder token) {
    for (ViewRoot r : new ArrayList<>(roots)) if (r.lp.token == token && find(r.view) != null) remove(r.view);
  }
  /** a window that takes touches: visible, touchable, and not a toast (other system windows, overlays, do) */
  static boolean touchable(ViewRoot r) {
    return r.visible && (r.lp.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) == 0 && r.lp.type != WindowManager.LayoutParams.TYPE_TOAST;
  }
  /** a touchable window under a point: the input method's window only within its touchable insets */
  static boolean takesTouchAt(ViewRoot r, float x, float y) {
    if (!r.contains(x, y)) return false;
    if (r.surface != null && !android.view.ViewHooks.touchableAt(r.surface, (int) (x - r.x), (int) (y - r.y))) return false;
    return r.lp.type != WindowManager.LayoutParams.TYPE_INPUT_METHOD || Imes.touchable(r, x - r.x, y - r.y);
  }
  /** the input method's window showed, hid or resized: the app windows lay out, pan and get insets again */
  static void imeInsetsChanged() {
    for (ViewRoot r : roots) if (r.appWindow() && r.imeAffected()) r.imeChanged();
    scheduleFrame(true);
  }
  public static void remove(View v) {
    ViewRoot r = find(v);
    if (r == null) throw new IllegalArgumentException("View not attached to window manager");
    roots.remove(r);
    if (touchRoot == r) touchRoot = null;
    if (focusRoot == r) { r.setWindowFocus(false); focusRoot = null; }
    r.detach();
    // windows of a removed activity go with it
    if (r.group == r) {
      for (ViewRoot o : new ArrayList<>(roots)) if (o.group == r) { roots.remove(o); o.detach(); if (focusRoot == o) focusRoot = null; }
    }
    scheduleFrame(true);
    Wallpapers.windowsChanged();
  }
  public static void setVisible(View v, boolean vis) {
    ViewRoot r = find(v);
    if (r != null && r.visible != vis) {
      r.visible = vis;
      r.requestLayout();
      scheduleFrame(true);
      if (r.lp.type != WindowManager.LayoutParams.TYPE_WALLPAPER) Wallpapers.windowsChanged();
    }
  }
  public static ViewRoot rootOf(View v) { return find(v); }
  static String debugState() {
    StringBuilder b = new StringBuilder("touch mode ").append(ViewRoot.touchMode).append('\n');
    for (ViewRoot r : roots) b.append(r == focusRoot ? "* " : "  ").append(r.view.getClass().getName()).append(" type=").append(r.lp.type)
        .append(" vis=").append(r.visible).append(" ").append(r.x).append(',').append(r.y).append(' ').append(r.w).append('x').append(r.h)
        .append(" flags=0x").append(Integer.toHexString(r.lp.flags)).append(" title=").append(r.lp.getTitle()).append('\n');
    return b.toString();
  }
  /** the view tree of every window: class, id, bounds, visibility, and a text or drawable hint */
  static String debugViews() {
    StringBuilder b = new StringBuilder();
    for (ViewRoot r : roots) dumpView(b, r.view, 0);
    return b.toString();
  }
  private static void dumpView(StringBuilder b, View v, int depth) {
    for (int i = 0; i < depth; i++) b.append("  ");
    b.append(v.getClass().getName());
    int id = v.getId();
    if (id != View.NO_ID) {
      try { b.append(" #").append(v.getResources().getResourceEntryName(id)); } catch (RuntimeException e) { b.append(" #0x").append(Integer.toHexString(id)); }
    }
    b.append(' ').append(v.getLeft()).append(',').append(v.getTop()).append(' ').append(v.getWidth()).append('x').append(v.getHeight());
    if (v.getVisibility() != View.VISIBLE) b.append(v.getVisibility() == View.GONE ? " GONE" : " INVISIBLE");
    if (v instanceof android.widget.TextView t && t.getText() != null && t.getText().length() > 0) {
      String s = t.getText().toString();
      b.append(" \"").append(s.length() > 40 ? s.substring(0, 40) + "..." : s).append('"');
    }
    if (v.isFocused()) b.append(" FOCUSED");
    else if (v.isFocusable()) b.append(v.isFocusableInTouchMode() ? " focusable(touch)" : " focusable");
    if (v.isSelected()) b.append(" selected");
    if (v instanceof android.widget.AdapterView<?> av) b.append(" sel=").append(av.getSelectedItemPosition()).append(" first=").append(av.getFirstVisiblePosition());
    if (v.getBackground() != null) b.append(" bg=").append(v.getBackground().getClass().getSimpleName());
    if (v instanceof android.widget.ImageView iv && iv.getDrawable() != null) b.append(" img=").append(iv.getDrawable().getClass().getSimpleName())
        .append('(').append(iv.getDrawable().getIntrinsicWidth()).append('x').append(iv.getDrawable().getIntrinsicHeight()).append(')');
    b.append('\n');
    if (v instanceof android.view.ViewGroup g) for (int i = 0; i < g.getChildCount(); i++) dumpView(b, g.getChildAt(i), depth + 1);
  }
  static boolean covered(ViewRoot r) {
    for (int i = roots.size() - 1; i >= 0; i--) {
      ViewRoot o = roots.get(i);
      if (o == r) return false;
      if (o.displayId != r.displayId) continue;
      if (o.visible && !o.firstLayout && o.isFullscreenOpaque()) return true;
    }
    return false;
  }

  public static void addFrameClient(FrameClient c) { if (!clients.contains(c)) clients.add(c); scheduleFrame(false); }
  public static void removeFrameClient(FrameClient c) { clients.remove(c); }

  // ---------------------------------------------------------------- frames
  public static void scheduleFrame(boolean invalidate) {
    // (as Choreographer's traversal barrier) messages wait for the frame an invalidation asks for; an invalidation
    // during a frame (its animations) is drawn in that frame and messages run before the next one
    if (invalidate) { dirty = true; if (!inFrame) android.os.Looper.getMainLooper().getQueue().setBarrier(true); }
    if (!frameScheduled) { frameScheduled = true; requestFrameJS(); }
  }

  static void frame() {
    inFrame = true;
    try { frameInner(); } finally { inFrame = false; }
  }
  private static void frameInner() {
    frameScheduled = false;
    android.os.Looper.getMainLooper().getQueue().setBarrier(false);
    long now = SystemClock.uptimeMillis();
    frameTime = now;
    long vsyncNs = System.nanoTime();
    android.view.Choreographer.mainFrame(now);   // frame callbacks (animations) before layout and drawing
    long traversalNs = System.nanoTime();
    if (screen == null) screen = new Canvas(screenCtx(), W, H);
    for (ViewRoot r : new ArrayList<>(roots)) {
      try {
        if (r.displayId == Display.DEFAULT_DISPLAY || r.embedded) r.traverse(W, H);
        else { int[] size = Displays.size(r.displayId); r.traverse(size[0], size[1]); }
      } catch (Throwable t) { Host.uncaught(t); }
    }
    updateFocus();
    int base = 0;
    // (a starting window covers its activity, which still draws under it: its first frame removes the starting window)
    for (int i = roots.size() - 1; i >= 0; i--) {
      ViewRoot r = roots.get(i);
      if (r.displayId == Display.DEFAULT_DISPLAY && r.visible && r.isFullscreenOpaque() && r.lp.type != WindowManager.LayoutParams.TYPE_APPLICATION_STARTING) { base = i; break; }
    }
    boolean wantFrame = false;
    boolean gl = false;
    for (FrameClient c : new ArrayList<>(clients)) {
      try {
        if (c.isShown()) { gl = true; wantFrame |= c.onFrame(now); }
      } catch (Throwable t) { Host.uncaught(t); }
    }
    showGL(gl);
    for (int i = 0; i < base; i++) {
      if (roots.get(i).displayId != Display.DEFAULT_DISPLAY) continue;
      try { roots.get(i).coveredFrame(); } catch (Throwable t) { Host.uncaught(t); }
    }
    if (dirty) {
      dirty = false;
      clearScreen();
      android.webkit.WebView.beginFrame();
      int save = screen.save();
      for (int i = base; i < roots.size(); i++) {
        if (roots.get(i).displayId != Display.DEFAULT_DISPLAY) continue;
        long drawNs = System.nanoTime();
        try { roots.get(i).draw(screen, now); } catch (Throwable t) { Host.uncaught(t); }
        try { frameMetrics(roots.get(i), vsyncNs, traversalNs, drawNs, System.nanoTime()); } catch (Throwable t) { Host.uncaught(t); }
      }
      // the display's overlay layers (accessibility overlays)
      try { android.view.ViewHooks.drawDisplayOverlay(screen, Display.DEFAULT_DISPLAY); } catch (Throwable t) { Host.uncaught(t); }
      screen.restoreToCount(save);
      android.webkit.WebView.endFrame();
      // the virtual displays: their windows, or the screen mirrored
      if (!Displays.all().isEmpty()) {
        try { Displays.frame(roots, now, screenElement()); } catch (Throwable t) { Host.uncaught(t); }
      }
      if (!roots.isEmpty() && ActivityThread.stackSize() > 0) Processes.firstFrame();   // the start completes (once)
      runAfterFrame();
    }
    if (dirty || wantFrame) scheduleFrame(false);
  }

  /** a frame's stages for the window's frame metrics listeners (FrameMetrics' timing indices) */
  private static void frameMetrics(ViewRoot r, long vsync, long traversal, long draw, long done) {
    if (!(r.view instanceof PhoneWindow.DecorView)) return;
    android.view.Window w = ((PhoneWindow.DecorView) r.view).window();
    if (!w.a2w$wantsFrameMetrics()) return;
    long[] t = new long[23];
    long interval = 16_666_667L;
    t[2] = t[3] = vsync;                    // intended vsync, vsync
    t[5] = t[6] = vsync;                    // input, animations
    t[7] = traversal;                       // traversals
    t[8] = draw;                            // draw
    t[9] = vsync + interval;                // deadline
    t[10] = vsync;                          // frame start
    t[11] = interval;                       // interval
    t[12] = t[13] = t[14] = done;           // sync queued, sync start, issue draw commands
    t[15] = t[16] = done;                   // swap buffers, frame completed
    t[19] = t[20] = done;                   // GPU completed, swap buffers completed
    w.a2w$frameMetrics(t);
  }

  static void updateFocus() {
    ViewRoot top = null;
    for (int i = roots.size() - 1; i >= 0; i--) {
      ViewRoot r = roots.get(i);
      if (r.displayId != Display.DEFAULT_DISPLAY) continue;
      if (!r.visible || (r.lp.flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0 || systemLayer(r.lp.type)) continue;
      if (r.firstLayout) continue;
      top = r; break;
    }
    if (top != focusRoot) {
      ViewRoot old = focusRoot;
      focusRoot = top;
      if (old != null) old.setWindowFocus(false);
      if (top != null) top.setWindowFocus(true);
      TextInput.hide();
    }
  }

  // ---------------------------------------------------------------- input
  static final int MAXP = 10;
  static final int[] pid = new int[MAXP];
  static final float[] px = new float[MAXP], py = new float[MAXP];
  static int pcount;
  static long downTime;

  static ViewRoot hitWindow(float x, float y) {
    for (int i = roots.size() - 1; i >= 0; i--) {
      ViewRoot r = roots.get(i);
      if (r.displayId != Display.DEFAULT_DISPLAY) continue;
      if (!touchable(r)) continue;
      if (takesTouchAt(r, x, y)) return r;
      // a focusable window is touch-modal unless it says otherwise: a touch outside it is "outside" and goes nowhere
      // else; a window watching outside touches is told, and the touch goes on to the windows below
      boolean modal = (r.lp.flags & (WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)) == 0;
      if (modal || (r.lp.flags & WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH) != 0) {
        long t = SystemClock.uptimeMillis();
        MotionEvent o = MotionEvent.obtain(t, t, MotionEvent.ACTION_OUTSIDE, x - r.x, y - r.y, 0);
        r.view.dispatchTouchEvent(o);
      }
      if (modal) return null;
    }
    return null;
  }

  /** Android pointer ids (the lowest free) for the browser's */
  static final int[] aid = new int[MAXP];
  static int tool = MotionEvent.TOOL_TYPE_FINGER, buttons;
  static float pressure = 1;
  /** coalesced samples waiting for the next move: browser id, x, y, age in ms */
  static final java.util.ArrayList<float[]> samples = new java.util.ArrayList<>();
  static void touchSample(int id, float x, float y, float ageMs) { samples.add(new float[] {id, x, y, ageMs}); }

  /** action: 0 down, 1 up, 2 move, 3 cancel; coordinates in screen pixels; tool: Android tool type; buttons: the mouse's */
  static void touch(int action, int id, float x, float y, float press, int toolType, int btns) {
    long t = SystemClock.uptimeMillis();
    int idx = -1;
    for (int i = 0; i < pcount; i++) if (pid[i] == id) idx = i;
    int act, actionButton = 0;
    if (action == 0) {
      if (idx >= 0) { samples.clear(); return; }
      if (pcount == 0) {
        ViewRoot.ensureTouchMode(true);
        touchRoot = hitWindow(x, y);
        downTime = t;
        TextInput.touchedOutside(x, y);
        tool = toolType;
      }
      if (pcount >= MAXP) { samples.clear(); return; }
      int free = 0;
      for (boolean used = true; used; ) { used = false; for (int i = 0; i < pcount; i++) if (aid[i] == free) { used = true; free++; break; } }
      pid[pcount] = id; aid[pcount] = free; px[pcount] = x; py[pcount] = y;
      idx = pcount++;
      act = pcount == 1 ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_POINTER_DOWN | (idx << MotionEvent.ACTION_POINTER_INDEX_SHIFT);
      actionButton = btns & ~buttons;
    } else {
      if (idx < 0) { samples.clear(); return; }
      if (action == 2) act = MotionEvent.ACTION_MOVE;
      else if (action == 3) act = MotionEvent.ACTION_CANCEL;
      else { act = pcount == 1 ? MotionEvent.ACTION_UP : MotionEvent.ACTION_POINTER_UP | (idx << MotionEvent.ACTION_POINTER_INDEX_SHIFT); actionButton = buttons & ~btns; }
    }
    buttons = btns;
    pressure = press;
    ViewRoot r = touchRoot;
    // the shade's pull-down from the top edge (a system gesture: the app's touch is cancelled)
    int shade = idx == 0 || action == 0 && pcount == 1 ? Shade.edge(action, x, y) : Shade.swallowing() ? Shade.SWALLOWED : Shade.APP;
    if (shade == Shade.PULLED && r != null && roots.contains(r)) {
      MotionEvent cancel = MotionEvent.obtain(downTime, t, MotionEvent.ACTION_CANCEL, x - r.x, y - r.y, 0);
      cancel.a2w$fromPage();
      try { r.view.dispatchTouchEvent(cancel); } catch (Throwable th) { Host.uncaught(th); }
      cancel.recycle();
    }
    if (shade != Shade.APP) {
      // (the rest of the touch is the shade's)
    } else if (DragDrop.active()) {
      // a drag in progress takes the pointer: its moves and release are the drag's
      if (idx == 0) try { DragDrop.touch(r, action, x, y); } catch (Throwable th) { Host.uncaught(th); }
    } else if (r != null && roots.contains(r)) {
      float[] xs = new float[pcount], ys = new float[pcount];
      int[] ids = new int[pcount];
      for (int i = 0; i < pcount; i++) { ids[i] = aid[i]; xs[i] = px[i] - r.x; ys[i] = py[i] - r.y; }
      if (idx >= 0) { xs[idx] = x - r.x; ys[idx] = y - r.y; }
      MotionEvent e = MotionEvent.obtain(downTime, t, act, pcount, ids, xs, ys, metaState);
      e.a2w$fromPage();
      e.a2wSetRawOffset(r.x, r.y);
      e.a2wSetPointer(tool, tool == MotionEvent.TOOL_TYPE_MOUSE ? btns : 0, tool == MotionEvent.TOOL_TYPE_MOUSE ? actionButton : 0, press);
      if (action == 2 && !samples.isEmpty()) {
        // the browser's coalesced moves become the event's history
        float[] hx = new float[pcount], hy = new float[pcount];
        for (int i = 0; i < pcount; i++) { hx[i] = px[i] - r.x; hy[i] = py[i] - r.y; }
        for (float[] smp : samples) {
          int k = -1;
          for (int i = 0; i < pcount; i++) if (pid[i] == (int) smp[0]) k = i;
          if (k < 0) continue;
          hx[k] = smp[1] - r.x; hy[k] = smp[2] - r.y;
          e.a2wAddHistory((long) ((t - smp[3]) * 1000000L), hx.clone(), hy.clone());
        }
      }
      boolean taken = false;
      if (A11yServices.wantsTouch()) {
        // the accessibility services that take the page's touches (motion event sources, touch interaction)
        MotionEvent s = MotionEvent.obtain(e);
        s.offsetLocation(r.x, r.y);
        try { taken = A11yServices.interceptTouch(s); } catch (Throwable th) { Host.uncaught(th); }
        s.recycle();
      }
      if (!taken) try { r.view.dispatchTouchEvent(e); } catch (Throwable th) { Host.uncaught(th); }
      // a window that shows the wallpaper shares its touches with it (the input dispatcher's duplicate to wallpaper)
      if (!taken && (r.lp.flags & WindowManager.LayoutParams.FLAG_SHOW_WALLPAPER) != 0) {
        try { Wallpapers.touch(e, r.x, r.y); } catch (Throwable th) { Host.uncaught(th); }
      }
    }
    samples.clear();
    if (idx >= 0) { px[idx] = x; py[idx] = y; }
    if (action == 1 || action == 3) {
      if (action == 3) pcount = 0;
      else {
        for (int i = idx; i < pcount - 1; i++) { pid[i] = pid[i + 1]; aid[i] = aid[i + 1]; px[i] = px[i + 1]; py[i] = py[i + 1]; }
        pcount--;
      }
      if (pcount == 0) { touchRoot = null; buttons = 0; }
    }
  }

  // ---- mouse hover and wheel: generic motion events to the window under the pointer
  static ViewRoot hoverRoot;
  static ViewRoot windowAt(float x, float y) {
    for (int i = roots.size() - 1; i >= 0; i--) {
      ViewRoot r = roots.get(i);
      if (r.embedded || !touchable(r)) continue;
      if (takesTouchAt(r, x, y)) return r;
      if ((r.lp.flags & (WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)) == 0) return null;
    }
    return null;
  }
  private static void generic(ViewRoot r, int action, float x, float y, float hscroll, float vscroll) {
    if (r == null || !roots.contains(r)) return;
    long t = SystemClock.uptimeMillis();
    MotionEvent e = MotionEvent.obtain(t, t, action, 1, new int[] {0}, new float[] {x - r.x}, new float[] {y - r.y}, metaState);
    e.a2wSetRawOffset(r.x, r.y);
    e.a2wSetPointer(MotionEvent.TOOL_TYPE_MOUSE, buttons, 0, 0);
    if (action == MotionEvent.ACTION_SCROLL) {
      MotionEvent.PointerCoords c = new MotionEvent.PointerCoords();
      e.getPointerCoords(0, c);
      c.setAxisValue(MotionEvent.AXIS_HSCROLL, hscroll);
      c.setAxisValue(MotionEvent.AXIS_VSCROLL, vscroll);
      MotionEvent.PointerProperties pp = new MotionEvent.PointerProperties();
      e.getPointerProperties(0, pp);
      e = MotionEvent.obtain(t, t, action, 1, new MotionEvent.PointerProperties[] {pp}, new MotionEvent.PointerCoords[] {c}, metaState, buttons, 1, 1, 0, 0,
          android.view.InputDevice.SOURCE_MOUSE, 0);
      e.a2wSetRawOffset(r.x, r.y);
    }
    e.a2w$fromPage();
    try { r.view.dispatchGenericMotionEvent(e); } catch (Throwable th) { Host.uncaught(th); }
  }
  /** action: MotionEvent.ACTION_HOVER_MOVE, _ENTER or _EXIT */
  static void hover(int action, float x, float y) {
    ViewRoot r = action == MotionEvent.ACTION_HOVER_EXIT ? null : windowAt(x, y);
    if (r != hoverRoot) {
      if (hoverRoot != null) generic(hoverRoot, MotionEvent.ACTION_HOVER_EXIT, x, y, 0, 0);
      hoverRoot = r;
      if (r != null) generic(r, MotionEvent.ACTION_HOVER_ENTER, x, y, 0, 0);
      return;
    }
    if (r != null && action == MotionEvent.ACTION_HOVER_MOVE) generic(r, action, x, y, 0, 0);
  }
  static void scroll(float x, float y, float h, float v) { ViewRoot.ensureTouchMode(true); generic(windowAt(x, y), MotionEvent.ACTION_SCROLL, x, y, h, v); }

  /** the keyboard's meta state, as the page last reported it */
  static int metaState;
  /** the shade's key (KEYCODE_NOTIFICATION, Meta+N) was taken down: its up is taken too */
  static int shadeKey;
  static void key(int code, boolean down, int repeat, int meta) {
    metaState = meta;
    // the system's shortcuts for the notification shade (PhoneWindowManager, before the app)
    if (down && (code == KeyEvent.KEYCODE_NOTIFICATION || code == KeyEvent.KEYCODE_N && (meta & KeyEvent.META_META_ON) != 0)) {
      if (repeat == 0) Shade.toggle();
      shadeKey = code;
      return;
    }
    if (!down && code == shadeKey && shadeKey != 0) { shadeKey = 0; return; }
    ViewRoot r = focusRoot;
    long t = SystemClock.uptimeMillis();
    KeyEvent e = new KeyEvent(t, t, down ? KeyEvent.ACTION_DOWN : KeyEvent.ACTION_UP, code, repeat, meta, 0, 0, 0, android.view.InputDevice.SOURCE_KEYBOARD);
    e.a2w$fromPage();
    // the accessibility services that filter key events see it first
    if (!A11yServices.anyBound() || !A11yServices.filterKey(e)) {
    boolean handled = false;
    if (r != null) try { handled = r.processKey(e); } catch (Throwable th) { Host.uncaught(th); }
    // media keys no window handled go to the media key session (PhoneWindow -> MediaSessionManager)
    if (!handled && KeyEvent.isMediaSessionKey(code)) MediaSessions.dispatchMediaKey(e);
    // the assist keys no window took: the digital assistant (as the system's assist gesture)
    if (!handled && down && repeat == 0 && (code == KeyEvent.KEYCODE_ASSIST || code == KeyEvent.KEYCODE_VOICE_ASSIST)) Voice.assistKey();
    }
  }
  /** Instrumentation's injected key: through the key window's full input path */
  public static boolean injectKey(KeyEvent e) {
    ViewRoot r = focusRoot;
    if (r == null) return false;
    return r.processKey(e);
  }
  /** an activity's windows, bottom to top: its own and those of its group (dialogs, popups) */
  public static ArrayList<ViewRoot> windowsOf(android.app.Activity a) {
    ArrayList<ViewRoot> l = new ArrayList<>();
    android.view.Window w = a.getWindow();
    ViewRoot own = w instanceof PhoneWindow ? ((PhoneWindow) w).root() : null;
    if (own == null) return l;
    for (ViewRoot r : roots) if (r == own || r.group == own) l.add(r);
    return l;
  }
  /** the window list, bottom to top (UiAutomation's windows) */
  public static java.util.List<ViewRoot> roots() { return new ArrayList<>(roots); }
  /** the focused window (the active one) */
  public static ViewRoot activeRoot() { return focusRoot; }
  /** an injected touch event in screen coordinates (UiAutomation, the input manager's injection): to the window under it */
  private static ViewRoot screenTouchRoot;
  public static boolean injectScreenTouch(MotionEvent e) {
    int a = e.getActionMasked();
    // the shade's pull-down, as for the page's touches
    int am = a == MotionEvent.ACTION_DOWN ? 0 : a == MotionEvent.ACTION_UP ? 1 : a == MotionEvent.ACTION_MOVE ? 2 : a == MotionEvent.ACTION_CANCEL ? 3 : -1;
    int shade = am < 0 ? Shade.APP : Shade.edge(am, e.getRawX(), e.getRawY());
    if (shade != Shade.APP) {
      ViewRoot was = screenTouchRoot;
      screenTouchRoot = null;
      if (shade == Shade.PULLED && was != null && roots.contains(was)) {
        MotionEvent cancel = MotionEvent.obtain(e);
        cancel.setAction(MotionEvent.ACTION_CANCEL);
        cancel.offsetLocation(-was.x, -was.y);
        try { was.view.dispatchTouchEvent(cancel); } finally { cancel.recycle(); }
      }
      return true;
    }
    ViewRoot r = screenTouchRoot;
    if (a == MotionEvent.ACTION_DOWN || r == null) r = hitWindow(e.getX(), e.getY());
    if (r == null) return false;
    screenTouchRoot = a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL ? null : r;
    if (a == MotionEvent.ACTION_DOWN) ViewRoot.ensureTouchMode(true);
    MotionEvent w = MotionEvent.obtain(e);
    w.offsetLocation(-r.x, -r.y);
    try { return r.view.dispatchTouchEvent(w); } finally { w.recycle(); }
  }
  /** Instrumentation's injected touch event (window coordinates of the top touchable window) */
  public static boolean injectTouch(MotionEvent e) {
    ViewRoot r = null;
    for (int i = roots.size() - 1; i >= 0 && r == null; i--) { ViewRoot c = roots.get(i); if (c.displayId == Display.DEFAULT_DISPLAY && c.visible && (c.lp.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) == 0) r = c; }
    if (r == null) return false;
    int a = e.getActionMasked();
    float sx = e.getX() + r.x, sy = e.getY() + r.y;
    if (a == MotionEvent.ACTION_DOWN) { ViewRoot.ensureTouchMode(true); injectedDown = true; }
    else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) injectedDown = false;
    injectedX = sx;
    injectedY = sy;
    if (DragDrop.active()) {
      // a drag takes the injected pointer as it takes the page's
      DragDrop.touch(r, a == MotionEvent.ACTION_MOVE ? 2 : a == MotionEvent.ACTION_UP ? 1 : a == MotionEvent.ACTION_CANCEL ? 3 : 0, sx, sy);
      return true;
    }
    return r.view.dispatchTouchEvent(e);
  }
  /** an injected gesture's pointer (Instrumentation): whether it is down, and where on the screen */
  static boolean injectedDown;
  static float injectedX, injectedY;
}
