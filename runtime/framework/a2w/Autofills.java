package a2w;

import android.app.Activity;
import android.app.assist.AssistStructure;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Binder;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.service.autofill.AutofillService;
import android.service.autofill.Dataset;
import android.service.autofill.FieldClassification;
import android.service.autofill.FillCallback;
import android.service.autofill.FillContext;
import android.service.autofill.FillEventHistory;
import android.service.autofill.FillRequest;
import android.service.autofill.FillResponse;
import android.service.autofill.InternalValidator;
import android.service.autofill.SaveCallback;
import android.service.autofill.SaveInfo;
import android.service.autofill.SaveRequest;
import android.service.autofill.UserData;
import android.service.autofill.ValueFinder;
import android.util.ArraySet;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.autofill.AutofillId;
import android.view.autofill.AutofillManager;
import android.view.autofill.AutofillValue;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.RemoteViews;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * (not API) The autofill manager service's part for the app's own autofill service. The service the user set
 * (Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE's dialog) is the secure setting AUTOFILL_SERVICE. While it is set,
 * an activity's autofillable views start a session when they are entered: the activity's AssistStructure goes to
 * the service as a FillRequest, and the response's datasets show in a dropdown under the focused field (filtered
 * by what is typed); picking one fills its fields (or starts its authentication, whose result is a dataset or a
 * response). When the session is committed (AutofillManager.commit, the activity finishing, the save trigger view
 * clicked, the views to save all gone) and the response has SaveInfo whose required fields have values that
 * changed from what the datasets filled, the save dialog asks the user, and the service gets a SaveRequest. The
 * service's FillEventHistory records what happened since its last fill request.
 */
public final class Autofills {
  private Autofills() {}
  static final String TAG = "AutofillManagerService";
  private static final int AUTH_REQUEST_CODE_BASE = 0x7af10000;

  /** the binder an autofill service's onBind returns: the service itself, for the runtime */
  static final class Client extends Binder {
    final AutofillService service;
    Client(AutofillService service) { this.service = service; }
  }
  public static IBinder client(AutofillService s) { return new Client(s); }

  private static Handler main() { return new Handler(Looper.getMainLooper()); }
  private static Context ctx() { return ActivityThread.baseContext(); }

  // ---------------------------------------------------------------- the service the user set

