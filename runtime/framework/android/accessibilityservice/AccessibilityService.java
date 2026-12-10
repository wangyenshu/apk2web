// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.accessibilityservice;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.ColorSpace;
import android.graphics.Region;
import android.hardware.HardwareBuffer;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.util.SparseArray;
import android.view.Display;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

/**
 * An accessibility service of the app: the runtime binds it as the system does once the user turns it on
 * (a2w.A11yServices: Settings' accessibility screen asks, and the choice is kept in the secure settings), sends it the
 * accessibility events of the app's windows its info asks for, and answers its window, node and action queries from
 * those windows. Gestures become touch events in screen coordinates, global actions key presses, screenshots copies of
 * the screen; the magnification and soft keyboard controllers keep their state and tell their listeners (the page is
 * not magnified), and the page has no accessibility button, fingerprint sensor or braille display.
 */
public abstract class AccessibilityService extends android.app.Service {
  public static final java.lang.String SERVICE_INTERFACE = "android.accessibilityservice.AccessibilityService";
  public static final java.lang.String SERVICE_META_DATA = "android.accessibilityservice";
  public static final int ERROR_TAKE_SCREENSHOT_INTERNAL_ERROR = 1;
  public static final int ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT = 3;
  public static final int ERROR_TAKE_SCREENSHOT_INVALID_DISPLAY = 4;
  public static final int ERROR_TAKE_SCREENSHOT_INVALID_WINDOW = 5;
  public static final int ERROR_TAKE_SCREENSHOT_NO_ACCESSIBILITY_ACCESS = 2;
  public static final int ERROR_TAKE_SCREENSHOT_SECURE_WINDOW = 6;
  public static final int GESTURE_2_FINGER_DOUBLE_TAP = 20;
  public static final int GESTURE_2_FINGER_DOUBLE_TAP_AND_HOLD = 40;
  public static final int GESTURE_2_FINGER_SINGLE_TAP = 19;
  public static final int GESTURE_2_FINGER_SWIPE_DOWN = 26;
  public static final int GESTURE_2_FINGER_SWIPE_LEFT = 27;
  public static final int GESTURE_2_FINGER_SWIPE_RIGHT = 28;
  public static final int GESTURE_2_FINGER_SWIPE_UP = 25;
  public static final int GESTURE_2_FINGER_TRIPLE_TAP = 21;
  public static final int GESTURE_2_FINGER_TRIPLE_TAP_AND_HOLD = 43;
  public static final int GESTURE_3_FINGER_DOUBLE_TAP = 23;
  public static final int GESTURE_3_FINGER_DOUBLE_TAP_AND_HOLD = 41;
  public static final int GESTURE_3_FINGER_SINGLE_TAP = 22;
  public static final int GESTURE_3_FINGER_SINGLE_TAP_AND_HOLD = 44;
  public static final int GESTURE_3_FINGER_SWIPE_DOWN = 30;
  public static final int GESTURE_3_FINGER_SWIPE_LEFT = 31;
  public static final int GESTURE_3_FINGER_SWIPE_RIGHT = 32;
  public static final int GESTURE_3_FINGER_SWIPE_UP = 29;
  public static final int GESTURE_3_FINGER_TRIPLE_TAP = 24;
  public static final int GESTURE_3_FINGER_TRIPLE_TAP_AND_HOLD = 45;
  public static final int GESTURE_4_FINGER_DOUBLE_TAP = 38;
  public static final int GESTURE_4_FINGER_DOUBLE_TAP_AND_HOLD = 42;
  public static final int GESTURE_4_FINGER_SINGLE_TAP = 37;
  public static final int GESTURE_4_FINGER_SWIPE_DOWN = 34;
  public static final int GESTURE_4_FINGER_SWIPE_LEFT = 35;
  public static final int GESTURE_4_FINGER_SWIPE_RIGHT = 36;
  public static final int GESTURE_4_FINGER_SWIPE_UP = 33;
  public static final int GESTURE_4_FINGER_TRIPLE_TAP = 39;
  public static final int GESTURE_DOUBLE_TAP = 17;
  public static final int GESTURE_DOUBLE_TAP_AND_HOLD = 18;
  public static final int GESTURE_SWIPE_DOWN = 2;
  public static final int GESTURE_SWIPE_DOWN_AND_LEFT = 15;
  public static final int GESTURE_SWIPE_DOWN_AND_RIGHT = 16;
  public static final int GESTURE_SWIPE_DOWN_AND_UP = 8;
  public static final int GESTURE_SWIPE_LEFT = 3;
  public static final int GESTURE_SWIPE_LEFT_AND_DOWN = 10;
  public static final int GESTURE_SWIPE_LEFT_AND_RIGHT = 5;
  public static final int GESTURE_SWIPE_LEFT_AND_UP = 9;
  public static final int GESTURE_SWIPE_RIGHT = 4;
  public static final int GESTURE_SWIPE_RIGHT_AND_DOWN = 12;
  public static final int GESTURE_SWIPE_RIGHT_AND_LEFT = 6;
  public static final int GESTURE_SWIPE_RIGHT_AND_UP = 11;
  public static final int GESTURE_SWIPE_UP = 1;
  public static final int GESTURE_SWIPE_UP_AND_DOWN = 7;
  public static final int GESTURE_SWIPE_UP_AND_LEFT = 13;
  public static final int GESTURE_SWIPE_UP_AND_RIGHT = 14;
  public static final int GESTURE_UNKNOWN = 0;
  public static final int GLOBAL_ACTION_ACCESSIBILITY_ALL_APPS = 14;
  public static final int GLOBAL_ACTION_ACCESSIBILITY_BUTTON = 11;
  public static final int GLOBAL_ACTION_ACCESSIBILITY_BUTTON_CHOOSER = 12;
  public static final int GLOBAL_ACTION_ACCESSIBILITY_SHORTCUT = 13;
  public static final int GLOBAL_ACTION_BACK = 1;
  public static final int GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE = 15;
  public static final int GLOBAL_ACTION_DPAD_CENTER = 20;
  public static final int GLOBAL_ACTION_DPAD_DOWN = 17;
  public static final int GLOBAL_ACTION_DPAD_LEFT = 18;
  public static final int GLOBAL_ACTION_DPAD_RIGHT = 19;
  public static final int GLOBAL_ACTION_DPAD_UP = 16;
  public static final int GLOBAL_ACTION_HOME = 2;
  public static final int GLOBAL_ACTION_KEYCODE_HEADSETHOOK = 10;
  public static final int GLOBAL_ACTION_LOCK_SCREEN = 8;
  public static final int GLOBAL_ACTION_NOTIFICATIONS = 4;
  public static final int GLOBAL_ACTION_POWER_DIALOG = 6;
  public static final int GLOBAL_ACTION_QUICK_SETTINGS = 5;
  public static final int GLOBAL_ACTION_RECENTS = 3;
  public static final int GLOBAL_ACTION_TAKE_SCREENSHOT = 9;
  public static final int GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN = 7;
  public static final int SHOW_MODE_AUTO = 0;
  public static final int SHOW_MODE_HIDDEN = 1;
  public static final int SHOW_MODE_IGNORE_HARD_KEYBOARD = 2;
  /** (hidden) the gesture ids of touch exploration and passthrough */
  public static final int GESTURE_TOUCH_EXPLORATION = -2;
  public static final int GESTURE_PASSTHROUGH = -1;
  /** (hidden) the screenshot keys of AOSP's result bundle */
  public static final String KEY_ACCESSIBILITY_SCREENSHOT_HARDWAREBUFFER = "screenshot_hardwareBuffer";
  public static final String KEY_ACCESSIBILITY_SCREENSHOT_COLORSPACE = "screenshot_colorSpace";
  public static final String KEY_ACCESSIBILITY_SCREENSHOT_TIMESTAMP = "screenshot_timestamp";

