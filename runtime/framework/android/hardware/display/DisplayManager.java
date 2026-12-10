// From the Android SDK's declaration (tools/genapi.sh), moved here so the runtime can create it as a system service.
// The page's screen is the default display; the app's virtual displays (a2w.Displays) are the others.
package android.hardware.display;

public final class DisplayManager {
  public static final java.lang.String DISPLAY_CATEGORY_PRESENTATION = "android.hardware.display.category.PRESENTATION";
  public static final int MATCH_CONTENT_FRAMERATE_ALWAYS = 2;
  public static final int MATCH_CONTENT_FRAMERATE_NEVER = 0;
  public static final int MATCH_CONTENT_FRAMERATE_SEAMLESSS_ONLY = 1;
  public static final int MATCH_CONTENT_FRAMERATE_UNKNOWN = -1;
  public static final int VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR = 16;
  public static final int VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY = 8;
  public static final int VIRTUAL_DISPLAY_FLAG_PRESENTATION = 2;
  public static final int VIRTUAL_DISPLAY_FLAG_PUBLIC = 1;
  public static final int VIRTUAL_DISPLAY_FLAG_SECURE = 4;
  /** @hide the flags only the system may use */
  public static final int VIRTUAL_DISPLAY_FLAG_CAN_SHOW_WITH_INSECURE_KEYGUARD = 1 << 5, VIRTUAL_DISPLAY_FLAG_SUPPORTS_TOUCH = 1 << 6,
      VIRTUAL_DISPLAY_FLAG_ROTATES_WITH_CONTENT = 1 << 7, VIRTUAL_DISPLAY_FLAG_DESTROY_CONTENT_ON_REMOVAL = 1 << 8,
      VIRTUAL_DISPLAY_FLAG_SHOULD_SHOW_SYSTEM_DECORATIONS = 1 << 9, VIRTUAL_DISPLAY_FLAG_TRUSTED = 1 << 10,
      VIRTUAL_DISPLAY_FLAG_OWN_DISPLAY_GROUP = 1 << 11, VIRTUAL_DISPLAY_FLAG_ALWAYS_UNLOCKED = 1 << 12,
      VIRTUAL_DISPLAY_FLAG_TOUCH_FEEDBACK_DISABLED = 1 << 13, VIRTUAL_DISPLAY_FLAG_OWN_FOCUS = 1 << 14,
      VIRTUAL_DISPLAY_FLAG_DEVICE_DISPLAY_GROUP = 1 << 15, VIRTUAL_DISPLAY_FLAG_STEAL_TOP_FOCUS_DISABLED = 1 << 16;
  private final android.content.Context mContext;
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public DisplayManager(a2w.Hidden hidden) { this(a2w.ActivityThread.baseContext()); }
  /** @hide */
  public DisplayManager(android.content.Context context) { mContext = context; }
  // ---------------------------------------------------------------- virtual displays
  public VirtualDisplay createVirtualDisplay(String name, int width, int height, int densityDpi, android.view.Surface surface, int flags) {
    return createVirtualDisplay(name, width, height, densityDpi, surface, flags, null, null);
  }
  public VirtualDisplay createVirtualDisplay(String name, int width, int height, int densityDpi, android.view.Surface surface, int flags,
      VirtualDisplay.Callback callback, android.os.Handler handler) {
    VirtualDisplayConfig.Builder builder = new VirtualDisplayConfig.Builder(name, width, height, densityDpi).setFlags(flags);
    if (surface != null) builder.setSurface(surface);
    return createVirtualDisplay(null, builder.build(), callback, handler);
  }
  public VirtualDisplay createVirtualDisplay(VirtualDisplayConfig config) { return createVirtualDisplay(config, null, null); }
  public VirtualDisplay createVirtualDisplay(VirtualDisplayConfig config, android.os.Handler handler, VirtualDisplay.Callback callback) {
    return createVirtualDisplay(null, config, callback, handler);
  }
  /** @hide a virtual display, for a media projection or not */
  public VirtualDisplay createVirtualDisplay(android.media.projection.MediaProjection projection, VirtualDisplayConfig config,
      VirtualDisplay.Callback callback, android.os.Handler handler) {
    if (config == null) throw new IllegalArgumentException("virtualDisplayConfig must not be null");
    int flags = config.getFlags();
    Object token = null;
    if (projection != null) {
      token = projection.getProjection();
      flags = android.media.projection.MediaProjection.a2w$applyVirtualDisplayFlags(projection, flags);
    }
    a2w.Displays.Virtual v = a2w.Displays.create(config, token, flags, callback, handler, mContext.getPackageName());
    if (projection != null) android.media.projection.MediaProjection.a2w$displayCreated(projection, v.display.getDisplayId());
    return new VirtualDisplay(v, config.getSurface());
  }

