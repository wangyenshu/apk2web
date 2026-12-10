package a2w;

import android.content.Context;
import android.os.CancellationSignal;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsAnimationControlListener;
import android.view.WindowInsetsController;
import android.view.animation.Interpolator;
import android.view.inputmethod.InputMethodManager;
import java.util.ArrayList;

/**
 * (not API) A window's insets controller (InsetsController of its ViewRootImpl). The page shows no system bars, so
 * showing or hiding them changes only what the window asked for; the input method is the one inset that answers:
 * show(ime()) shows it for the window's focused editor, hide(ime()) hides it. No inset can be animated by the app
 * (controlWindowInsetsAnimation is canceled, as for insets the window doesn't control).
 */
public final class InsetsController implements WindowInsetsController {
  private View mHost;
  private int mRequestedVisibleTypes = WindowInsets.Type.systemBars();
  private int mAppearance, mBehavior = BEHAVIOR_DEFAULT;
  private final ArrayList<OnControllableInsetsChangedListener> mListeners = new ArrayList<>();

  /** the window's root view, once it has one */
  public void setHost(View host) { mHost = host; }

  @Override public void show(int types) {
    mRequestedVisibleTypes |= types;
    if ((types & WindowInsets.Type.ime()) != 0 && mHost != null) {
      View focus = mHost.findFocus();
      if (focus != null && focus.onCheckIsTextEditor()) imm(focus.getContext()).showSoftInput(focus, 0);
    }
  }

  @Override public void hide(int types) {
    mRequestedVisibleTypes &= ~types;
    if ((types & WindowInsets.Type.ime()) != 0 && mHost != null && mHost.getWindowToken() != null) {
      imm(mHost.getContext()).hideSoftInputFromWindow(mHost.getWindowToken(), 0);
    }
  }

  private static InputMethodManager imm(Context c) { return (InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE); }

  /** (hidden in AOSP) the types the window asked to show */
  public int getRequestedVisibleTypes() { return mRequestedVisibleTypes; }

  @Override public void controlWindowInsetsAnimation(int types, long durationMillis, Interpolator interpolator,
      CancellationSignal cancellationSignal, WindowInsetsAnimationControlListener listener) {
    // none of the types is controllable: the request is canceled, as InsetsController cancels it
    listener.onCancelled(null);
  }

  @Override public void setSystemBarsAppearance(int appearance, int mask) { mAppearance = (mAppearance & ~mask) | (appearance & mask); }
  @Override public int getSystemBarsAppearance() { return mAppearance; }
  @Override public void setSystemBarsBehavior(int behavior) { mBehavior = behavior; }
  @Override public int getSystemBarsBehavior() { return mBehavior; }

  @Override public void addOnControllableInsetsChangedListener(OnControllableInsetsChangedListener listener) {
    if (mListeners.contains(listener)) return;
    mListeners.add(listener);
    listener.onControllableInsetsChanged(this, 0);   // told at once, as InsetsController does: nothing to control
  }
  @Override public void removeOnControllableInsetsChangedListener(OnControllableInsetsChangedListener listener) { mListeners.remove(listener); }
}