  private final Object mLock = new Object();
  private int mConnectionId = -1;
  /** the token of the service's accessibility overlay windows while connected (AOSP's mWindowToken) */
  private IBinder mWindowToken;
  private android.view.WindowManager mWindowManager;
  private a2w.A11yServices.Bound mBound;
  private AccessibilityServiceInfo mInfo;
  private MagnificationController mMagnificationController;
  private SoftKeyboardController mSoftKeyboardController;
  private final SparseArray<AccessibilityButtonController> mButtonControllers = new SparseArray<>();
  private FingerprintGestureController mFingerprintGestureController;
  private final SparseArray<TouchInteractionController> mTouchInteractionControllers = new SparseArray<>();
  private InputMethod mInputMethod;
  private boolean mInputMethodInitialized;
  private BrailleDisplayController mBrailleDisplayController;
  private boolean mCacheEnabled = true;
  private final SparseArray<Region> mGesturePassthrough = new SparseArray<>(), mTouchExplorationPassthrough = new SparseArray<>();
  private long mLastScreenshot = -1;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AccessibilityService(a2w.Hidden hidden) { super(); }
  public AccessibilityService() { super(); }

  public abstract void onAccessibilityEvent(AccessibilityEvent event);
  public abstract void onInterrupt();
  protected void onServiceConnected() { }
  public void onSystemActionsChanged() { }
  public void onMotionEvent(MotionEvent event) { }