  /** the app's services for SERVICE_INTERFACE that require BIND_AUTOFILL_SERVICE */
  public static List<ResolveInfo> services() {
    List<ResolveInfo> out = new ArrayList<>();
    Context c = ctx();
    if (c == null) return out;
    for (ResolveInfo ri : c.getPackageManager().queryIntentServices(new Intent(AutofillService.SERVICE_INTERFACE), PackageManager.GET_META_DATA)) {
      if (ri.serviceInfo == null) continue;
      if (!android.Manifest.permission.BIND_AUTOFILL_SERVICE.equals(ri.serviceInfo.permission)) {
        Log.w(TAG, "AutofillService from '" + ri.serviceInfo.packageName + "' does not require permission " + android.Manifest.permission.BIND_AUTOFILL_SERVICE);
        continue;
      }
      out.add(ri);
    }
    return out;
  }
  /** the service AUTOFILL_SERVICE names, when it is one of the app's */
  public static ComponentName serviceComponent() {
    Context c = ctx();
    if (c == null) return null;
    String v = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.AUTOFILL_SERVICE);
    ComponentName cn = v == null ? null : ComponentName.unflattenFromString(v);
    if (cn == null) return null;
    for (ResolveInfo ri : services()) if (cn.equals(new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name))) return cn;
    return null;
  }
  public static boolean enabled() { return serviceComponent() != null; }
  static void setService(ComponentName c) {
    Settings.runAsSystem(() -> Settings.Secure.putString(ctx().getContentResolver(), Settings.Secure.AUTOFILL_SERVICE, c == null ? "" : c.flattenToString()));
    if (c == null) {
      for (Session s : new ArrayList<>(sessions.values())) finish(s);
      unbindIfIdle();
    }
  }
  /** AutofillManager.disableAutofillServices: only the service's own app may (this app's) */
  public static void disable() { if (enabled()) setService(null); }
  static CharSequence serviceLabel() {
    ComponentName cn = serviceComponent();
    if (cn == null) return "";
    for (ResolveInfo ri : services()) {
      if (cn.equals(new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name))) return ri.loadLabel(ctx().getPackageManager());
    }
    return cn.getPackageName();
  }

  // ---------------------------------------------------------------- Settings' request to set the service

  public static boolean isRequest(Intent intent) {
    if (!Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE.equals(intent.getAction())) return false;
    return !services().isEmpty();
  }
  private static Context dialogContext(Context c) {
    return new android.view.ContextThemeWrapper(c.getApplicationContext(), Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
  }
  public static void request(final Activity from, Intent intent, final int requestCode) {
    final Context c = from != null ? from : ctx();
    final java.util.function.IntConsumer result = code -> {
      if (from != null && requestCode >= 0) main().post(() -> android.app.ActivityHooks.result(from, requestCode, code, null));
    };
    android.net.Uri data = intent.getData();
    String pkg = data != null && "package".equals(data.getScheme()) ? data.getSchemeSpecificPart() : null;
    if (pkg == null || !pkg.equals(c.getPackageName())) {
      Log.w(TAG, "REQUEST_SET_AUTOFILL_SERVICE for " + pkg + ": only the app's own package");
      result.accept(Activity.RESULT_CANCELED);
      return;
    }
    final ResolveInfo ri = services().get(0);
    final ComponentName cn = new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name);
    if (cn.equals(serviceComponent())) { result.accept(Activity.RESULT_OK); return; }
    CharSequence label = ri.loadLabel(c.getPackageManager());
    final boolean[] answered = {false};
    new android.app.AlertDialog.Builder(dialogContext(c))
        .setTitle("Make sure you trust this app")
        .setMessage(label + " uses what's on your screen to determine what can be autofilled.")
        .setPositiveButton(android.R.string.ok, (d, w) -> { if (answered[0]) return; answered[0] = true; setService(cn); result.accept(Activity.RESULT_OK); })
        .setNegativeButton(android.R.string.cancel, (d, w) -> { if (answered[0]) return; answered[0] = true; result.accept(Activity.RESULT_CANCELED); })
        .setOnCancelListener(d -> { if (answered[0]) return; answered[0] = true; result.accept(Activity.RESULT_CANCELED); })
        .show();
  }

  // ---------------------------------------------------------------- binding the service

  static final class Bound {
    final ComponentName component;
    ServiceConnection conn;
    AutofillService service;
    final ArrayList<java.util.function.Consumer<AutofillService>> pending = new ArrayList<>();
    Bound(ComponentName c) { component = c; }
  }
  static Bound bound;

  /** runs with the connected service, binding it first */
  static void withService(java.util.function.Consumer<AutofillService> r) {
    ComponentName cn = serviceComponent();
    if (cn == null) return;
    Bound b = bound;
    if (b != null && !b.component.equals(cn)) { unbind(b); b = null; }
    if (b != null && b.service != null) { run(b, r); return; }
    if (b != null) { b.pending.add(r); return; }
    final Bound nb = new Bound(cn);
    nb.pending.add(r);
    bound = nb;
    nb.conn = new ServiceConnection() {
      @Override public void onServiceConnected(ComponentName name, IBinder binder) {
        if (bound != nb) return;
        if (!(binder instanceof Client)) { Log.w(TAG, "Autofill service " + name.flattenToShortString() + " gave no client"); return; }
        nb.service = ((Client) binder).service;
        try { nb.service.onConnected(); } catch (Throwable t) { Host.uncaught(t); }
        List<java.util.function.Consumer<AutofillService>> l = new ArrayList<>(nb.pending);
        nb.pending.clear();
        for (java.util.function.Consumer<AutofillService> p : l) run(nb, p);
      }
      @Override public void onServiceDisconnected(ComponentName name) { }
    };
    ActivityThread.bindService(ctx(), new Intent(AutofillService.SERVICE_INTERFACE).setComponent(cn), nb.conn);
  }
  private static void run(Bound b, java.util.function.Consumer<AutofillService> r) {
    try { r.accept(b.service); } catch (Throwable t) { Host.uncaught(t); }
  }
  private static void unbind(Bound b) {
    if (b.service != null) { try { b.service.onDisconnected(); } catch (Throwable t) { Host.uncaught(t); } }
    if (bound == b) bound = null;
    ActivityThread.unbindService(b.conn);
  }
  /** no session and no save in flight: the service goes */
  static void unbindIfIdle() {
    main().post(() -> {
      Bound b = bound;
      if (b != null && sessions.isEmpty() && savesInFlight == 0 && b.pending.isEmpty()) unbind(b);
    });
  }

  // ---------------------------------------------------------------- sessions

  static final class Session {
    final int id;
    final Activity activity;
    final ArrayList<FillContext> contexts = new ArrayList<>();
    final ArrayList<FillResponse> responses = new ArrayList<>();
    Bundle clientState;
    boolean requestPending, finished, shownReported;
    /** the values datasets filled, by field */
    final LinkedHashMap<AutofillId, AutofillValue> filled = new LinkedHashMap<>();
    final ArrayList<String> selectedDatasetIds = new ArrayList<>();
    final ArraySet<AutofillId> changed = new ArraySet<>();
    View current;
    /** the input method's inline suggestions request (when one serves the field), and whether it shows suggestions */
    android.view.inputmethod.InlineSuggestionsRequest inlineRequest;
    boolean inlineShown;
    Session(int id, Activity a) { this.id = id; this.activity = a; }
    FillResponse latest() { return responses.isEmpty() ? null : responses.get(responses.size() - 1); }
    SaveInfo saveInfo() {
      for (int i = responses.size() - 1; i >= 0; i--) if (responses.get(i).getSaveInfo() != null) return responses.get(i).getSaveInfo();
      return null;
    }
  }
  static final HashMap<Activity, Session> sessions = new HashMap<>();
  private static int nextSessionId = 1, nextRequestId = 1;
  static FillEventHistory history;
  static int savesInFlight;
  public static UserData userData;
  public static final ArrayList<AutofillManager.AutofillCallback> callbacks = new ArrayList<>();

  static Activity activityOf(View v) {
    Context c = v.getContext();
    while (c instanceof android.content.ContextWrapper && !(c instanceof Activity)) c = ((android.content.ContextWrapper) c).getBaseContext();
    if (c instanceof Activity) return (Activity) c;
    View root = v.getRootView();
    for (Activity a : sessions.keySet()) for (ViewRoot r : Windows.windowsOf(a)) if (r.view == root) return a;
    return null;
  }
  static boolean onMain() { return Looper.myLooper() == Looper.getMainLooper(); }

  /** a view gained focus (or a manual request): the session for its activity starts or shows its datasets */
  public static void viewEntered(View v, boolean manual) {
    if (!onMain()) { main().post(() -> viewEntered(v, manual)); return; }
    if (!enabled()) return;
    Activity a = activityOf(v);
    if (a == null || a.isFinishing()) return;
    Session s = sessions.get(a);
    if (s == null) {
      s = new Session(nextSessionId++, a);
      sessions.put(a, s);
    }
    s.current = v;
    if (manual || (!covers(s, v.getAutofillId()) && !s.requestPending)) {
      startFill(s, v, manual ? FillRequest.FLAG_MANUAL_REQUEST : 0);
      return;
    }
    showUi(s, v);
  }
  public static void viewExited(View v) {
    if (!onMain()) { main().post(() -> viewExited(v)); return; }
    Session s = sessionOf(v);
    if (s != null && s.current == v) hideUi(s);
  }
  static Session sessionOf(View v) {
    if (sessions.isEmpty()) return null;
    Activity a = activityOf(v);
    return a == null ? null : sessions.get(a);
  }
  /** the response of a session that has datasets (or authentication) for a field */
  static boolean covers(Session s, AutofillId id) {
    for (FillResponse r : s.responses) {
      if (r.getAuthentication() != null && contains(r.getAuthenticationIds(), id)) return true;
      if (r.getDatasets() != null) for (Dataset d : r.getDatasets()) if (d.getFieldIds() != null && d.getFieldIds().contains(id)) return true;
      if (r.getSaveInfo() != null && (contains(r.getSaveInfo().getRequiredIds(), id) || contains(r.getSaveInfo().getOptionalIds(), id))) return true;
      if (contains(r.getIgnoredIds(), id)) return true;
    }
    return false;
  }
  static boolean contains(AutofillId[] a, AutofillId id) {
    if (a == null) return false;
    for (AutofillId x : a) if (x.equals(id)) return true;
    return false;
  }

  static void startFill(final Session s, View v, int flags) {
    AssistStructure structure = new AssistStructure(s.activity, true, flags);
    structure.setActivityComponent(s.activity.getComponentName());
    structure.setTaskId(s.activity.getTaskId());
    final int requestId = nextRequestId++;
    s.contexts.add(new FillContext(requestId, structure, v.getAutofillId()));
    s.inlineRequest = InlineSuggestions.request(v);
    final FillRequest request = new FillRequest(requestId, new ArrayList<>(s.contexts), new ArrayList<>(), s.clientState, flags, s.inlineRequest, null);
    s.requestPending = true;
    history = null;   // the history is what happens after the last request
    final FillCallback.A2wReceiver receiver = new FillCallback.A2wReceiver() {
      public void onSuccess(int id, FillResponse response) { main().post(() -> onResponse(s, id, response)); }
      public void onFailure(int id, CharSequence message) {
        main().post(() -> {
          s.requestPending = false;
          Log.w(TAG, "fill request failed: " + message);
          if (s.responses.isEmpty()) { event(s.current, AutofillManager.AutofillCallback.EVENT_INPUT_UNAVAILABLE); finish(s); }
        });
      }
    };
    withService(svc -> svc.onFillRequest(request, new CancellationSignal(), new FillCallback(receiver, requestId)));
  }

  static void onResponse(Session s, int requestId, FillResponse response) {
    s.requestPending = false;
    if (s.finished) return;
    if (response == null) {
      if (s.responses.isEmpty()) {
        event(s.current, AutofillManager.AutofillCallback.EVENT_INPUT_UNAVAILABLE);
        finish(s);
      }
      return;
    }
    if (response.getClientState() != null) s.clientState = response.getClientState();
    s.responses.add(response);
    s.shownReported = false;
    history = new FillEventHistory(s.id, s.clientState);
    if (s.current != null && s.current.isFocused()) showUi(s, s.current);
  }

  // ---------------------------------------------------------------- the dataset dropdown

  private static PopupWindow popup;
  private static Session popupSession;
  private static View popupAnchor;

  /** the current text of a view, for filtering (lower case) */
  static String typed(View v) {
    AutofillValue val = v.getAutofillValue();
    return val != null && val.isText() ? val.getTextValue().toString().toLowerCase(java.util.Locale.ROOT) : "";
  }
  /** as FillUi's filtering: the dataset's value (or its filter pattern) for the field against what is typed */
  static boolean matches(Dataset d, int index, String typed) {
    Dataset.DatasetFieldFilter f = d.getFilter(index);
    if (f != null) {
      Pattern p = f.pattern;
      if (p == null) return typed.isEmpty();
      return p.matcher(typed).matches();
    }
    if (typed.isEmpty()) return true;
    AutofillValue v = d.getFieldValues().get(index);
    if (v == null || !v.isText()) return false;
    return v.getTextValue().toString().toLowerCase(java.util.Locale.ROOT).startsWith(typed);
  }

  static void showUi(final Session s, final View v) {
    final AutofillId id = v.getAutofillId();
    final FillResponse r = responseFor(s, id);
    if (r == null) { hideUi(s); return; }
    final Context c = v.getContext();
    if (showInline(s, v, r)) return;
    LinearLayout list = new LinearLayout(c);
    list.setOrientation(LinearLayout.VERTICAL);
    list.setBackgroundColor(0xffffffff);
    list.setElevation(8 * c.getResources().getDisplayMetrics().density);
    int items = 0;
    if (r.getAuthentication() != null && contains(r.getAuthenticationIds(), id)) {
      if (addItem(list, c, r.getPresentation(), () -> authenticate(s, r.getAuthentication(), null, r))) items++;
    } else if (r.getDatasets() != null) {
      String t = typed(v);
      if (r.getHeader() != null) addItem(list, c, r.getHeader(), null);
      for (final Dataset d : r.getDatasets()) {
        int index = d.getFieldIds() == null ? -1 : d.getFieldIds().indexOf(id);
        if (index < 0 || !matches(d, index, t)) continue;
        RemoteViews p = d.getFieldPresentation(index);
        if (addItem(list, c, p, () -> pick(s, d, r))) items++;
      }
      if (r.getFooter() != null && items > 0) addItem(list, c, r.getFooter(), null);
    }
    if (items == 0) { hideUi(s); return; }
    if (!s.shownReported) {
      s.shownReported = true;
      addEvent(s, FillEventHistory.Event.TYPE_DATASETS_SHOWN, null);
    }
    boolean wasShown = popup != null && popupAnchor == v;
    if (popup != null) popup.dismiss();
    PopupWindow p = new PopupWindow(list, Math.max(v.getWidth(), (int) (200 * c.getResources().getDisplayMetrics().density)), ViewGroup.LayoutParams.WRAP_CONTENT, false);
    p.setOutsideTouchable(false);
    p.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
    popup = p;
    popupSession = s;
    popupAnchor = v;
    p.showAsDropDown(v);
    if (!wasShown) event(v, AutofillManager.AutofillCallback.EVENT_INPUT_SHOWN);
  }
  private static boolean addItem(LinearLayout list, Context c, RemoteViews rv, Runnable click) {
    if (rv == null) return false;
    View content;
    try { content = rv.apply(c, list); } catch (Throwable t) { Log.w(TAG, "Unable to show a dataset's presentation", t); return false; }
    FrameLayout item = new FrameLayout(c);
    item.addView(content, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL));
    if (click != null) {
      item.setClickable(true);
      item.setOnClickListener(x -> click.run());
    }
    list.addView(item, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    return true;
  }
  static FillResponse responseFor(Session s, AutofillId id) {
    for (int i = s.responses.size() - 1; i >= 0; i--) {
      FillResponse r = s.responses.get(i);
      if (r.getAuthentication() != null && contains(r.getAuthenticationIds(), id)) return r;
      if (r.getDatasets() != null) for (Dataset d : r.getDatasets()) if (d.getFieldIds() != null && d.getFieldIds().contains(id)) return r;
    }
    return null;
  }
  /**
   * Inline suggestions: when the input method serving the field asked for them, the datasets with inline
   * presentations for the field (filtered by what is typed) go to it; true when it shows them instead of the dropdown.
   */
  static boolean showInline(final Session s, View v, final FillResponse r) {
    if (s.inlineRequest == null || InlineSuggestions.inputMethod() == null) return false;
    AutofillId id = v.getAutofillId();
    ArrayList<InlineSuggestions.Item> items = new ArrayList<>();
    if (r.getAuthentication() != null && contains(r.getAuthenticationIds(), id)) {
      if (r.getInlinePresentation() != null) items.add(new InlineSuggestions.Item(r.getInlinePresentation(), () -> authenticate(s, r.getAuthentication(), null, r)));
    } else if (r.getDatasets() != null) {
      String t = typed(v);
      for (final Dataset d : r.getDatasets()) {
        int index = d.getFieldIds() == null ? -1 : d.getFieldIds().indexOf(id);
        if (index < 0 || !matches(d, index, t)) continue;
        android.service.autofill.InlinePresentation p = d.getFieldInlinePresentation(index);
        if (p != null) items.add(new InlineSuggestions.Item(p, () -> pick(s, d, r)));
      }
    }
    if (items.isEmpty()) {
      clearInline(s, v.getContext());
      return false;
    }
    boolean taken = InlineSuggestions.send(v.getContext(), s.inlineRequest, items);
    if (taken) {
      if (popup != null && popupSession == s) hideUi(s);
      if (!s.inlineShown) {
        s.inlineShown = true;
        if (!s.shownReported) { s.shownReported = true; addEvent(s, FillEventHistory.Event.TYPE_DATASETS_SHOWN, null); }
        event(v, AutofillManager.AutofillCallback.EVENT_INPUT_SHOWN);
      }
    }
    return taken;
  }
  /** the input method's inline suggestions go away (an empty response) */
  static void clearInline(Session s, Context c) {
    if (!s.inlineShown) return;
    s.inlineShown = false;
    InlineSuggestions.send(c, s.inlineRequest, new ArrayList<>());
    if (s.current != null) event(s.current, AutofillManager.AutofillCallback.EVENT_INPUT_HIDDEN);
  }

  static void hideUi(Session s) {
    if (s != null && s.inlineShown && s.current != null) clearInline(s, s.current.getContext());
    if (popup == null || (s != null && popupSession != s)) return;
    View anchor = popupAnchor;
    popup.dismiss();
    popup = null;
    popupSession = null;
    popupAnchor = null;
    event(anchor, AutofillManager.AutofillCallback.EVENT_INPUT_HIDDEN);
  }
  /** AutofillManager.showAutofillDialog: a response with a fill dialog for the view shows its datasets in a dialog */
  public static boolean showFillDialog(View v) {
    Session s = sessionOf(v);
    if (s == null) return false;
    AutofillId id = v.getAutofillId();
    FillResponse r = null;
    for (int i = s.responses.size() - 1; i >= 0 && r == null; i--) if (contains(s.responses.get(i).getFillDialogTriggerIds(), id)) r = s.responses.get(i);
    if (r == null || r.getDatasets() == null || r.getDatasets().isEmpty()) return false;
    final FillResponse resp = r;
    Context c = v.getContext();
    LinearLayout list = new LinearLayout(c);
    list.setOrientation(LinearLayout.VERTICAL);
    if (r.getDialogHeader() != null) addItem(list, c, r.getDialogHeader(), null);
    final android.app.AlertDialog[] dialog = new android.app.AlertDialog[1];
    int items = 0;
    for (final Dataset d : r.getDatasets()) {
      int index = d.getFieldIds() == null ? -1 : d.getFieldIds().indexOf(id);
      if (index < 0) continue;
      RemoteViews p = d.getFieldDialogPresentation(index);
      if (p == null) p = d.getFieldPresentation(index);
      if (addItem(list, c, p, () -> { if (dialog[0] != null) dialog[0].dismiss(); pick(s, d, resp); })) items++;
    }
    if (items == 0) return false;
    hideUi(s);
    dialog[0] = new android.app.AlertDialog.Builder(dialogContext(c)).setView(list).setNegativeButton(android.R.string.cancel, null).show();
    return true;
  }
  /** whether the dropdown is shown (for the tests' and the manager's sake) */
  public static boolean uiShown() { return popup != null; }

  /** a dataset picked: its values go into its fields */
  static void pick(Session s, Dataset d, FillResponse r) {
    if (d.getAuthentication() != null) {
      addEvent(s, FillEventHistory.Event.TYPE_DATASET_AUTHENTICATION_SELECTED, d.getId());
      authenticate(s, d.getAuthentication(), d, r);
      return;
    }
    apply(s, d);
    hideUi(s);
  }
  static void apply(Session s, Dataset d) {
    ArrayList<AutofillId> ids = d.getFieldIds();
    ArrayList<AutofillValue> values = d.getFieldValues();
    for (int i = 0; ids != null && i < ids.size(); i++) {
      AutofillValue value = values.get(i);
      if (value == null) continue;
      View v = findView(s.activity, ids.get(i));
      if (v == null) continue;
      s.filled.put(ids.get(i), value);
      try { v.autofill(value); } catch (Throwable t) { Host.uncaught(t); }
      v.setAutofilled(true, false);
      s.changed.remove(ids.get(i));
    }
    if (d.getId() != null) s.selectedDatasetIds.add(d.getId());
    addEvent(s, FillEventHistory.Event.TYPE_DATASET_SELECTED, d.getId());
  }
  static View findView(Activity a, AutofillId id) {
    for (ViewRoot r : Windows.windowsOf(a)) {
      View v = find(r.view, id);
      if (v != null) return v;
    }
    return null;
  }
  private static View find(View v, AutofillId id) {
    if (id.equals(v.getAutofillId())) return v;
    if (v instanceof ViewGroup) {
      ViewGroup g = (ViewGroup) v;
      for (int i = 0; i < g.getChildCount(); i++) { View f = find(g.getChildAt(i), id); if (f != null) return f; }
    }
    return null;
  }

  // ---------------------------------------------------------------- authentication

  private static int nextAuth;
  static final HashMap<Integer, Object[]> auths = new HashMap<>();
  static void authenticate(Session s, IntentSender sender, Dataset dataset, FillResponse response) {
    if (dataset == null) addEvent(s, FillEventHistory.Event.TYPE_AUTHENTICATION_SELECTED, null);
    hideUi(s);
    Intent fillIn = new Intent();
    FillContext last = s.contexts.isEmpty() ? null : s.contexts.get(s.contexts.size() - 1);
    if (last != null) fillIn.putExtra(AutofillManager.EXTRA_ASSIST_STRUCTURE, last.getStructure());
    if (s.clientState != null) fillIn.putExtra(AutofillManager.EXTRA_CLIENT_STATE, s.clientState);
    int code = AUTH_REQUEST_CODE_BASE + (nextAuth++ & 0xffff);
    auths.put(code, new Object[] {s, dataset, response});
    try {
      s.activity.startIntentSenderForResult(sender, code, fillIn, 0, 0, 0);
    } catch (IntentSender.SendIntentException e) {
      auths.remove(code);
      Log.e(TAG, "Unable to start the authentication", e);
    }
  }
  /** the activity's result for an authentication this started: consumed */
  public static boolean onActivityResult(Activity a, int requestCode, int resultCode, Intent data) {
    Object[] o = auths.remove(requestCode);
    if (o == null) return false;
    Session s = (Session) o[0];
    Dataset forDataset = (Dataset) o[1];
    if (s.finished || resultCode != Activity.RESULT_OK || data == null) return true;
    Bundle cs = data.getBundleExtra(AutofillManager.EXTRA_CLIENT_STATE);
    if (cs != null) s.clientState = cs;
    Object result = data.getParcelableExtra(AutofillManager.EXTRA_AUTHENTICATION_RESULT);
    if (result instanceof FillResponse) {
      FillResponse r = (FillResponse) result;
      s.responses.remove(o[2]);
      if (r.getClientState() != null) s.clientState = r.getClientState();
      s.responses.add(r);
      s.shownReported = false;
      if (s.current != null && s.current.isFocused()) showUi(s, s.current);
    } else if (result instanceof Dataset) {
      apply(s, (Dataset) result);
    } else if (forDataset != null) {
      Log.w(TAG, "No dataset in the authentication's result");
    }
    return true;
  }

  // ---------------------------------------------------------------- values, visibility, clicks

  public static void valueChanged(View v) {
    if (!onMain()) { main().post(() -> valueChanged(v)); return; }
    Session s = sessionOf(v);
    if (s == null) return;
    AutofillId id = v.getAutofillId();
    AutofillValue filled = s.filled.get(id);
    AutofillValue now = v.getAutofillValue();
    if (filled != null && !filled.equals(now)) { v.setAutofilled(false, false); s.changed.add(id); }
    else if (filled == null) s.changed.add(id);
    if (popup != null && popupAnchor == v || s.inlineShown && s.current == v) showUi(s, v);
  }
  public static void visibilityChanged(View v, boolean visible) {
    if (visible || sessions.isEmpty()) return;
    if (!onMain()) { main().post(() -> visibilityChanged(v, visible)); return; }
    Session s = sessionOf(v);
    SaveInfo info = s == null ? null : s.saveInfo();
    if (info == null || (info.getFlags() & SaveInfo.FLAG_SAVE_ON_ALL_VIEWS_INVISIBLE) == 0) return;
    for (AutofillId id : idsToSave(info)) {
      View f = findView(s.activity, id);
      if (f != null && f.isShown()) return;
    }
    commit(s.activity);
  }
  public static void viewClicked(View v) {
    if (sessions.isEmpty()) return;
    Session s = sessionOf(v);
    SaveInfo info = s == null ? null : s.saveInfo();
    if (info != null && v.getAutofillId().equals(info.getTriggerId())) commit(s.activity);
  }
  static List<AutofillId> idsToSave(SaveInfo info) {
    List<AutofillId> l = new ArrayList<>();
    if (info.getRequiredIds() != null) for (AutofillId id : info.getRequiredIds()) l.add(id);
    if (info.getOptionalIds() != null) for (AutofillId id : info.getOptionalIds()) l.add(id);
    return l;
  }

  // ---------------------------------------------------------------- commit, cancel, save

  /** AutofillManager.commit for a context's activity (all sessions when it has none) */
  public static void commit(Context c) {
    if (!onMain()) { main().post(() -> commit(c)); return; }
    Activity a = c instanceof Activity ? (Activity) c : null;
    for (Session s : new ArrayList<>(sessions.values())) if (a == null || s.activity == a) commit(s.activity);
  }
  public static void cancel(Context c) {
    if (!onMain()) { main().post(() -> cancel(c)); return; }
    Activity a = c instanceof Activity ? (Activity) c : null;
    for (Session s : new ArrayList<>(sessions.values())) if (a == null || s.activity == a) finish(s);
  }
  /** the activity is finishing: its session is committed (AOSP's onActivityFinishing) */
  public static void activityFinishing(Activity a) {
    if (sessions.containsKey(a)) commit(a);
  }
  static void finish(Session s) {
    s.finished = true;
    hideUi(s);
    sessions.remove(s.activity);
    unbindIfIdle();
  }

  static void commit(Activity a) {
    Session s = sessions.get(a);
    if (s == null || s.finished) return;
    // the values now, for the save request and the history
    final LinkedHashMap<AutofillId, AutofillValue> now = new LinkedHashMap<>();
    SaveInfo info = s.saveInfo();
    List<AutofillId> ids = info == null ? new ArrayList<>() : idsToSave(info);
    for (AutofillId id : ids) {
      View v = findView(a, id);
      if (v != null) now.put(id, v.getAutofillValue());
    }
    contextCommitted(s);
    finish(s);
    if (info == null) return;
    // required fields need values; something must differ from what datasets filled
    if (info.getRequiredIds() != null) for (AutofillId id : info.getRequiredIds()) {
      AutofillValue v = now.get(id);
      if (v == null || (v.isText() && v.getTextValue().length() == 0)) { Log.d(TAG, "Not showing save UI: required field " + id + " has no value"); return; }
    }
    boolean changed = false;
    for (AutofillId id : ids) {
      AutofillValue v = now.get(id);
      if (v == null || (v.isText() && v.getTextValue().length() == 0)) continue;
      if (!v.equals(s.filled.get(id))) changed = true;
    }
    if (!changed) { Log.d(TAG, "Not showing save UI: nothing changed"); return; }
    ValueFinder finder = new ValueFinder() {
      @Override public AutofillValue findRawValueByAutofillId(AutofillId id) { return now.get(id); }
    };
    InternalValidator validator = info.getValidator();
    if (validator != null) {
      boolean valid;
      try { valid = validator.isValid(finder); } catch (Throwable t) { Log.e(TAG, "Not showing save UI: validator failed", t); return; }
      if (!valid) { Log.d(TAG, "Not showing save UI: the values are not valid"); return; }
    }
    showSaveUi(s, info, now, finder);
  }
  /** CONTEXT_COMMITTED: the fields the user changed and the ones field classification detected */
  static void contextCommitted(Session s) {
    if (history == null) return;
    ArrayList<AutofillId> changedIds = new ArrayList<>();
    ArrayList<String> changedDatasets = new ArrayList<>();
    ArrayList<AutofillId> manual = new ArrayList<>();
    ArrayList<ArrayList<String>> manualDatasets = new ArrayList<>();
    for (AutofillId id : s.changed) {
      if (s.filled.containsKey(id)) { changedIds.add(id); changedDatasets.add(s.selectedDatasetIds.isEmpty() ? null : s.selectedDatasetIds.get(s.selectedDatasetIds.size() - 1)); }
    }
    AutofillId[] detected = null;
    FieldClassification[] classes = null;
    FillResponse r = s.latest();
    if (r != null && r.getFieldClassificationIds() != null && userData != null) {
      ArrayList<AutofillId> dIds = new ArrayList<>();
      ArrayList<FieldClassification> dClasses = new ArrayList<>();
      for (AutofillId id : r.getFieldClassificationIds()) {
        View v = findView(s.activity, id);
        AutofillValue val = v == null ? null : v.getAutofillValue();
        if (val == null || !val.isText()) continue;
        ArrayList<FieldClassification.Match> matches = classify(val.getTextValue().toString());
        if (!matches.isEmpty()) { dIds.add(id); dClasses.add(new FieldClassification(matches)); }
      }
      if (!dIds.isEmpty()) { detected = dIds.toArray(new AutofillId[0]); classes = dClasses.toArray(new FieldClassification[0]); }
    }
    if (changedIds.isEmpty() && detected == null) return;
    history.addEvent(new FillEventHistory.Event(FillEventHistory.Event.TYPE_CONTEXT_COMMITTED, null, s.clientState,
        s.selectedDatasetIds.isEmpty() ? null : new ArrayList<>(s.selectedDatasetIds), null, changedIds.isEmpty() ? null : changedIds,
        changedDatasets.isEmpty() ? null : changedDatasets, manual.isEmpty() ? null : manual, manualDatasets.isEmpty() ? null : manualDatasets,
        detected, classes));
  }
  /** field classification against the user data: each category's best score (edit distance or exact match) */
  static ArrayList<FieldClassification.Match> classify(String value) {
    ArrayList<FieldClassification.Match> out = new ArrayList<>();
    UserData u = userData;
    String[] cats = u.getCategoryIds(), vals = u.getValues();
    LinkedHashMap<String, Float> best = new LinkedHashMap<>();
    for (int i = 0; i < vals.length; i++) {
      String algo = u.getFieldClassificationAlgorithmForCategory(cats[i]);
      if (algo == null) algo = u.getFieldClassificationAlgorithm();
      float score = "EXACT_MATCH".equals(algo) ? (value.equalsIgnoreCase(vals[i]) ? 1f : 0f) : editSimilarity(value, vals[i]);
      if (score <= 0) continue;
      Float b = best.get(cats[i]);
      if (b == null || score > b) best.put(cats[i], score);
    }
    for (Map.Entry<String, Float> e : best.entrySet()) out.add(new FieldClassification.Match(e.getKey(), e.getValue()));
    return out;
  }
  static float editSimilarity(String a, String b) {
    a = a.toLowerCase(java.util.Locale.ROOT); b = b.toLowerCase(java.util.Locale.ROOT);
    int n = a.length(), m = b.length();
    if (n == 0 && m == 0) return 1;
    int[] prev = new int[m + 1], cur = new int[m + 1];
    for (int j = 0; j <= m; j++) prev[j] = j;
    for (int i = 1; i <= n; i++) {
      cur[0] = i;
      for (int j = 1; j <= m; j++) cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1));
      int[] t = prev; prev = cur; cur = t;
    }
    return 1f - (float) prev[m] / Math.max(n, m);
  }

  /** as SaveUi's title: what is saved, and to which service */
  static CharSequence saveTitle(int type, CharSequence service) {
    ArrayList<String> types = new ArrayList<>();
    if ((type & SaveInfo.SAVE_DATA_TYPE_PASSWORD) != 0) types.add("password");
    if ((type & SaveInfo.SAVE_DATA_TYPE_ADDRESS) != 0) types.add("address");
    if ((type & SaveInfo.SAVE_DATA_TYPE_CREDIT_CARD) != 0) types.add("card");
    if ((type & SaveInfo.SAVE_DATA_TYPE_DEBIT_CARD) != 0) types.add("debit card");
    if ((type & SaveInfo.SAVE_DATA_TYPE_PAYMENT_CARD) != 0) types.add("payment card");
    if ((type & SaveInfo.SAVE_DATA_TYPE_GENERIC_CARD) != 0) types.add("card");
    if ((type & SaveInfo.SAVE_DATA_TYPE_USERNAME) != 0) types.add("username");
    if ((type & SaveInfo.SAVE_DATA_TYPE_EMAIL_ADDRESS) != 0) types.add("email address");
    switch (types.size()) {
      case 1: return "Save " + types.get(0) + " to " + service + "?";
      case 2: return "Save " + types.get(0) + " and " + types.get(1) + " to " + service + "?";
      case 3: return "Save " + types.get(0) + ", " + types.get(1) + ", and " + types.get(2) + " to " + service + "?";
      default: return "Save to " + service + "?";
    }
  }

  static void showSaveUi(final Session s, final SaveInfo info, final Map<AutofillId, AutofillValue> now, ValueFinder finder) {
    Context base = ctx();
    final Context dc = dialogContext(base);
    final boolean[] answered = {false};
    android.app.AlertDialog.Builder b = new android.app.AlertDialog.Builder(dc).setTitle(saveTitle(info.getType(), serviceLabel()));
    View custom = null;
    if (info.getCustomDescription() != null) {
      try { custom = a2w$customDescription(info.getCustomDescription(), dc, finder); } catch (Throwable t) { Log.w(TAG, "Unable to show the custom description", t); }
    }
    if (custom != null) b.setView(custom); else if (info.getDescription() != null) b.setMessage(info.getDescription());
    boolean cont = info.getPositiveActionStyle() == SaveInfo.POSITIVE_BUTTON_STYLE_CONTINUE;
    boolean never = info.getNegativeActionStyle() == SaveInfo.NEGATIVE_BUTTON_STYLE_REJECT;
    final IntentSender negative = info.getNegativeActionListener();
    b.setPositiveButton(cont ? "Continue" : "Save", (d, w) -> {
      if (answered[0]) return;
      answered[0] = true;
      save(s, info, now);
    });
    b.setNegativeButton(never ? "Never" : "Not now", (d, w) -> {
      if (answered[0]) return;
      answered[0] = true;
      if (negative != null) { try { negative.sendIntent(base, 0, null, null, null); } catch (IntentSender.SendIntentException e) { Log.w(TAG, "Unable to send the negative action", e); } }
    });
    b.setOnCancelListener(d -> answered[0] = true);
    b.show();
    addEvent(s, FillEventHistory.Event.TYPE_SAVE_SHOWN, null);
  }
  /** a custom description: its template with the transformations applied to the values */
  static View a2w$customDescription(android.service.autofill.CustomDescription cd, Context c, ValueFinder finder) throws Exception {
    RemoteViews template = cd.getPresentation();
    if (template == null) return null;
    if (cd.getTransformations() != null) android.service.autofill.InternalTransformation.batchApply(finder, template, cd.getTransformations());
    return template.apply(c, null);
  }

  static void save(final Session s, SaveInfo info, Map<AutofillId, AutofillValue> now) {
    // the contexts' structures carry the values the user ends with
    for (FillContext fc : s.contexts) {
      AssistStructure st = fc.getStructure();
      for (int w = 0; w < st.getWindowNodeCount(); w++) update(st.getWindowNodeAt(w).getRootViewNode(), now, info);
    }
    final SaveRequest request = new SaveRequest(new ArrayList<>(s.contexts), s.clientState, s.selectedDatasetIds.isEmpty() ? null : new ArrayList<>(s.selectedDatasetIds));
    savesInFlight++;
    final SaveCallback.A2wReceiver receiver = new SaveCallback.A2wReceiver() {
      public void onSuccess(IntentSender sender) {
        main().post(() -> {
          savesInFlight--;
          if (sender != null) {
            try { sender.sendIntent(ctx(), 0, null, null, null); } catch (IntentSender.SendIntentException e) { Log.w(TAG, "Unable to send the save's intent", e); }
          }
          unbindIfIdle();
        });
      }
      public void onFailure(CharSequence message) {
        main().post(() -> {
          savesInFlight--;
          if (message != null && message.length() > 0) android.widget.Toast.makeText(ctx(), message, android.widget.Toast.LENGTH_LONG).show();
          unbindIfIdle();
        });
      }
    };
    withService(svc -> svc.onSaveRequest(request, new SaveCallback(receiver)));
  }
  /** the structure's node for each saved field gets its value now (sanitized as the save info says) */
  private static void update(AssistStructure.ViewNode n, Map<AutofillId, AutofillValue> now, SaveInfo info) {
    if (n == null) return;
    AutofillId id = n.getAutofillId();
    if (id != null && now.containsKey(id)) {
      AutofillValue v = now.get(id);
      if (info.getSanitizerKeys() != null) {
        for (int i = 0; i < info.getSanitizerKeys().length; i++) {
          if (contains(info.getSanitizerValues()[i], id)) { try { v = info.getSanitizerKeys()[i].sanitize(v); } catch (Throwable t) { Log.w(TAG, "sanitizer failed", t); } }
        }
      }
      n.updateAutofillValue(v);
    }
    for (int i = 0; i < n.getChildCount(); i++) update(n.getChildAt(i), now, info);
  }

  // ---------------------------------------------------------------- history and callbacks

  static void addEvent(Session s, int type, String datasetId) {
    if (history == null) history = new FillEventHistory(s.id, s.clientState);
    history.addEvent(new FillEventHistory.Event(type, datasetId, s.clientState, null, null, null, null, null, null, null, null));
  }
  public static FillEventHistory fillEventHistory(AutofillService service) {
    Bound b = bound;
    if (b == null || b.service != service) return history;
    return history;
  }
  static void event(View v, int event) {
    if (v == null) return;
    for (AutofillManager.AutofillCallback cb : new ArrayList<>(callbacks)) {
      try { cb.onAutofillEvent(v, event); } catch (Throwable t) { Host.uncaught(t); }
    }
  }
}
