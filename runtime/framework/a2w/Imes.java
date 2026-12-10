package a2w;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.inputmethodservice.AbstractInputMethodService;
import android.inputmethodservice.InputMethodService;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Process;
import android.os.ResultReceiver;
import android.provider.Settings;
import android.text.Editable;
import android.text.Selection;
import android.util.Log;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.BaseInputConnection;
import android.view.inputmethod.CompletionInfo;
import android.view.inputmethod.CursorAnchorInfo;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.ExtractedText;
import android.view.inputmethod.InputBinding;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethod;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.inputmethod.InputMethodSession;
import android.view.inputmethod.InputMethodSubtype;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * (not API) The input method manager service's part for the app's own input methods. The page's keyboard (its text
 * field over the focused editor, {@link TextInput}) is the system's input method, always enabled and the default.
 * The app's input methods (services for android.view.InputMethod that require BIND_INPUT_METHOD, their
 * {@code input-method} meta-data read into AOSP's InputMethodInfo) are turned on in Settings' input method screen,
 * after its warning, and picked with the input method picker; the choices are the secure settings
 * ENABLED_INPUT_METHODS, DEFAULT_INPUT_METHOD and SELECTED_INPUT_METHOD_SUBTYPE, as on a device.
 *
 * <p>While an app input method is current it is bound (attachToken, bindInput, createSession) and serves the app's
 * editors in the page keyboard's place: an editor that would open the page's field instead starts input on the
 * input method with the editor's connection ({@code onCreateInputConnection}) and asks it to show its window, a
 * TYPE_INPUT_METHOD window at the bottom of the screen that takes touches. Its content and visible insets give the
 * app's windows their IME insets: soft input mode adjustResize shrinks them, adjustPan moves them up to keep the
 * focused view visible. The editor's selection and composing region go to the session as onUpdateSelection, and
 * key events go to the input method before the app's window (after the pre-IME stage).
 */
public final class Imes {
  private Imes() {}
  static final String TAG = "InputMethodManagerService";
  /** (hidden in Settings.Secure) the history of input methods and subtypes, latest first */
  static final String INPUT_METHODS_SUBTYPE_HISTORY = "input_methods_subtype_history";
  static final String SHOW_IME_WITH_HARD_KEYBOARD = "show_ime_with_hard_keyboard";
  private static final int NOT_A_SUBTYPE_ID = -1;

  /** the binder an input method service's onBind returns: the service and its InputMethod, for the runtime */
  static final class Client extends Binder {
    final AbstractInputMethodService service;
    final InputMethod method;
    Client(AbstractInputMethodService service, InputMethod method) { this.service = service; this.method = method; }
  }
  public static IBinder client(AbstractInputMethodService s, InputMethod m) { return new Client(s, m); }

  private static Handler main() { return new Handler(Looper.getMainLooper()); }
  private static Context ctx() { return ActivityThread.baseContext(); }
  private static boolean onMain() { return Looper.myLooper() == Looper.getMainLooper(); }

  // ---------------------------------------------------------------- installed, enabled and current input methods

  /** subtypes the input methods added (setAdditionalInputMethodSubtypes), by input method id */
  private static final HashMap<String, InputMethodSubtype[]> additional = new HashMap<>();
  private static List<InputMethodInfo> cache;