  // ---------------------------------------------------------------- displays
  /** the page's screen, or one of the app's virtual displays */
  public android.view.Display getDisplay(int displayId) {
    if (displayId == android.view.Display.DEFAULT_DISPLAY) return android.view.Display.DEFAULT;
    a2w.Displays.Virtual v = a2w.Displays.byId(displayId);
    return v == null ? null : v.display;
  }
  public android.view.Display[] getDisplays() {
    java.util.ArrayList<android.view.Display> l = new java.util.ArrayList<>();
    l.add(android.view.Display.DEFAULT);
    for (a2w.Displays.Virtual v : a2w.Displays.all()) l.add(v.display);
    return l.toArray(new android.view.Display[0]);
  }
  /** the displays of the category: all for none; the presentation displays (not the screen) for presentations */
  public android.view.Display[] getDisplays(java.lang.String category) {
    if (category == null) return getDisplays();
    java.util.ArrayList<android.view.Display> l = new java.util.ArrayList<>();
    if (DISPLAY_CATEGORY_PRESENTATION.equals(category)) {
      for (a2w.Displays.Virtual v : a2w.Displays.all()) if ((v.display.getFlags() & android.view.Display.FLAG_PRESENTATION) != 0) l.add(v.display);
    }
    return l.toArray(new android.view.Display[0]);
  }
  /** the screen shows no HDR: nothing is converted */
  public android.hardware.display.HdrConversionMode getHdrConversionMode() { return new HdrConversionMode(HdrConversionMode.HDR_CONVERSION_PASSTHROUGH); }
  /** the settings' default: switch only when seamless */
  public int getMatchContentFrameRateUserPreference() { return MATCH_CONTENT_FRAMERATE_SEAMLESSS_ONLY; }
  public void registerDisplayListener(android.hardware.display.DisplayManager.DisplayListener listener, android.os.Handler handler) {
    if (listener == null) throw new IllegalArgumentException("listener must not be null");
    android.os.Looper looper = handler != null ? handler.getLooper() : android.os.Looper.myLooper();
    if (looper == null) looper = android.os.Looper.getMainLooper();
    synchronized (sListeners) {
      for (Object[] e : sListeners) if (e[0] == listener) return;
      sListeners.add(new Object[] {listener, new android.os.Handler(looper)});
    }
  }
  public void unregisterDisplayListener(android.hardware.display.DisplayManager.DisplayListener listener) {
    if (listener == null) throw new IllegalArgumentException("listener must not be null");
    synchronized (sListeners) { sListeners.removeIf(e -> e[0] == listener); }
  }

  private static final java.util.ArrayList<Object[]> sListeners = new java.util.ArrayList<>();
  /** (runtime) the screen changed (its size, its orientation): the listeners hear of display 0 */
  public static void a2w$displayChanged(int displayId) { a2w$displayEvent(displayId, a2w$CHANGED); }
  /** (runtime) the display events */
  public static final int a2w$ADDED = 1, a2w$CHANGED = 2, a2w$REMOVED = 3;
  /** (runtime) a display was added, changed or removed: the listeners hear of it on their handlers */
  public static void a2w$displayEvent(int displayId, int event) {
    java.util.ArrayList<Object[]> l;
    synchronized (sListeners) { l = new java.util.ArrayList<>(sListeners); }
    for (Object[] e : l) {
      DisplayListener d = (DisplayListener) e[0];
      ((android.os.Handler) e[1]).post(() -> {
        synchronized (sListeners) { boolean still = false; for (Object[] x : sListeners) if (x[0] == d) still = true; if (!still) return; }
        if (event == a2w$ADDED) d.onDisplayAdded(displayId);
        else if (event == a2w$REMOVED) d.onDisplayRemoved(displayId);
        else d.onDisplayChanged(displayId);
      });
    }
  }

    public interface DisplayListener {
    void onDisplayAdded(int p0);
    void onDisplayChanged(int p0);
    void onDisplayRemoved(int p0);
  }
}
