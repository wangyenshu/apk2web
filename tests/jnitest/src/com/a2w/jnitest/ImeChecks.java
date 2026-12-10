package com.a2w.jnitest;

import android.app.Instrumentation;
import android.app.UiAutomation;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcel;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSubtype;
import android.widget.EditText;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/** The app's own input method: turned on in Settings' keyboard screen, picked, then serving an editor. */
final class ImeChecks {
  private ImeChecks() {}
  static final String TITLE = "input method service: Settings' keyboard screen and warning, picker, binding, input view in its window, "
      + "commitText and composing into an editor, onUpdateSelection, editor action, IME key stage, subtypes and switching, adjustResize, back hides";

  static void run(final MainActivity t) {
    new Thread(() -> {
      StringBuilder b = new StringBuilder();
      boolean ok;
      try {
        // after the accessibility service check, whose dialogs this one's would cover
        AccessibilityServiceChecks.DONE.await(60, TimeUnit.SECONDS);
        DisplayChecks.DONE.await(60, TimeUnit.SECONDS);   // (and the screen capture consent)
        ok = all(t, b);
      } catch (Throwable e) {
        android.util.Log.e("JNITEST", "input method service", e);
        b.append(" error=").append(e);
        ok = false;
      }
      final boolean pass = ok;
      MAIN.post(() -> { t.check(TITLE, pass, b.toString()); DONE.countDown(); });
    }).start();
  }
  /** the check is over (the autofill check waits for it) */
  static final CountDownLatch DONE = new CountDownLatch(1);

