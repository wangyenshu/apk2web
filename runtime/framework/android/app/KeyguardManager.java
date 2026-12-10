package android.app;

import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import java.util.ArrayList;
import java.util.concurrent.Executor;

/**
 * The page's keyguard: a browser tab has no lock screen of its own to show, so the keyguard never shows. The device is
 * secured while the browser has a user-verifying platform authenticator (a2w.AuthService: Touch ID, Windows Hello, a
 * phone's screen lock), which confirms the credential when an app asks; without one the answers are the platform's for a
 * device with no secure lock screen.
 */
public class KeyguardManager {
  /** @hide the system service object (SystemServices) */
  public KeyguardManager() {}

  /** @deprecated use WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD and FLAG_SHOW_WHEN_LOCKED */
  @Deprecated
  public class KeyguardLock {
    private final String mTag;
    KeyguardLock(String tag) { mTag = tag; }
    public void disableKeyguard() {}
    public void reenableKeyguard() {}
  }

  /** @deprecated use KeyguardDismissCallback */
  @Deprecated
  public interface OnKeyguardExitResult {
    void onKeyguardExitResult(boolean success);
  }

  /** Callback passed to requestDismissKeyguard to notify the caller of the result. */
  public static abstract class KeyguardDismissCallback {
    public void onDismissError() {}
    public void onDismissSucceeded() {}
    public void onDismissCancelled() {}
  }

  /** Listener for keyguard locked state changes. */
  @FunctionalInterface
  public interface KeyguardLockedStateListener {
    void onKeyguardLockedStateChanged(boolean isKeyguardLocked);
  }

  private final ArrayList<Object[]> mListeners = new ArrayList<>();   // {listener, executor}

  /** @hide ACTION_CONFIRM_DEVICE_CREDENTIAL and its extras */
  public static final String ACTION_CONFIRM_DEVICE_CREDENTIAL = "android.app.action.CONFIRM_DEVICE_CREDENTIAL";
  /** @hide */
  public static final String EXTRA_TITLE = "android.app.extra.TITLE";
  /** @hide */
  public static final String EXTRA_DESCRIPTION = "android.app.extra.DESCRIPTION";

  /**
   * An intent that asks the user to confirm the device credential (its activity, the runtime's, answers RESULT_OK once
   * they did), or null when the device has none (AOSP returns null when !isDeviceSecure()).
   */
  @Deprecated
  public Intent createConfirmDeviceCredentialIntent(CharSequence title, CharSequence description) {
    if (!isDeviceSecure()) return null;
    Intent intent = new Intent(ACTION_CONFIRM_DEVICE_CREDENTIAL);
    intent.putExtra(EXTRA_TITLE, title);
    intent.putExtra(EXTRA_DESCRIPTION, description);
    intent.setPackage("com.android.settings");
    return intent;
  }

  @Deprecated
  public KeyguardLock newKeyguardLock(String tag) { return new KeyguardLock(tag); }

  public boolean isKeyguardLocked() { return false; }
  public boolean isKeyguardSecure() { return isDeviceSecure(); }
  @Deprecated
  public boolean inKeyguardRestrictedInputMode() { return isKeyguardLocked(); }
  public boolean isDeviceLocked() { return false; }
  public boolean isDeviceSecure() { return a2w.AuthService.available(); }

  /**
   * As KeyguardViewMediator.handleDismiss: with no keyguard showing, the request fails (onDismissError), after the
   * current message as the binder callback would arrive.
   */
  public void requestDismissKeyguard(Activity activity, KeyguardDismissCallback callback) {
    if (activity == null) throw new NullPointerException("activity");
    if (callback == null) return;
    new Handler(Looper.getMainLooper()).post(callback::onDismissError);
  }

  /** @deprecated use requestDismissKeyguard; an unsecured keyguard exits at once (WindowManagerService.exitKeyguardSecurely) */
  @Deprecated
  public void exitKeyguardSecurely(OnKeyguardExitResult callback) {
    if (callback == null) return;
    new Handler(Looper.getMainLooper()).post(() -> callback.onKeyguardExitResult(true));
  }

  /** the keyguard never locks, so listeners hear nothing after they are added */
  public void addKeyguardLockedStateListener(Executor executor, KeyguardLockedStateListener listener) {
    if (executor == null) throw new NullPointerException("executor");
    if (listener == null) throw new NullPointerException("listener");
    synchronized (mListeners) { mListeners.add(new Object[] {listener, executor}); }
  }

  public void removeKeyguardLockedStateListener(KeyguardLockedStateListener listener) {
    synchronized (mListeners) { mListeners.removeIf(e -> e[0] == listener); }
  }
}