  /** the binder the runtime connects through (AOSP's IAccessibilityServiceClient) */
  @Override public final IBinder onBind(Intent intent) { return a2w.A11yServices.client(this); }

  // ---------------------------------------------------------------- the runtime's side (hidden)

  /** (hidden) the connection the system made: the service's info, then onServiceConnected */
  public final void a2w$connect(int connectionId, a2w.A11yServices.Bound bound) {
    synchronized (mLock) {
      mConnectionId = connectionId;
      mBound = bound;
      mInfo = bound.info;
      mWindowToken = new android.os.Binder();
    }
    onServiceConnected();
    if ((mInfo.flags & AccessibilityServiceInfo.FLAG_INPUT_METHOD_EDITOR) != 0) {
      synchronized (mLock) {
        mInputMethod = onCreateInputMethod();
        mInputMethodInitialized = true;
      }
    }
  }
  /** (hidden) the system disconnected the service */
  public final void a2w$disconnect() {
    synchronized (mLock) {
      mConnectionId = -1;
      mBound = null;
      if (mWindowToken != null) a2w.Windows.removeToken(mWindowToken);
      mWindowToken = null;
    }
  }
  /** (hidden) the token the service's overlay windows carry, null while not connected */
  public final IBinder a2w$windowToken() { synchronized (mLock) { return mWindowToken; } }
  /** (hidden) AOSP's connection id: -1 while not connected */
  public int getConnectionId() { return mConnectionId; }
  /** (hidden) the input method the system starts and finishes input on, once made */
  public final InputMethod a2w$inputMethod() { synchronized (mLock) { return mInputMethod; } }
  /** (hidden) the controllers the runtime feeds */
  public final TouchInteractionController a2w$touchController(int displayId) { synchronized (mLock) { return mTouchInteractionControllers.get(displayId); } }

  private boolean connected() { return mConnectionId >= 0; }
  private boolean canRetrieveWindowContent() {
    AccessibilityServiceInfo i = mInfo;
    return i != null && (i.getCapabilities() & AccessibilityServiceInfo.CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT) != 0;
  }

  // ---------------------------------------------------------------- windows and nodes

  public AccessibilityNodeInfo getRootInActiveWindow() { return getRootInActiveWindow(AccessibilityNodeInfo.FLAG_PREFETCH_DESCENDANTS_HYBRID); }
  public AccessibilityNodeInfo getRootInActiveWindow(int prefetchingStrategy) {
    if (!connected() || !canRetrieveWindowContent()) return null;
    return android.app.UiAutomation.a2w$root();
  }
  public AccessibilityNodeInfo findFocus(int focus) {
    if (!connected() || !canRetrieveWindowContent()) return null;
    return android.app.UiAutomation.a2w$findFocus(focus);
  }
  /** the windows of the default display, when the service's info asks to retrieve interactive windows */
  public List<AccessibilityWindowInfo> getWindows() {
    if (!connected() || !canRetrieveWindowContent() || (mInfo.flags & AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS) == 0) return new ArrayList<>();
    return android.app.UiAutomation.a2w$windows(Display.DEFAULT_DISPLAY);
  }
  public final SparseArray<List<AccessibilityWindowInfo>> getWindowsOnAllDisplays() {
    if (!connected() || !canRetrieveWindowContent() || (mInfo.flags & AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS) == 0) return new SparseArray<>();
    return android.app.UiAutomation.a2w$windowsOnAllDisplays();
  }
  /** nodes are made fresh for each query: no cache to hold them */
  public boolean clearCache() { return connected(); }
  public boolean clearCachedSubtree(AccessibilityNodeInfo node) { return connected() && node != null; }
  public boolean setCacheEnabled(boolean enabled) {
    if (!connected()) return false;
    mCacheEnabled = enabled;
    return true;
  }
  public boolean isCacheEnabled() { return mCacheEnabled; }
  public boolean isNodeInCache(AccessibilityNodeInfo node) { return false; }

  // ---------------------------------------------------------------- info

  public final AccessibilityServiceInfo getServiceInfo() {
    synchronized (mLock) {
      if (mInfo == null) return null;
      android.os.Parcel p = android.os.Parcel.obtain();
      try {
        mInfo.writeToParcel(p, 0);
        p.setDataPosition(0);
        AccessibilityServiceInfo copy = AccessibilityServiceInfo.CREATOR.createFromParcel(p);
        copy.setComponentName(mInfo.getComponentName());
        copy.setResolveInfo(mInfo.getResolveInfo());
        return copy;
      } finally {
        p.recycle();
      }
    }
  }
  /** the properties a service may change itself (event types, packages, feedback, timeouts, flags, motion sources) */
  public final void setServiceInfo(AccessibilityServiceInfo info) {
    synchronized (mLock) {
      if (mInfo == null || info == null) {
        mInfo = info;
        return;
      }
      mInfo.updateDynamicallyConfigurableProperties(null, info);
    }
    a2w.A11yServices.infoChanged(this);
  }

