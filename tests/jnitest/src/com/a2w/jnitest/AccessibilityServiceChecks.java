package com.a2w.jnitest;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.accessibilityservice.GestureDescription;
import android.accessibilityservice.TouchInteractionController;
import android.app.AlertDialog;
import android.app.Instrumentation;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Path;
import android.graphics.Region;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcel;
import android.provider.Settings;
import android.view.Display;
import android.view.MotionEvent;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.view.View;
import android.graphics.PixelFormat;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.EditText;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/** The app's own accessibility service: turned on through Settings' details screen, then events, nodes, gestures, input, screenshots, controllers, disableSelf. */
final class AccessibilityServiceChecks {
  private AccessibilityServiceChecks() {}

  static final String TITLE = "accessibility service: details-screen consent, binding, events with sources, windows, gestures, input method, screenshots, magnification, show mode, touch interaction, disableSelf";

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok;
      try {
        ok = all(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "accessibility service", e);
        b.append(" error=").append(e);
        ok = false;
      }
      final boolean pass = ok;
      main(() -> { t.check(TITLE, pass, b.toString()); DONE.countDown(); });
    }).start();
  }
  /** the check is over (the input method check waits for it) */
  static final CountDownLatch DONE = new CountDownLatch(1);

  static final Handler MAIN = new Handler(Looper.getMainLooper());
  static void main(Runnable r) { MAIN.post(r); }
  static void onMain(Runnable r) throws InterruptedException {
    CountDownLatch l = new CountDownLatch(1);
    MAIN.post(() -> { try { r.run(); } finally { l.countDown(); } });
    l.await(5, TimeUnit.SECONDS);
  }
  static final Executor MAIN_EXECUTOR = MAIN::post;

  static boolean click(String text) throws InterruptedException {
    for (int i = 0; i < 30; i++) {
      AccessibilityNodeInfo root = new Instrumentation().getUiAutomation().getRootInActiveWindow();
      if (root != null) {
        List<AccessibilityNodeInfo> l = root.findAccessibilityNodeInfosByText(text);
        for (AccessibilityNodeInfo n : l) if (n.isClickable()) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
      }
      Thread.sleep(100);
    }
    return false;
  }

  static boolean all(final MainActivity t, StringBuilder b) throws Exception {
    AccessibilityManager am = t.getSystemService(AccessibilityManager.class);
    final ComponentName cn = new ComponentName(t, TestA11yService.class);
    AccessibilityServiceInfo installed = null;
    for (AccessibilityServiceInfo i : am.getInstalledAccessibilityServiceList()) if (cn.flattenToShortString().equals(i.getId())) installed = i;
    boolean info = installed != null && (installed.eventTypes & AccessibilityEvent.TYPE_VIEW_CLICKED) != 0
        && (installed.getCapabilities() & AccessibilityServiceInfo.CAPABILITY_CAN_PERFORM_GESTURES) != 0
        && (installed.getCapabilities() & AccessibilityServiceInfo.CAPABILITY_CAN_TAKE_SCREENSHOT) != 0
        && "Watches the test app for the accessibility checks".equals(installed.loadDescription(t.getPackageManager()))
        && "jnitest accessibility".contentEquals(installed.getResolveInfo().loadLabel(t.getPackageManager()))
        && (installed.flags & AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS) != 0;
    Parcel p = Parcel.obtain();
    installed.writeToParcel(p, 0);
    p.setDataPosition(0);
    AccessibilityServiceInfo copy = AccessibilityServiceInfo.CREATOR.createFromParcel(p);
    p.recycle();
    info &= copy.eventTypes == installed.eventTypes && copy.getCapabilities() == installed.getCapabilities();

    // turned on through its details screen
    onMain(() -> t.startActivity(new Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS")
        .putExtra(Intent.EXTRA_COMPONENT_NAME, cn.flattenToString())));
    boolean allowed = click("Allow");
    synchronized (TestA11yService.class) {
      long until = System.currentTimeMillis() + 5000;
      while (TestA11yService.instance == null && System.currentTimeMillis() < until) TestA11yService.class.wait(200);
    }
    final TestA11yService s = TestA11yService.instance;
    if (s == null) {
      b.append(" info=").append(info).append(" allowed=").append(allowed).append(" connected=false");
      return false;
    }
    String setting = Settings.Secure.getString(t.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
    boolean bound = am.isEnabled() && am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).size() == 1
        && setting != null && setting.contains(cn.flattenToString()) && s.getServiceInfo() != null && cn.flattenToShortString().equals(s.getServiceInfo().getId());

    // events, with their sources
    synchronized (TestA11yService.events) { TestA11yService.events.clear(); }
    onMain(() -> t.getWindow().getDecorView().sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_CLICKED));
    AccessibilityEvent got = null;
    synchronized (TestA11yService.events) {
      long until = System.currentTimeMillis() + 3000;
      while (System.currentTimeMillis() < until && got == null) {
        for (AccessibilityEvent e : TestA11yService.events) if (e.getEventType() == AccessibilityEvent.TYPE_VIEW_CLICKED) got = e;
        if (got == null) TestA11yService.events.wait(100);
      }
    }
    boolean events = got != null && t.getPackageName().contentEquals(got.getPackageName()) && got.getSource() != null;
    boolean windows = s.getRootInActiveWindow() != null && !s.getWindows().isEmpty() && s.getWindowsOnAllDisplays().get(Display.DEFAULT_DISPLAY) != null;

    // the gesture target: a button in the service's accessibility overlay, above the app windows; an editor in a dialog for the input method
    final AtomicReference<AlertDialog> dialog = new AtomicReference<>();
    final AtomicReference<Button> button = new AtomicReference<>();
    final AtomicReference<EditText> editor = new AtomicReference<>();
    final CountDownLatch clicked = new CountDownLatch(1);
    final boolean[] overlayRefused = new boolean[1];
    onMain(() -> {
      Button bt = new Button(s);
      bt.setText("Gesture target");
      bt.setOnClickListener(v -> clicked.countDown());
      WindowManager.LayoutParams lp = new WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
          WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
      lp.gravity = Gravity.TOP | Gravity.LEFT;
      lp.x = 60;
      lp.y = 120;
      s.getSystemService(WindowManager.class).addView(bt, lp);
      button.set(bt);
      try {
        // the app's own window manager has no token for these
        t.getSystemService(WindowManager.class).addView(new View(t), new WindowManager.LayoutParams(WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY));
      } catch (WindowManager.BadTokenException e) {
        overlayRefused[0] = true;
      }
      EditText et = new EditText(t);
      editor.set(et);
      dialog.set(new AlertDialog.Builder(t).setTitle("a11y").setView(et).show());
    });
    Thread.sleep(400);
    final int[] loc = new int[2];
    onMain(() -> button.get().getLocationOnScreen(loc));
    float x = loc[0] + button.get().getWidth() / 2f, y = loc[1] + button.get().getHeight() / 2f;
    Path path = new Path();
    path.moveTo(x, y);
    final CountDownLatch completed = new CountDownLatch(1);
    boolean dispatched = s.dispatchGesture(new GestureDescription.Builder().addStroke(new GestureDescription.StrokeDescription(path, 0, 60)).build(),
        new AccessibilityService.GestureResultCallback() {
          @Override public void onCompleted(GestureDescription g) { completed.countDown(); }
        }, null);
    boolean done = completed.await(3, TimeUnit.SECONDS), hit = clicked.await(3, TimeUnit.SECONDS);
    boolean overlayListed = false;
    for (android.view.accessibility.AccessibilityWindowInfo w : s.getWindows()) {
      if (w.getType() == android.view.accessibility.AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY) overlayListed = true;
    }
    onMain(() -> s.getSystemService(WindowManager.class).removeView(button.get()));
    boolean gesture = dispatched && done && hit && overlayRefused[0] && overlayListed;
    if (!gesture) b.append(" gestureParts=").append(dispatched).append('/').append(done).append('/').append(hit).append('/').append(overlayRefused[0]).append('/').append(overlayListed);

    // the editor takes text input: the service's input method commits into it
    onMain(() -> {
      editor.get().requestFocus();
      t.getSystemService(InputMethodManager.class).showSoftInput(editor.get(), 0);
    });
    boolean started = s.getInputMethod() != null && s.getInputMethod().getCurrentInputStarted();
    if (started) s.getInputMethod().getCurrentInputConnection().commitText("hi", 1, null);
    Thread.sleep(100);
    final String[] typed = new String[1];
    onMain(() -> typed[0] = editor.get().getText().toString());
    onMain(() -> t.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(editor.get().getWindowToken(), 0));
    boolean input = started && "hi".equals(typed[0]) && !s.getInputMethod().getCurrentInputStarted();

    // a screenshot
    final CountDownLatch shot = new CountDownLatch(1);
    final int[] size = new int[2];
    s.takeScreenshot(Display.DEFAULT_DISPLAY, MAIN_EXECUTOR, new AccessibilityService.TakeScreenshotCallback() {
      @Override public void onSuccess(AccessibilityService.ScreenshotResult r) {
        Bitmap bm = Bitmap.wrapHardwareBuffer(r.getHardwareBuffer(), r.getColorSpace());
        size[0] = bm.getWidth();
        size[1] = bm.getHeight();
        shot.countDown();
      }
      @Override public void onFailure(int errorCode) {
        size[0] = -errorCode;
        shot.countDown();
      }
    });
    boolean screenshot = shot.await(3, TimeUnit.SECONDS) && size[0] == t.getResources().getDisplayMetrics().widthPixels && size[1] > 0;

    // magnification and the soft keyboard's show mode: kept and told
    final CountDownLatch magnified = new CountDownLatch(1);
    final float[] scale = new float[1];
    AccessibilityService.MagnificationController mc = s.getMagnificationController();
    mc.addListener((c, region, sc, cx, cy) -> { scale[0] = sc; magnified.countDown(); });
    boolean magnification = mc.setScale(2f, false) && magnified.await(2, TimeUnit.SECONDS) && scale[0] == 2f && mc.getScale() == 2f && mc.reset(false) && mc.getScale() == 1f;
    AccessibilityService.SoftKeyboardController kc = s.getSoftKeyboardController();
    boolean showMode = kc.setShowMode(AccessibilityService.SHOW_MODE_HIDDEN) && kc.getShowMode() == AccessibilityService.SHOW_MODE_HIDDEN
        && kc.setShowMode(AccessibilityService.SHOW_MODE_AUTO);

    // system actions, the info the service may change, the controllers the page cannot back
    boolean actions = false;
    for (AccessibilityNodeInfo.AccessibilityAction a : s.getSystemActions()) if (a.getId() == AccessibilityService.GLOBAL_ACTION_BACK) actions = true;
    actions &= !s.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS);
    AccessibilityServiceInfo changed = s.getServiceInfo();
    changed.eventTypes |= AccessibilityEvent.TYPE_VIEW_LONG_CLICKED;
    s.setServiceInfo(changed);
    actions &= (s.getServiceInfo().eventTypes & AccessibilityEvent.TYPE_VIEW_LONG_CLICKED) != 0
        && !s.getAccessibilityButtonController().isAccessibilityButtonAvailable() && !s.getBrailleDisplayController().isConnected();

    // touch interaction: a callback, a state request, the state told back
    final CountDownLatch state = new CountDownLatch(1);
    final int[] newState = new int[1];
    TouchInteractionController tic = s.getTouchInteractionController(Display.DEFAULT_DISPLAY);
    tic.registerCallback(MAIN_EXECUTOR, new TouchInteractionController.Callback() {
      @Override public void onMotionEvent(MotionEvent event) { }
      @Override public void onStateChanged(int st) { newState[0] = st; state.countDown(); }
    });
    tic.requestTouchExploration();
    boolean touch = state.await(2, TimeUnit.SECONDS) && newState[0] == TouchInteractionController.STATE_TOUCH_EXPLORING
        && tic.getState() == TouchInteractionController.STATE_TOUCH_EXPLORING && tic.getMaxPointerCount() > 1;
    tic.unregisterAllCallbacks();
    s.setGestureDetectionPassthroughRegion(Display.DEFAULT_DISPLAY, new Region());

    onMain(() -> dialog.get().dismiss());

    // turned off by itself
    s.disableSelf();
    synchronized (TestA11yService.class) {
      long until = System.currentTimeMillis() + 3000;
      while (!TestA11yService.unbound && System.currentTimeMillis() < until) TestA11yService.class.wait(100);
    }
    String after = Settings.Secure.getString(t.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
    boolean disabled = TestA11yService.unbound && am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).isEmpty()
        && (after == null || !after.contains(cn.flattenToString()));

    b.append(" info=").append(info).append(" allowed=").append(allowed).append(" bound=").append(bound).append(" events=").append(events)
        .append(" windows=").append(windows).append(" gesture=").append(gesture).append(" input=").append(input).append('/').append(typed[0])
        .append(" screenshot=").append(screenshot).append('/').append(size[0]).append('x').append(size[1]).append(" magnification=").append(magnification)
        .append(" showMode=").append(showMode).append(" actions=").append(actions).append(" touch=").append(touch).append(" disabled=").append(disabled);
    return info && allowed && bound && events && windows && gesture && input && screenshot && magnification && showMode && actions && touch && disabled;
  }
}
