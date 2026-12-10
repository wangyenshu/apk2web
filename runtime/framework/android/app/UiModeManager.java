package android.app;

import android.content.res.Configuration;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.concurrent.Executor;

/**
 * The page's UI mode: a normal (not car, desk, TV or watch) device. Night mode settings are kept; the application night
 * mode changes the app's configuration as UiModeManagerService does (the converter keeps day resources only). The
 * contrast is the browser's prefers-contrast.
 */
public class UiModeManager {
  public static final int ENABLE_CAR_MODE_ALLOW_SLEEP = 2;
  public static final int MODE_NIGHT_CUSTOM = 3;
  public static final int MODE_NIGHT_AUTO = 0, MODE_NIGHT_NO = 1, MODE_NIGHT_YES = 2, DISABLE_CAR_MODE_GO_HOME = 1, ENABLE_CAR_MODE_GO_CAR_HOME = 1;
  public static String ACTION_ENTER_CAR_MODE = "android.app.action.ENTER_CAR_MODE", ACTION_EXIT_CAR_MODE = "android.app.action.EXIT_CAR_MODE";
  public static String ACTION_ENTER_DESK_MODE = "android.app.action.ENTER_DESK_MODE", ACTION_EXIT_DESK_MODE = "android.app.action.EXIT_DESK_MODE";
  /** @hide */
  public static final float MIN_CONTRAST = -1f, MAX_CONTRAST = 1f;

  /** Listener for the UI contrast changes. */
  public interface ContrastChangeListener {
    void onContrastChanged(float contrast);
  }

  private static int sNight = MODE_NIGHT_NO;
  private static LocalTime sCustomStart = LocalTime.of(22, 0), sCustomEnd = LocalTime.of(6, 0);
  private final ArrayList<Object[]> mContrastListeners = new ArrayList<>();   // {listener, executor}
  private float mContrast = Float.NaN;
  private Runnable mContrastHook;

  /** @hide the system service object (SystemServices) */
  public UiModeManager() {}

  public int getCurrentModeType() { return Configuration.UI_MODE_TYPE_NORMAL; }
  /** car mode needs a car dock (or the ENTER_CAR_MODE_PRIORITIZED permission an app does not get): nothing changes */
  public void enableCarMode(int flags) {}
  public void disableCarMode(int flags) {}

  /** the system's night mode (kept; it does not change the configuration of the page) */
  public void setNightMode(int mode) {
    if (mode < MODE_NIGHT_AUTO || mode > MODE_NIGHT_CUSTOM) throw new IllegalArgumentException("Unknown mode: " + mode);
    sNight = mode;
  }
  public int getNightMode() { return sNight; }

  /**
   * The app's own night mode, kept across loads: MODE_NIGHT_YES or MODE_NIGHT_NO set the night bit of its
   * configuration, MODE_NIGHT_AUTO and MODE_NIGHT_CUSTOM follow the system (day); activities get the change.
   */
  public void setApplicationNightMode(int mode) {
    if (mode < MODE_NIGHT_AUTO || mode > MODE_NIGHT_CUSTOM) throw new IllegalArgumentException("Unknown mode: " + mode);
    a2w.AppSettings.setAppNightMode(mode);
  }

  public LocalTime getCustomNightModeStart() { return sCustomStart; }
  public void setCustomNightModeStart(LocalTime time) {
    if (time == null) throw new NullPointerException("time");
    sCustomStart = time;
  }
  public LocalTime getCustomNightModeEnd() { return sCustomEnd; }
  public void setCustomNightModeEnd(LocalTime time) {
    if (time == null) throw new NullPointerException("time");
    sCustomEnd = time;
  }

  /** the browser's prefers-contrast: 1 for more, -1 for less, else 0 (standard) */
  public float getContrast() {
    if (Float.isNaN(mContrast) || mContrastListeners.isEmpty()) mContrast = a2w.AppSettings.contrast();
    return mContrast;
  }

  public void addContrastChangeListener(Executor executor, ContrastChangeListener listener) {
    if (executor == null) throw new NullPointerException("executor");
    if (listener == null) throw new NullPointerException("listener");
    synchronized (mContrastListeners) {
      for (Object[] e : mContrastListeners) if (e[0] == listener) return;
      mContrastListeners.add(new Object[] {listener, executor});
    }
    mContrast = a2w.AppSettings.contrast();
    if (mContrastHook == null) { mContrastHook = this::contrastChanged; a2w.AppSettings.onContrastChange(mContrastHook); }
  }

  public void removeContrastChangeListener(ContrastChangeListener listener) {
    if (listener == null) throw new NullPointerException("listener");
    synchronized (mContrastListeners) { mContrastListeners.removeIf(e -> e[0] == listener); }
  }

  private void contrastChanged() {
    float c = a2w.AppSettings.contrast();
    if (c == mContrast) return;
    mContrast = c;
    Object[][] ls;
    synchronized (mContrastListeners) { ls = mContrastListeners.toArray(new Object[0][]); }
    for (Object[] e : ls) {
      ContrastChangeListener l = (ContrastChangeListener) e[0];
      ((Executor) e[1]).execute(() -> l.onContrastChanged(c));
    }
  }
}
