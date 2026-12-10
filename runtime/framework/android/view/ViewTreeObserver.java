package android.view;

import java.util.concurrent.CopyOnWriteArrayList;

public final class ViewTreeObserver {
  public interface OnGlobalFocusChangeListener { void onGlobalFocusChanged(View oldFocus, View newFocus); }
  public interface OnGlobalLayoutListener { void onGlobalLayout(); }
  public interface OnPreDrawListener { boolean onPreDraw(); }
  public interface OnDrawListener { void onDraw(); }
  public interface OnTouchModeChangeListener { void onTouchModeChanged(boolean isInTouchMode); }
  public interface OnScrollChangedListener { void onScrollChanged(); }
  public interface OnWindowFocusChangeListener { void onWindowFocusChanged(boolean hasFocus); }
  public interface OnWindowAttachListener { void onWindowAttached(); void onWindowDetached(); }
  public interface OnWindowVisibilityChangeListener { void onWindowVisibilityChanged(int visibility); }

  CopyOnWriteArrayList<OnGlobalFocusChangeListener> focus;
  CopyOnWriteArrayList<OnGlobalLayoutListener> layout;
  CopyOnWriteArrayList<OnPreDrawListener> preDraw;
  CopyOnWriteArrayList<OnDrawListener> draw;
  CopyOnWriteArrayList<OnTouchModeChangeListener> touch;
  CopyOnWriteArrayList<OnScrollChangedListener> scroll;
  CopyOnWriteArrayList<OnWindowFocusChangeListener> wfocus;
  CopyOnWriteArrayList<OnWindowAttachListener> wattach;
  CopyOnWriteArrayList<OnWindowVisibilityChangeListener> wvisibility;
  CopyOnWriteArrayList<java.util.function.Consumer<java.util.List<android.graphics.Rect>>> gestureRects;
  java.util.ArrayList<Runnable> frameCommit;
  private boolean alive = true;

  public ViewTreeObserver() {}
  void merge(ViewTreeObserver o) {
    if (o.focus != null) { if (focus == null) focus = new CopyOnWriteArrayList<>(); focus.addAll(o.focus); }
    if (o.layout != null) { if (layout == null) layout = new CopyOnWriteArrayList<>(); layout.addAll(o.layout); }
    if (o.preDraw != null) { if (preDraw == null) preDraw = new CopyOnWriteArrayList<>(); preDraw.addAll(o.preDraw); }
    if (o.draw != null) { if (draw == null) draw = new CopyOnWriteArrayList<>(); draw.addAll(o.draw); }
    if (o.touch != null) { if (touch == null) touch = new CopyOnWriteArrayList<>(); touch.addAll(o.touch); }
    if (o.scroll != null) { if (scroll == null) scroll = new CopyOnWriteArrayList<>(); scroll.addAll(o.scroll); }
    if (o.wfocus != null) { if (wfocus == null) wfocus = new CopyOnWriteArrayList<>(); wfocus.addAll(o.wfocus); }
    if (o.wattach != null) { if (wattach == null) wattach = new CopyOnWriteArrayList<>(); wattach.addAll(o.wattach); }
    if (o.wvisibility != null) { if (wvisibility == null) wvisibility = new CopyOnWriteArrayList<>(); wvisibility.addAll(o.wvisibility); }
    if (o.gestureRects != null) { if (gestureRects == null) gestureRects = new CopyOnWriteArrayList<>(); gestureRects.addAll(o.gestureRects); }
    if (o.frameCommit != null) { if (frameCommit == null) frameCommit = new java.util.ArrayList<>(); frameCommit.addAll(o.frameCommit); }
    o.alive = false;
  }
  public boolean isAlive() { return alive; }
  public void addOnGlobalFocusChangeListener(OnGlobalFocusChangeListener l) { if (focus == null) focus = new CopyOnWriteArrayList<>(); focus.add(l); }
  public void removeOnGlobalFocusChangeListener(OnGlobalFocusChangeListener l) { if (focus != null) focus.remove(l); }
  public void addOnGlobalLayoutListener(OnGlobalLayoutListener l) { if (layout == null) layout = new CopyOnWriteArrayList<>(); layout.add(l); }
  public void removeGlobalOnLayoutListener(OnGlobalLayoutListener l) { removeOnGlobalLayoutListener(l); }
  public void removeOnGlobalLayoutListener(OnGlobalLayoutListener l) { if (layout != null) layout.remove(l); }
  public void addOnPreDrawListener(OnPreDrawListener l) { if (preDraw == null) preDraw = new CopyOnWriteArrayList<>(); preDraw.add(l); }
  public void removeOnPreDrawListener(OnPreDrawListener l) { if (preDraw != null) preDraw.remove(l); }
  public void addOnDrawListener(OnDrawListener l) { if (draw == null) draw = new CopyOnWriteArrayList<>(); draw.add(l); }
  public void removeOnDrawListener(OnDrawListener l) { if (draw != null) draw.remove(l); }
  public void addOnTouchModeChangeListener(OnTouchModeChangeListener l) { if (touch == null) touch = new CopyOnWriteArrayList<>(); touch.add(l); }
  public void removeOnTouchModeChangeListener(OnTouchModeChangeListener l) { if (touch != null) touch.remove(l); }
  public void addOnScrollChangedListener(OnScrollChangedListener l) { if (scroll == null) scroll = new CopyOnWriteArrayList<>(); scroll.add(l); }
  public void removeOnScrollChangedListener(OnScrollChangedListener l) { if (scroll != null) scroll.remove(l); }
  public void addOnWindowFocusChangeListener(OnWindowFocusChangeListener l) { if (wfocus == null) wfocus = new CopyOnWriteArrayList<>(); wfocus.add(l); }
  public void removeOnWindowFocusChangeListener(OnWindowFocusChangeListener l) { if (wfocus != null) wfocus.remove(l); }

