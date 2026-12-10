package a2w;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.GestureDescription;
import android.accessibilityservice.InputMethod;
import android.accessibilityservice.TouchInteractionController;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.util.SparseArray;
import android.view.Display;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityInteractionClient;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * (not API) The accessibility manager service's part for the app's own accessibility services. The services the user
 * turned on are the secure setting ENABLED_ACCESSIBILITY_SERVICES, as on a device; Settings' accessibility screens
 * (ACTION_ACCESSIBILITY_SETTINGS, ACTION_ACCESSIBILITY_DETAILS_SETTINGS) are a dialog listing the app's services to
 * turn on or off. An enabled service is bound when the app starts or when it is turned on, and gets the accessibility
 * events of the app's windows its info asks for (types, packages, coalesced over its notification timeout), the page's
 * key presses first when it filters them, the page's touches when it takes them (its motion event sources, or a touch
 * interaction controller with callbacks), and input on the app's editors when it is an input method.
 */
public final class A11yServices {
  private A11yServices() {}
  static final String TAG = "AccessibilityManager";
  public static final String ACTION_ACCESSIBILITY_DETAILS_SETTINGS = "android.settings.ACCESSIBILITY_DETAILS_SETTINGS";

  /** an enabled service the runtime bound */
  public static final class Bound {
    public final ComponentName component;
    public final AccessibilityServiceInfo info;
    AccessibilityService service;
    ServiceConnection conn;
    int connectionId = -1;
    final SparseArray<AccessibilityEvent> pending = new SparseArray<>();
    Bound(ComponentName component, AccessibilityServiceInfo info) {
      this.component = component;
      this.info = info;
    }
  }

  /** the binder an accessibility service's onBind returns: the service itself, for the runtime */
  static final class Client extends android.os.Binder {
    final AccessibilityService service;
    Client(AccessibilityService service) { this.service = service; }
  }
  public static IBinder client(AccessibilityService s) { return new Client(s); }

  private static final ArrayList<Bound> bound = new ArrayList<>();
  private static int nextConnectionId = 100;
  private static Handler main() { return new Handler(Looper.getMainLooper()); }
  private static Context ctx() { return ActivityThread.baseContext(); }

  // ---------------------------------------------------------------- installed and enabled services

