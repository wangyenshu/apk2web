// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in.
package android.hardware.input;

public final class InputManager {
  public static final java.lang.String ACTION_QUERY_KEYBOARD_LAYOUTS = "android.hardware.input.action.QUERY_KEYBOARD_LAYOUTS";
  public static final java.lang.String META_DATA_KEYBOARD_LAYOUTS = "android.hardware.input.metadata.KEYBOARD_LAYOUTS";
  /** for subclasses, this class's own constructors and the runtime's service objects (not part of the API) */
  public InputManager(a2w.Hidden hidden) { }
  private final java.util.LinkedHashMap<InputDeviceListener, android.os.Handler> mListeners = new java.util.LinkedHashMap<>();
  public android.hardware.input.HostUsiVersion getHostUsiVersion(android.view.Display display) { java.util.Objects.requireNonNull(display); return null;   /* no universal stylus on the page */ }
  public android.view.InputDevice getInputDevice(int id) { return android.view.InputDevice.getDevice(id); }
  public int[] getInputDeviceIds() { return android.view.InputDevice.getDeviceIds(); }
  public android.view.InputDevice.ViewBehavior getInputDeviceViewBehavior(int deviceId) { android.view.InputDevice d = android.view.InputDevice.getDevice(deviceId); return d == null ? null : d.a2w$viewBehavior(); }
  public float getMaximumObscuringOpacityForTouch() { return 0.8f; }
  public boolean isStylusPointerIconEnabled() { return false; }
  public void registerInputDeviceListener(android.hardware.input.InputManager.InputDeviceListener listener, android.os.Handler handler) { java.util.Objects.requireNonNull(listener, "listener must not be null"); synchronized (mListeners) { mListeners.put(listener, handler); }   /* the page's devices don't change */ }
  public void unregisterInputDeviceListener(android.hardware.input.InputManager.InputDeviceListener listener) { java.util.Objects.requireNonNull(listener, "listener must not be null"); synchronized (mListeners) { mListeners.remove(listener); } }
  public android.view.VerifiedInputEvent verifyInputEvent(android.view.InputEvent event) { if (event == null || !event.a2w$isFromPage()) return null;
    if (event instanceof android.view.MotionEvent) {
      android.view.MotionEvent m = (android.view.MotionEvent) event;
      return new android.view.VerifiedMotionEvent(m.getDeviceId(), m.getEventTime() * 1_000_000L, m.getSource(), 0, m.getRawX(), m.getRawY(),
          m.getActionMasked(), m.getDownTime() * 1_000_000L, m.getFlags() & (0x800 | android.view.MotionEvent.FLAG_WINDOW_IS_OBSCURED | android.view.MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED),
          m.getMetaState(), m.getButtonState());
    }
    if (event instanceof android.view.KeyEvent) {
      android.view.KeyEvent k = (android.view.KeyEvent) event;
      return new android.view.VerifiedKeyEvent(k.getDeviceId(), k.getEventTime() * 1_000_000L, k.getSource(), 0, k.getAction(), k.getDownTime() * 1_000_000L,
          k.getFlags() & (0x800 | android.view.KeyEvent.FLAG_CANCELED), k.getKeyCode(), k.getScanCode(), k.getMetaState(), k.getRepeatCount());
    }
    return null; }

    public interface InputDeviceListener {
    void onInputDeviceAdded(int p0);
    void onInputDeviceChanged(int p0);
    void onInputDeviceRemoved(int p0);
  }
}