  static final Handler MAIN = new Handler(Looper.getMainLooper());
  static void onMain(Runnable r) throws InterruptedException {
    CountDownLatch l = new CountDownLatch(1);
    MAIN.post(() -> { try { r.run(); } finally { l.countDown(); } });
    l.await(5, TimeUnit.SECONDS);
  }
  static AccessibilityNodeInfo find(String text) throws InterruptedException {
    for (int i = 0; i < 30; i++) {
      AccessibilityNodeInfo root = new Instrumentation().getUiAutomation().getRootInActiveWindow();
      if (root != null) {
        List<AccessibilityNodeInfo> l = root.findAccessibilityNodeInfosByText(text);
        if (!l.isEmpty()) return l.get(0);
      }
      Thread.sleep(100);
    }
    return null;
  }
  /** a button of the active window, clicked through its node */
  static boolean click(String text) throws InterruptedException {
    for (int i = 0; i < 30; i++) {
      AccessibilityNodeInfo root = new Instrumentation().getUiAutomation().getRootInActiveWindow();
      if (root != null) {
        for (AccessibilityNodeInfo n : root.findAccessibilityNodeInfosByText(text)) if (n.isClickable()) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK);
      }
      Thread.sleep(100);
    }
    return false;
  }
  /** a tap on the screen, at the middle of a node of the active window (a list item) */
  static boolean tap(String text) throws InterruptedException {
    AccessibilityNodeInfo n = find(text);
    if (n == null) return false;
    Rect r = new Rect();
    n.getBoundsInScreen(r);
    tapAt(r.exactCenterX(), r.exactCenterY());
    return true;
  }
  static void tapAt(float x, float y) throws InterruptedException {
    UiAutomation ua = new Instrumentation().getUiAutomation();
    long down = SystemClock.uptimeMillis();
    MotionEvent d = MotionEvent.obtain(down, down, MotionEvent.ACTION_DOWN, x, y, 0);
    d.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
    ua.injectInputEvent(d, true);
    Thread.sleep(40);
    MotionEvent u = MotionEvent.obtain(down, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, x, y, 0);
    u.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
    ua.injectInputEvent(u, true);
  }
  static void tapView(final View v) throws InterruptedException {
    final int[] loc = new int[2];
    onMain(() -> v.getLocationOnScreen(loc));
    tapAt(loc[0] + v.getWidth() / 2f, loc[1] + v.getHeight() / 2f);
  }
  static boolean contains(List<InputMethodInfo> l, String id) {
    for (InputMethodInfo i : l) if (i.getId().equals(id)) return true;
    return false;
  }
  static String text(final EditText e) throws InterruptedException {
    final String[] s = new String[1];
    onMain(() -> s[0] = e.getText().toString());
    return s[0];
  }
  static boolean awaitText(EditText e, String want) throws InterruptedException {
    for (int i = 0; i < 40; i++) {
      if (want.equals(text(e))) return true;
      Thread.sleep(50);
    }
    return false;
  }

  static boolean all(final MainActivity t, StringBuilder b) throws Exception {
    final InputMethodManager imm = t.getSystemService(InputMethodManager.class);
    final String id = new ComponentName(t, TestIme.class).flattenToShortString();
    InputMethodInfo info = null;
    for (InputMethodInfo i : imm.getInputMethodList()) if (id.equals(i.getId())) info = i;
    if (info == null) { b.append(" listed=false"); return false; }
    Parcel p = Parcel.obtain();
    info.writeToParcel(p, 0);
    p.setDataPosition(0);
    InputMethodInfo copy = InputMethodInfo.CREATOR.createFromParcel(p);
    p.recycle();
    boolean listed = info.getSubtypeCount() == 2 && "en_US".equals(info.getSubtypeAt(0).getLocale()) && info.getSubtypeAt(1).hashCode() == 102
        && "jnitest keyboard".contentEquals(info.loadLabel(t.getPackageManager()))
        && imm.getInputMethodList().size() >= 2 && !contains(imm.getEnabledInputMethodList(), id)
        && copy.getId().equals(id) && copy.getSubtypeCount() == 2;
    final InputMethodSubtype en = info.getSubtypeAt(0), fr = info.getSubtypeAt(1);

    // turned on in Settings' keyboard screen, after its warning
    onMain(() -> t.startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)));
    boolean settings = tap("jnitest keyboard") && click("OK") && click("Done");
    Thread.sleep(200);
    String enabledSetting = Settings.Secure.getString(t.getContentResolver(), Settings.Secure.ENABLED_INPUT_METHODS);
    boolean enabled = contains(imm.getEnabledInputMethodList(), id) && enabledSetting != null && enabledSetting.contains(id)
        && imm.getEnabledInputMethodSubtypeList(info, true).contains(en);

    // picked: bound, with its subtype
    onMain(imm::showInputMethodPicker);
    boolean picked = tap("Test English - jnitest keyboard");
    boolean bound = TestIme.await("bindInput", 5000) && TestIme.await("subtype en_US", 3000)
        && imm.getCurrentInputMethodInfo() != null && id.equals(imm.getCurrentInputMethodInfo().getId())
        && en.equals(imm.getCurrentInputMethodSubtype())
        && id.equals(Settings.Secure.getString(t.getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD));
    if (!bound) {
      b.append(" listed=").append(listed).append(" settings=").append(settings).append(" enabled=").append(enabled)
          .append(" picked=").append(picked).append(" bound=false log=").append(TestIme.log);
      return false;
    }

    // an editor: input starts on it and the input view shows in the input method's window
    ImeActivity.instance = null;
    onMain(() -> t.startActivity(new Intent(t, ImeActivity.class)));
    for (int i = 0; i < 50 && (ImeActivity.instance == null || !ImeActivity.instance.hasWindowFocus()); i++) Thread.sleep(100);
    final ImeActivity a = ImeActivity.instance;
    if (a == null) { b.append(" activity=false"); return false; }
    final EditText e = a.editor;
    final AtomicInteger changes = new AtomicInteger();
    final int[] action = {-1};
    onMain(() -> {
      e.addTextChangedListener(new TextWatcher() {
        public void beforeTextChanged(CharSequence s, int st, int c, int af) {}
        public void onTextChanged(CharSequence s, int st, int bf, int c) {}
        public void afterTextChanged(Editable s) { changes.incrementAndGet(); }
      });
      e.setOnEditorActionListener((v, act, ev) -> { action[0] = act; return true; });
      e.requestFocus();
      imm.showSoftInput(e, 0);
    });
    boolean shown = TestIme.await("startInputView", 3000) && TestIme.await("windowShown", 3000) && TestIme.saw("createInputView");
    EditorInfo ei = TestIme.startedOn;
    boolean editorInfo = ei != null && t.getPackageName().equals(ei.packageName)
        && (ei.imeOptions & EditorInfo.IME_MASK_ACTION) == EditorInfo.IME_ACTION_DONE && (ei.inputType & EditorInfo.TYPE_MASK_CLASS) == EditorInfo.TYPE_CLASS_TEXT;
    Thread.sleep(300);
    boolean imeWindow = false;
    for (AccessibilityWindowInfo w : new Instrumentation().getUiAutomation().getWindows()) {
      if (w.getType() == AccessibilityWindowInfo.TYPE_INPUT_METHOD) imeWindow = true;
    }
    final int[] dims = new int[4];
    final boolean[] insetsShown = new boolean[1];
    final boolean[] themed = new boolean[1];
    onMain(() -> {
      dims[0] = a.root.getRootView().getHeight();
      dims[1] = t.getResources().getDisplayMetrics().heightPixels;
      dims[2] = TestIme.instance.getWindow().getWindow().getDecorView().getHeight();
      // the input method theme (Theme.DeviceDefault.InputMethod): a floating panel with the fullscreen background
      android.content.res.TypedArray ta = TestIme.instance.obtainStyledAttributes(new int[] {android.R.attr.imeFullscreenBackground, android.R.attr.windowIsFloating});
      themed[0] = ta.getDrawable(0) != null && ta.getBoolean(1, false);
      ta.recycle();
      WindowInsets wi = e.getRootWindowInsets();
      insetsShown[0] = wi != null && wi.isVisible(WindowInsets.Type.ime());
    });
    boolean active = imm.isActive(e) && imm.isAcceptingText() && TestIme.instance.isInputViewShown() && TestIme.instance.getCurrentInputStarted();
    // adjustResize: the activity's window ends at the keyboard's top
    boolean resized = dims[2] > 0 && dims[0] == dims[1] - dims[2] && insetsShown[0];
    shown &= themed[0];

    // a tap on the keyboard's key commits into the editor; the selection goes to the input method
    tapView(TestIme.keyA);
    boolean typed = awaitText(e, "a") && changes.get() > 0 && TestIme.await("selection 1,1,-1,-1", 2000);
    // composing text, then finished
    final InputConnection[] ic = new InputConnection[1];
    onMain(() -> { ic[0] = TestIme.instance.getCurrentInputConnection(); ic[0].setComposingText("bc", 1); });
    boolean composing = awaitText(e, "abc") && TestIme.await("selection 3,3,1,3", 2000);
    final int[] span = new int[1];
    onMain(() -> span[0] = BaseInputConnection.getComposingSpanStart(e.getText()));
    composing &= span[0] == 1;
    onMain(() -> ic[0].finishComposingText());
    composing &= TestIme.await("selection 3,3,-1,-1", 2000);

    // a physical key goes to the input method first; one it leaves goes on to the editor
    Instrumentation ins = new Instrumentation();
    ins.sendKeyDownUpSync(KeyEvent.KEYCODE_F2);
    boolean imeKey = TestIme.await("keyF2", 2000) && awaitText(e, "abc!");
    ins.sendKeyDownUpSync(KeyEvent.KEYCODE_Z);
    imeKey &= awaitText(e, "abc!z");

    // the keyboard's enter: the editor's action (done)
    tapView(TestIme.keyEnter);
    for (int i = 0; i < 20 && action[0] < 0; i++) Thread.sleep(50);
    boolean editorAction = action[0] == EditorInfo.IME_ACTION_DONE;

    // subtypes: the input method switches to French, then (only its own) next is English again
    final boolean[] offers = new boolean[1];
    onMain(() -> {
      offers[0] = TestIme.instance.shouldOfferSwitchingToNextInputMethod();
      TestIme.instance.switchInputMethod(id, fr);
    });
    boolean subtypes = offers[0] && TestIme.await("subtype fr_FR", 2000) && fr.equals(imm.getCurrentInputMethodSubtype())
        && en.equals(imm.getLastInputMethodSubtype());
    final boolean[] next = new boolean[1];
    onMain(() -> next[0] = TestIme.instance.switchToNextInputMethod(true));
    Thread.sleep(200);
    subtypes &= next[0] && en.equals(imm.getCurrentInputMethodSubtype()) && en.equals(TestIme.subtype);

    // back: the keyboard hides (the activity stays), and the window gets its height back
    ins.sendKeyDownUpSync(KeyEvent.KEYCODE_BACK);
    boolean back = TestIme.await("windowHidden", 2000) && !TestIme.instance.isInputViewShown() && !a.isFinishing();
    Thread.sleep(300);
    onMain(() -> {
      dims[3] = a.root.getRootView().getHeight();
      WindowInsets wi = e.getRootWindowInsets();
      insetsShown[0] = wi != null && wi.isVisible(WindowInsets.Type.ime());
    });
    back &= dims[3] == dims[1] && !insetsShown[0] && imm.isActive(e);

    // the page's keyboard again: the input method is unbound
    onMain(() -> TestIme.instance.switchInputMethod(imm.getInputMethodList().get(0).getId()));
    boolean unbound = TestIme.await("destroy", 3000) && !id.equals(imm.getCurrentInputMethodInfo().getId()) && imm.getCurrentInputMethodSubtype() == null;
    onMain(a::finish);
    Thread.sleep(200);

    boolean all = listed && settings && enabled && picked && bound && shown && editorInfo && imeWindow && active && resized && typed
        && composing && imeKey && editorAction && subtypes && back && unbound;
    if (!all) {
      b.append(" listed=").append(listed).append(" settings=").append(settings).append(" enabled=").append(enabled)
          .append(" picked=").append(picked).append(" shown=").append(shown).append(" editorInfo=").append(editorInfo)
          .append(" imeWindow=").append(imeWindow).append(" active=").append(active)
          .append(" resized=").append(resized).append('/').append(dims[0]).append(',').append(dims[1]).append(',').append(dims[2])
          .append(" typed=").append(typed).append('/').append(text(e)).append(" composing=").append(composing)
          .append(" imeKey=").append(imeKey).append(" editorAction=").append(editorAction).append(" subtypes=").append(subtypes)
          .append(" back=").append(back).append('/').append(dims[3]).append(" unbound=").append(unbound).append(" log=").append(TestIme.log);
    } else {
      b.append(" keyboard=").append(dims[2]).append("px text=").append(text(e));
    }
    return all;
  }
}