  public final void disableSelf() {
    a2w.A11yServices.Bound b = mBound;
    if (b != null) a2w.A11yServices.disable(b.component);
  }

  // ---------------------------------------------------------------- global actions

  public final List<AccessibilityNodeInfo.AccessibilityAction> getSystemActions() {
    List<AccessibilityNodeInfo.AccessibilityAction> l = new ArrayList<>();
    if (!connected()) return l;
    l.add(new AccessibilityNodeInfo.AccessibilityAction(GLOBAL_ACTION_BACK, "Back"));
    l.add(new AccessibilityNodeInfo.AccessibilityAction(GLOBAL_ACTION_HOME, "Home"));
    l.add(new AccessibilityNodeInfo.AccessibilityAction(GLOBAL_ACTION_NOTIFICATIONS, "Notifications"));
    l.add(new AccessibilityNodeInfo.AccessibilityAction(GLOBAL_ACTION_QUICK_SETTINGS, "Quick Settings"));
    return l;
  }

  /** back and home (their keys), the D-pad's directions and center, the headset hook, the shade (notifications and
   *  quick settings); the rest are the system UI's */
  public final boolean performGlobalAction(int action) {
    if (!connected()) return false;
    int code;
    switch (action) {
      case GLOBAL_ACTION_NOTIFICATIONS: case GLOBAL_ACTION_QUICK_SETTINGS: a2w.Shade.expand(); return true;
      case GLOBAL_ACTION_BACK: code = KeyEvent.KEYCODE_BACK; break;
      case GLOBAL_ACTION_HOME: code = KeyEvent.KEYCODE_HOME; break;
      case GLOBAL_ACTION_DPAD_UP: code = KeyEvent.KEYCODE_DPAD_UP; break;
      case GLOBAL_ACTION_DPAD_DOWN: code = KeyEvent.KEYCODE_DPAD_DOWN; break;
      case GLOBAL_ACTION_DPAD_LEFT: code = KeyEvent.KEYCODE_DPAD_LEFT; break;
      case GLOBAL_ACTION_DPAD_RIGHT: code = KeyEvent.KEYCODE_DPAD_RIGHT; break;
      case GLOBAL_ACTION_DPAD_CENTER: code = KeyEvent.KEYCODE_DPAD_CENTER; break;
      case GLOBAL_ACTION_KEYCODE_HEADSETHOOK: code = KeyEvent.KEYCODE_HEADSETHOOK; break;
      default: return false;
    }
    return android.app.UiAutomation.a2w$pressKey(code);
  }

  public void setAccessibilityFocusAppearance(int strokeWidth, int color) {
    if (connected()) android.view.accessibility.AccessibilityManager.a2w$setFocusAppearance(strokeWidth, color);
  }

  public void setAnimationScale(float scale) {
    if (connected()) android.animation.ValueAnimator.setDurationScale(scale);
  }

  // ---------------------------------------------------------------- gestures

  public final boolean dispatchGesture(GestureDescription gesture, GestureResultCallback callback, Handler handler) {
    if (!connected()) return false;
    if ((mInfo.getCapabilities() & AccessibilityServiceInfo.CAPABILITY_CAN_PERFORM_GESTURES) == 0) return false;
    if (gesture.getDisplayId() != Display.DEFAULT_DISPLAY) return false;
    List<GestureDescription.GestureStep> steps = GestureDescription.MotionEventGenerator.getGestureStepsFromGestureDescription(gesture, 16);
    a2w.A11yServices.dispatchGesture(this, gesture, steps, callback, handler);
    return true;
  }

  protected boolean onGesture(int gestureId) { return false; }
  public boolean onGesture(AccessibilityGestureEvent gestureEvent) {
    if (gestureEvent.getDisplayId() == Display.DEFAULT_DISPLAY) onGesture(gestureEvent.getGestureId());
    return false;
  }
  protected boolean onKeyEvent(KeyEvent event) { return false; }
  /** (hidden) the runtime's call of onKeyEvent */
  public final boolean a2w$onKeyEvent(KeyEvent event) { return onKeyEvent(event); }

