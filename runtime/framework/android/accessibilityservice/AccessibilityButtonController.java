// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.accessibilityservice;

import android.os.Handler;
import android.os.Looper;
import android.util.ArrayMap;

/** The accessibility button of a display: the page has no navigation bar to show it in, so it is never available. */
public final class AccessibilityButtonController {
  private final Object mLock = new Object();
  private final ArrayMap<AccessibilityButtonCallback, Handler> mCallbacks = new ArrayMap<>();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public AccessibilityButtonController(a2w.Hidden hidden) { }

  public boolean isAccessibilityButtonAvailable() { return false; }

  public void registerAccessibilityButtonCallback(AccessibilityButtonCallback callback) {
    registerAccessibilityButtonCallback(callback, new Handler(Looper.getMainLooper()));
  }
  public void registerAccessibilityButtonCallback(AccessibilityButtonCallback callback, Handler handler) {
    if (callback == null) throw new NullPointerException("callback");
    if (handler == null) throw new NullPointerException("handler");
    synchronized (mLock) { mCallbacks.put(callback, handler); }
  }
  public void unregisterAccessibilityButtonCallback(AccessibilityButtonCallback callback) {
    if (callback == null) throw new NullPointerException("callback");
    synchronized (mLock) { mCallbacks.remove(callback); }
  }

  /** (hidden) the button was clicked */
  public void dispatchAccessibilityButtonClicked() {
    ArrayMap<AccessibilityButtonCallback, Handler> l;
    synchronized (mLock) { l = new ArrayMap<>(mCallbacks); }
    for (int i = 0; i < l.size(); i++) {
      final AccessibilityButtonCallback c = l.keyAt(i);
      l.valueAt(i).post(() -> c.onClicked(this));
    }
  }
  /** (hidden) the button's availability changed */
  public void dispatchAccessibilityButtonAvailabilityChanged(boolean available) {
    ArrayMap<AccessibilityButtonCallback, Handler> l;
    synchronized (mLock) { l = new ArrayMap<>(mCallbacks); }
    for (int i = 0; i < l.size(); i++) {
      final AccessibilityButtonCallback c = l.keyAt(i);
      l.valueAt(i).post(() -> c.onAvailabilityChanged(this, available));
    }
  }

  public static abstract class AccessibilityButtonCallback {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public AccessibilityButtonCallback(a2w.Hidden hidden) { }
    public AccessibilityButtonCallback() { this((a2w.Hidden) null); }
    public void onAvailabilityChanged(AccessibilityButtonController controller, boolean available) { }
    public void onClicked(AccessibilityButtonController controller) { }
  }
}