  public final void dispatchOnGlobalFocusChange(View o, View n) { if (focus != null) for (OnGlobalFocusChangeListener l : focus) l.onGlobalFocusChanged(o, n); }
  public final void dispatchOnGlobalLayout() { if (layout != null) for (OnGlobalLayoutListener l : layout) l.onGlobalLayout(); }
  public final boolean dispatchOnPreDraw() { boolean cancel = false; if (preDraw != null) for (OnPreDrawListener l : preDraw) cancel |= !l.onPreDraw(); return cancel; }
  public final void dispatchOnDraw() { if (draw != null) for (OnDrawListener l : draw) l.onDraw(); }
  final void dispatchOnTouchModeChanged(boolean t) { if (touch != null) for (OnTouchModeChangeListener l : touch) l.onTouchModeChanged(t); }
  final void dispatchOnScrollChanged() { if (scroll != null) for (OnScrollChangedListener l : scroll) l.onScrollChanged(); }
  public void addOnWindowAttachListener(OnWindowAttachListener l) { checkIsAlive(); if (wattach == null) wattach = new CopyOnWriteArrayList<>(); wattach.add(l); }
  public void removeOnWindowAttachListener(OnWindowAttachListener l) { checkIsAlive(); if (wattach != null) wattach.remove(l); }
  public void addOnWindowVisibilityChangeListener(OnWindowVisibilityChangeListener l) { checkIsAlive(); if (wvisibility == null) wvisibility = new CopyOnWriteArrayList<>(); wvisibility.add(l); }
  public void removeOnWindowVisibilityChangeListener(OnWindowVisibilityChangeListener l) { checkIsAlive(); if (wvisibility != null) wvisibility.remove(l); }
  /** listeners hear the window's exclusion rectangles (in window coordinates) when they change */
  public void addOnSystemGestureExclusionRectsChangedListener(java.util.function.Consumer<java.util.List<android.graphics.Rect>> l) {
    checkIsAlive();
    if (gestureRects == null) gestureRects = new CopyOnWriteArrayList<>();
    gestureRects.add(l);
  }
  public void removeOnSystemGestureExclusionRectsChangedListener(java.util.function.Consumer<java.util.List<android.graphics.Rect>> l) {
    checkIsAlive();
    if (gestureRects != null) gestureRects.remove(l);
  }
  /** runs once, after the next frame is drawn */
  public void registerFrameCommitCallback(Runnable callback) {
    checkIsAlive();
    java.util.Objects.requireNonNull(callback);
    if (frameCommit == null) frameCommit = new java.util.ArrayList<>();
    frameCommit.add(callback);
  }
  public boolean unregisterFrameCommitCallback(Runnable callback) {
    checkIsAlive();
    java.util.Objects.requireNonNull(callback);
    return frameCommit != null && frameCommit.remove(callback);
  }
  private void checkIsAlive() {
    if (!alive) throw new IllegalStateException("This ViewTreeObserver is not alive, call getViewTreeObserver() again");
  }
  /** (runtime) the window was attached or detached */
  public final void dispatchOnWindowAttachedChange(boolean attached) {
    if (wattach != null) for (OnWindowAttachListener l : wattach) { if (attached) l.onWindowAttached(); else l.onWindowDetached(); }
  }
  /** (runtime) the window was shown or hidden */
  public final void dispatchOnWindowVisibilityChange(int visibility) {
    if (wvisibility != null) for (OnWindowVisibilityChangeListener l : wvisibility) l.onWindowVisibilityChanged(visibility);
  }
  /** (runtime) a frame was drawn */
  public final void dispatchFrameCommit() {
    if (frameCommit == null || frameCommit.isEmpty()) return;
    java.util.ArrayList<Runnable> run = frameCommit;
    frameCommit = null;
    for (Runnable r : run) r.run();
  }
  private java.util.List<android.graphics.Rect> mLastGestureRects = java.util.Collections.emptyList();
  /** (runtime) the window's exclusion rectangles, told to the listeners when they changed */
  public final void dispatchSystemGestureExclusionRects(java.util.List<android.graphics.Rect> rects) {
    if (rects.equals(mLastGestureRects)) return;
    mLastGestureRects = rects;
    if (gestureRects != null) for (java.util.function.Consumer<java.util.List<android.graphics.Rect>> l : gestureRects) l.accept(new java.util.ArrayList<>(rects));
  }
  /** (runtime) the exclusion rectangles of a window's views, collected when someone listens */
  public final void a2w$updateGestureRects(View root) {
    if (gestureRects == null || gestureRects.isEmpty() || root == null) return;
    java.util.ArrayList<android.graphics.Rect> out = new java.util.ArrayList<>();
    collectGestureRects(root, out);
    dispatchSystemGestureExclusionRects(out);
  }
  private static void collectGestureRects(View v, java.util.List<android.graphics.Rect> out) {
    if (v.getVisibility() != View.VISIBLE) return;
    java.util.List<android.graphics.Rect> rects = v.getSystemGestureExclusionRects();
    if (!rects.isEmpty()) {
      int[] at = new int[2];
      v.getLocationInWindow(at);
      for (android.graphics.Rect r : rects) {
        android.graphics.Rect w = new android.graphics.Rect(r);
        if (!w.intersect(0, 0, v.getWidth(), v.getHeight())) continue;
        w.offset(at[0], at[1]);
        out.add(w);
      }
    }
    if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) collectGestureRects(((ViewGroup) v).getChildAt(i), out);
  }
  public final void dispatchOnWindowFocusChange(boolean f) { if (wfocus != null) for (OnWindowFocusChangeListener l : wfocus) l.onWindowFocusChanged(f); }
}
