package android.os;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.Executor;

/**
 * PowerManager, written for the runtime: wake locks with AOSP's reference counting, timeouts and validation (a held
 * screen wake lock keeps the page's screen on through the Screen Wake Lock API), interactivity from the page's
 * visibility, and a device without power save, idle modes, low power standby or thermal reporting. Sleeping, waking,
 * rebooting and user activity need DEVICE_POWER or REBOOT, which apps do not get.
 */
public final class PowerManager {
  public static final String ACTION_DEVICE_IDLE_MODE_CHANGED = "android.os.action.DEVICE_IDLE_MODE_CHANGED";
  public static final String ACTION_DEVICE_LIGHT_IDLE_MODE_CHANGED = "android.os.action.LIGHT_DEVICE_IDLE_MODE_CHANGED";
  public static final String ACTION_LOW_POWER_STANDBY_ENABLED_CHANGED = "android.os.action.LOW_POWER_STANDBY_ENABLED_CHANGED";
  public static final String ACTION_LOW_POWER_STANDBY_POLICY_CHANGED = "android.os.action.LOW_POWER_STANDBY_POLICY_CHANGED";
  public static final String ACTION_POWER_SAVE_MODE_CHANGED = "android.os.action.POWER_SAVE_MODE_CHANGED";
  public static final String FEATURE_WAKE_ON_LAN_IN_LOW_POWER_STANDBY = "com.android.lowpowerstandby.WAKE_ON_LAN";
  public static final int LOCATION_MODE_ALL_DISABLED_WHEN_SCREEN_OFF = 2;
  public static final int LOCATION_MODE_FOREGROUND_ONLY = 3;
  public static final int LOCATION_MODE_GPS_DISABLED_WHEN_SCREEN_OFF = 1;
  public static final int LOCATION_MODE_NO_CHANGE = 0;
  public static final int LOCATION_MODE_THROTTLE_REQUESTS_WHEN_SCREEN_OFF = 4;
  public static final int LOW_POWER_STANDBY_ALLOWED_REASON_ONGOING_CALL = 4;
  public static final int LOW_POWER_STANDBY_ALLOWED_REASON_TEMP_POWER_SAVE_ALLOWLIST = 2;
  public static final int LOW_POWER_STANDBY_ALLOWED_REASON_VOICE_INTERACTION = 1;
  public static final int PROXIMITY_SCREEN_OFF_WAKE_LOCK = 32;
  public static final int RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY = 1;
  public static final int THERMAL_STATUS_CRITICAL = 4;
  public static final int THERMAL_STATUS_EMERGENCY = 5;
  public static final int THERMAL_STATUS_LIGHT = 1;
  public static final int THERMAL_STATUS_MODERATE = 2;
  public static final int THERMAL_STATUS_NONE = 0;
  public static final int THERMAL_STATUS_SEVERE = 3;
  public static final int THERMAL_STATUS_SHUTDOWN = 6;
  public static final int PARTIAL_WAKE_LOCK = 1, SCREEN_DIM_WAKE_LOCK = 6, SCREEN_BRIGHT_WAKE_LOCK = 10, FULL_WAKE_LOCK = 26, ACQUIRE_CAUSES_WAKEUP = 0x10000000, ON_AFTER_RELEASE = 0x20000000;
  public static final int WAKE_LOCK_LEVEL_MASK = 0x0000ffff;
  public static final int DOZE_WAKE_LOCK = 0x40, DRAW_WAKE_LOCK = 0x80;
  /** @hide */ public static final int RELEASE_FLAG_TIMEOUT = 1 << 16;
  private static final ArrayList<WakeLock> sScreenLocks = new ArrayList<>();
  private final ArrayList<Object[]> mThermalListeners = new ArrayList<>();
  private final Handler mHandler = new Handler(Looper.getMainLooper());

  public PowerManager() {}

  public interface OnThermalStatusChangedListener {
    void onThermalStatusChanged(int status);
  }

  public interface WakeLockStateListener {
    void onStateChanged(boolean enabled);
  }

