// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.app;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.graphics.Region;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.SystemClock;
import android.util.SparseArray;
import android.view.Display;
import android.view.InputEvent;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityInteractionClient;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import java.util.ArrayList;
import java.util.List;

/**
 * UI automation for the app's own windows: their accessibility node trees and windows (the app's direct accessibility
 * connection), input injected in screen coordinates, global back, screenshots of the screen, the accessibility events
 * the app's views send (accessibility is on while a listener or a wait wants them), permissions granted, revoked or
 * adopted from the shell, and a shell for the commands a test runs on its device (appops, pm grant/revoke, settings,
 * getprop, input, wm, echo).
 */
public final class UiAutomation {
  public static final int FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES = 1;
  public static final int FLAG_DONT_USE_ACCESSIBILITY = 2;
  public static final int ROTATION_FREEZE_0 = 0;
  public static final int ROTATION_FREEZE_180 = 2;
  public static final int ROTATION_FREEZE_270 = 3;
  public static final int ROTATION_FREEZE_90 = 1;
  public static final int ROTATION_FREEZE_CURRENT = -1;
  public static final int ROTATION_UNFREEZE = -2;
  private static final String TAG = "UiAutomation";

  private static UiAutomation sInstance;
  /** (runtime) the shell's permissions the app adopted: null none, an empty set all of them */
  private static java.util.Set<String> sAdopted;
  /** (runtime) the runtime permissions revoked through the shell */
  private static final java.util.HashSet<String> sRevoked = new java.util.HashSet<>();
  private static boolean sMonkey;

  private AccessibilityServiceInfo mServiceInfo;
  private OnAccessibilityEventListener mListener;
  private final ArrayList<AccessibilityEvent> mWaitedEvents = new ArrayList<>();
  private boolean mWaiting;
  private final int mFlags;

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public UiAutomation(a2w.Hidden hidden) { this(0); }
  private UiAutomation(int flags) { mFlags = flags; }

  /** (runtime) the instrumentation's UI automation */
  static UiAutomation a2w$instance(int flags) {
    synchronized (UiAutomation.class) {
      if (sInstance == null) sInstance = new UiAutomation(flags);
      return sInstance;
    }
  }
  /** (runtime) whether a permission check passes through the shell's identity (adoptShellPermissionIdentity) */
  public static boolean a2w$adopted(String permission) {
    java.util.Set<String> a = sAdopted;
    return a != null && (a.isEmpty() || a.contains(permission));
  }
  /** (runtime) whether the shell revoked the runtime permission */
  public static boolean a2w$revoked(String permission) { synchronized (sRevoked) { return sRevoked.contains(permission); } }
  /** (runtime) the permission controller's grant and revocation of a runtime permission (Health Connect's) */
  public static void a2w$grant(String permission) { synchronized (sRevoked) { sRevoked.remove(permission); } }
  public static void a2w$revoke(String permission) { synchronized (sRevoked) { sRevoked.add(permission); } }
  /** (runtime) ActivityManager.isUserAMonkey */
  public static boolean a2w$monkey() { return sMonkey; }

  // ---------------------------------------------------------------- windows and nodes
  private static final int CONNECTION = AccessibilityInteractionClient.DIRECT_CONNECTION_ID;