  public void setGestureDetectionPassthroughRegion(int displayId, Region region) {
    if (region == null) throw new NullPointerException("region");
    synchronized (mLock) { mGesturePassthrough.put(displayId, new Region(region)); }
  }
  public void setTouchExplorationPassthroughRegion(int displayId, Region region) {
    if (region == null) throw new NullPointerException("region");
    synchronized (mLock) { mTouchExplorationPassthrough.put(displayId, new Region(region)); }
  }

  // ---------------------------------------------------------------- screenshots

  public void takeScreenshot(int displayId, Executor executor, TakeScreenshotCallback callback) {
    if (executor == null) throw new NullPointerException("executor");
    if (callback == null) throw new NullPointerException("callback");
    screenshot(displayId, -1, executor, callback);
  }
  public void takeScreenshotOfWindow(int accessibilityWindowId, Executor executor, TakeScreenshotCallback callback) {
    if (executor == null) throw new NullPointerException("executor");
    if (callback == null) throw new NullPointerException("callback");
    screenshot(Display.DEFAULT_DISPLAY, accessibilityWindowId, executor, callback);
  }
  private void screenshot(int displayId, int windowId, Executor executor, TakeScreenshotCallback callback) {
    int error = 0;
    long now = SystemClock.uptimeMillis();
    if (!connected() || (mInfo.getCapabilities() & AccessibilityServiceInfo.CAPABILITY_CAN_TAKE_SCREENSHOT) == 0) error = ERROR_TAKE_SCREENSHOT_NO_ACCESSIBILITY_ACCESS;
    else if (displayId != Display.DEFAULT_DISPLAY) error = ERROR_TAKE_SCREENSHOT_INVALID_DISPLAY;
    else if (windowId < 0 && mLastScreenshot >= 0 && now - mLastScreenshot < 333) error = ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT;
    Bitmap shot = null;
    if (error == 0) {
      shot = windowId < 0 ? a2w.Windows.screenshot() : a2w.A11yServices.windowScreenshot(windowId);
      if (shot == null) error = windowId < 0 ? ERROR_TAKE_SCREENSHOT_INTERNAL_ERROR : ERROR_TAKE_SCREENSHOT_INVALID_WINDOW;
    }
    if (error != 0) {
      final int e = error;
      executor.execute(() -> callback.onFailure(e));
      return;
    }
    if (windowId < 0) mLastScreenshot = now;
    Bitmap hw = shot.copy(Bitmap.Config.HARDWARE, false);
    final ScreenshotResult result = new ScreenshotResult(hw.getHardwareBuffer(), ColorSpace.get(ColorSpace.Named.SRGB), now);
    executor.execute(() -> callback.onSuccess(result));
  }

  // ---------------------------------------------------------------- overlays and contexts

  /** the layer goes over the display's windows (the page draws it over the screen) */
  public void attachAccessibilityOverlayToDisplay(int displayId, android.view.SurfaceControl sc) {
    if (sc == null) throw new NullPointerException("SurfaceControl cannot be null");
    new android.view.SurfaceControl.Transaction().reparent(sc, android.view.ViewHooks.displayOverlay(displayId)).apply();
  }
  /** the layer goes over the window's views (the window with the accessibility window id) */
  public void attachAccessibilityOverlayToWindow(int accessibilityWindowId, android.view.SurfaceControl sc) {
    if (sc == null) throw new NullPointerException("SurfaceControl cannot be null");
    for (a2w.ViewRoot r : a2w.Windows.roots()) {
      if (r.accessibilityWindowId == accessibilityWindowId) {
        r.rootSurfaceControl().buildReparentTransaction(sc).setLayer(sc, Integer.MAX_VALUE).apply();
        return;
      }
    }
    android.util.Log.w("AccessibilityService", "attachAccessibilityOverlayToWindow: no window " + accessibilityWindowId);
  }
  @Override public Context createDisplayContext(Display display) { return super.createDisplayContext(display); }
  @Override public Context createWindowContext(int type, android.os.Bundle options) { return super.createWindowContext(type, options); }
  @Override public Context createWindowContext(Display display, int type, android.os.Bundle options) { return super.createWindowContext(display, type, options); }
  /**
   * As AOSP's: the window manager gives the windows it adds the service's token by default, which is what lets a
   * connected service add TYPE_ACCESSIBILITY_OVERLAY windows (above the apps' windows, taking touches).
   */
  @Override public Object getSystemService(String name) {
    if (WINDOW_SERVICE.equals(name)) {
      if (mWindowManager == null) {
        final android.view.WindowManager wm = (android.view.WindowManager) super.getSystemService(name);
        mWindowManager = new android.view.WindowManager() {
          private android.view.ViewGroup.LayoutParams token(android.view.ViewGroup.LayoutParams p) {
            if (p instanceof android.view.WindowManager.LayoutParams && ((android.view.WindowManager.LayoutParams) p).token == null) {
              ((android.view.WindowManager.LayoutParams) p).token = a2w$windowToken();
            }
            return p;
          }
          public void addView(android.view.View v, android.view.ViewGroup.LayoutParams p) { wm.addView(v, token(p)); }
          public void updateViewLayout(android.view.View v, android.view.ViewGroup.LayoutParams p) { wm.updateViewLayout(v, p); }
          public void removeView(android.view.View v) { wm.removeView(v); }
          public void removeViewImmediate(android.view.View v) { wm.removeViewImmediate(v); }
          public android.view.Display getDefaultDisplay() { return wm.getDefaultDisplay(); }
          @Override public android.view.WindowMetrics getCurrentWindowMetrics() { return wm.getCurrentWindowMetrics(); }
          @Override public android.view.WindowMetrics getMaximumWindowMetrics() { return wm.getMaximumWindowMetrics(); }
        };
      }
      return mWindowManager;
    }
    return super.getSystemService(name);
  }