  /** the page's keyboard and the app's input methods */
  public static List<InputMethodInfo> installed() {
    List<InputMethodInfo> out = new ArrayList<>();
    out.add(InputMethodManager.a2w$pageKeyboard());
    out.addAll(appImes());
    return out;
  }
  static List<InputMethodInfo> appImes() {
    if (cache != null) return cache;
    List<InputMethodInfo> out = new ArrayList<>();
    Context c = ctx();
    if (c == null) return out;
    for (ResolveInfo ri : c.getPackageManager().queryIntentServices(new Intent(InputMethod.SERVICE_INTERFACE), PackageManager.GET_META_DATA)) {
      if (ri.serviceInfo == null) continue;
      String id = new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name).flattenToShortString();
      if (!android.Manifest.permission.BIND_INPUT_METHOD.equals(ri.serviceInfo.permission)) {
        Log.w(TAG, "Skipping input method " + id + ": it does not require the permission " + android.Manifest.permission.BIND_INPUT_METHOD);
        continue;
      }
      try {
        InputMethodInfo imi = new InputMethodInfo(c, ri, subtypesOf(id));
        out.add(imi);
      } catch (Exception e) {
        Log.w(TAG, "Unable to load input method " + id, e);
      }
    }
    cache = out;
    return out;
  }
  private static List<InputMethodSubtype> subtypesOf(String id) {
    InputMethodSubtype[] a = additional.get(id);
    List<InputMethodSubtype> l = new ArrayList<>();
    if (a != null) for (InputMethodSubtype s : a) l.add(s);
    return l;
  }
  public static InputMethodInfo find(String id) {
    if (id == null) return null;
    for (InputMethodInfo i : installed()) if (i.getId().equals(id)) return i;
    return null;
  }
  public static boolean isPage(String id) { return InputMethodManager.a2w$pageKeyboard().getId().equals(id); }

  /** ENABLED_INPUT_METHODS: id -> its explicitly enabled subtypes' hash codes (the page keyboard is always there) */
  static LinkedHashMap<String, List<Integer>> enabledMap() {
    LinkedHashMap<String, List<Integer>> m = new LinkedHashMap<>();
    m.put(InputMethodManager.a2w$pageKeyboard().getId(), new ArrayList<>());
    String v = Settings.Secure.getString(ctx().getContentResolver(), Settings.Secure.ENABLED_INPUT_METHODS);
    if (v != null) for (String part : v.split(":")) {
      if (part.isEmpty()) continue;
      String[] f = part.split(";");
      List<Integer> hashes = new ArrayList<>();
      for (int i = 1; i < f.length; i++) { try { hashes.add(Integer.parseInt(f[i])); } catch (NumberFormatException e) { /* skip */ } }
      if (find(f[0]) != null) m.put(f[0], hashes);
    }
    return m;
  }
  static void writeEnabled(Map<String, List<Integer>> m) {
    StringBuilder b = new StringBuilder();
    for (Map.Entry<String, List<Integer>> e : m.entrySet()) {
      if (b.length() > 0) b.append(':');
      b.append(e.getKey());
      for (Integer h : e.getValue()) b.append(';').append(h);
    }
    putSecure(Settings.Secure.ENABLED_INPUT_METHODS, b.toString());
  }
  private static void putSecure(String key, String value) {
    Settings.runAsSystem(() -> Settings.Secure.putString(ctx().getContentResolver(), key, value));
  }
  public static List<InputMethodInfo> enabled() {
    List<InputMethodInfo> out = new ArrayList<>();
    for (String id : enabledMap().keySet()) { InputMethodInfo i = find(id); if (i != null) out.add(i); }
    return out;
  }
  public static boolean isEnabled(String id) { return enabledMap().containsKey(id); }

  /** DEFAULT_INPUT_METHOD when it names an enabled input method, else the page keyboard */
  public static String currentId() {
    String v = Settings.Secure.getString(ctx().getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
    if (v != null && isEnabled(v) && find(v) != null) return v;
    return InputMethodManager.a2w$pageKeyboard().getId();
  }
  public static InputMethodInfo current() { return find(currentId()); }
  public static boolean appImeCurrent() { return !isPage(currentId()); }

  /** an input method's enabled subtypes: the explicit ones, else (when allowed) the implicitly enabled ones */
  public static List<InputMethodSubtype> enabledSubtypes(InputMethodInfo imi, boolean allowImplicit) {
    List<InputMethodSubtype> out = new ArrayList<>();
    if (imi == null) return out;
    List<Integer> explicit = enabledMap().get(imi.getId());
    if (explicit != null && !explicit.isEmpty()) {
      for (int i = 0; i < imi.getSubtypeCount(); i++) if (explicit.contains(imi.getSubtypeAt(i).hashCode())) out.add(imi.getSubtypeAt(i));
      if (!out.isEmpty()) return out;
    }
    return allowImplicit ? implicitSubtypes(imi) : out;
  }
  /**
   * As SubtypeUtils.getImplicitlyApplicableSubtypes: the subtypes that override implicit enabling, else the
   * keyboard subtypes of the system locale (its language), else the first keyboard subtype; with the auxiliary
   * subtypes of other modes.
   */
  static List<InputMethodSubtype> implicitSubtypes(InputMethodInfo imi) {
    List<InputMethodSubtype> out = new ArrayList<>();
    int n = imi.getSubtypeCount();
    for (int i = 0; i < n; i++) if (imi.getSubtypeAt(i).overridesImplicitlyEnabledSubtype()) out.add(imi.getSubtypeAt(i));
    if (!out.isEmpty()) return out;
    Locale sys = Locale.getDefault();
    for (int i = 0; i < n; i++) {
      InputMethodSubtype s = imi.getSubtypeAt(i);
      if (s.isAuxiliary()) continue;
      Locale l = s.getLocaleObject();
      if (l != null && l.getLanguage().equals(sys.getLanguage()) && (l.getCountry().isEmpty() || l.getCountry().equals(sys.getCountry()))) out.add(s);
    }
    if (out.isEmpty()) {
      for (int i = 0; i < n; i++) {
        InputMethodSubtype s = imi.getSubtypeAt(i);
        if (!s.isAuxiliary() && "keyboard".equals(s.getMode())) { out.add(s); break; }
      }
      if (out.isEmpty()) for (int i = 0; i < n; i++) if (!imi.getSubtypeAt(i).isAuxiliary()) { out.add(imi.getSubtypeAt(i)); break; }
    }
    return out;
  }
  /** SELECTED_INPUT_METHOD_SUBTYPE for the current input method, or its first enabled subtype; null without */
  public static InputMethodSubtype currentSubtype() {
    InputMethodInfo imi = current();
    if (imi == null || isPage(imi.getId()) || imi.getSubtypeCount() == 0) return null;
    String v = Settings.Secure.getString(ctx().getContentResolver(), Settings.Secure.SELECTED_INPUT_METHOD_SUBTYPE);
    int hash = NOT_A_SUBTYPE_ID;
    if (v != null) { try { hash = Integer.parseInt(v); } catch (NumberFormatException e) { /* none */ } }
    List<InputMethodSubtype> en = enabledSubtypes(imi, true);
    for (int i = 0; i < imi.getSubtypeCount(); i++) if (imi.getSubtypeAt(i).hashCode() == hash) return imi.getSubtypeAt(i);
    return en.isEmpty() ? null : en.get(0);
  }

  // the history, for switchToLastInputMethod and getLastInputMethodSubtype
  private static String lastId;
  private static int lastSubtypeHash = NOT_A_SUBTYPE_ID;
  public static InputMethodSubtype lastSubtype() {
    InputMethodInfo imi = find(lastId);
    if (imi == null) return null;
    for (int i = 0; i < imi.getSubtypeCount(); i++) if (imi.getSubtypeAt(i).hashCode() == lastSubtypeHash) return imi.getSubtypeAt(i);
    return null;
  }

  /** makes an input method (and subtype, or its default) current: settings, history, binding, the served editor */
  public static void select(String id, InputMethodSubtype subtype) {
    InputMethodInfo imi = find(id);
    if (imi == null) throw new IllegalArgumentException("Unknown id: " + id);
    String was = currentId();
    InputMethodSubtype wasSubtype = currentSubtype();
    if (!isEnabled(id)) {
      LinkedHashMap<String, List<Integer>> m = enabledMap();
      m.put(id, new ArrayList<>());
      writeEnabled(m);
    }
    if (!was.equals(id) || subtype != null && !subtype.equals(wasSubtype)) {
      lastId = was;
      lastSubtypeHash = wasSubtype == null ? NOT_A_SUBTYPE_ID : wasSubtype.hashCode();
      putSecure(INPUT_METHODS_SUBTYPE_HISTORY, was + ";" + lastSubtypeHash);
    }
    putSecure(Settings.Secure.DEFAULT_INPUT_METHOD, id);
    int hash = NOT_A_SUBTYPE_ID;
    if (subtype != null) {
      for (int i = 0; i < imi.getSubtypeCount(); i++) if (imi.getSubtypeAt(i).equals(subtype)) hash = imi.getSubtypeAt(i).hashCode();
    }
    if (hash == NOT_A_SUBTYPE_ID) {
      List<InputMethodSubtype> en = enabledSubtypes(imi, true);
      if (!en.isEmpty()) hash = en.get(0).hashCode();
    }
    putSecure(Settings.Secure.SELECTED_INPUT_METHOD_SUBTYPE, Integer.toString(hash));
    if (was.equals(id)) {
      // the same input method: only its subtype changes
      Bound b = bound;
      InputMethodSubtype now = currentSubtype();
      if (b != null && b.method != null && now != null && !now.equals(wasSubtype)) {
        try { b.method.changeInputMethodSubtype(now); } catch (Throwable t) { Host.uncaught(t); }
      }
      return;
    }
    sync();
  }

  // ---------------------------------------------------------------- binding the current input method

  static final class Bound {
    final InputMethodInfo info;
    ServiceConnection conn;
    AbstractInputMethodService service;
    InputMethod method;
    InputMethodSession session;
    final IBinder token = new Binder();
    Bound(InputMethodInfo info) { this.info = info; }
  }
  static Bound bound;

  /** binds the current input method when it is the app's, unbinding one no longer current */
  public static void sync() {
    if (!onMain()) { main().post(Imes::sync); return; }
    if (bound == null) {
      // nothing to bind unless the user picked an app input method (the app's start stays cheap)
      String v = Settings.Secure.getString(ctx().getContentResolver(), Settings.Secure.DEFAULT_INPUT_METHOD);
      if (v == null || isPage(v)) return;
    }
    cache = null;
    String want = appImeCurrent() ? currentId() : null;
    Bound b = bound;
    if (b != null && (want == null || !want.equals(b.info.getId()))) {
      View v = served;
      boolean wasShown = showRequested;
      unbind(b);
      // the page keyboard takes over the served editor
      if (v != null && want == null && wasShown) TextInput.show(v);
    }
    if (want != null && bound == null) {
      View v = TextInput.target;
      if (v != null) {
        // the page's field gives the editor up to the new input method
        TextInput.hide();
        served = v;
        showRequested = true;
        showFlags = InputMethod.SHOW_EXPLICIT;
      }
      bind(find(want));
    }
  }

  private static void bind(InputMethodInfo info) {
    final Bound b = new Bound(info);
    bound = b;
    b.conn = new ServiceConnection() {
      @Override public void onServiceConnected(ComponentName name, IBinder binder) {
        if (bound != b) return;
        if (!(binder instanceof Client)) {
          Log.w(TAG, "Input method " + name.flattenToShortString() + " gave no input method interface");
          return;
        }
        Client c = (Client) binder;
        b.service = c.service;
        b.method = c.method;
        Log.i(TAG, "Bound input method " + b.info.getId());
        try {
          b.method.attachToken(b.token);
          b.method.bindInput(new InputBinding(null, b.token, Process.myUid(), Process.myPid()));
          b.method.createSession(session -> {
            if (bound != b) return;
            b.session = session;
            InputMethodSubtype st = currentSubtype();
            if (st != null) {
              try { b.method.changeInputMethodSubtype(st); } catch (Throwable t) { Host.uncaught(t); }
            }
            // the editor that asked while binding
            View v = served;
            if (v != null) {
              served = null;
              boolean show = showRequested;
              int flags = showFlags;
              startInput(v);
              if (show) showOn(flags, null);
            }
          });
        } catch (Throwable t) {
          Host.uncaught(t);
        }
      }
      @Override public void onServiceDisconnected(ComponentName name) { }
    };
    ActivityThread.bindService(ctx(), new Intent(InputMethod.SERVICE_INTERFACE).setComponent(info.getComponent()), b.conn);
  }

  private static void unbind(Bound b) {
    finishInput();
    showRequested = false;
    if (b.method != null) {
      try {
        if (b.session != null) b.method.revokeSession(b.session);
        b.method.unbindInput();
      } catch (Throwable t) { Host.uncaught(t); }
    }
    bound = null;
    if (b.conn != null) ActivityThread.unbindService(b.conn);
    imeHeights = new int[] {0, 0, 0};
    Windows.imeInsetsChanged();
    Log.i(TAG, "Unbound input method " + b.info.getId());
  }

  static boolean ready() { Bound b = bound; return b != null && b.session != null; }

  // ---------------------------------------------------------------- the served editor

  static View served;
  static InputConnection servedIc;
  static EditorInfo servedInfo;
  static boolean started;
  static boolean showRequested;
  static int showFlags;
  // the last selection and composing region reported to the session
  private static int selStart = -1, selEnd = -1, candStart = -1, candEnd = -1;
  private static boolean reportPosted;

  /** an editor is being served */
  public static boolean isServed(View v) { return served != null && (v == null || served == v); }
  /** the input method's window is asked to be shown for an editor */
  public static boolean isShown(View v) { return isServed(v) && showRequested; }
  public static View servedView() { return served; }
  /** the bound app input method's service (an InputMethodService), or null */
  public static InputMethodService boundInputMethodService() {
    Bound b = bound;
    return b != null && b.service instanceof InputMethodService ? (InputMethodService) b.service : null;
  }
  public static boolean acceptingText() { return served != null && servedIc != null; }

  /** input starts on an editor: its connection and attributes, to the input method */
  static void startInput(View v) {
    if (served != null && served != v) finishInput();
    EditorInfo ei = new EditorInfo();
    ei.packageName = v.getContext().getPackageName();
    ei.fieldId = v.getId();
    InputConnection ic;
    try { ic = v.onCreateInputConnection(ei); } catch (Throwable t) { Host.uncaught(t); ic = null; }
    boolean restarting = served == v && started;
    served = v;
    servedIc = ic;
    servedInfo = ei;
    selStart = selEnd = candStart = candEnd = -1;
    if (ic == null) { started = false; return; }
    if (!ready()) return;
    try {
      if (restarting) bound.method.restartInput(ic, ei); else bound.method.startInput(ic, ei);
      started = true;
      report();
    } catch (Throwable t) { Host.uncaught(t); }
  }
  /** input finishes on the served editor */
  static void finishInput() {
    View v = served;
    if (v == null) return;
    if (started && ready()) {
      try { bound.session.finishInput(); } catch (Throwable t) { Host.uncaught(t); }
    }
    if (servedIc != null) { try { servedIc.closeConnection(); } catch (Throwable t) { Host.uncaught(t); } }
    served = null;
    servedIc = null;
    servedInfo = null;
    started = false;
    if (v instanceof TextView) v.invalidate();
  }

  /** IMM.showSoftInput (or the page keyboard's places): input starts on the editor and the window shows */
  public static boolean show(View v, int immFlags, ResultReceiver rr) {
    if (!onMain()) { main().post(() -> show(v, immFlags, rr)); return true; }
    if (bound == null) sync();
    if (served != v || !started) startInput(v);
    if (servedIc == null && ready()) return false;
    int flags = (immFlags & InputMethodManager.SHOW_IMPLICIT) != 0 ? 0 : InputMethod.SHOW_EXPLICIT;
    if ((immFlags & InputMethodManager.SHOW_FORCED) != 0) flags |= InputMethod.SHOW_EXPLICIT | InputMethod.SHOW_FORCED;
    showRequested = true;
    showFlags = flags;
    if (!ready()) return true;   // shown when the session is made
    showOn(flags, rr);
    v.invalidate();
    return true;
  }
  private static void showOn(int flags, ResultReceiver rr) {
    Bound b = bound;
    if (b == null || b.method == null) return;
    try {
      if (b.method instanceof InputMethodService.InputMethodImpl) ((InputMethodService.InputMethodImpl) b.method).a2w$systemShow(flags, rr);
      else b.method.showSoftInput(flags, rr);
    } catch (Throwable t) { Host.uncaught(t); }
  }
  /** IMM.hideSoftInputFromWindow (or the page keyboard's places): the window hides, input stays on the editor */
  public static boolean hide(int immFlags, ResultReceiver rr) {
    if (!onMain()) { main().post(() -> hide(immFlags, rr)); return true; }
    if (!showRequested) {
      if (rr != null) rr.send(InputMethodManager.RESULT_UNCHANGED_HIDDEN, null);
      return false;
    }
    if ((immFlags & InputMethodManager.HIDE_IMPLICIT_ONLY) != 0 && (showFlags & InputMethod.SHOW_EXPLICIT) != 0) return false;
    if ((immFlags & InputMethodManager.HIDE_NOT_ALWAYS) != 0 && (showFlags & InputMethod.SHOW_FORCED) != 0) return false;
    showRequested = false;
    showFlags = 0;
    Bound b = bound;
    if (b != null && b.method != null) {
      try {
        if (b.method instanceof InputMethodService.InputMethodImpl) ((InputMethodService.InputMethodImpl) b.method).a2w$systemHide(0, rr);
        else b.method.hideSoftInput(0, rr);
      } catch (Throwable t) { Host.uncaught(t); }
    }
    if (served != null) served.invalidate();
    return true;
  }
  /** the served editor lost focus or went away: the window hides and input finishes */
  public static void focusOut(View v) {
    if (served != v) return;
    hide(0, null);
    finishInput();
  }
  /** IMM.restartInput: the editor's attributes and connection again */
  public static void restart(View v) {
    if (served == v) startInput(v);
  }

  /** the editor's text or selection changed: the session hears of it after the change (batch) is done */
  public static void changed(View v) {
    if (v != served || !started) return;
    if (reportPosted) return;
    reportPosted = true;
    main().post(() -> { reportPosted = false; report(); });
  }
  private static void report() {
    View v = served;
    if (!(v instanceof TextView) || !started || !ready()) return;
    CharSequence t = ((TextView) v).getText();
    if (!(t instanceof Editable)) return;
    Editable e = (Editable) t;
    int ns = Selection.getSelectionStart(e), ne = Selection.getSelectionEnd(e);
    int cs = BaseInputConnection.getComposingSpanStart(e), ce = BaseInputConnection.getComposingSpanEnd(e);
    updateSelection(v, ns, ne, cs, ce);
  }
  /** IMM.updateSelection, and the TextView's reports */
  public static void updateSelection(View v, int ns, int ne, int cs, int ce) {
    if (v != served || !started || !ready()) return;
    if (ns == selStart && ne == selEnd && cs == candStart && ce == candEnd) return;
    int os = selStart, oe = selEnd;
    selStart = ns; selEnd = ne; candStart = cs; candEnd = ce;
    try { bound.session.updateSelection(os, oe, ns, ne, cs, ce); } catch (Throwable t) { Host.uncaught(t); }
  }
  public static void viewClicked(View v, boolean focusChanged) {
    if (v == served && started && ready()) { try { bound.session.viewClicked(focusChanged); } catch (Throwable t) { Host.uncaught(t); } }
  }
  public static void displayCompletions(View v, CompletionInfo[] c) {
    if (v == served && started && ready()) { try { bound.session.displayCompletions(c); } catch (Throwable t) { Host.uncaught(t); } }
  }
  public static void updateExtractedText(View v, int token, ExtractedText text) {
    if (v == served && started && ready()) { try { bound.session.updateExtractedText(token, text); } catch (Throwable t) { Host.uncaught(t); } }
  }
  public static void updateCursorAnchorInfo(View v, CursorAnchorInfo info) {
    if (v == served && started && ready()) { try { bound.session.updateCursorAnchorInfo(info); } catch (Throwable t) { Host.uncaught(t); } }
  }
  public static void updateCursor(View v, android.graphics.Rect r) {
    if (v == served && started && ready()) { try { bound.session.updateCursor(r); } catch (Throwable t) { Host.uncaught(t); } }
  }
  public static void appPrivateCommand(View v, String action, android.os.Bundle data) {
    if (v == served && started && ready()) { try { bound.session.appPrivateCommand(action, data); } catch (Throwable t) { Host.uncaught(t); } }
  }
  public static void toggle(int showFlags, int hideFlags) {
    if (ready()) { try { bound.session.toggleSoftInput(showFlags, hideFlags); } catch (Throwable t) { Host.uncaught(t); } }
  }

  /** the IME stage of a window's key input: an input method serving an editor in the window sees keys first */
  static boolean dispatchKey(ViewRoot r, KeyEvent e) {
    View v = served;
    if (v == null || !ready() || !started || v.getRootView() != r.view) return false;
    final boolean[] handled = {false};
    try {
      bound.session.dispatchKeyEvent(0, e, (seq, h) -> handled[0] = h);
    } catch (Throwable t) { Host.uncaught(t); }
    return handled[0];
  }
  /** whether the key stage should run in a window (an app input method serves an editor there) */
  static boolean servesIn(ViewRoot r) {
    View v = served;
    return v != null && ready() && v.getRootView() == r.view;
  }

  // ---------------------------------------------------------------- the input method's window

  /** the shown window's content and visible heights from the bottom of the screen, and its touchable top */
  static int[] imeHeights = {0, 0, 0};
  public static int contentHeight() { return imeHeights[0]; }
  public static int visibleHeight() { return imeHeights[1]; }

  /** the input method's window laid out, showed or hid: the app's windows get its insets */
  public static void imeLayoutChanged(InputMethodService s) {
    Bound b = bound;
    if (b == null || b.service != s) return;
    int[] h = s.a2w$insets();
    if (h[0] == imeHeights[0] && h[1] == imeHeights[1]) { imeHeights = h; return; }
    imeHeights = h;
    Windows.imeInsetsChanged();
  }
  /** the window token of the bound input method: only it adds TYPE_INPUT_METHOD windows */
  static boolean isWindowToken(IBinder token) {
    Bound b = bound;
    return b != null && token != null && b.token == token;
  }
  /** whether a touch (window coordinates) is in the input method window's touchable insets */
  static boolean touchable(ViewRoot r, float x, float y) {
    Bound b = bound;
    if (b == null || !(b.service instanceof InputMethodService)) return true;
    try { return ((InputMethodService) b.service).a2w$touchable((int) x, (int) y); } catch (Throwable t) { Host.uncaught(t); return true; }
  }

  // ---------------------------------------------------------------- the input method's privileged operations

  private static boolean isCurrent(AbstractInputMethodService s) { Bound b = bound; return b != null && b.service == s; }
  private static boolean isCurrentToken(IBinder token) { Bound b = bound; return b != null && token != null && b.token == token; }

  public static void hideMySoftInput(AbstractInputMethodService s, int flags) {
    if (!isCurrent(s)) return;
    hide(flags, null);
  }
  public static void showMySoftInput(AbstractInputMethodService s, int flags) {
    if (!isCurrent(s) || served == null) return;
    show(served, flags, null);
  }
  public static void hideFromInputMethod(IBinder token, int flags) { if (isCurrentToken(token)) hide(flags, null); }
  public static void showFromInputMethod(IBinder token, int flags) { if (isCurrentToken(token) && served != null) show(served, flags, null); }
  public static void setInputMethod(AbstractInputMethodService s, String id, InputMethodSubtype subtype, boolean withSubtype) {
    if (!isCurrent(s)) return;
    switchTo(id, subtype);
  }
  public static void setInputMethodWithToken(IBinder token, String id, InputMethodSubtype subtype) {
    if (!isCurrentToken(token)) return;
    switchTo(id, subtype);
  }
  private static void switchTo(String id, InputMethodSubtype subtype) {
    if (!onMain()) { main().post(() -> switchTo(id, subtype)); return; }
    if (find(id) == null) throw new IllegalArgumentException("Unknown id: " + id);
    select(id, subtype);
  }
  public static boolean switchToPreviousInputMethod(AbstractInputMethodService s) { return isCurrent(s) && switchToLast(); }
  public static boolean switchToLastWithToken(IBinder token) { return isCurrentToken(token) && switchToLast(); }
  private static boolean switchToLast() {
    if (lastId == null) {
      String h = Settings.Secure.getString(ctx().getContentResolver(), INPUT_METHODS_SUBTYPE_HISTORY);
      if (h != null) {
        String[] f = h.split(":")[0].split(";");
        lastId = f[0];
        try { lastSubtypeHash = f.length > 1 ? Integer.parseInt(f[1]) : NOT_A_SUBTYPE_ID; } catch (NumberFormatException e) { lastSubtypeHash = NOT_A_SUBTYPE_ID; }
      }
    }
    if (lastId == null || !isEnabled(lastId) || lastId.equals(currentId())) return false;
    switchTo(lastId, lastSubtype());
    return true;
  }
  /** the next enabled input method and subtype after the current one (in the picker's order) */
  private static Object[] next(boolean onlyCurrentIme) {
    List<Object[]> items = pickerItems();
    if (items.isEmpty()) return null;
    String cur = currentId();
    InputMethodSubtype cs = currentSubtype();
    int at = -1;
    for (int i = 0; i < items.size(); i++) {
      Object[] it = items.get(i);
      if (((InputMethodInfo) it[0]).getId().equals(cur) && (it[1] == null || it[1].equals(cs))) { at = i; break; }
    }
    int count = at < 0 ? items.size() : items.size() - 1;
    for (int k = 1; k <= count; k++) {
      Object[] it = items.get(((at < 0 ? -1 : at) + k) % items.size());
      if (onlyCurrentIme && !((InputMethodInfo) it[0]).getId().equals(cur)) continue;
      return it;
    }
    return null;
  }
  public static boolean switchToNextInputMethod(AbstractInputMethodService s, boolean onlyCurrentIme) {
    if (!isCurrent(s)) return false;
    return switchToNext(onlyCurrentIme);
  }
  public static boolean switchToNextWithToken(IBinder token, boolean onlyCurrentIme) {
    return isCurrentToken(token) && switchToNext(onlyCurrentIme);
  }
  private static boolean switchToNext(boolean onlyCurrentIme) {
    Object[] n = next(onlyCurrentIme);
    if (n == null) return false;
    switchTo(((InputMethodInfo) n[0]).getId(), (InputMethodSubtype) n[1]);
    return true;
  }
  public static boolean shouldOfferSwitchingToNextInputMethod(AbstractInputMethodService s) {
    return isCurrent(s) && next(false) != null;
  }
  public static boolean shouldOfferSwitchingWithToken(IBinder token) { return isCurrentToken(token) && next(false) != null; }

  static boolean fullscreen;
  public static boolean isFullscreen() { return fullscreen && served != null; }
  public static void reportFullscreenMode(AbstractInputMethodService s, boolean fs) { if (isCurrent(s)) fullscreen = fs; }
  static int windowStatus, backDisposition;
  public static void setImeWindowStatus(AbstractInputMethodService s, int vis, int back) {
    if (!isCurrent(s)) return;
    windowStatus = vis;
    backDisposition = back;
  }
  static String statusIconPackage;
  static int statusIcon;
  public static void updateStatusIcon(AbstractInputMethodService s, String pkg, int icon) {
    if (!isCurrent(s)) return;
    statusIconPackage = pkg;
    statusIcon = icon;
  }
  public static void statusIconWithToken(IBinder token, String pkg, int icon) {
    if (!isCurrentToken(token)) return;
    statusIconPackage = pkg;
    statusIcon = icon;
  }

  // ---------------------------------------------------------------- subtypes the input methods set

  public static void setAdditionalSubtypes(String imiId, InputMethodSubtype[] subtypes) {
    InputMethodInfo imi = find(imiId);
    if (imi == null || isPage(imiId)) return;
    additional.put(imiId, subtypes == null ? new InputMethodSubtype[0] : subtypes.clone());
    cache = null;
  }
  public static void setExplicitlyEnabledSubtypes(String imiId, int[] hashCodes) {
    InputMethodInfo imi = find(imiId);
    if (imi == null || isPage(imiId)) return;
    LinkedHashMap<String, List<Integer>> m = enabledMap();
    if (!m.containsKey(imiId)) return;
    List<Integer> l = new ArrayList<>();
    if (hashCodes != null) for (int h : hashCodes) {
      for (int i = 0; i < imi.getSubtypeCount(); i++) if (imi.getSubtypeAt(i).hashCode() == h && !l.contains(h)) l.add(h);
    }
    m.put(imiId, l);
    writeEnabled(m);
  }

  // ---------------------------------------------------------------- Settings' screens and the picker

  public static boolean isRequest(Intent intent) {
    String a = intent.getAction();
    if (!Settings.ACTION_INPUT_METHOD_SETTINGS.equals(a) && !Settings.ACTION_INPUT_METHOD_SUBTYPE_SETTINGS.equals(a)) return false;
    return !appImes().isEmpty();
  }
  private static Context dialogContext(Context c) {
    return new android.view.ContextThemeWrapper(c.getApplicationContext(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
  }
  public static void request(final Activity from, Intent intent, final int requestCode) {
    final Context c = from != null ? from : ctx();
    final Runnable result = () -> {
      if (from != null && requestCode >= 0) {
        main().post(() -> android.app.ActivityHooks.result(from, requestCode, Activity.RESULT_CANCELED, null));
      }
    };
    if (Settings.ACTION_INPUT_METHOD_SUBTYPE_SETTINGS.equals(intent.getAction())) {
      showSubtypeEnabler(c, intent.getStringExtra(Settings.EXTRA_INPUT_METHOD_ID), result);
      return;
    }
    // "On-screen keyboard": the input methods, each to turn on (after the warning) or off
    final List<InputMethodInfo> imes = installed();
    final LinkedHashMap<String, List<Integer>> on = enabledMap();
    final CharSequence[] labels = new CharSequence[imes.size()];
    final boolean[] checked = new boolean[imes.size()];
    PackageManager pm = c.getPackageManager();
    for (int i = 0; i < imes.size(); i++) {
      labels[i] = imes.get(i).loadLabel(pm);
      checked[i] = on.containsKey(imes.get(i).getId());
    }
    final boolean[] answered = {false};
    final Context dc = dialogContext(c);
    android.app.AlertDialog d = new android.app.AlertDialog.Builder(dc)
        .setTitle("On-screen keyboard")
        .setMultiChoiceItems(labels, checked, (dlg, which, isChecked) -> {
          InputMethodInfo imi = imes.get(which);
          if (isPage(imi.getId())) {
            // the system keyboard stays on
            checked[which] = true;
            ((android.app.AlertDialog) dlg).getListView().setItemChecked(which, true);
            return;
          }
          checked[which] = isChecked;
          if (!isChecked) return;
          final android.widget.ListView lv = ((android.app.AlertDialog) dlg).getListView();
          new android.app.AlertDialog.Builder(dc)
              .setTitle(android.R.string.dialog_alert_title)
              .setMessage("This input method may be able to collect all the text you type, including personal data like passwords and "
                  + "credit card numbers. It comes from the app " + appLabel(c) + ". Use this input method?")
              .setPositiveButton(android.R.string.ok, null)
              .setNegativeButton(android.R.string.cancel, (w, b) -> { checked[which] = false; lv.setItemChecked(which, false); })
              .setOnCancelListener(w -> { checked[which] = false; lv.setItemChecked(which, false); })
              .show();
        })
        .setPositiveButton("Done", (dlg, w) -> {
          if (answered[0]) return;
          answered[0] = true;
          LinkedHashMap<String, List<Integer>> m = enabledMap();
          for (int i = 0; i < imes.size(); i++) {
            String id = imes.get(i).getId();
            if (checked[i]) { if (!m.containsKey(id)) m.put(id, new ArrayList<>()); }
            else m.remove(id);
          }
          writeEnabled(m);
          sync();
          result.run();
        })
        .setNegativeButton(android.R.string.cancel, (dlg, w) -> { if (!answered[0]) { answered[0] = true; result.run(); } })
        .setOnCancelListener(dlg -> { if (!answered[0]) { answered[0] = true; result.run(); } })
        .create();
    d.show();
  }
  private static CharSequence appLabel(Context c) {
    try { return c.getApplicationInfo().loadLabel(c.getPackageManager()); } catch (RuntimeException e) { return c.getPackageName(); }
  }
  /** Settings' languages screen for one input method: its subtypes to turn on */
  public static void showSubtypeEnabler(Context c, String imiId, final Runnable result) {
    final InputMethodInfo imi = imiId == null ? current() : find(imiId);
    if (imi == null || imi.getSubtypeCount() == 0) {
      Log.w(TAG, "No subtypes of input method " + imiId + " to show");
      if (result != null) result.run();
      return;
    }
    final int n = imi.getSubtypeCount();
    final CharSequence[] labels = new CharSequence[n];
    final boolean[] checked = new boolean[n];
    List<InputMethodSubtype> en = enabledSubtypes(imi, true);
    for (int i = 0; i < n; i++) {
      InputMethodSubtype s = imi.getSubtypeAt(i);
      labels[i] = s.getDisplayName(c, imi.getPackageName(), imi.getServiceInfo().applicationInfo);
      checked[i] = en.contains(s);
    }
    final boolean[] answered = {false};
    new android.app.AlertDialog.Builder(dialogContext(c))
        .setTitle(imi.loadLabel(c.getPackageManager()))
        .setMultiChoiceItems(labels, checked, (d, which, isChecked) -> checked[which] = isChecked)
        .setPositiveButton("Done", (d, w) -> {
          if (answered[0]) return;
          answered[0] = true;
          List<Integer> l = new ArrayList<>();
          for (int i = 0; i < n; i++) if (checked[i]) l.add(imi.getSubtypeAt(i).hashCode());
          LinkedHashMap<String, List<Integer>> m = enabledMap();
          if (m.containsKey(imi.getId())) { m.put(imi.getId(), l); writeEnabled(m); }
          if (result != null) result.run();
        })
        .setNegativeButton(android.R.string.cancel, (d, w) -> { if (!answered[0]) { answered[0] = true; if (result != null) result.run(); } })
        .setOnCancelListener(d -> { if (!answered[0]) { answered[0] = true; if (result != null) result.run(); } })
        .show();
  }
  /** the picker's entries: each enabled input method with each of its enabled subtypes (or alone) */
  static List<Object[]> pickerItems() {
    List<Object[]> items = new ArrayList<>();
    for (InputMethodInfo imi : enabled()) {
      if (!imi.shouldShowInInputMethodPicker()) continue;
      List<InputMethodSubtype> subs = new ArrayList<>();
      for (InputMethodSubtype s : enabledSubtypes(imi, true)) if (!s.isAuxiliary()) subs.add(s);
      if (subs.isEmpty()) items.add(new Object[] {imi, null});
      else for (InputMethodSubtype s : subs) items.add(new Object[] {imi, s});
    }
    return items;
  }
  /** IMM.showInputMethodPicker: "Choose input method", one entry per input method and subtype */
  public static void showPicker(Context c) {
    if (!onMain()) { main().post(() -> showPicker(c)); return; }
    final Context base = c != null ? c : ctx();
    final List<Object[]> items = pickerItems();
    if (items.isEmpty()) return;
    PackageManager pm = base.getPackageManager();
    final CharSequence[] labels = new CharSequence[items.size()];
    int checkedItem = -1;
    String cur = currentId();
    InputMethodSubtype cs = currentSubtype();
    for (int i = 0; i < items.size(); i++) {
      InputMethodInfo imi = (InputMethodInfo) items.get(i)[0];
      InputMethodSubtype s = (InputMethodSubtype) items.get(i)[1];
      CharSequence l = imi.loadLabel(pm);
      if (s != null) l = s.getDisplayName(base, imi.getPackageName(), imi.getServiceInfo().applicationInfo) + " - " + l;
      labels[i] = l;
      if (imi.getId().equals(cur) && (s == null || s.equals(cs))) checkedItem = i;
    }
    new android.app.AlertDialog.Builder(dialogContext(base))
        .setTitle("Choose input method")
        .setSingleChoiceItems(labels, checkedItem, (d, which) -> {
          d.dismiss();
          Object[] it = items.get(which);
          switchTo(((InputMethodInfo) it[0]).getId(), (InputMethodSubtype) it[1]);
        })
        .show();
  }
}