  /** the active window: the focused one, else the topmost visible one of the screen */
  private static a2w.ViewRoot active() {
    a2w.ViewRoot r = a2w.Windows.activeRoot();
    if (r != null) return r;
    List<a2w.ViewRoot> l = a2w.Windows.roots();
    for (int i = l.size() - 1; i >= 0; i--) if (l.get(i).displayId == Display.DEFAULT_DISPLAY && l.get(i).isVisible()) return l.get(i);
    return null;
  }
  public AccessibilityNodeInfo getRootInActiveWindow() {
    a2w.ViewRoot r = active();
    if (r == null) return null;
    return AccessibilityInteractionClient.getInstance().findAccessibilityNodeInfoByAccessibilityId(CONNECTION, r.view.getAccessibilityWindowId(),
        AccessibilityNodeInfo.ROOT_NODE_ID, false, 0, null);
  }
  public AccessibilityNodeInfo findFocus(int focus) {
    a2w.ViewRoot r = active();
    if (r == null) return null;
    return AccessibilityInteractionClient.getInstance().findFocus(CONNECTION, r.view.getAccessibilityWindowId(), AccessibilityNodeInfo.ROOT_NODE_ID, focus);
  }
  /** the windows of a display, top first */
  private static List<AccessibilityWindowInfo> windows(int displayId) {
    ArrayList<AccessibilityWindowInfo> out = new ArrayList<>();
    a2w.ViewRoot activeRoot = active();
    List<a2w.ViewRoot> l = a2w.Windows.roots();
    int layer = l.size();
    for (int i = l.size() - 1; i >= 0; i--) {
      a2w.ViewRoot r = l.get(i);
      if (r.displayId != displayId || !r.isVisible()) continue;
      AccessibilityWindowInfo w = new AccessibilityWindowInfo();
      w.setId(r.view.getAccessibilityWindowId());
      int t = r.lp.type;
      w.setType(t == WindowManager.LayoutParams.TYPE_INPUT_METHOD ? AccessibilityWindowInfo.TYPE_INPUT_METHOD
          : t == WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY ? AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY
          : t >= WindowManager.LayoutParams.FIRST_SYSTEM_WINDOW ? AccessibilityWindowInfo.TYPE_SYSTEM : AccessibilityWindowInfo.TYPE_APPLICATION);
      w.setLayer(layer--);
      w.setRegionInScreen(new Region(new Rect(r.windowLeft(), r.windowTop(), r.windowLeft() + r.windowWidth(), r.windowTop() + r.windowHeight())));
      w.setActive(r == activeRoot);
      w.setFocused(r == activeRoot);
      CharSequence title = r.lp.getTitle();
      if (title != null && title.length() > 0) w.setTitle(title);
      w.setConnectionId(CONNECTION);
      out.add(w);
    }
    return out;
  }
  public List<AccessibilityWindowInfo> getWindows() { return windows(Display.DEFAULT_DISPLAY); }
  public SparseArray<List<AccessibilityWindowInfo>> getWindowsOnAllDisplays() {
    SparseArray<List<AccessibilityWindowInfo>> a = new SparseArray<>();
    a.put(Display.DEFAULT_DISPLAY, getWindows());
    for (a2w.Displays.Virtual v : a2w.Displays.all()) {
      List<AccessibilityWindowInfo> l = windows(v.display.getDisplayId());
      if (!l.isEmpty()) a.put(v.display.getDisplayId(), l);
    }
    return a;
  }
  public boolean clearCache() { return true; }

