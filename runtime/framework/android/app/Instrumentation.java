package android.app;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;

/**
 * android.app.Instrumentation: the parts apps call themselves (sending key events, e.g. a "back" button that sends
 * KEYCODE_BACK, and the callActivityOn* hooks); events go to the front activity on the main thread.
 */
public class Instrumentation {
  public static final String REPORT_KEY_IDENTIFIER = "id", REPORT_KEY_STREAMRESULT = "stream";
  public Instrumentation() {}
  public void onCreate(Bundle arguments) {}
  public void start() {}
  public void onStart() {}
  public boolean onException(Object obj, Throwable e) { return false; }
  public void finish(int resultCode, Bundle results) {}
  public Context getContext() { return a2w.ActivityThread.baseContext(); }
  public Context getTargetContext() { return a2w.ActivityThread.application(); }
  public String getProcessName() { return a2w.Res.pkg(); }
  public boolean isProfiling() { return false; }
  public void startProfiling() {}
  public void stopProfiling() {}
  public void setInTouchMode(boolean inTouch) {}
  public void waitForIdleSync() {}
  public void waitForIdle(Runnable recipient) { android.os.Looper.myQueue(); new android.os.Handler(android.os.Looper.getMainLooper()).post(recipient); }
  /** holds the looper for the test (TestLooperManager); from another thread than the looper's */
  public android.os.TestLooperManager acquireLooperManager(android.os.Looper looper) { return new android.os.TestLooperManager(looper); }
  public void runOnMainSync(Runnable runner) {
    if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) { runner.run(); return; }
    final Object lock = new Object();
    final boolean[] done = {false};
    new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> { try { runner.run(); } finally { synchronized (lock) { done[0] = true; lock.notifyAll(); } } });
    synchronized (lock) { while (!done[0]) { try { lock.wait(); } catch (InterruptedException e) { return; } } }
  }
  public Activity startActivitySync(Intent intent) { return startActivitySync(intent, null); }
  /**
   * Starts the activity in a new task and waits (off the main thread, as on a device) for it to be created and the main
   * thread to be idle; returns it.
   */
  public Activity startActivitySync(Intent intent, Bundle options) {
    validateNotAppThread();
    intent = new Intent(intent);
    android.content.pm.ActivityInfo ai = intent.resolveActivityInfo(getTargetContext().getPackageManager(), 0);
    if (ai == null) throw new RuntimeException("Unable to resolve activity for: " + intent);
    String myProc = getProcessName();
    if (!ai.processName.equals(myProc)) {
      // todo: if this intent is ambiguous, look here to see if there is a single match that is in our package.
      throw new RuntimeException("Intent in process " + ai.processName + " resolved to different process " + myProc + ": " + intent);
    }
    intent.setComponent(new android.content.ComponentName(ai.applicationInfo.packageName, ai.name));
    final Intent start = intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    final Object[] made = {null};
    ActivityWaiter w = new ActivityWaiter(start);
    synchronized (sSync) { sWaiting.add(w); }
    runOnMainSync(() -> getTargetContext().startActivity(start, options));
    synchronized (sSync) {
      while (sWaiting.contains(w)) {
        try { sSync.wait(); } catch (InterruptedException e) { }
      }
      made[0] = w.activity;
    }
    waitForIdleSync();
    return (Activity) made[0];
  }
  private static final class ActivityWaiter {
    final Intent intent;
    Activity activity;
    ActivityWaiter(Intent intent) { this.intent = intent; }
  }
  private static final Object sSync = new Object();
  private static final java.util.ArrayList<ActivityWaiter> sWaiting = new java.util.ArrayList<>();
  private static final java.util.ArrayList<ActivityMonitor> sMonitors = new java.util.ArrayList<>();
  private final Bundle mResults = new Bundle();

  private static void validateNotAppThread() {
    if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
      throw new RuntimeException("This method can not be called from the main application thread");
    }
  }

  /** @hide (ActivityThread) a start: the monitors that match count a hit; a blocking one answers it with its result */
  public static ActivityResult checkStart(Context who, Intent intent, Bundle options, int requestCode, boolean[] blocked) {
    synchronized (sSync) {
      for (ActivityMonitor am : sMonitors) {
        ActivityResult result = null;
        if (am.ignoreMatchingSpecificIntents()) {
          if (options == null) options = ActivityOptions.makeBasic().toBundle();
          result = am.onStartActivity(intent);
        }
        if (result != null) {
          am.mHits++;
          blocked[0] = true;
          return result;
        } else if (am.match(who, null, intent)) {
          am.mHits++;
          if (am.isBlocking()) {
            blocked[0] = true;
            return requestCode >= 0 ? am.getResult() : null;
          }
          break;
        }
      }
    }
    return null;
  }
  /** @hide (ActivityThread) an activity is about to be created: prePerformCreate's waiters and monitors */
  public static void prePerformCreate(Activity activity) {
    synchronized (sSync) {
      for (ActivityWaiter w : sWaiting) {
        if (w.intent.filterEquals(activity.getIntent())) {
          w.activity = activity;
          sWaiting.remove(w);
          sSync.notifyAll();
          break;
        }
      }
      for (ActivityMonitor am : sMonitors) am.match(activity, activity, activity.getIntent());
    }
  }

  public void addMonitor(ActivityMonitor monitor) {
    synchronized (sSync) { sMonitors.add(monitor); }
  }
  public ActivityMonitor addMonitor(android.content.IntentFilter filter, ActivityResult result, boolean block) {
    ActivityMonitor am = new ActivityMonitor(filter, result, block);
    addMonitor(am);
    return am;
  }
  public ActivityMonitor addMonitor(String cls, ActivityResult result, boolean block) {
    ActivityMonitor am = new ActivityMonitor(cls, result, block);
    addMonitor(am);
    return am;
  }
  public boolean checkMonitorHit(ActivityMonitor monitor, int minHits) {
    waitForIdleSync();
    synchronized (sSync) {
      if (monitor.getHits() < minHits) return false;
      sMonitors.remove(monitor);
    }
    return true;
  }
  public Activity waitForMonitor(ActivityMonitor monitor) {
    Activity activity = monitor.waitForActivity();
    synchronized (sSync) { sMonitors.remove(monitor); }
    return activity;
  }
  public Activity waitForMonitorWithTimeout(ActivityMonitor monitor, long timeOut) {
    Activity activity = monitor.waitForActivityWithTimeout(timeOut);
    synchronized (sSync) { sMonitors.remove(monitor); }
    return activity;
  }
  public void removeMonitor(ActivityMonitor monitor) {
    synchronized (sSync) { sMonitors.remove(monitor); }
  }

  /** the options menu item's action, on the main thread (Window.performPanelIdentifierAction) */
  public boolean invokeMenuActionSync(final Activity targetActivity, final int id, final int flag) {
    final boolean[] r = {false};
    runOnMainSync(() -> r[0] = targetActivity.getWindow().performPanelIdentifierAction(android.view.Window.FEATURE_OPTIONS_PANEL, id, flag));
    return r[0];
  }
  /** the long press that opens the context menu of the focused view, then the item's action */
  public boolean invokeContextMenuAction(Activity targetActivity, int id, int flag) {
    validateNotAppThread();
    sendKeySync(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_DPAD_CENTER));
    waitForIdleSync();
    try { Thread.sleep(android.view.ViewConfiguration.getLongPressTimeout()); } catch (InterruptedException e) { return false; }
    sendKeySync(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_DPAD_CENTER));
    waitForIdleSync();
    final boolean[] r = {false};
    runOnMainSync(() -> r[0] = targetActivity.getWindow().performContextMenuIdentifierAction(id, flag));
    return r[0];
  }

  public void addResults(Bundle results) {
    if (results == null) throw new IllegalArgumentException("results cannot be null");
    mResults.putAll(results);
  }
  public ComponentName getComponentName() { return new ComponentName(getContext().getPackageName(), getClass().getName()); }
  public void onDestroy() {}
  /** no UiAutomation connection: the instrumentation was not started by a shell (AOSP returns null then) */
  /** the UI automation of the app's windows (the app is its own instrumentation here) */
  public UiAutomation getUiAutomation() { return getUiAutomation(0); }
  public UiAutomation getUiAutomation(int flags) { return UiAutomation.a2w$instance(flags); }
  /** (runtime) the UI automation (the shell's input and permissions) */
  public static UiAutomation a2w$uiAutomation() { return UiAutomation.a2w$instance(0); }
  public void resetInTouchMode() { setInTouchMode(true); }   // config_defaultInTouchMode
  public void startPerformanceSnapshot() {}
  public void endPerformanceSnapshot() {}
  @Deprecated public void startAllocCounting() { Runtime.getRuntime().gc(); android.os.Debug.resetAllCounts(); android.os.Debug.startAllocCounting(); }
  @Deprecated public void stopAllocCounting() { Runtime.getRuntime().gc(); android.os.Debug.stopAllocCounting(); }
  public Bundle getAllocCounts() {
    Bundle results = new Bundle();
    results.putLong("global_alloc_count", android.os.Debug.getGlobalAllocCount());
    results.putLong("global_alloc_size", android.os.Debug.getGlobalAllocSize());
    results.putLong("global_freed_count", android.os.Debug.getGlobalFreedCount());
    results.putLong("global_freed_size", android.os.Debug.getGlobalFreedSize());
    results.putLong("gc_invocation_count", android.os.Debug.getGlobalGcInvocationCount());
    return results;
  }
  public Bundle getBinderCounts() {
    Bundle results = new Bundle();
    results.putLong("sent_transactions", android.os.Debug.getBinderSentTransactions());
    results.putLong("received_transactions", android.os.Debug.getBinderReceivedTransactions());
    return results;
  }
  /** the key goes through the key window's input path (touch mode, the view tree, focus navigation), as an injected key does */
  public void sendKeySync(KeyEvent event) { runOnMainSync(() -> a2w.Windows.injectKey(event)); }
  public void sendKeyDownUpSync(int key) {
    sendKeySync(new KeyEvent(KeyEvent.ACTION_DOWN, key));
    sendKeySync(new KeyEvent(KeyEvent.ACTION_UP, key));
  }
  public void sendCharacterSync(int keyCode) { sendKeyDownUpSync(keyCode); }
  public void sendStringSync(String text) {
    if (text == null) return;
    for (char c : text.toCharArray()) {
      Activity a = topActivity();
      if (a != null && a.getCurrentFocus() instanceof android.widget.TextView) {
        android.widget.TextView v = (android.widget.TextView) a.getCurrentFocus();
        runOnMainSync(() -> v.append(String.valueOf(c)));
      }
    }
  }
  public void sendPointerSync(MotionEvent event) { runOnMainSync(() -> a2w.Windows.injectTouch(event)); }
  public void sendTrackballEventSync(MotionEvent event) {}
  static Activity topActivity() { return a2w.ActivityThread.front(); }
  public void callActivityOnCreate(Activity activity, Bundle icicle) { prePerformCreate(activity); activity.onCreate(icicle); }
  public void callActivityOnCreate(Activity activity, Bundle icicle, android.os.PersistableBundle persistentState) { prePerformCreate(activity); activity.onCreate(icicle, persistentState); }
  public void callActivityOnPostCreate(Activity activity, Bundle icicle, android.os.PersistableBundle persistentState) { activity.onPostCreate(icicle, persistentState); }
  public void callActivityOnRestoreInstanceState(Activity activity, Bundle savedInstanceState, android.os.PersistableBundle persistentState) { activity.onRestoreInstanceState(savedInstanceState, persistentState); }
  public void callActivityOnSaveInstanceState(Activity activity, Bundle outState, android.os.PersistableBundle outPersistentState) { activity.onSaveInstanceState(outState, outPersistentState); }
  public void callActivityOnNewIntent(Activity activity, Intent intent, ComponentCaller caller) { activity.onNewIntent(intent, caller); }
  public void callActivityOnPictureInPictureRequested(Activity activity) { activity.onPictureInPictureRequested(); }
  public void callActivityOnDestroy(Activity activity) {}
  public void callActivityOnRestoreInstanceState(Activity activity, Bundle savedInstanceState) { activity.onRestoreInstanceState(savedInstanceState); }
  public void callActivityOnPostCreate(Activity activity, Bundle icicle) { activity.onPostCreate(icicle); }
  public void callActivityOnNewIntent(Activity activity, Intent intent) { activity.onNewIntent(intent); }
  public void callActivityOnStart(Activity activity) { activity.onStart(); }
  public void callActivityOnRestart(Activity activity) { activity.onRestart(); }
  public void callActivityOnResume(Activity activity) { activity.onResume(); }
  public void callActivityOnStop(Activity activity) { activity.onStop(); }
  public void callActivityOnSaveInstanceState(Activity activity, Bundle outState) { activity.onSaveInstanceState(outState); }
  public void callActivityOnPause(Activity activity) { activity.onPause(); }
  public void callActivityOnUserLeaving(Activity activity) { activity.onUserLeaveHint(); }
  public void callApplicationOnCreate(Application app) { app.onCreate(); }
  public Activity newActivity(ClassLoader cl, String className, Intent intent) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
    return (Activity) a2w.jdk.Compat.Class_newInstance(a2w.Reflection.forName(className));
  }
  /** the test runner's status (there is no runner to report to) */
  public void sendStatus(int resultCode, Bundle results) {}
  public void setAutomaticPerformanceSnapshots() {}
  /** an activity attached to a context and application, not started (a unit test's activity) */
  public Activity newActivity(Class<?> clazz, Context context, android.os.IBinder token, Application application, Intent intent,
      android.content.pm.ActivityInfo info, CharSequence title, Activity parent, String id, Object lastNonConfigurationInstance)
      throws InstantiationException, IllegalAccessException {
    Activity activity = (Activity) a2w.jdk.Compat.Class_newInstance(clazz);
    activity.attachWeb(context, application, intent, info != null ? info.getThemeResource() : 0);
    if (title != null) activity.setTitle(title);
    return activity;
  }
  public Application newApplication(ClassLoader cl, String className, Context context) throws InstantiationException, IllegalAccessException, ClassNotFoundException {
    return (Application) a2w.jdk.Compat.Class_newInstance(a2w.Reflection.forName(className));
  }
  public static Application newApplication(Class<?> clazz, Context context) throws InstantiationException, IllegalAccessException {
    return (Application) a2w.jdk.Compat.Class_newInstance(clazz);
  }
  public static final class ActivityResult {
    private final int mResultCode;
    private final Intent mResultData;
    public ActivityResult(int resultCode, Intent resultData) { mResultCode = resultCode; mResultData = resultData; }
    public int getResultCode() { return mResultCode; }
    public Intent getResultData() { return mResultData; }
  }
  /** AOSP's: what starts to count or answer, and the last activity made that matches */
  public static class ActivityMonitor {
    private final android.content.IntentFilter mWhich;
    private final String mClass;
    private final ActivityResult mResult;
    private final boolean mBlock;
    private final boolean mIgnoreMatchingSpecificIntents;
    int mHits = 0;
    Activity mLastActivity = null;

    public ActivityMonitor(android.content.IntentFilter which, ActivityResult result, boolean block) {
      mWhich = which; mClass = null; mResult = result; mBlock = block; mIgnoreMatchingSpecificIntents = false;
    }
    public ActivityMonitor(String cls, ActivityResult result, boolean block) {
      mWhich = null; mClass = cls; mResult = result; mBlock = block; mIgnoreMatchingSpecificIntents = false;
    }
    /** a monitor whose onStartActivity decides (subclasses override it) */
    public ActivityMonitor() {
      mWhich = null; mClass = null; mResult = null; mBlock = false; mIgnoreMatchingSpecificIntents = true;
    }
    final boolean ignoreMatchingSpecificIntents() { return mIgnoreMatchingSpecificIntents; }
    public final android.content.IntentFilter getFilter() { return mWhich; }
    public final ActivityResult getResult() { return mResult; }
    public final boolean isBlocking() { return mBlock; }
    public final int getHits() { return mHits; }
    public final Activity getLastActivity() { return mLastActivity; }
    public final Activity waitForActivity() {
      synchronized (this) {
        while (mLastActivity == null) {
          try { wait(); } catch (InterruptedException e) { }
        }
        Activity res = mLastActivity;
        mLastActivity = null;
        return res;
      }
    }
    public final Activity waitForActivityWithTimeout(long timeOut) {
      synchronized (this) {
        if (mLastActivity == null) {
          try { wait(timeOut); } catch (InterruptedException e) { }
        }
        if (mLastActivity == null) return null;
        Activity res = mLastActivity;
        mLastActivity = null;
        return res;
      }
    }
    /** for monitors made with the no-argument constructor: a result to answer the start with, or null to let it go */
    public ActivityResult onStartActivity(Intent intent) { return null; }
    final boolean match(Context who, Activity activity, Intent intent) {
      if (mIgnoreMatchingSpecificIntents) return false;
      synchronized (this) {
        if (mWhich != null && mWhich.match(who.getContentResolver(), intent, true, "Instrumentation") < 0) return false;
        if (mClass != null) {
          String cls = null;
          if (activity != null) cls = activity.getClass().getName();
          else if (intent.getComponent() != null) cls = intent.getComponent().getClassName();
          if (cls == null || !mClass.equals(cls)) return false;
        }
        if (activity != null) {
          mLastActivity = activity;
          notifyAll();
        }
        return true;
      }
    }
  }
}