  // ---------------------------------------------------------------- controllers

  public final MagnificationController getMagnificationController() {
    synchronized (mLock) {
      if (mMagnificationController == null) mMagnificationController = new MagnificationController(this, mLock, Display.DEFAULT_DISPLAY);
      return mMagnificationController;
    }
  }
  public final SoftKeyboardController getSoftKeyboardController() {
    synchronized (mLock) {
      if (mSoftKeyboardController == null) mSoftKeyboardController = new SoftKeyboardController(this, mLock);
      return mSoftKeyboardController;
    }
  }
  public final AccessibilityButtonController getAccessibilityButtonController() { return getAccessibilityButtonController(Display.DEFAULT_DISPLAY); }
  public final AccessibilityButtonController getAccessibilityButtonController(int displayId) {
    synchronized (mLock) {
      AccessibilityButtonController c = mButtonControllers.get(displayId);
      if (c == null) {
        c = new AccessibilityButtonController((a2w.Hidden) null);
        mButtonControllers.put(displayId, c);
      }
      return c;
    }
  }
  public final FingerprintGestureController getFingerprintGestureController() {
    if (mInfo != null && (mInfo.getCapabilities() & AccessibilityServiceInfo.CAPABILITY_CAN_REQUEST_FINGERPRINT_GESTURES) == 0) {
      throw new SecurityException("Fingerprint gesture detection requires the canRequestFingerprintGestures capability");
    }
    synchronized (mLock) {
      if (mFingerprintGestureController == null) mFingerprintGestureController = new FingerprintGestureController((a2w.Hidden) null);
      return mFingerprintGestureController;
    }
  }
  public final TouchInteractionController getTouchInteractionController(int displayId) {
    synchronized (mLock) {
      TouchInteractionController c = mTouchInteractionControllers.get(displayId);
      if (c == null) {
        c = new TouchInteractionController(this, mLock, displayId);
        mTouchInteractionControllers.put(displayId, c);
      }
      return c;
    }
  }
  public final InputMethod getInputMethod() { synchronized (mLock) { return mInputMethod; } }
  public InputMethod onCreateInputMethod() { return new InputMethod(this); }
  public final BrailleDisplayController getBrailleDisplayController() {
    synchronized (mLock) {
      if (mBrailleDisplayController == null) mBrailleDisplayController = new NoBrailleDisplay();
      return mBrailleDisplayController;
    }
  }

  /** the page reaches no Bluetooth or USB braille display: connections fail as for one that is not there */
  private static final class NoBrailleDisplay implements BrailleDisplayController {
    private static void fail(Executor executor, BrailleDisplayCallback callback) {
      if (callback == null) throw new NullPointerException("callback");
      Executor e = executor != null ? executor : r -> new Handler(Looper.getMainLooper()).post(r);
      e.execute(() -> callback.onConnectionFailed(BrailleDisplayCallback.FLAG_ERROR_BRAILLE_DISPLAY_NOT_FOUND));
    }
    @Override public void connect(android.bluetooth.BluetoothDevice device, BrailleDisplayCallback callback) { fail(null, callback); }
    @Override public void connect(android.bluetooth.BluetoothDevice device, Executor executor, BrailleDisplayCallback callback) { fail(executor, callback); }
    @Override public void connect(android.hardware.usb.UsbDevice device, BrailleDisplayCallback callback) { fail(null, callback); }
    @Override public void connect(android.hardware.usb.UsbDevice device, Executor executor, BrailleDisplayCallback callback) { fail(executor, callback); }
    @Override public void disconnect() { }
    @Override public boolean isConnected() { return false; }
    @Override public void write(byte[] buffer) throws java.io.IOException {
      throw new java.io.IOException("Braille display is not connected");
    }
  }