  // (runtime) the same queries for the app's accessibility services (android.accessibilityservice.AccessibilityService)
  public static AccessibilityNodeInfo a2w$root() {
    a2w.ViewRoot r = active();
    if (r == null) return null;
    return AccessibilityInteractionClient.getInstance().findAccessibilityNodeInfoByAccessibilityId(CONNECTION, r.view.getAccessibilityWindowId(),
        AccessibilityNodeInfo.ROOT_NODE_ID, false, 0, null);
  }
  public static AccessibilityNodeInfo a2w$findFocus(int focus) {
    a2w.ViewRoot r = active();
    if (r == null) return null;
    return AccessibilityInteractionClient.getInstance().findFocus(CONNECTION, r.view.getAccessibilityWindowId(), AccessibilityNodeInfo.ROOT_NODE_ID, focus);
  }
  public static List<AccessibilityWindowInfo> a2w$windows(int displayId) { return windows(displayId); }
  public static SparseArray<List<AccessibilityWindowInfo>> a2w$windowsOnAllDisplays() { return a2w$instance(0).getWindowsOnAllDisplays(); }
  /** a key's press (down and up) through the focused window */
  public static boolean a2w$pressKey(int code) {
    long now = SystemClock.uptimeMillis();
    a2w$instance(0).injectInputEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0), true);
    a2w$instance(0).injectInputEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0), true);
    return true;
  }

  // ---------------------------------------------------------------- input
  private static void onMain(Runnable r, boolean sync) {
    if (Looper.myLooper() == Looper.getMainLooper()) { r.run(); return; }
    if (!sync) { new android.os.Handler(Looper.getMainLooper()).post(r); return; }
    final boolean[] done = {false};
    new android.os.Handler(Looper.getMainLooper()).post(() -> {
      try { r.run(); } finally { synchronized (done) { done[0] = true; done.notifyAll(); } }
    });
    synchronized (done) {
      while (!done[0]) { try { done.wait(); } catch (InterruptedException e) { Thread.currentThread().interrupt(); return; } }
    }
  }
  /** an input event at screen coordinates (a key goes to the focused window, a touch to the window under it) */
  public boolean injectInputEvent(InputEvent event, boolean sync) {
    if (event == null) throw new IllegalArgumentException("event must not be null");
    final boolean[] handled = {true};
    if (event instanceof KeyEvent k) onMain(() -> a2w.Windows.injectKey(k), sync);
    else if (event instanceof MotionEvent m) onMain(() -> a2w.Windows.injectScreenTouch(m), sync);
    else return false;
    return handled[0];
  }
  /** back (the back key's down and up), home (the home key), the shade (notifications, quick settings) */
  public boolean performGlobalAction(int action) {
    if (action == AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS || action == AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS) {
      a2w.Shade.expand();
      return true;
    }
    int code = action == AccessibilityService.GLOBAL_ACTION_BACK ? KeyEvent.KEYCODE_BACK
        : action == AccessibilityService.GLOBAL_ACTION_HOME ? KeyEvent.KEYCODE_HOME : 0;
    if (code == 0) return false;
    long now = SystemClock.uptimeMillis();
    injectInputEvent(new KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0), true);
    injectInputEvent(new KeyEvent(now, now, KeyEvent.ACTION_UP, code, 0), true);
    return true;
  }
  /** the page cannot rotate: the current rotation (frozen or not) is all there is */
  public boolean setRotation(int rotation) {
    if (rotation == ROTATION_FREEZE_CURRENT || rotation == ROTATION_UNFREEZE) return true;
    if (rotation < ROTATION_FREEZE_0 || rotation > ROTATION_FREEZE_270) throw new IllegalArgumentException("Invalid rotation.");
    return rotation == Display.DEFAULT.getRotation();
  }
  public void setAnimationScale(float scale) {
    android.animation.ValueAnimator.setDurationScale(scale);
  }
  public void setRunAsMonkey(boolean enable) { sMonkey = enable; }

  // ---------------------------------------------------------------- screenshots and frame statistics
  public Bitmap takeScreenshot() { return a2w.Windows.screenshot(); }
  public Bitmap takeScreenshot(android.view.Window window) {
    if (window == null) return null;
    android.view.View v = window.peekDecorView();
    if (v == null || v.getWidth() <= 0 || v.getHeight() <= 0) return null;
    Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
    v.draw(new android.graphics.Canvas(b));
    return b;
  }
  public boolean clearWindowContentFrameStats(int windowId) { return true; }
  public android.view.WindowContentFrameStats getWindowContentFrameStats(int windowId) { return new android.view.WindowContentFrameStats(); }
  public void clearWindowAnimationFrameStats() { }
  public android.view.WindowAnimationFrameStats getWindowAnimationFrameStats() { return new android.view.WindowAnimationFrameStats(); }

  // ---------------------------------------------------------------- accessibility events
  public AccessibilityServiceInfo getServiceInfo() { return mServiceInfo; }
  public void setServiceInfo(AccessibilityServiceInfo info) { mServiceInfo = info; }
  public void setOnAccessibilityEventListener(OnAccessibilityEventListener listener) {
    synchronized (this) { mListener = listener; }
    updateSink();
  }
  private void updateSink() {
    boolean want;
    synchronized (this) { want = mListener != null || mWaiting; }
    android.view.accessibility.AccessibilityManager.a2w$setSink(want ? this::onEvent : null);
  }
  private void onEvent(AccessibilityEvent event) {
    OnAccessibilityEventListener l;
    synchronized (this) {
      l = mListener;
      if (mWaiting) { mWaitedEvents.add(AccessibilityEvent.obtain(event)); notifyAll(); }
    }
    if (l != null) l.onAccessibilityEvent(AccessibilityEvent.obtain(event));
  }
  public AccessibilityEvent executeAndWaitForEvent(Runnable command, AccessibilityEventFilter filter, long timeoutMillis)
      throws a2w.jdk.util.concurrent.TimeoutException {
    synchronized (this) { mWaitedEvents.clear(); mWaiting = true; }
    updateSink();
    try {
      long start = SystemClock.uptimeMillis();
      command.run();
      synchronized (this) {
        int seen = 0;
        while (true) {
          for (; seen < mWaitedEvents.size(); seen++) {
            AccessibilityEvent e = mWaitedEvents.get(seen);
            if (filter.accept(e)) return e;
          }
          long left = timeoutMillis - (SystemClock.uptimeMillis() - start);
          if (left <= 0) throw new a2w.jdk.util.concurrent.TimeoutException("Expected event not received within: " + timeoutMillis + " ms among: "
              + mWaitedEvents.size() + " events.");
          try { wait(Math.min(left, 50)); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
        }
      }
    } finally {
      synchronized (this) { mWaiting = false; mWaitedEvents.clear(); }
      updateSink();
    }
  }
  /** waits until the main thread has had nothing to do for the idle time (else the global timeout) */
  public void waitForIdle(long idleTimeoutMillis, long globalTimeoutMillis) throws a2w.jdk.util.concurrent.TimeoutException {
    long start = SystemClock.uptimeMillis(), idleSince = -1;
    while (true) {
      long now = SystemClock.uptimeMillis();
      boolean idle = Looper.getMainLooper().getQueue().isIdle();
      if (idle) { if (idleSince < 0) idleSince = now; if (now - idleSince >= idleTimeoutMillis) return; }
      else idleSince = -1;
      if (now - start > globalTimeoutMillis) throw new a2w.jdk.util.concurrent.TimeoutException("No idle state with idle timeout: "
          + idleTimeoutMillis + " within global timeout: " + globalTimeoutMillis);
      try { Thread.sleep(10); } catch (InterruptedException e) { Thread.currentThread().interrupt(); return; }
    }
  }

  // ---------------------------------------------------------------- permissions
  public void adoptShellPermissionIdentity() { sAdopted = new java.util.HashSet<>(); }
  public void adoptShellPermissionIdentity(String... permissions) {
    if (permissions == null) { adoptShellPermissionIdentity(); return; }
    sAdopted = new java.util.HashSet<>(java.util.Arrays.asList(permissions));
    if (sAdopted.isEmpty()) sAdopted.add("");
  }
  public void dropShellPermissionIdentity() { sAdopted = null; }
  private static void checkOwn(String packageName) {
    if (!a2w.ActivityThread.baseContext().getPackageName().equals(packageName)) {
      throw new SecurityException("Error granting runtime permission: package " + packageName + " not found");
    }
  }
  public void grantRuntimePermission(String packageName, String permission) {
    checkOwn(packageName);
    synchronized (sRevoked) { sRevoked.remove(permission); }
  }
  public void grantRuntimePermissionAsUser(String packageName, String permission, android.os.UserHandle userHandle) { grantRuntimePermission(packageName, permission); }
  public void revokeRuntimePermission(String packageName, String permission) {
    checkOwn(packageName);
    synchronized (sRevoked) { sRevoked.add(permission); }
  }
  public void revokeRuntimePermissionAsUser(String packageName, String permission, android.os.UserHandle userHandle) { revokeRuntimePermission(packageName, permission); }

  // ---------------------------------------------------------------- the shell
  public ParcelFileDescriptor executeShellCommand(String command) { return executeShellCommandRwe(command)[0]; }
  public ParcelFileDescriptor[] executeShellCommandRw(String command) {
    ParcelFileDescriptor[] r = executeShellCommandRwe(command);
    return new ParcelFileDescriptor[] {r[0], r[1]};
  }
  public ParcelFileDescriptor[] executeShellCommandRwe(String command) {
    String[] result = a2w.Shell.run(command);
    try {
      return new ParcelFileDescriptor[] {pipeWith(result[0]), sink(), pipeWith(result[1])};
    } catch (java.io.IOException e) {
      throw new RuntimeException("Error running shell command '" + command + "'", e);
    }
  }
  private static ParcelFileDescriptor pipeWith(String text) throws java.io.IOException {
    ParcelFileDescriptor[] p = ParcelFileDescriptor.createPipe();
    try (java.io.OutputStream o = new ParcelFileDescriptor.AutoCloseOutputStream(p[1])) {
      o.write(text.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }
    return p[0];
  }
  /** the command's input: nothing reads it */
  private static ParcelFileDescriptor sink() throws java.io.IOException {
    ParcelFileDescriptor[] p = ParcelFileDescriptor.createPipe();
    p[0].close();
    return p[1];
  }

  @Override public String toString() {
    return "UiAutomation@" + Integer.toHexString(hashCode()) + "[id=" + CONNECTION + ", displayId=" + Display.DEFAULT_DISPLAY + ", flags=" + mFlags + "]";
  }

  public interface AccessibilityEventFilter {
    boolean accept(AccessibilityEvent event);
  }
  public interface OnAccessibilityEventListener {
    void onAccessibilityEvent(AccessibilityEvent event);
  }
}
