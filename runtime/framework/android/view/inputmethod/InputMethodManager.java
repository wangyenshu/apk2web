package android.view.inputmethod;

import android.os.Bundle;
import android.os.IBinder;
import android.os.ResultReceiver;
import android.view.KeyEvent;
import android.view.View;

/**
 * The input method manager. The page's keyboard (its text field placed over the focused EditText, a2w.TextInput)
 * is the system's input method and the default; the app's own input methods, once turned on in Settings and picked,
 * serve the editors instead (a2w.Imes binds them). There is no stylus handwriting and no status bar for the
 * input method's icon.
 */
public final class InputMethodManager {
  public static final int HANDWRITING_DELEGATE_FLAG_HOME_DELEGATOR_ALLOWED = 1;
  public static final int SHOW_IMPLICIT = 1, SHOW_FORCED = 2, HIDE_IMPLICIT_ONLY = 1, HIDE_NOT_ALWAYS = 2,
      RESULT_UNCHANGED_SHOWN = 0, RESULT_UNCHANGED_HIDDEN = 1, RESULT_SHOWN = 2, RESULT_HIDDEN = 3;
  private static final InputMethodManager I = new InputMethodManager();
  /** the page's keyboard, as the system's input method */
  static final InputMethodInfo KEYBOARD = new InputMethodInfo("a2w.page", "a2w.TextInput", "Browser keyboard", null);
  /** (hidden) the page's keyboard's info */
  public static InputMethodInfo a2w$pageKeyboard() { return KEYBOARD; }
  InputMethodManager() {}
  public static InputMethodManager get() { return I; }
  private static boolean app() { return a2w.Imes.appImeCurrent(); }