  // ---------------------------------------------------------------- nested API classes

  public static abstract class GestureResultCallback {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public GestureResultCallback(a2w.Hidden hidden) { }
    public GestureResultCallback() { this((a2w.Hidden) null); }
    public void onCancelled(GestureDescription gestureDescription) { }
    public void onCompleted(GestureDescription gestureDescription) { }
  }

  public interface TakeScreenshotCallback {
    void onFailure(int errorCode);
    void onSuccess(ScreenshotResult screenshot);
  }

  public static final class ScreenshotResult {
    private final HardwareBuffer mHardwareBuffer;
    private final ColorSpace mColorSpace;
    private final long mTimestamp;
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public ScreenshotResult(a2w.Hidden hidden) { this(null, null, 0); }
    ScreenshotResult(HardwareBuffer hardwareBuffer, ColorSpace colorSpace, long timestamp) {
      mHardwareBuffer = hardwareBuffer;
      mColorSpace = colorSpace;
      mTimestamp = timestamp;
    }
    public ColorSpace getColorSpace() { return mColorSpace; }
    public HardwareBuffer getHardwareBuffer() { return mHardwareBuffer; }
    public long getTimestamp() { return mTimestamp; }
  }

  /**
   * The magnification of a display: its scale (1 to 8), center and config, kept here and told to the listeners;
   * the page itself is not magnified.
   */
  public static final class MagnificationController {
    private final AccessibilityService mService;
    private final Object mLock;
    private final int mDisplayId;
    private final android.util.ArrayMap<OnMagnificationChangedListener, Handler> mListeners = new android.util.ArrayMap<>();
    private float mScale = 1f, mCenterX = Float.NaN, mCenterY = Float.NaN;
    private int mMode = MagnificationConfig.MAGNIFICATION_MODE_FULLSCREEN;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public MagnificationController(a2w.Hidden hidden) { this(null, new Object(), Display.DEFAULT_DISPLAY); }
    MagnificationController(AccessibilityService service, Object lock, int displayId) {
      mService = service;
      mLock = lock;
      mDisplayId = displayId;
    }

    public void addListener(OnMagnificationChangedListener listener) { addListener(listener, null); }
    public void addListener(OnMagnificationChangedListener listener, Handler handler) {
      if (listener == null) throw new NullPointerException("listener");
      synchronized (mLock) { mListeners.put(listener, handler); }
    }
    public boolean removeListener(OnMagnificationChangedListener listener) {
      if (listener == null) throw new NullPointerException("listener");
      synchronized (mLock) { return mListeners.remove(listener) != null; }
    }
    private boolean able() {
      return mService != null && mService.connected() && mService.mInfo != null
          && (mService.mInfo.getCapabilities() & AccessibilityServiceInfo.CAPABILITY_CAN_CONTROL_MAGNIFICATION) != 0;
    }
    private float centerX() { return Float.isNaN(mCenterX) ? a2w.Screen.W / 2f : mCenterX; }
    private float centerY() { return Float.isNaN(mCenterY) ? a2w.Screen.H / 2f : mCenterY; }
    public float getScale() { return mScale; }
    public float getCenterX() { return centerX(); }
    public float getCenterY() { return centerY(); }
    public Region getMagnificationRegion() { return new Region(0, 0, a2w.Screen.W, a2w.Screen.H); }
    public Region getCurrentMagnificationRegion() {
      float w = a2w.Screen.W / mScale, h = a2w.Screen.H / mScale;
      return new Region(Math.round(centerX() - w / 2), Math.round(centerY() - h / 2), Math.round(centerX() + w / 2), Math.round(centerY() + h / 2));
    }
    public MagnificationConfig getMagnificationConfig() {
      return new MagnificationConfig.Builder().setMode(mMode).setScale(mScale).setCenterX(centerX()).setCenterY(centerY()).build();
    }
    public boolean reset(boolean animate) { return set(1f, Float.NaN, Float.NaN); }
    public boolean resetCurrentMagnification(boolean animate) { return reset(animate); }
    public boolean setScale(float scale, boolean animate) { return set(scale, mCenterX, mCenterY); }
    public boolean setCenter(float centerX, float centerY, boolean animate) { return set(mScale, centerX, centerY); }
    public boolean setMagnificationConfig(MagnificationConfig config, boolean animate) {
      if (config == null) throw new NullPointerException("config");
      if (config.getMode() == MagnificationConfig.MAGNIFICATION_MODE_WINDOW) return false;   // (no window magnifier here)
      float scale = Float.isNaN(config.getScale()) ? mScale : config.getScale();
      return set(scale, Float.isNaN(config.getCenterX()) ? mCenterX : config.getCenterX(), Float.isNaN(config.getCenterY()) ? mCenterY : config.getCenterY());
    }
    private boolean set(float scale, float cx, float cy) {
      if (!able()) return false;
      scale = Math.max(1f, Math.min(8f, scale));
      synchronized (mLock) {
        if (scale == mScale && same(cx, mCenterX) && same(cy, mCenterY)) return true;
        mScale = scale;
        mCenterX = cx;
        mCenterY = cy;
      }
      final Region region = getMagnificationRegion();
      final MagnificationConfig config = getMagnificationConfig();
      final float s = mScale, x = centerX(), y = centerY();
      android.util.ArrayMap<OnMagnificationChangedListener, Handler> l;
      synchronized (mLock) { l = new android.util.ArrayMap<>(mListeners); }
      for (int i = 0; i < l.size(); i++) {
        final OnMagnificationChangedListener listener = l.keyAt(i);
        Handler h = l.valueAt(i) != null ? l.valueAt(i) : new Handler(Looper.getMainLooper());
        h.post(() -> {
          listener.onMagnificationChanged(this, region, config);
          listener.onMagnificationChanged(this, region, s, x, y);
        });
      }
      return true;
    }
    private static boolean same(float a, float b) { return a == b || Float.isNaN(a) && Float.isNaN(b); }