  private static boolean isScreenLevel(int flags) {
    int level = flags & WAKE_LOCK_LEVEL_MASK;
    return level == SCREEN_DIM_WAKE_LOCK || level == SCREEN_BRIGHT_WAKE_LOCK || level == FULL_WAKE_LOCK;
  }

  public final class WakeLock {
    private final int mFlags;
    private final String mTag;
    private int mInternalCount, mExternalCount;
    private boolean mRefCounted = true;
    private boolean mHeld;
    private WorkSource mWorkSource;
    private Executor mListenerExecutor;
    private WakeLockStateListener mListener;
    private final Runnable mReleaser = () -> release(RELEASE_FLAG_TIMEOUT);

    WakeLock(int flags, String tag) {
      mFlags = flags;
      mTag = tag;
    }

    public void setReferenceCounted(boolean value) {
      synchronized (this) {
        mRefCounted = value;
      }
    }

    public void acquire() {
      synchronized (this) {
        acquireLocked();
      }
    }

    public void acquire(long timeout) {
      synchronized (this) {
        acquireLocked();
        mHandler.postDelayed(mReleaser, timeout);
      }
    }

    private void acquireLocked() {
      mInternalCount++;
      mExternalCount++;
      if (!mRefCounted || mInternalCount == 1) {
        mHandler.removeCallbacks(mReleaser);
        if (!mHeld) {
          mHeld = true;
          held(true);
        }
      }
    }

    public void release() {
      release(0);
    }

    public void release(int flags) {
      synchronized (this) {
        if (!mRefCounted || mInternalCount > 0) mInternalCount--;
        if ((flags & RELEASE_FLAG_TIMEOUT) == 0) mExternalCount--;
        if (!mRefCounted || mInternalCount == 0) {
          mHandler.removeCallbacks(mReleaser);
          if (mHeld) {
            mHeld = false;
            held(false);
          }
        }
        if (mRefCounted && mExternalCount < 0) throw new RuntimeException("WakeLock under-locked " + mTag);
      }
    }

    private void held(boolean held) {
      if (isScreenLevel(mFlags)) {
        synchronized (sScreenLocks) {
          if (held) sScreenLocks.add(this);
          else sScreenLocks.remove(this);
          a2w.Power.keepScreenOn(!sScreenLocks.isEmpty());
        }
      }
      WakeLockStateListener l = mListener;
      Executor e = mListenerExecutor;
      if (l != null && e != null) e.execute(() -> l.onStateChanged(held));
    }

    public boolean isHeld() {
      synchronized (this) {
        return mHeld;
      }
    }

    public void setWorkSource(WorkSource ws) {
      synchronized (this) {
        mWorkSource = ws == null || ws.isEmpty() ? null : new WorkSource(ws);
      }
    }

    public void setStateListener(Executor executor, WakeLockStateListener listener) {
      if (executor == null) throw new NullPointerException("executor must not be null");
      synchronized (this) {
        mListenerExecutor = executor;
        mListener = listener;
      }
    }

    /** @hide */
    public String getTag() { return mTag; }

    @Override
    public String toString() {
      synchronized (this) {
        return "WakeLock{" + Integer.toHexString(System.identityHashCode(this)) + " held=" + mHeld + ", refCount=" + mInternalCount + "}";
      }
    }

    /** @hide */
    public Runnable wrap(Runnable r) {
      acquire();
      return () -> {
        try {
          r.run();
        } finally {
          release();
        }
      };
    }
  }

  public WakeLock newWakeLock(int levelAndFlags, String tag) {
    validateWakeLockParameters(levelAndFlags, tag);
    return new WakeLock(levelAndFlags, tag);
  }

