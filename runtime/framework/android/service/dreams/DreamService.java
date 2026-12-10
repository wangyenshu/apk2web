// From the Android SDK's declaration (tools/genapi.sh), moved here and filled in, with the behavior of AOSP's
// DreamService (platform/frameworks/base@cc8bb19595c6 core/java/android/service/dreams/DreamService.java, Apache
// License 2.0) for a window of its own, as before the dream activity.
package android.service.dreams;

import android.app.Service;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.IRemoteCallback;
import android.os.Looper;
import android.os.RemoteException;
import android.util.Log;
import android.view.ActionMode;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.SearchEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.WindowManager.LayoutParams;
import android.view.accessibility.AccessibilityEvent;
import java.io.PrintWriter;

/**
 * Extend this class to implement a custom dream (available to the user as a "Daydream").
 * <p>
 * The dream manager ({@code a2w.Dreams}) binds the dream with {@link #SERVICE_INTERFACE} and attaches it: the dream's
 * window (TYPE_DREAM, over the app, black by default) is added, {@link #onAttachedToWindow} and then
 * {@link #onDreamingStarted} follow. A non-interactive dream wakes up on the first key, the end of a touch or a
 * trackball or generic motion; an interactive one on the back key. Waking up calls {@link #onWakeUp}, which finishes
 * the dream: {@link #onDreamingStopped}, the window removed ({@link #onDetachedFromWindow}), the dream unbound.
 */
public class DreamService extends Service implements Window.Callback {
  /** The name of the dream manager service. */
  public static final String DREAM_SERVICE = "dreams";
  /** The {@link Intent} that must be declared as handled by the service. */
  public static final String SERVICE_INTERFACE = "android.service.dreams.DreamService";
  /** Name under which a Dream publishes information about itself. */
  public static final String DREAM_META_DATA = "android.service.dream";

  private final String mTag = DreamService.class.getSimpleName() + "[" + getClass().getSimpleName() + "]";
  private final Handler mHandler = new Handler(Looper.getMainLooper());
  private IBinder mDreamToken;
  private Window mWindow;
  private boolean mInteractive;
  private boolean mFullscreen;
  private boolean mScreenBright = true;
  private boolean mStarted;
  private boolean mWaking;
  private boolean mFinished;
  private boolean mPreviewMode;
  private boolean mDebug;

  public DreamService() {}

  /** (hidden) */
  public void setDebug(boolean dbg) { mDebug = dbg; }

  // ---------------------------------------------------------------- Window.Callback