    public interface OnMagnificationChangedListener {
      void onMagnificationChanged(MagnificationController controller, Region region, float scale, float centerX, float centerY);
      default void onMagnificationChanged(MagnificationController controller, Region region, MagnificationConfig config) { }
    }
  }

  /** the soft keyboard's show mode, kept and told to the listeners; the page has no input method services to switch to */
  public static final class SoftKeyboardController {
    public static final int ENABLE_IME_FAIL_BY_ADMIN = 1;
    public static final int ENABLE_IME_FAIL_UNKNOWN = 2;
    public static final int ENABLE_IME_SUCCESS = 0;
    private final AccessibilityService mService;
    private final Object mLock;
    private final android.util.ArrayMap<OnShowModeChangedListener, Handler> mListeners = new android.util.ArrayMap<>();
    private static int sShowMode = SHOW_MODE_AUTO;

    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public SoftKeyboardController(a2w.Hidden hidden) { this(null, new Object()); }
    SoftKeyboardController(AccessibilityService service, Object lock) {
      mService = service;
      mLock = lock;
    }
    public void addOnShowModeChangedListener(OnShowModeChangedListener listener) { addOnShowModeChangedListener(listener, null); }
    public void addOnShowModeChangedListener(OnShowModeChangedListener listener, Handler handler) {
      synchronized (mLock) { mListeners.put(listener, handler); }
    }
    public boolean removeOnShowModeChangedListener(OnShowModeChangedListener listener) {
      synchronized (mLock) { return mListeners.remove(listener) != null; }
    }
    public int getShowMode() { return sShowMode; }
    public boolean setShowMode(int showMode) {
      if (mService == null || !mService.connected()) return false;
      if (showMode != SHOW_MODE_AUTO && showMode != SHOW_MODE_HIDDEN && showMode != SHOW_MODE_IGNORE_HARD_KEYBOARD) return false;
      if (sShowMode == showMode) return true;
      sShowMode = showMode;
      android.util.ArrayMap<OnShowModeChangedListener, Handler> l;
      synchronized (mLock) { l = new android.util.ArrayMap<>(mListeners); }
      for (int i = 0; i < l.size(); i++) {
        final OnShowModeChangedListener listener = l.keyAt(i);
        Handler h = l.valueAt(i) != null ? l.valueAt(i) : new Handler(Looper.getMainLooper());
        h.post(() -> listener.onShowModeChanged(this, showMode));
      }
      return true;
    }
    /** only the service's own package's input methods; the page runs none */
    public int setInputMethodEnabled(String imeId, boolean enabled) throws SecurityException {
      String pkg = imeId == null ? null : ComponentName.unflattenFromString(imeId) != null ? ComponentName.unflattenFromString(imeId).getPackageName() : null;
      if (mService == null || pkg == null || !pkg.equals(mService.getPackageName())) {
        throw new SecurityException("The input method is in a different package with the accessibility service");
      }
      return ENABLE_IME_FAIL_UNKNOWN;
    }
    public boolean switchToInputMethod(String imeId) { return false; }

    public interface OnShowModeChangedListener {
      void onShowModeChanged(SoftKeyboardController controller, int showMode);
    }
  }
}
