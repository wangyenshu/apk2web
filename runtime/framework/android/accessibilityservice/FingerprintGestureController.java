// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.accessibilityservice;

import android.os.Handler;
import android.os.Looper;
import android.util.ArrayMap;

/** Fingerprint sensor gestures: the page has no fingerprint sensor, so detection is never available. */
public final class FingerprintGestureController {
  public static final int FINGERPRINT_GESTURE_SWIPE_DOWN = 8;
  public static final int FINGERPRINT_GESTURE_SWIPE_LEFT = 2;
  public static final int FINGERPRINT_GESTURE_SWIPE_RIGHT = 1;
  public static final int FINGERPRINT_GESTURE_SWIPE_UP = 4;
  private final Object mLock = new Object();
  private final ArrayMap<FingerprintGestureCallback, Handler> mCallbacks = new ArrayMap<>();

  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public FingerprintGestureController(a2w.Hidden hidden) { }

  public boolean isGestureDetectionAvailable() { return false; }

  public void registerFingerprintGestureCallback(FingerprintGestureCallback callback, Handler handler) {
    if (callback == null) throw new NullPointerException("callback");
    synchronized (mLock) { mCallbacks.put(callback, handler); }
  }
  public void unregisterFingerprintGestureCallback(FingerprintGestureCallback callback) {
    synchronized (mLock) { mCallbacks.remove(callback); }
  }

  /** (hidden) a gesture or an availability change for the callbacks */
  public void onGesture(int gesture) {
    ArrayMap<FingerprintGestureCallback, Handler> l;
    synchronized (mLock) { l = new ArrayMap<>(mCallbacks); }
    for (int i = 0; i < l.size(); i++) {
      final FingerprintGestureCallback c = l.keyAt(i);
      Handler h = l.valueAt(i) != null ? l.valueAt(i) : new Handler(Looper.getMainLooper());
      h.post(() -> c.onGestureDetected(gesture));
    }
  }
  public void onGestureDetectionActiveChanged(boolean active) {
    ArrayMap<FingerprintGestureCallback, Handler> l;
    synchronized (mLock) { l = new ArrayMap<>(mCallbacks); }
    for (int i = 0; i < l.size(); i++) {
      final FingerprintGestureCallback c = l.keyAt(i);
      Handler h = l.valueAt(i) != null ? l.valueAt(i) : new Handler(Looper.getMainLooper());
      h.post(() -> c.onGestureDetectionAvailabilityChanged(active));
    }
  }

  public static abstract class FingerprintGestureCallback {
    /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
    public FingerprintGestureCallback(a2w.Hidden hidden) { }
    public FingerprintGestureCallback() { this((a2w.Hidden) null); }
    public void onGestureDetected(int gesture) { }
    public void onGestureDetectionAvailabilityChanged(boolean available) { }
  }
}
