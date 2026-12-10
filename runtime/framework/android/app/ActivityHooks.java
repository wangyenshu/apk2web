package android.app;

import android.content.Intent;
import android.os.Bundle;

/** Lets the web ActivityThread call the protected lifecycle methods. */
public final class ActivityHooks {
  private ActivityHooks() {}
  public static void call(Activity a, String what) {
    a.dispatchLifecycle(what, true, null);
    a.mCalled = false;
    // as Activity.performXxx: the activity's fragments, loaders and managed cursors follow its state
    switch (what) {
      case "onStart":   // Activity.performStart
        a.mFragments.noteStateNotSaved();
        a.mFragments.execPendingActions();
        a.onStart();
        a.mFragments.dispatchStart();
        a.mFragments.reportLoaderStart();
        break;
      case "onPostCreate": a.onPostCreate(null); break;
      case "onRestart": a.managedCursors(1); a.onRestart(); break;
      case "onResume": a.mFragments.execPendingActions(); a.onResume(); a.mFragments.dispatchResume(); a.mFragments.execPendingActions(); break;
      case "onPostResume": a.onPostResume(); break;
      case "onPause": a.mFragments.dispatchPause(); a.onPause(); break;
      case "onStop": a.mFragments.doLoaderStop(a.mChangingConfigurations); a.mFragments.dispatchStop(); a.onStop(); a.managedCursors(0); break;
      case "onDestroy": a.mFragments.dispatchDestroy(); a.onDestroy(); a.mFragments.doLoaderDestroy(); a.managedCursors(2); break;
    }
    if (!a.mCalled) android.util.Log.w("ActivityThread", "Activity " + a.getClass().getName() + " did not call through to super." + what + "()");
    // the usage events UsageStatsManager.queryEventsForSelf reports
    switch (what) {
      case "onResume": a2w.UsageLog.activity(a, android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED); break;
      case "onPause": a2w.UsageLog.activity(a, android.app.usage.UsageEvents.Event.ACTIVITY_PAUSED); break;
      case "onStop": a2w.UsageLog.activity(a, android.app.usage.UsageEvents.Event.ACTIVITY_STOPPED); break;
      case "onDestroy": a2w.UsageLog.activity(a, android.app.usage.UsageEvents.Event.ACTIVITY_DESTROYED); break;
      default: break;
    }
    a.dispatchLifecycle(what, false, null);
  }
  public static void create(Activity a, Bundle b) {
    a.dispatchLifecycle("onCreate", true, b);
    a.mCalled = false;
    a.onCreate(b);
    if (!a.mCalled) android.util.Log.w("ActivityThread", "Activity " + a.getClass().getName() + " did not call through to super.onCreate()");
    a.mFragments.dispatchActivityCreated();
    a.dispatchLifecycle("onCreate", false, b);
  }
  public static void newIntent(Activity a, Intent i) { a.webNewIntent(i); }
  public static void launchedBy(Activity a, boolean byApp) { a.webLaunchedBy(byApp); }
  public static boolean launchedByApp(Activity a) { return a.mLaunchedByApp; }
  /** Activity.performSaveInstanceState: the state the activity and its window keep */
  public static Bundle saveState(Activity a) {
    Bundle b = new Bundle();
    a.dispatchLifecycle("onSaveInstanceState", true, b);
    a.onSaveInstanceState(b);
    a.dispatchLifecycle("onSaveInstanceState", false, b);
    return b;
  }
  public static void restoreState(Activity a, Bundle b) { a.onRestoreInstanceState(b); }
  public static void postCreate(Activity a, Bundle b) { a.mCalled = false; a.onPostCreate(b); }
  public static Object retainNonConfiguration(Activity a) { return a.retainNonConfigurationInstances(); }
  /** the recreated activity's retained instances (from retainNonConfiguration) */
  public static void setLastNonConfiguration(Activity a, Object nci) { a.mLastNonConfigurationInstances = (Activity.NonConfigurationInstances) nci; }
  public static void result(Activity a, int req, int res, Intent data) { a.dispatchActivityResult(req, res, data); }
  public static void dismissDialogs(Activity a) { Dialog.dismissAll(a); }
  public static ActivityManager.TaskDescription taskDescription(Activity a) { return a.mTaskDescription; }
  public static boolean isForeground(Service s) { return s.isForegroundService(); }
}