  /** {@inheritDoc} */
  @Override public boolean dispatchKeyEvent(KeyEvent event) {
    if (!mInteractive) {
      if (mDebug) Log.v(mTag, "Waking up on keyEvent");
      wakeUp();
      return true;
    } else if (event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
      if (mDebug) Log.v(mTag, "Waking up on back key");
      wakeUp();
      return true;
    }
    return mWindow.superDispatchKeyEvent(event);
  }
  /** {@inheritDoc} */
  @Override public boolean dispatchKeyShortcutEvent(KeyEvent event) {
    if (!mInteractive) {
      if (mDebug) Log.v(mTag, "Waking up on keyShortcutEvent");
      wakeUp();
      return true;
    }
    return mWindow.superDispatchKeyShortcutEvent(event);
  }
  /** {@inheritDoc} */
  @Override public boolean dispatchTouchEvent(MotionEvent event) {
    // (as AOSP's: a non-interactive dream ends at the end of a touch)
    if (!mInteractive && event.getActionMasked() == MotionEvent.ACTION_UP) {
      if (mDebug) Log.v(mTag, "Waking up on touchEvent");
      wakeUp();
      return true;
    }
    return mWindow.superDispatchTouchEvent(event);
  }
  /** {@inheritDoc} */
  @Override public boolean dispatchTrackballEvent(MotionEvent event) {
    if (!mInteractive) {
      if (mDebug) Log.v(mTag, "Waking up on trackballEvent");
      wakeUp();
      return true;
    }
    return mWindow.superDispatchTrackballEvent(event);
  }
  /** {@inheritDoc} */
  @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
    if (!mInteractive) {
      if (mDebug) Log.v(mTag, "Waking up on genericMotionEvent");
      wakeUp();
      return true;
    }
    return mWindow.superDispatchGenericMotionEvent(event);
  }
  /** {@inheritDoc} */
  @Override public boolean dispatchPopulateAccessibilityEvent(AccessibilityEvent event) { return false; }
  /** {@inheritDoc} */
  @Override public View onCreatePanelView(int featureId) { return null; }
  /** {@inheritDoc} */
  @Override public boolean onCreatePanelMenu(int featureId, Menu menu) { return false; }
  /** {@inheritDoc} */
  @Override public boolean onPreparePanel(int featureId, View view, Menu menu) { return false; }
  /** {@inheritDoc} */
  @Override public boolean onMenuOpened(int featureId, Menu menu) { return false; }
  /** {@inheritDoc} */
  @Override public boolean onMenuItemSelected(int featureId, MenuItem item) { return false; }
  /** {@inheritDoc} */
  @Override public void onWindowAttributesChanged(LayoutParams attrs) {}
  /** {@inheritDoc} */
  @Override public void onContentChanged() {}
  /** {@inheritDoc} */
  @Override public void onWindowFocusChanged(boolean hasFocus) {}
  /** {@inheritDoc} */
  @Override public void onAttachedToWindow() {}
  /** {@inheritDoc} */
  @Override public void onDetachedFromWindow() {}
  /** {@inheritDoc} */
  @Override public void onPanelClosed(int featureId, Menu menu) {}
  /** {@inheritDoc} */
  @Override public boolean onSearchRequested(SearchEvent event) { return onSearchRequested(); }
  /** {@inheritDoc} */
  @Override public boolean onSearchRequested() { return false; }
  /** {@inheritDoc} */
  @Override public ActionMode onWindowStartingActionMode(ActionMode.Callback callback) { return null; }
  /** {@inheritDoc} */
  @Override public ActionMode onWindowStartingActionMode(ActionMode.Callback callback, int type) { return null; }
  /** {@inheritDoc} */
  @Override public void onActionModeStarted(ActionMode mode) {}
  /** {@inheritDoc} */
  @Override public void onActionModeFinished(ActionMode mode) {}

  // ---------------------------------------------------------------- the window

  /**
   * Retrieves the current {@link android.view.WindowManager} for the dream. Behaves similarly to
   * {@link android.app.Activity#getWindowManager()}.
   */
  public WindowManager getWindowManager() { return mWindow != null ? mWindow.getWindowManager() : null; }
  /** Retrieves the current {@link android.view.Window} for the dream. */
  public Window getWindow() { return mWindow; }

  /** Inflates a layout resource and set it to be the content view for this Dream. */
  public void setContentView(int layoutResID) { getWindow().setContentView(layoutResID); }
  /** Sets a view to be the content view for this Dream, filling the window. */
  public void setContentView(View view) { getWindow().setContentView(view); }
  /** Sets a view to be the content view for this Dream. */
  public void setContentView(View view, ViewGroup.LayoutParams params) { getWindow().setContentView(view, params); }
  /** Adds a view to the Dream's window, leaving other content views in place. */
  public void addContentView(View view, ViewGroup.LayoutParams params) { getWindow().addContentView(view, params); }

  /** Finds a view that was identified by the id attribute from the XML that was processed in {@link #onCreate}. */
  @SuppressWarnings("unchecked")
  public <T extends View> T findViewById(int id) { return (T) getWindow().findViewById(id); }
  /** Finds a view by its id, throwing when there is none. */
  public final <T extends View> T requireViewById(int id) {
    T view = findViewById(id);
    if (view == null) throw new IllegalArgumentException("ID does not reference a View inside this DreamService");
    return view;
  }

  /** Marks this dream as interactive to receive input events. Non-interactive dreams wake up on any input. */
  public void setInteractive(boolean interactive) { mInteractive = interactive; }
  /** Returns whether this dream is interactive. Defaults to false. */
  public boolean isInteractive() { return mInteractive; }

  /** Controls {@link android.view.WindowManager.LayoutParams#FLAG_FULLSCREEN} on the dream's window. */
  public void setFullscreen(boolean fullscreen) {
    if (mFullscreen != fullscreen) {
      mFullscreen = fullscreen;
      applyWindowFlags(mFullscreen ? WindowManager.LayoutParams.FLAG_FULLSCREEN : 0, WindowManager.LayoutParams.FLAG_FULLSCREEN);
    }
  }
  /** Returns whether this dream is in fullscreen mode. Defaults to false. */
  public boolean isFullscreen() { return mFullscreen; }

  /** Marks this dream as keeping the screen bright while dreaming. */
  public void setScreenBright(boolean screenBright) {
    if (mScreenBright != screenBright) {
      mScreenBright = screenBright;
      applyWindowFlags(mScreenBright ? WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON : 0, WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }
  }
  /** Returns whether this dream keeps the screen bright while dreaming. Defaults to true. */
  public boolean isScreenBright() { return mScreenBright; }

  private void applyWindowFlags(int flags, int mask) {
    if (mWindow != null) {
      WindowManager.LayoutParams lp = mWindow.getAttributes();
      lp.flags = (lp.flags & ~mask) | (flags & mask);
      mWindow.setAttributes(lp);
    }
  }

  // ---------------------------------------------------------------- the dream's lifecycle

  /** Called when this Dream is constructed. */
  @Override public void onCreate() {
    if (mDebug) Log.v(mTag, "onCreate()");
    super.onCreate();
  }
  /** Called when the dream's window has been created and is visible and animation may now begin. */
  public void onDreamingStarted() {
    if (mDebug) Log.v(mTag, "onDreamingStarted()");
  }
  /** Called when this Dream is stopped, either by external request or by calling finish(), before the window has been removed. */
  public void onDreamingStopped() {
    if (mDebug) Log.v(mTag, "onDreamingStopped()");
  }
  /**
   * Called when the dream is being asked to stop itself and wake. The default implementation simply calls
   * {@link #finish} which ends the dream immediately.
   */
  public void onWakeUp() {
    finish();
  }

  /** {@inheritDoc} */
  @Override public final IBinder onBind(Intent intent) {
    if (mDebug) Log.v(mTag, "onBind() intent = " + intent);
    return new DreamServiceWrapper();
  }
  /** {@inheritDoc} */
  @Override public boolean onUnbind(Intent intent) {
    detach();
    return super.onUnbind(intent);
  }

  /**
   * Stops the dream and detaches from the window.
   * <p>
   * When the dream ends, the system will be allowed to go to sleep fully unless there is a reason for it to be
   * awake such as recent user activity or wake locks being held.
   */
  public final void finish() {
    if (mDebug) Log.v(mTag, "finish(): mFinished=" + mFinished);
    if (mFinished) return;
    mFinished = true;
    detach();
    a2w.Dreams.finished(this, mDreamToken);
  }

  /** Wakes the dream up gently: {@link #onWakeUp} decides when it finishes. */
  public final void wakeUp() {
    if (mDebug) Log.v(mTag, "wakeUp(): mWaking=" + mWaking + ", mFinished=" + mFinished);
    if (!mWaking && !mFinished) {
      mWaking = true;
      onWakeUp();
    }
  }

  /** {@inheritDoc} */
  @Override public void onDestroy() {
    if (mDebug) Log.v(mTag, "onDestroy()");
    detach();
    super.onDestroy();
  }

  /** the dream's window: added with the dream manager's token (attach) */
  private void attach(IBinder dreamToken, boolean canDoze, boolean isPreviewMode, IRemoteCallback started) {
    if (mWindow != null) {
      Log.w(mTag, "attach() called when dream with token=" + mDreamToken + " already attached");
      return;
    }
    if (mFinished || mWaking) {
      Log.w(mTag, "attach() called after dream already finished");
      a2w.Dreams.finished(this, dreamToken);
      return;
    }
    mDreamToken = dreamToken;
    mPreviewMode = isPreviewMode;
    a2w.PhoneWindow w = new a2w.PhoneWindow(this);
    mWindow = w;
    w.setCallback(this);
    w.requestFeature(Window.FEATURE_NO_TITLE);
    w.setBackgroundDrawable(new ColorDrawable(0xFF000000));
    w.setFormat(PixelFormat.OPAQUE);
    WindowManager.LayoutParams lp = w.getAttributes();
    lp.type = WindowManager.LayoutParams.TYPE_DREAM;
    lp.token = dreamToken;
    lp.setTitle("DreamWindow:" + getClass().getName());
    lp.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_INSET_DECOR
        | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
        | WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON
        | (mFullscreen ? WindowManager.LayoutParams.FLAG_FULLSCREEN : 0)
        | (mScreenBright ? WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON : 0);
    w.setAttributes(lp);
    // the dream's onAttachedToWindow (where it sets its content) comes with the window, then it starts
    mHandler.post(() -> {
      if (mWindow == null || mFinished) return;
      try {
        w.show(null);
      } catch (WindowManager.BadTokenException e) {
        Log.i(mTag, "attach() called after window token already removed, dream will finish soon");
        mWindow = null;
        return;
      }
      mStarted = true;
      onDreamingStarted();
      if (started != null) {
        try { started.sendResult(null); } catch (RemoteException e) { throw e.rethrowFromSystemServer(); }
      }
    });
  }

  /** stops the dream (onDreamingStopped) and removes its window */
  private void detach() {
    if (mStarted) {
      if (mDebug) Log.v(mTag, "detach(): Calling onDreamingStopped()");
      mStarted = false;
      onDreamingStopped();
    }
    if (mWindow != null) {
      ((a2w.PhoneWindow) mWindow).remove();
      mWindow = null;
    }
  }

  /** (hidden) whether the dream was started as a preview */
  public boolean isPreviewMode() { return mPreviewMode; }

  @Override protected void dump(a2w.jdk.FileDescriptor fd, PrintWriter pw, String[] args) {
    pw.print(mTag + ": ");
    if (mFinished) pw.println("stopped");
    else pw.println("running (dreamToken=" + mDreamToken + ")");
    pw.println("  window: " + mWindow);
    pw.print("  flags:");
    if (isInteractive()) pw.print(" interactive");
    if (isFullscreen()) pw.print(" fullscreen");
    if (isScreenBright()) pw.print(" bright");
    pw.println();
  }

  /** what the dream manager calls */
  final class DreamServiceWrapper extends IDreamService.Stub {
    @Override public void attach(IBinder dreamToken, boolean canDoze, boolean isPreviewMode, IRemoteCallback started) {
      mHandler.post(() -> DreamService.this.attach(dreamToken, canDoze, isPreviewMode, started));
    }
    @Override public void detach() { mHandler.post(DreamService.this::detach); }
    @Override public void wakeUp() { mHandler.post(DreamService.this::wakeUp); }
    @Override public void comeToFront() {}
  }
}