  public boolean showSoftInput(View v, int flags) { return showSoftInput(v, flags, null); }
  public boolean showSoftInput(View v, int flags, ResultReceiver r) {
    if (v == null) return false;
    if (app()) {
      if (!v.onCheckIsTextEditor() && !(v instanceof android.widget.TextView)) return false;
      return a2w.Imes.show(v, flags, r);
    }
    boolean was = a2w.TextInput.isActive(v), shown = a2w.TextInput.show(v);
    if (r != null) r.send(shown ? (was ? RESULT_UNCHANGED_SHOWN : RESULT_SHOWN) : RESULT_UNCHANGED_HIDDEN, null);
    return shown;
  }
  /** @deprecated the input method's own: InputMethodService#requestShowSelf */
  @Deprecated public void showSoftInputFromInputMethod(IBinder t, int f) { a2w.Imes.showFromInputMethod(t, f); }
  public boolean hideSoftInputFromWindow(IBinder token, int flags) { return hideSoftInputFromWindow(token, flags, null); }
  public boolean hideSoftInputFromWindow(IBinder token, int flags, ResultReceiver r) {
    if (app()) {
      View v = a2w.Imes.servedView();
      if (v == null || (token != null && v.getWindowToken() != token && v.getApplicationWindowToken() != token)) return false;
      return a2w.Imes.hide(flags, r);
    }
    boolean hid = a2w.TextInput.hide();
    if (r != null) r.send(hid ? RESULT_HIDDEN : RESULT_UNCHANGED_HIDDEN, null);
    return hid;
  }
  /** @deprecated the input method's own: InputMethodService#requestHideSelf */
  @Deprecated public void hideSoftInputFromInputMethod(IBinder token, int flags) { a2w.Imes.hideFromInputMethod(token, flags); }
  @Deprecated public void toggleSoftInput(int show, int hide) {
    if (app()) { a2w.Imes.toggle(show, hide); return; }
    a2w.TextInput.toggle();
  }
  @Deprecated public void toggleSoftInputFromWindow(IBinder t, int show, int hide) { toggleSoftInput(show, hide); }
  /** the view is the one input goes to */
  public boolean isActive(View v) { return app() ? a2w.Imes.isServed(v) : a2w.TextInput.isActive(v); }
  public boolean isActive() { return app() ? a2w.Imes.isServed(null) : a2w.TextInput.isActive(null); }
  public boolean isAcceptingText() { return app() ? a2w.Imes.acceptingText() : a2w.TextInput.isActive(null); }
  /** the input method reported its fullscreen (extract) mode */
  public boolean isFullscreenMode() { return app() && a2w.Imes.isFullscreen(); }
  /** the view's text changed under the input method: it starts input again (the page's field takes it again) */
  public void restartInput(View v) {
    if (app()) { a2w.Imes.restart(v); return; }
    if (a2w.TextInput.isActive(v)) a2w.TextInput.show(v);
  }
  public void invalidateInput(View v) { restartInput(v); }
  public void updateSelection(View v, int selStart, int selEnd, int candidatesStart, int candidatesEnd) {
    a2w.Imes.updateSelection(v, selStart, selEnd, candidatesStart, candidatesEnd);
  }
  @Deprecated public void updateCursor(View v, int left, int top, int right, int bottom) { a2w.Imes.updateCursor(v, new android.graphics.Rect(left, top, right, bottom)); }
  public void updateCursorAnchorInfo(View v, CursorAnchorInfo info) { a2w.Imes.updateCursorAnchorInfo(v, info); }
  public void updateExtractedText(View v, int token, ExtractedText text) { a2w.Imes.updateExtractedText(v, token, text); }
  /** the completions go to the app's input method (the browser's keyboard shows none) */
  public void displayCompletions(View v, CompletionInfo[] completions) { a2w.Imes.displayCompletions(v, completions); }
  public boolean isWatchingCursor(View v) { return false; }
  public void sendAppPrivateCommand(View v, String action, Bundle data) { a2w.Imes.appPrivateCommand(v, action, data); }
  @Deprecated public void viewClicked(View v) { a2w.Imes.viewClicked(v, false); }
  /** a key as if the input method sent it: through the view's window */
  public void dispatchKeyEventFromInputMethod(View targetView, KeyEvent event) {
    if (targetView == null) return;
    a2w.ViewRoot r = a2w.Windows.rootOf(targetView.getRootView());
    if (r != null) r.processKey(event, true); else targetView.dispatchKeyEvent(event);
  }
  // ---- input methods and subtypes
  public java.util.List<InputMethodInfo> getInputMethodList() { return a2w.Imes.installed(); }
  public java.util.List<InputMethodInfo> getEnabledInputMethodList() { return a2w.Imes.enabled(); }
  public InputMethodInfo getCurrentInputMethodInfo() { return a2w.Imes.current(); }
  public java.util.List<InputMethodSubtype> getEnabledInputMethodSubtypeList(InputMethodInfo imi, boolean allowsImplicitlyEnabledSubtypes) {
    return a2w.Imes.enabledSubtypes(imi == null ? a2w.Imes.current() : imi, allowsImplicitlyEnabledSubtypes);
  }
  public InputMethodSubtype getCurrentInputMethodSubtype() { return a2w.Imes.currentSubtype(); }
  public InputMethodSubtype getLastInputMethodSubtype() { return a2w.Imes.lastSubtype(); }
  /** the input methods with voice subtypes, as AOSP's: each with its voice subtypes */
  public java.util.Map<InputMethodInfo, java.util.List<InputMethodSubtype>> getShortcutInputMethodsAndSubtypes() {
    java.util.Map<InputMethodInfo, java.util.List<InputMethodSubtype>> m = new java.util.LinkedHashMap<>();
    for (InputMethodInfo imi : a2w.Imes.enabled()) {
      java.util.List<InputMethodSubtype> l = new java.util.ArrayList<>();
      for (int i = 0; i < imi.getSubtypeCount(); i++) if ("voice".equals(imi.getSubtypeAt(i).getMode())) l.add(imi.getSubtypeAt(i));
      if (!l.isEmpty()) m.put(imi, l);
    }
    return m;
  }
  /** @deprecated only the current input method's process may: the app's own input method's subtype */
  @Deprecated public boolean setCurrentInputMethodSubtype(InputMethodSubtype subtype) {
    InputMethodInfo imi = a2w.Imes.current();
    if (subtype == null || imi == null || a2w.Imes.isPage(imi.getId())) return false;
    for (int i = 0; i < imi.getSubtypeCount(); i++) {
      if (imi.getSubtypeAt(i).equals(subtype)) { a2w.Imes.select(imi.getId(), subtype); return true; }
    }
    return false;
  }
  @Deprecated public void setAdditionalInputMethodSubtypes(String imiId, InputMethodSubtype[] subtypes) { a2w.Imes.setAdditionalSubtypes(imiId, subtypes); }
  public void setExplicitlyEnabledInputMethodSubtypes(String imiId, int[] subtypeHashCodes) { a2w.Imes.setExplicitlyEnabledSubtypes(imiId, subtypeHashCodes); }
  /** the system's dialog to choose the input method and subtype */
  public void showInputMethodPicker() { a2w.Imes.showPicker(null); }
  /** Settings' screen of an input method's subtypes */
  public void showInputMethodAndSubtypeEnabler(String imiId) {
    android.content.Context c = a2w.ActivityThread.baseContext();
    android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
    h.post(() -> a2w.Imes.showSubtypeEnabler(c, imiId, null));
  }
  @Deprecated public void setInputMethod(IBinder token, String id) { a2w.Imes.setInputMethodWithToken(token, id, null); }
  @Deprecated public void setInputMethodAndSubtype(IBinder token, String id, InputMethodSubtype subtype) { a2w.Imes.setInputMethodWithToken(token, id, subtype); }
  @Deprecated public boolean switchToLastInputMethod(IBinder imeToken) { return a2w.Imes.switchToLastWithToken(imeToken); }
  @Deprecated public boolean switchToNextInputMethod(IBinder imeToken, boolean onlyCurrentIme) { return a2w.Imes.switchToNextWithToken(imeToken, onlyCurrentIme); }
  @Deprecated public boolean shouldOfferSwitchingToNextInputMethod(IBinder imeToken) { return a2w.Imes.shouldOfferSwitchingWithToken(imeToken); }
  @Deprecated public void showStatusIcon(IBinder imeToken, String packageName, int iconId) { a2w.Imes.statusIconWithToken(imeToken, packageName, iconId); }
  @Deprecated public void hideStatusIcon(IBinder imeToken) { a2w.Imes.statusIconWithToken(imeToken, null, 0); }
  public boolean isInputMethodSuppressingSpellChecker() { InputMethodInfo i = a2w.Imes.current(); return i != null && i.suppressesSpellChecker(); }
  // ---- stylus handwriting: not available
  public boolean isStylusHandwritingAvailable() { return false; }
  public boolean isConnectionlessStylusHandwritingAvailable() { return false; }
  public void startStylusHandwriting(View view) {}
  public void prepareStylusHandwritingDelegation(View delegatorView) {}
  public void prepareStylusHandwritingDelegation(View delegatorView, String delegatePackageName) {}
  public boolean acceptStylusHandwritingDelegation(View delegateView) { return false; }
  public boolean acceptStylusHandwritingDelegation(View delegateView, String delegatorPackageName) { return false; }
  public void acceptStylusHandwritingDelegation(View delegateView, String delegatorPackageName, java.util.concurrent.Executor executor, java.util.function.Consumer<Boolean> callback) {
    executor.execute(() -> callback.accept(false));
  }
  public void acceptStylusHandwritingDelegation(View delegateView, String delegatorPackageName, int flags, java.util.concurrent.Executor executor, java.util.function.Consumer<Boolean> callback) {
    executor.execute(() -> callback.accept(false));
  }
  public void startConnectionlessStylusHandwriting(View view, CursorAnchorInfo cursorAnchorInfo, java.util.concurrent.Executor executor, ConnectionlessHandwritingCallback callback) {
    executor.execute(() -> callback.onError(ConnectionlessHandwritingCallback.CONNECTIONLESS_HANDWRITING_ERROR_UNSUPPORTED));
  }
  public void startConnectionlessStylusHandwritingForDelegation(View view, CursorAnchorInfo cursorAnchorInfo, java.util.concurrent.Executor executor, ConnectionlessHandwritingCallback callback) {
    startConnectionlessStylusHandwriting(view, cursorAnchorInfo, executor, callback);
  }
  public void startConnectionlessStylusHandwritingForDelegation(View view, CursorAnchorInfo cursorAnchorInfo, String delegatorPackageName, java.util.concurrent.Executor executor, ConnectionlessHandwritingCallback callback) {
    startConnectionlessStylusHandwriting(view, cursorAnchorInfo, executor, callback);
  }
}