  /** the app's services for SERVICE_INTERFACE that require BIND_ACCESSIBILITY_SERVICE, with their infos */
  public static List<AccessibilityServiceInfo> installed() {
    List<AccessibilityServiceInfo> out = new ArrayList<>();
    Context c = ctx();
    if (c == null) return out;
    for (ResolveInfo ri : c.getPackageManager().queryIntentServices(new Intent(AccessibilityService.SERVICE_INTERFACE), PackageManager.GET_META_DATA)) {
      if (ri.serviceInfo == null) continue;
      if (!android.Manifest.permission.BIND_ACCESSIBILITY_SERVICE.equals(ri.serviceInfo.permission)) {
        Log.w(TAG, "Skipping accessibility service " + new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name).flattenToShortString()
            + ": it does not require the permission " + android.Manifest.permission.BIND_ACCESSIBILITY_SERVICE);
        continue;
      }
      try {
        out.add(new AccessibilityServiceInfo(ri, c));
      } catch (org.xmlpull.v1.XmlPullParserException | java.io.IOException e) {
        Log.e(TAG, "Error while initializing AccessibilityServiceInfo", e);
      }
    }
    return out;
  }

  /** the services the setting names */
  public static Set<ComponentName> enabled() {
    Set<ComponentName> s = new LinkedHashSet<>();
    String v = Settings.Secure.getString(ctx().getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
    if (v != null) for (String part : v.split(":")) {
      ComponentName c = ComponentName.unflattenFromString(part.trim());
      if (c != null) s.add(c);
    }
    return s;
  }

  private static void write(Set<ComponentName> s) {
    StringBuilder b = new StringBuilder();
    for (ComponentName c : s) {
      if (b.length() > 0) b.append(':');
      b.append(c.flattenToString());
    }
    Settings.runAsSystem(() -> {
      Settings.Secure.putString(ctx().getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, b.toString());
      Settings.Secure.putString(ctx().getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED, s.isEmpty() ? "0" : "1");
    });
  }

  public static void enable(ComponentName c) {
    Set<ComponentName> s = enabled();
    if (s.add(c)) write(s);
    sync();
  }
  public static void disable(ComponentName c) {
    Set<ComponentName> s = enabled();
    if (s.remove(c)) write(s);
    sync();
  }

  /** binds the enabled services not yet bound, unbinds the ones turned off (the app's start: what was on before) */
  public static void sync() {
    if (Looper.myLooper() != Looper.getMainLooper()) {
      main().post(A11yServices::sync);
      return;
    }
    Set<ComponentName> want = enabled();
    List<AccessibilityServiceInfo> infos = installed();
    List<Bound> drop = new ArrayList<>();
    synchronized (bound) {
      for (Bound b : bound) if (!want.contains(b.component)) drop.add(b);
      bound.removeAll(drop);
    }
    for (Bound b : drop) unbind(b);
    for (AccessibilityServiceInfo info : infos) {
      ComponentName c = info.getComponentName();
      if (!want.contains(c)) continue;
      boolean have = false;
      synchronized (bound) { for (Bound b : bound) if (b.component.equals(c)) have = true; }
      if (!have) bind(new Bound(c, info));
    }
    AccessibilityManager.a2w$stateChanged();
  }

  private static void bind(final Bound b) {
    synchronized (bound) { bound.add(b); }
    b.conn = new ServiceConnection() {
      @Override public void onServiceConnected(ComponentName name, IBinder binder) {
        if (!(binder instanceof Client)) {
          Log.w(TAG, "Accessibility service " + name.flattenToShortString() + " gave no client");
          return;
        }
        synchronized (bound) { if (!bound.contains(b)) return; }
        b.service = ((Client) binder).service;
        b.connectionId = nextConnectionId++;
        Log.i(TAG, "Connected accessibility service " + name.flattenToShortString());
        b.service.a2w$connect(b.connectionId, b);
        AccessibilityManager.a2w$stateChanged();
        startInputOn(b);
      }
      @Override public void onServiceDisconnected(ComponentName name) { }
    };
    ActivityThread.bindService(ctx(), new Intent(AccessibilityService.SERVICE_INTERFACE).setComponent(b.component), b.conn);
  }

  private static void unbind(Bound b) {
    if (b.service != null) {
      InputMethod im = b.service.a2w$inputMethod();
      if (im != null) im.a2w$finishInput();
      b.service.a2w$disconnect();
    }
    if (b.conn != null) ActivityThread.unbindService(b.conn);
    Log.i(TAG, "Unbound accessibility service " + b.component.flattenToShortString());
  }

  /** a connected service's window token (the one its accessibility overlays carry) */
  public static boolean isWindowToken(android.os.IBinder token) {
    if (token == null) return false;
    for (Bound b : connected()) if (b.service.a2w$windowToken() == token) return true;
    return false;
  }
  private static List<Bound> connected() {
    List<Bound> l = new ArrayList<>();
    synchronized (bound) { for (Bound b : bound) if (b.service != null) l.add(b); }
    return l;
  }

  public static boolean anyBound() {
    synchronized (bound) { for (Bound b : bound) if (b.service != null) return true; }
    return false;
  }

  public static boolean touchExploration() {
    for (Bound b : connected()) {
      if ((b.info.flags & AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE) != 0
          && (b.info.getCapabilities() & AccessibilityServiceInfo.CAPABILITY_CAN_REQUEST_TOUCH_EXPLORATION) != 0) return true;
    }
    return false;
  }

  public static List<AccessibilityServiceInfo> enabledInfos(int feedbackTypeFlags) {
    List<AccessibilityServiceInfo> l = new ArrayList<>();
    for (Bound b : connected()) if (feedbackTypeFlags == AccessibilityServiceInfo.FEEDBACK_ALL_MASK || (b.info.feedbackType & feedbackTypeFlags) != 0) l.add(b.info);
    return l;
  }

  public static void infoChanged(AccessibilityService s) { AccessibilityManager.a2w$stateChanged(); }

  // ---------------------------------------------------------------- events

  /** an event of the app's windows, to the services its type and package interest */
  public static void dispatch(AccessibilityEvent event) {
    for (final Bound b : connected()) {
      AccessibilityServiceInfo info = b.info;
      if ((info.eventTypes & event.getEventType()) == 0) continue;
      String[] pkgs = info.packageNames;
      if (pkgs != null && pkgs.length > 0) {
        CharSequence p = event.getPackageName();
        boolean match = false;
        for (String s : pkgs) if (p != null && s.contentEquals(p)) match = true;
        if (!match) continue;
      }
      final AccessibilityEvent copy = AccessibilityEvent.obtain(event);
      boolean content = (info.getCapabilities() & AccessibilityServiceInfo.CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT) != 0;
      copy.setConnectionId(content ? AccessibilityInteractionClient.DIRECT_CONNECTION_ID : -1);
      copy.setSealed(true);
      long timeout = info.notificationTimeout;
      if (timeout <= 0) {
        main().post(() -> deliver(b, copy));
        continue;
      }
      // events of a type within the timeout: the last one, when it ends
      final int type = event.getEventType();
      boolean scheduled;
      synchronized (b.pending) {
        scheduled = b.pending.get(type) != null;
        b.pending.put(type, copy);
      }
      if (!scheduled) {
        main().postDelayed(() -> {
          AccessibilityEvent e;
          synchronized (b.pending) {
            e = b.pending.get(type);
            b.pending.remove(type);
          }
          if (e != null) deliver(b, e);
        }, timeout);
      }
    }
  }

  private static void deliver(Bound b, AccessibilityEvent e) {
    AccessibilityService s = b.service;
    if (s == null) return;
    try {
      s.onAccessibilityEvent(e);
    } catch (Throwable t) {
      Host.uncaught(t);
    }
  }

  public static void interrupt() {
    for (final Bound b : connected()) {
      main().post(() -> {
        AccessibilityService s = b.service;
        if (s != null) s.onInterrupt();
      });
    }
  }

  // ---------------------------------------------------------------- keys and touches

  /** a page key press: to the services that filter key events first; true when one of them consumed it */
  public static boolean filterKey(KeyEvent e) {
    for (Bound b : connected()) {
      if ((b.info.flags & AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS) == 0) continue;
      if ((b.info.getCapabilities() & AccessibilityServiceInfo.CAPABILITY_CAN_REQUEST_FILTER_KEY_EVENTS) == 0) continue;
      try {
        if (b.service.a2w$onKeyEvent(new KeyEvent(e))) return true;
      } catch (Throwable t) {
        Host.uncaught(t);
      }
    }
    return false;
  }

  /** the touch interaction controller taking the page's touches, if one has callbacks */
  private static TouchInteractionController touchController() {
    for (Bound b : connected()) {
      TouchInteractionController c = b.service.a2w$touchController(Display.DEFAULT_DISPLAY);
      if (c != null && c.a2w$detectsGestures()) return c;
    }
    return null;
  }

  public static boolean wantsTouch() {
    if (bound.isEmpty()) return false;
    for (Bound b : connected()) if (b.info.getMotionEventSources() != 0) return true;
    return touchController() != null;
  }

  private static TouchInteractionController sGestureController;
  private static boolean sGestureDelegated;

  /**
   * A page touch in screen coordinates: to the services whose motion event sources take touchscreen events (they
   * keep it unless they only observe it), else to a touch interaction controller with callbacks, whose state the
   * gesture moves through (interacting, then clear; delegating or dragging hands the rest to the app). True when the
   * app does not get it.
   */
  public static boolean interceptTouch(MotionEvent e) {
    boolean consumed = false;
    for (Bound b : connected()) {
      int sources = b.info.getMotionEventSources();
      if ((sources & android.view.InputDevice.SOURCE_TOUCHSCREEN) != android.view.InputDevice.SOURCE_TOUCHSCREEN) continue;
      final AccessibilityService s = b.service;
      final MotionEvent copy = MotionEvent.obtain(e);
      main().post(() -> s.onMotionEvent(copy));
      if ((b.info.getObservedMotionEventSources() & android.view.InputDevice.SOURCE_TOUCHSCREEN) == 0) consumed = true;
    }
    if (consumed) return true;
    int a = e.getActionMasked();
    TouchInteractionController c = a == MotionEvent.ACTION_DOWN ? touchController() : sGestureController;
    if (c == null) return false;
    if (a == MotionEvent.ACTION_DOWN) {
      sGestureController = c;
      sGestureDelegated = false;
      c.a2w$onStateChanged(TouchInteractionController.STATE_TOUCH_INTERACTING);
    }
    int state = c.getState();
    if (state == TouchInteractionController.STATE_DELEGATING || state == TouchInteractionController.STATE_DRAGGING) {
      if (!sGestureDelegated) {
        // the app gets the gesture from where it is: a down at the pointers' places
        sGestureDelegated = true;
        if (a != MotionEvent.ACTION_DOWN) {
          MotionEvent down = MotionEvent.obtain(e);
          down.setAction(MotionEvent.ACTION_DOWN);
          Windows.injectScreenTouch(down);
          down.recycle();
        }
      }
      Windows.injectScreenTouch(e);
    } else {
      c.a2w$onMotionEvent(MotionEvent.obtain(e));
    }
    if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
      sGestureController = null;
      sGestureDelegated = false;
      c.a2w$onStateChanged(TouchInteractionController.STATE_CLEAR);
    }
    return true;
  }

  public static void setServiceDetectsGestures(AccessibilityService s, int displayId, boolean mode) {
    if (!mode && sGestureController != null && s.a2w$touchController(displayId) == sGestureController) sGestureController = null;
  }

  /** a controller's requested state: told to it after the request returns, as the system's answer comes */
  public static void requestTouchState(final TouchInteractionController c, final int state) {
    main().post(() -> c.a2w$onStateChanged(state));
  }

  /** a click or long click on the accessibility-focused node, else the input-focused one */
  public static void focusedAction(final int action) {
    main().post(() -> {
      AccessibilityNodeInfo n = android.app.UiAutomation.a2w$findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY);
      if (n == null) n = android.app.UiAutomation.a2w$findFocus(AccessibilityNodeInfo.FOCUS_INPUT);
      if (n != null) n.performAction(action);
    });
  }

  // ---------------------------------------------------------------- gestures

  /** the gesture being injected: its steps' events in time, then the callback */
  static final class Gesture {
    final AccessibilityService service;
    final GestureDescription description;
    final AccessibilityService.GestureResultCallback callback;
    final Handler handler;
    final Object token = new Object();
    boolean done;
    Gesture(AccessibilityService service, GestureDescription description, AccessibilityService.GestureResultCallback callback, Handler handler) {
      this.service = service;
      this.description = description;
      this.callback = callback;
      this.handler = handler;
    }
    void finish(boolean completed) {
      if (done) return;
      done = true;
      if (callback == null) return;
      Handler h = handler != null ? handler : new Handler(Looper.getMainLooper());
      h.post(() -> {
        if (completed) callback.onCompleted(description);
        else callback.onCancelled(description);
      });
    }
  }

  private static Gesture sGesture;
  /** the injected pointers down: stroke id, pointer id, x, y (a continued stroke keeps its pointer) */
  private static final ArrayList<float[]> sPointers = new ArrayList<>();
  private static long sDownTime;

  public static void dispatchGesture(final AccessibilityService s, GestureDescription g, List<GestureDescription.GestureStep> steps,
      AccessibilityService.GestureResultCallback callback, Handler handler) {
    final Handler h = main();
    final Gesture gesture = new Gesture(s, g, callback, handler);
    h.post(() -> {
      Gesture previous = sGesture;
      if (previous != null && !previous.done) {
        h.removeCallbacksAndMessages(previous.token);
        previous.finish(false);
        // pointers that do not continue in the new gesture are cancelled
        boolean continues = false;
        for (GestureDescription.GestureStep st : steps) for (int i = 0; i < st.numTouchPoints; i++) if (st.touchPoints[i].mContinuedStrokeId >= 0) continues = true;
        if (!continues) cancelPointers();
      }
      sGesture = gesture;
      long start = SystemClock.uptimeMillis();
      for (final GestureDescription.GestureStep st : steps) {
        h.postAtTime(() -> step(st), gesture.token, start + st.timeSinceGestureStart);
      }
      long end = steps.isEmpty() ? start : start + steps.get(steps.size() - 1).timeSinceGestureStart;
      h.postAtTime(() -> gesture.finish(true), gesture.token, end + 1);
    });
  }

  private static int pointerIndex(int strokeId) {
    for (int i = 0; i < sPointers.size(); i++) if ((int) sPointers.get(i)[0] == strokeId) return i;
    return -1;
  }

  private static MotionEvent event(int action, long now) {
    int n = sPointers.size();
    MotionEvent.PointerProperties[] props = new MotionEvent.PointerProperties[n];
    MotionEvent.PointerCoords[] coords = new MotionEvent.PointerCoords[n];
    for (int i = 0; i < n; i++) {
      float[] p = sPointers.get(i);
      props[i] = new MotionEvent.PointerProperties();
      props[i].id = (int) p[1];
      props[i].toolType = MotionEvent.TOOL_TYPE_FINGER;
      coords[i] = new MotionEvent.PointerCoords();
      coords[i].x = p[2];
      coords[i].y = p[3];
      coords[i].pressure = 1f;
      coords[i].size = 1f;
    }
    return MotionEvent.obtain(sDownTime, now, action, n, props, coords, 0, 0, 1f, 1f, 0, 0, android.view.InputDevice.SOURCE_TOUCHSCREEN, 0);
  }

  private static void inject(int action, long now) {
    MotionEvent e = event(action, now);
    try {
      Windows.injectScreenTouch(e);
    } catch (Throwable t) {
      Host.uncaught(t);
    }
    e.recycle();
  }

  private static int freeId() {
    for (int id = 0; ; id++) {
      boolean used = false;
      for (float[] p : sPointers) if ((int) p[1] == id) used = true;
      if (!used) return id;
    }
  }

  private static void step(GestureDescription.GestureStep st) {
    long now = SystemClock.uptimeMillis();
    boolean moved = false;
    for (int i = 0; i < st.numTouchPoints; i++) {
      GestureDescription.TouchPoint tp = st.touchPoints[i];
      int k = pointerIndex(tp.mContinuedStrokeId >= 0 && tp.mIsStartOfPath ? tp.mContinuedStrokeId : tp.mStrokeId);
      if (k >= 0) {
        float[] p = sPointers.get(k);
        p[0] = tp.mStrokeId;
        if (p[2] != tp.mX || p[3] != tp.mY) moved = true;
        p[2] = tp.mX;
        p[3] = tp.mY;
      } else if (tp.mIsStartOfPath) {
        if (sPointers.isEmpty()) sDownTime = now;
        sPointers.add(new float[] {tp.mStrokeId, freeId(), tp.mX, tp.mY});
        int idx = sPointers.size() - 1;
        inject(idx == 0 ? MotionEvent.ACTION_DOWN : MotionEvent.ACTION_POINTER_DOWN | (idx << MotionEvent.ACTION_POINTER_INDEX_SHIFT), now);
      }
    }
    if (moved) inject(MotionEvent.ACTION_MOVE, now);
    for (int i = 0; i < st.numTouchPoints; i++) {
      GestureDescription.TouchPoint tp = st.touchPoints[i];
      if (!tp.mIsEndOfPath) continue;
      int k = pointerIndex(tp.mStrokeId);
      if (k < 0) continue;
      inject(sPointers.size() == 1 ? MotionEvent.ACTION_UP : MotionEvent.ACTION_POINTER_UP | (k << MotionEvent.ACTION_POINTER_INDEX_SHIFT), now);
      sPointers.remove(k);
    }
  }

  private static void cancelPointers() {
    if (sPointers.isEmpty()) return;
    inject(MotionEvent.ACTION_CANCEL, SystemClock.uptimeMillis());
    sPointers.clear();
  }

  // ---------------------------------------------------------------- screenshots and input methods

  /** a window's part of the screen */
  public static Bitmap windowScreenshot(int accessibilityWindowId) {
    for (ViewRoot r : Windows.roots()) {
      if (r.view.getAccessibilityWindowId() != accessibilityWindowId || !r.isVisible()) continue;
      Bitmap screen = Windows.screenshot();
      if (screen == null) return null;
      int left = Math.max(0, r.windowLeft()), top = Math.max(0, r.windowTop());
      int w = Math.min(screen.getWidth() - left, r.windowWidth()), h = Math.min(screen.getHeight() - top, r.windowHeight());
      if (w <= 0 || h <= 0) return null;
      return Bitmap.createBitmap(screen, left, top, w, h);
    }
    return null;
  }

  private static View sEditor;
  private static InputConnection sConnection;
  private static EditorInfo sEditorInfo;

  /** an editor took the page's text input: the input-method services start input on it */
  public static void startInput(View editor) {
    if (bound.isEmpty()) return;
    EditorInfo info = new EditorInfo();
    info.packageName = editor.getContext().getPackageName();
    info.fieldId = editor.getId();
    InputConnection ic = editor.onCreateInputConnection(info);
    if (ic == null) return;
    boolean restarting = sEditor == editor;
    sEditor = editor;
    sConnection = ic;
    sEditorInfo = info;
    for (Bound b : connected()) {
      InputMethod im = b.service.a2w$inputMethod();
      if (im != null) im.a2w$startInput(ic, info, restarting);
    }
  }
  private static void startInputOn(Bound b) {
    InputMethod im = b.service.a2w$inputMethod();
    if (im != null && sConnection != null) im.a2w$startInput(sConnection, sEditorInfo, false);
  }
  public static void finishInput(View editor) {
    if (editor != sEditor) return;
    sEditor = null;
    sConnection = null;
    sEditorInfo = null;
    for (Bound b : connected()) {
      InputMethod im = b.service.a2w$inputMethod();
      if (im != null) im.a2w$finishInput();
    }
  }
  public static void selectionChanged(View editor, int oldStart, int oldEnd, int newStart, int newEnd) {
    if (editor != sEditor) return;
    for (Bound b : connected()) {
      InputMethod im = b.service.a2w$inputMethod();
      if (im != null && im.getCurrentInputStarted()) im.onUpdateSelection(oldStart, oldEnd, newStart, newEnd, -1, -1);
    }
  }

  // ---------------------------------------------------------------- Settings' accessibility screens

  /** Settings' accessibility screen, while the app has services to show there */
  public static boolean isRequest(Intent intent) {
    String a = intent.getAction();
    if (!Settings.ACTION_ACCESSIBILITY_SETTINGS.equals(a) && !ACTION_ACCESSIBILITY_DETAILS_SETTINGS.equals(a)) return false;
    return !installed().isEmpty();
  }

  /**
   * The accessibility screen: the app's services with switches (what is turned on is bound, what is turned off
   * unbound); a service's details screen asks to allow it full control, or to stop it when it is on.
   */
  public static void request(final Activity from, Intent intent, final int requestCode) {
    final Context c = from != null ? from : ctx();
    final List<AccessibilityServiceInfo> infos = installed();
    final Runnable result = () -> {
      if (from != null && requestCode >= 0) {
        main().post(() -> android.app.ActivityHooks.result(from, requestCode, Activity.RESULT_CANCELED, null));
      }
    };
    Context dialogContext = new android.view.ContextThemeWrapper(c.getApplicationContext(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
    String only = intent.getStringExtra(Intent.EXTRA_COMPONENT_NAME);
    ComponentName oc = only != null ? ComponentName.unflattenFromString(only) : null;
    AccessibilityServiceInfo detail = null;
    if (ACTION_ACCESSIBILITY_DETAILS_SETTINGS.equals(intent.getAction())) {
      for (AccessibilityServiceInfo i : infos) if (i.getComponentName().equals(oc)) detail = i;
      if (detail == null) {
        Log.w(TAG, "No accessibility service " + only + " to show");
        result.run();
        return;
      }
    }
    if (detail != null) {
      final ComponentName dc = detail.getComponentName();
      final boolean isOn = enabled().contains(dc);
      CharSequence label = detail.getResolveInfo().loadLabel(c.getPackageManager());
      final boolean[] answered = {false};
      android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(dialogContext);
      if (isOn) {
        b.setTitle("Stop " + label + "?").setMessage("Tapping Stop will stop " + label + ".")
            .setPositiveButton("Stop", (d, w) -> { answered[0] = true; disable(dc); result.run(); });
      } else {
        b.setTitle("Allow " + label + " to have full control of your device?")
            .setMessage("Full control is appropriate for apps that help you with accessibility needs. It can view and control the "
                + "screen, read all content on the screen, and perform actions for you.")
            .setPositiveButton("Allow", (d, w) -> { answered[0] = true; enable(dc); result.run(); });
      }
      b.setNegativeButton(isOn ? "Cancel" : "Deny", (d, w) -> { if (!answered[0]) { answered[0] = true; result.run(); } })
          .setOnCancelListener(d -> { if (!answered[0]) { answered[0] = true; result.run(); } })
          .show();
      return;
    }
    Set<ComponentName> on = enabled();
    final CharSequence[] labels = new CharSequence[infos.size()];
    final boolean[] checked = new boolean[infos.size()];
    PackageManager pm = c.getPackageManager();
    for (int i = 0; i < infos.size(); i++) {
      labels[i] = infos.get(i).getResolveInfo().loadLabel(pm);
      checked[i] = on.contains(infos.get(i).getComponentName());
    }
    final boolean[] answered = {false};
    new android.app.AlertDialog.Builder(dialogContext)
        .setTitle("Accessibility")
        .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> checked[which] = isChecked)
        .setPositiveButton("Done", (d, w) -> {
          if (answered[0]) return;
          answered[0] = true;
          Set<ComponentName> s = enabled();
          for (int i = 0; i < infos.size(); i++) {
            if (checked[i]) s.add(infos.get(i).getComponentName());
            else s.remove(infos.get(i).getComponentName());
          }
          write(s);
          sync();
          result.run();
        })
        .setNegativeButton(android.R.string.cancel, (d, w) -> {
          if (answered[0]) return;
          answered[0] = true;
          result.run();
        })
        .setOnCancelListener(d -> {
          if (answered[0]) return;
          answered[0] = true;
          result.run();
        })
        .show();
  }
}