  /** @hide */
  public static void validateWakeLockParameters(int levelAndFlags, String tag) {
    switch (levelAndFlags & WAKE_LOCK_LEVEL_MASK) {
      case PARTIAL_WAKE_LOCK: case SCREEN_DIM_WAKE_LOCK: case SCREEN_BRIGHT_WAKE_LOCK: case FULL_WAKE_LOCK:
      case PROXIMITY_SCREEN_OFF_WAKE_LOCK: case DOZE_WAKE_LOCK: case DRAW_WAKE_LOCK:
        break;
      default:
        throw new IllegalArgumentException("Must specify a valid wake lock level.");
    }
    if (tag == null) throw new IllegalArgumentException("The tag must not be null.");
  }

  public boolean isWakeLockLevelSupported(int level) {
    switch (level) {
      case PARTIAL_WAKE_LOCK: case SCREEN_DIM_WAKE_LOCK: case SCREEN_BRIGHT_WAKE_LOCK: case FULL_WAKE_LOCK: return true;
      default: return false; // no proximity sensor, doze or draw locks
    }
  }

  @Deprecated
  public boolean isScreenOn() { return isInteractive(); }

  /** interactive while the page is visible */
  public boolean isInteractive() { return a2w.Power.visible(); }

  public boolean isRebootingUserspaceSupported() { return false; }
  public boolean isPowerSaveMode() { return false; }
  public int getLocationPowerSaveMode() { return LOCATION_MODE_NO_CHANGE; }
  public boolean isDeviceIdleMode() { return false; }
  public boolean isDeviceLightIdleMode() { return false; }
  public boolean isLowPowerStandbyEnabled() { return false; }
  public boolean isAllowedInLowPowerStandby(int reason) { return true; }
  public boolean isAllowedInLowPowerStandby(String feature) { return true; }
  public boolean isExemptFromLowPowerStandby() { return true; }
  public boolean isIgnoringBatteryOptimizations(String packageName) { return false; }
  public boolean isSustainedPerformanceModeSupported() { return false; }
  public java.time.Duration getBatteryDischargePrediction() { return null; }
  public boolean isBatteryDischargePredictionPersonalized() { return false; }
  public int getCurrentThermalStatus() { return THERMAL_STATUS_NONE; }

  public void addThermalStatusListener(OnThermalStatusChangedListener listener) {
    Handler h = new Handler(Looper.getMainLooper());
    addThermalStatusListener(h::post, listener);
  }

  /** the listener hears the current status (the page reports no other) */
  public void addThermalStatusListener(Executor executor, OnThermalStatusChangedListener listener) {
    if (listener == null) throw new NullPointerException("listener cannot be null");
    if (executor == null) throw new NullPointerException("executor cannot be null");
    synchronized (mThermalListeners) {
      for (Object[] l : mThermalListeners) if (l[0] == listener) throw new IllegalArgumentException("Listener already registered: " + listener);
      mThermalListeners.add(new Object[] {listener, executor});
    }
    executor.execute(() -> listener.onThermalStatusChanged(THERMAL_STATUS_NONE));
  }

  public void removeThermalStatusListener(OnThermalStatusChangedListener listener) {
    if (listener == null) throw new NullPointerException("listener cannot be null");
    synchronized (mThermalListeners) {
      for (int i = 0; i < mThermalListeners.size(); i++) {
        if (mThermalListeners.get(i)[0] == listener) {
          mThermalListeners.remove(i);
          return;
        }
      }
    }
    throw new IllegalArgumentException("Listener was not added");
  }

  /** NaN: the page has no thermal headroom to report */
  public float getThermalHeadroom(int forecastSeconds) { return Float.NaN; }

  public Map<Integer, Float> getThermalHeadroomThresholds() { return Collections.emptyMap(); }

  private static SecurityException denied(String permission) {
    return new SecurityException("Neither user " + Process.myUid() + " nor current process has " + permission + ".");
  }

  public void goToSleep(long time) { throw denied("android.permission.DEVICE_POWER"); }
  public void wakeUp(long time) { throw denied("android.permission.DEVICE_POWER"); }
  @Deprecated public void userActivity(long when, boolean noChangeLights) { throw denied("android.permission.DEVICE_POWER"); }
  public void reboot(String reason) { throw denied("android.permission.REBOOT"); }
}
