package android.view;

/** Package-private View internals the web window system needs. */
public final class ViewHooks {
  private ViewHooks() {}
  public static void setParent(View v, ViewParent p) { v.mParent = p; }
  /** a SurfaceView's holder callbacks, in the order they were added */
  public static SurfaceHolder.Callback[] surfaceCallbacks(SurfaceView v) { return v.mCallbacks.toArray(new SurfaceHolder.Callback[0]); }
  public static void attach(View v, View.AttachInfo info) { v.dispatchAttachedToWindow(info, View.VISIBLE); }
  public static void detach(View v) { v.dispatchDetachedFromWindow(); }
  public static View.AttachInfo attachInfo(View v) { return v.mAttachInfo; }
  public static void touchModeChanged(View.AttachInfo ai, boolean inTouchMode) { ai.treeObserver.dispatchOnTouchModeChanged(inTouchMode); }

  // ---- a window's root SurfaceControl (WindowSurface)
  /** the window's root surface, made when first asked for */
  public static AttachedSurfaceControl rootSurface(a2w.ViewRoot r) {
    if (r.surface == null) r.surface = new WindowSurface(r);
    return (AttachedSurfaceControl) r.surface;
  }
  /** the window's layers: those under its views (below) or over them */
  public static void drawRootLayers(android.graphics.Canvas c, Object surface, boolean below) {
    if (surface instanceof WindowSurface) SurfaceControl.drawChildren(c, ((WindowSurface) surface).surfaceControl.mLayer, below);
  }
  /** the transactions waiting for the window's next frame */
  public static void applyOnDraw(Object surface) {
    if (surface instanceof WindowSurface) ((WindowSurface) surface).applyPending();
  }
  // ---- a display's overlay layer (accessibility overlays): drawn over the display's windows
  private static final java.util.HashMap<Integer, SurfaceControl> DISPLAY_OVERLAYS = new java.util.HashMap<>();
  public static SurfaceControl displayOverlay(int displayId) {
    synchronized (DISPLAY_OVERLAYS) {
      SurfaceControl sc = DISPLAY_OVERLAYS.get(displayId);
      if (sc == null) DISPLAY_OVERLAYS.put(displayId, sc = SurfaceControl.forView(null, null, "AccessibilityOverlay[" + displayId + "]"));
      return sc;
    }
  }
  public static void drawDisplayOverlay(android.graphics.Canvas c, int displayId) {
    SurfaceControl sc;
    synchronized (DISPLAY_OVERLAYS) { sc = DISPLAY_OVERLAYS.get(displayId); }
    if (sc == null) return;
    SurfaceControl.drawChildren(c, sc.mLayer, true);
    SurfaceControl.drawChildren(c, sc.mLayer, false);
  }

  /** whether the window takes a touch at the point (window coordinates): within its touchable region, if set */
  public static boolean touchableAt(Object surface, int x, int y) {
    android.graphics.Region r = surface instanceof WindowSurface ? ((WindowSurface) surface).touchableRegion : null;
    return r == null || r.contains(x, y);
  }
}
