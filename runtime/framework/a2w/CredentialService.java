package a2w;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.app.slice.Slice;
import android.app.slice.SliceItem;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.content.ServiceConnection;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.content.pm.SigningInfo;
import android.credentials.ClearCredentialStateException;
import android.credentials.ClearCredentialStateRequest;
import android.credentials.CreateCredentialException;
import android.credentials.CreateCredentialRequest;
import android.credentials.CreateCredentialResponse;
import android.credentials.Credential;
import android.credentials.CredentialOption;
import android.credentials.GetCredentialException;
import android.credentials.GetCredentialRequest;
import android.credentials.GetCredentialResponse;
import android.credentials.IClearCredentialStateCallback;
import android.credentials.ICreateCredentialCallback;
import android.credentials.IGetCredentialCallback;
import android.credentials.IPrepareGetCredentialCallback;
import android.credentials.PrepareGetCredentialResponseInternal;
import android.credentials.RegisterCredentialDescriptionRequest;
import android.credentials.UnregisterCredentialDescriptionRequest;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.ICancellationSignal;
import android.os.Looper;
import android.os.RemoteException;
import android.service.credentials.Action;
import android.service.credentials.BeginCreateCredentialRequest;
import android.service.credentials.BeginCreateCredentialResponse;
import android.service.credentials.BeginGetCredentialOption;
import android.service.credentials.BeginGetCredentialRequest;
import android.service.credentials.BeginGetCredentialResponse;
import android.service.credentials.CallingAppInfo;
import android.service.credentials.CreateEntry;
import android.service.credentials.CredentialEntry;
import android.service.credentials.CredentialProviderService;
import android.service.credentials.IBeginCreateCredentialCallback;
import android.service.credentials.IBeginGetCredentialCallback;
import android.service.credentials.ICredentialProviderService;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/**
 * The runtime's credential manager service (CredentialManagerService with the CredentialSelector app's UI): requests go
 * to the credential providers, the app's {@link CredentialProviderService}s that declare the type among their
 * capabilities (the android.credentials.provider metadata) and the browser, which is the system provider: passkeys
 * through WebAuthn (androidx.credentials' public key requests, whose JSON the browser takes and gives back) and, where
 * it has one, the browser's password manager (PasswordCredential). The providers' entries are offered in a selector;
 * a provider's entry starts its PendingIntent for a result (the request in the fill-in intent, the response or
 * exception in the result, as CredentialProviderService's extras say), the browser's runs the ceremony. With only the
 * browser to ask, its own UI is the selector. The client reaches the selector through a PendingIntent, as from the
 * system service: its activity (or the one on top) is the one the providers' activities return to.
 */
public final class CredentialService {
  private static final String TAG = "CredentialManager";
  private static CredentialService sInstance;

  public static synchronized CredentialService get() {
    if (sInstance == null) sInstance = new CredentialService();
    return sInstance;
  }
  private CredentialService() {}

  // androidx.credentials' types and bundle keys
  static final String TYPE_PUBLIC_KEY = "androidx.credentials.TYPE_PUBLIC_KEY_CREDENTIAL";
  static final String KEY_REQUEST_JSON = "androidx.credentials.BUNDLE_KEY_REQUEST_JSON";
  static final String KEY_AUTHENTICATION_RESPONSE_JSON = "androidx.credentials.BUNDLE_KEY_AUTHENTICATION_RESPONSE_JSON";
  static final String KEY_REGISTRATION_RESPONSE_JSON = "androidx.credentials.BUNDLE_KEY_REGISTRATION_RESPONSE_JSON";
  static final String KEY_ID = "androidx.credentials.BUNDLE_KEY_ID";
  static final String KEY_PASSWORD = "androidx.credentials.BUNDLE_KEY_PASSWORD";
  static final String GET_DOM_EXCEPTION = "androidx.credentials.TYPE_GET_PUBLIC_KEY_CREDENTIAL_DOM_EXCEPTION/";
  static final String CREATE_DOM_EXCEPTION = "androidx.credentials.TYPE_CREATE_PUBLIC_KEY_CREDENTIAL_DOM_EXCEPTION/";

  private final Handler mMain = new Handler(Looper.getMainLooper());

  // ------------------------------------------------------------------ the browser

  @JSBody(script = "return !!(globalThis.HW && HW.credPasskeys && HW.credPasskeys());")
  private static native boolean passkeys();
  @JSBody(script = "return !!(globalThis.HW && HW.credPasswords && HW.credPasswords());")
  private static native boolean passwords();
  @JSFunctor interface Done extends JSObject { void call(int code, String result); }
  @JSBody(params = {"id", "kind", "json", "cb"}, script = "HW.credGet(id, kind, json, cb);")
  private static native void browserGet(int id, String kind, String json, Done cb);
  @JSBody(params = {"id", "kind", "json", "cb"}, script = "HW.credCreate(id, kind, json, cb);")
  private static native void browserCreate(int id, String kind, String json, Done cb);
  @JSBody(params = {"id"}, script = "HW.credAbort(id);")
  private static native void browserAbort(int id);
  @JSBody(script = "HW.credPreventSilent();")
  private static native void browserPreventSilentAccess();
  /** hw.js's answers */
  private static final int OK = 0, NOT_ALLOWED = 1, ABORTED = 2, INVALID_STATE = 3, SECURITY = 4, NONE = 6;
  private static int sNextBrowser = 1;

  private static boolean browserSupports(String type) {
    try {
      if (TYPE_PUBLIC_KEY.equals(type)) return passkeys();
      if (Credential.TYPE_PASSWORD_CREDENTIAL.equals(type)) return passwords();
    } catch (Throwable t) { }
    return false;
  }

  // ------------------------------------------------------------------ the providers

  static final class Provider {
    ComponentName component;
    CharSequence label;
    final Set<String> capabilities = new HashSet<>();
  }

  /** the app's credential provider services (their capabilities from the android.credentials.provider metadata) */
  static List<Provider> providers() {
    List<Provider> out = new ArrayList<>();
    Context c = app();
    if (c == null) return out;
    PackageManager pm = c.getPackageManager();
    List<ResolveInfo> ris = pm.queryIntentServices(new Intent(CredentialProviderService.SERVICE_INTERFACE), PackageManager.GET_META_DATA);
    for (ResolveInfo ri : ris) {
      ServiceInfo si = ri.serviceInfo;
      if (si == null) continue;
      Provider p = new Provider();
      p.component = new ComponentName(si.packageName, si.name);
      p.label = si.loadLabel(pm);
      try (android.content.res.XmlResourceParser x = si.loadXmlMetaData(pm, CredentialProviderService.SERVICE_META_DATA)) {
        if (x != null) {
          int ev;
          while ((ev = x.next()) != org.xmlpull.v1.XmlPullParser.END_DOCUMENT) {
            if (ev == org.xmlpull.v1.XmlPullParser.START_TAG && "capability".equals(x.getName())) {
              String name = x.getAttributeValue(null, "name");
              if (name != null) p.capabilities.add(name);
            }
          }
        }
      } catch (Exception e) {
        Host.log(5, "W/" + TAG + ": " + p.component.flattenToShortString() + " metadata: " + e);
      }
      out.add(p);
    }
    return out;
  }

  private static Context app() { return android.app.ActivityThread.currentApplication(); }

  private static CallingAppInfo callingAppInfo(String pkg, String origin) {
    SigningInfo si = null;
    try {
      PackageInfo pi = app().getPackageManager().getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES);
      si = pi.signingInfo;
    } catch (Exception e) { }
    return new CallingAppInfo(pkg, si != null ? si : new SigningInfo(), origin);
  }

  /** a provider's service, bound for a session (unbound when it ends) */
  private interface Bound { void connected(ICredentialProviderService service); }
  private void bind(Session s, Provider p, Bound then) {
    Context c = app();
    ServiceConnection conn = new ServiceConnection() {
      boolean called;
      @Override public void onServiceConnected(ComponentName name, IBinder binder) {
        if (called) return;
        called = true;
        then.connected(ICredentialProviderService.Stub.asInterface(binder));
      }
      @Override public void onServiceDisconnected(ComponentName name) { }
    };
    try {
      if (c.bindService(new Intent(CredentialProviderService.SERVICE_INTERFACE).setComponent(p.component), conn, Context.BIND_AUTO_CREATE)) {
        s.connections.add(conn);
      } else {
        then.connected(null);
      }
    } catch (Throwable t) {
      Host.log(5, "W/" + TAG + ": binding " + p.component.flattenToShortString() + ": " + t);
      then.connected(null);
    }
  }

  // ------------------------------------------------------------------ sessions

  private static final String ACTION_SELECTOR = "a2w.credentials.action.SELECTOR";
  private static final String EXTRA_SESSION = "a2w.credentials.extra.SESSION";
  private static final long QUERY_TIMEOUT_MS = 3000;
  private final HashMap<Integer, Session> mSessions = new HashMap<>();
  private int mNextSession = 1;

  /** an entry in the selector */
  static final class Entry {
    static final int CREDENTIAL = 0, ACTION = 1, AUTHENTICATION = 2, CREATE = 3, BROWSER = 4;
    int kind;
    Provider provider;   // null: the browser
    String type;
    CharSequence title, subtitle;
    PendingIntent pendingIntent;
    List<CredentialOption> options;   // a get entry's options (its provider's request)
  }

  abstract class Session {
    final int id = mNextSession++;
    final String pkg;
    final List<Entry> entries = new ArrayList<>();
    final List<ServiceConnection> connections = new ArrayList<>();
    int pending;
    boolean done, queried;
    int browserRun;
    AlertDialog dialog;
    Session(String pkg) { this.pkg = pkg; mSessions.put(id, this); }
    abstract void error(String type, String message);
    abstract void queriedAll();
    abstract void picked(Activity from, Entry e);
    abstract void result(Entry e, int resultCode, Intent data);
    abstract CharSequence selectorTitle();
    final void answered() {
      if (--pending == 0 && !queried && !done) {
        queried = true;
        queriedAll();
      }
    }
    final void finish() {
      if (done) return;
      done = true;
      mSessions.remove(id);
      if (browserRun != 0) { try { browserAbort(browserRun); } catch (Throwable t) { } browserRun = 0; }
      if (dialog != null) { try { dialog.dismiss(); } catch (Throwable t) { } dialog = null; }
      Context c = app();
      for (ServiceConnection conn : connections) { try { c.unbindService(conn); } catch (Throwable t) { } }
      connections.clear();
    }
    final void cancel() {
      if (done) return;
      finish();
    }
    final ICancellationSignal signal() {
      return new ICancellationSignal.Stub() {
        @Override public void cancel() { mMain.post(Session.this::cancel); }
      };
    }
    /** the selector, reached through a PendingIntent the client starts */
    final PendingIntent selectorIntent() {
      Intent i = new Intent(ACTION_SELECTOR).putExtra(EXTRA_SESSION, id);
      return PendingIntent.getActivity(app(), id, i, PendingIntent.FLAG_IMMUTABLE);
    }
    final void timeout() {
      mMain.postDelayed(() -> {
        if (!queried && !done) {
          queried = true;
          queriedAll();
        }
      }, QUERY_TIMEOUT_MS);
    }
    final void browserEntry(String type, CharSequence title, CharSequence subtitle, List<CredentialOption> options) {
      Entry e = new Entry();
      e.kind = Entry.BROWSER;
      e.type = type;
      e.title = title;
      e.subtitle = subtitle;
      e.options = options;
      entries.add(e);
    }
    final boolean onlyBrowser() {
      if (entries.size() != 1) return false;
      return entries.get(0).kind == Entry.BROWSER;
    }
  }

  // ------------------------------------------------------------------ getting a credential

  final class GetSession extends Session {
    final GetCredentialRequest request;
    final IGetCredentialCallback callback;
    IPrepareGetCredentialCallback prepare;
    GetSession(GetCredentialRequest request, IGetCredentialCallback callback, String pkg) {
      super(pkg);
      this.request = request;
      this.callback = callback;
    }
    @Override CharSequence selectorTitle() { return "Choose a saved sign-in for " + appLabel(); }
    @Override void error(String type, String message) {
      if (done) return;
      finish();
      try { callback.onError(type, message); } catch (RemoteException e) { }
    }
    void respond(GetCredentialResponse r) {
      if (done) return;
      finish();
      try { callback.onResponse(r); } catch (RemoteException e) { }
    }
    void start() {
      List<CredentialOption> options = request.getCredentialOptions();
      pending = 1;
      for (Provider p : providers()) {
        final List<CredentialOption> mine = new ArrayList<>();
        for (CredentialOption o : options) {
          if (o.isSystemProviderRequired() || !p.capabilities.contains(o.getType())) continue;
          if (!o.getAllowedProviders().isEmpty() && !o.getAllowedProviders().contains(p.component)) continue;
          mine.add(o);
        }
        if (mine.isEmpty()) continue;
        pending++;
        final Provider provider = p;
        bind(this, p, service -> query(provider, service, mine));
      }
      // the browser, the system provider: an entry per type it can answer
      for (CredentialOption o : options) {
        if (!browserSupports(o.getType())) continue;
        boolean seen = false;
        for (Entry e : entries) seen |= e.kind == Entry.BROWSER && e.type.equals(o.getType());
        if (seen) continue;
        List<CredentialOption> same = new ArrayList<>();
        for (CredentialOption x : options) if (x.getType().equals(o.getType())) same.add(x);
        if (TYPE_PUBLIC_KEY.equals(o.getType())) browserEntry(o.getType(), "Passkey", "Saved in this browser", same);
        else browserEntry(o.getType(), "Saved password", "From this browser", same);
      }
      timeout();
      answered();
    }
    private void query(Provider p, ICredentialProviderService service, List<CredentialOption> mine) {
      if (service == null || done) { answered(); return; }
      BeginGetCredentialRequest.Builder b = new BeginGetCredentialRequest.Builder();
      if (request.alwaysSendAppInfoToProvider()) b.setCallingAppInfo(callingAppInfo(pkg, request.getOrigin()));
      final List<String> ids = new ArrayList<>();
      for (CredentialOption o : mine) {
        String optionId = String.valueOf(ids.size());
        ids.add(optionId);
        b.addBeginGetCredentialOption(new BeginGetCredentialOption(optionId, o.getType(), o.getCandidateQueryData()));
      }
      final boolean[] once = {false};
      try {
        service.onBeginGetCredential(b.build(), new IBeginGetCredentialCallback.Stub() {
          @Override public void onSuccess(BeginGetCredentialResponse r) {
            mMain.post(() -> {
              if (once[0]) return;
              once[0] = true;
              if (!queried && !done) add(p, r, mine);
              answered();
            });
          }
          @Override public void onFailure(String errorType, CharSequence message) {
            mMain.post(() -> {
              if (once[0]) return;
              once[0] = true;
              Host.log(4, "I/" + TAG + ": " + p.component.flattenToShortString() + ": " + errorType + " " + message);
              answered();
            });
          }
          @Override public void onCancellable(ICancellationSignal cancellation) { }
        });
      } catch (Throwable t) {
        Host.log(5, "W/" + TAG + ": " + p.component.flattenToShortString() + ": " + t);
        answered();
      }
    }
    private void add(Provider p, BeginGetCredentialResponse r, List<CredentialOption> mine) {
      for (CredentialEntry ce : r.getCredentialEntries()) {
        Entry e = fromSlice(ce.getSlice(), Entry.CREDENTIAL, p);
        if (e == null) continue;
        e.type = ce.getType();
        e.options = new ArrayList<>();
        try { e.options.add(mine.get(Integer.parseInt(ce.getBeginGetCredentialOptionId()))); } catch (RuntimeException x) { e.options.addAll(mine); }
        entries.add(e);
      }
      for (Action a : r.getAuthenticationActions()) {
        Entry e = fromSlice(a.getSlice(), Entry.AUTHENTICATION, p);
        if (e == null) continue;
        if (TextUtils.isEmpty(e.subtitle)) e.subtitle = "Unlock " + p.label;
        e.options = mine;
        entries.add(e);
      }
      for (Action a : r.getActions()) {
        Entry e = fromSlice(a.getSlice(), Entry.ACTION, p);
        if (e == null) continue;
        e.options = mine;
        entries.add(e);
      }
    }
    @Override void queriedAll() {
      if (prepare != null) {
        Set<String> types = new HashSet<>();
        boolean auth = false;
        for (Entry e : entries) {
          if (e.kind == Entry.CREDENTIAL || e.kind == Entry.BROWSER) types.add(e.type);
          auth |= e.kind == Entry.AUTHENTICATION;
        }
        PrepareGetCredentialResponseInternal r = new PrepareGetCredentialResponseInternal(true, types, auth, false,
            entries.isEmpty() ? null : selectorIntent());
        IPrepareGetCredentialCallback p = prepare;
        prepare = null;
        if (entries.isEmpty()) finish();
        try { p.onResponse(r); } catch (RemoteException e) { }
        return;
      }
      if (entries.isEmpty()) {
        error(GetCredentialException.TYPE_NO_CREDENTIAL, "No credentials available");
      } else if (onlyBrowser()) {
        picked(null, entries.get(0));
      } else {
        try { callback.onPendingIntent(selectorIntent()); } catch (RemoteException e) { }
      }
    }
    @Override void picked(Activity from, Entry e) {
      if (e.kind == Entry.BROWSER) {
        browser(e);
        return;
      }
      Intent fill = new Intent();
      if (e.kind == Entry.AUTHENTICATION) {
        BeginGetCredentialRequest.Builder b = new BeginGetCredentialRequest.Builder();
        for (int i = 0; i < e.options.size(); i++) {
          b.addBeginGetCredentialOption(new BeginGetCredentialOption(String.valueOf(i), e.options.get(i).getType(), e.options.get(i).getCandidateQueryData()));
        }
        fill.putExtra(CredentialProviderService.EXTRA_BEGIN_GET_CREDENTIAL_REQUEST, b.build());
      } else {
        fill.putExtra(CredentialProviderService.EXTRA_GET_CREDENTIAL_REQUEST,
            new android.service.credentials.GetCredentialRequest(callingAppInfo(pkg, request.getOrigin()), e.options));
      }
      launch(this, from, e, fill);
    }
    @Override void result(Entry e, int resultCode, Intent data) {
      if (done) return;
      if (data != null) {
        Object ex = data.getSerializableExtra(CredentialProviderService.EXTRA_GET_CREDENTIAL_EXCEPTION);
        if (ex instanceof GetCredentialException) {
          GetCredentialException g = (GetCredentialException) ex;
          error(g.getType(), g.getMessage());
          return;
        }
        GetCredentialResponse r = data.getParcelableExtra(CredentialProviderService.EXTRA_GET_CREDENTIAL_RESPONSE, GetCredentialResponse.class);
        if (r != null && resultCode == Activity.RESULT_OK) { respond(r); return; }
        BeginGetCredentialResponse more = data.getParcelableExtra(CredentialProviderService.EXTRA_BEGIN_GET_CREDENTIAL_RESPONSE, BeginGetCredentialResponse.class);
        if (more != null && e.kind == Entry.AUTHENTICATION && resultCode == Activity.RESULT_OK) {
          // the provider unlocked: its entries replace the authentication action
          entries.remove(e);
          add(e.provider, more, e.options);
        }
      }
      // back to the selector (the user left the provider's screen)
      if (entries.isEmpty()) error(GetCredentialException.TYPE_NO_CREDENTIAL, "No credentials available");
      else showSelector(this, null);
    }
    private void browser(Entry e) {
      final int run = sNextBrowser++;
      browserRun = run;
      String json = null;
      if (TYPE_PUBLIC_KEY.equals(e.type)) {
        for (CredentialOption o : e.options) {
          json = o.getCredentialRetrievalData().getString(KEY_REQUEST_JSON);
          if (json != null) break;
        }
        if (json == null) { error(GetCredentialException.TYPE_UNKNOWN, "The request has no JSON"); return; }
      }
      final String kind = TYPE_PUBLIC_KEY.equals(e.type) ? "publicKey" : "password";
      try {
        browserGet(run, kind, json, (code, result) -> mMain.post(() -> browserDone(e, run, code, result)));
      } catch (Throwable t) {
        error(GetCredentialException.TYPE_UNKNOWN, String.valueOf(t));
      }
    }
    private void browserDone(Entry e, int run, int code, String result) {
      if (done || browserRun != run) return;
      browserRun = 0;
      Bundle b = new Bundle();
      switch (code) {
        case OK:
          if (TYPE_PUBLIC_KEY.equals(e.type)) {
            b.putString(KEY_AUTHENTICATION_RESPONSE_JSON, result);
          } else {
            int nl = result.indexOf('\n');
            b.putString(KEY_ID, result.substring(0, nl));
            b.putString(KEY_PASSWORD, result.substring(nl + 1));
          }
          respond(new GetCredentialResponse(new Credential(e.type, b)));
          break;
        case NOT_ALLOWED: error(GetCredentialException.TYPE_USER_CANCELED, "The user canceled the operation"); break;
        case ABORTED: break;
        case NONE: error(GetCredentialException.TYPE_NO_CREDENTIAL, "No credentials available"); break;
        case SECURITY: error(GET_DOM_EXCEPTION + "androidx.credentials.TYPE_SECURITY_ERROR", result); break;
        default: error(GetCredentialException.TYPE_UNKNOWN, result);
      }
    }
  }

  public ICancellationSignal executeGetCredential(GetCredentialRequest request, IGetCredentialCallback callback, String pkg) throws RemoteException {
    final GetSession s = new GetSession(request, callback, pkg);
    mMain.post(s::start);
    return s.signal();
  }

  public ICancellationSignal executePrepareGetCredential(GetCredentialRequest request, IPrepareGetCredentialCallback prepare,
      IGetCredentialCallback callback, String pkg) throws RemoteException {
    final GetSession s = new GetSession(request, callback, pkg);
    s.prepare = prepare;
    mMain.post(s::start);
    return s.signal();
  }

  // ------------------------------------------------------------------ creating a credential

  final class CreateSession extends Session {
    final CreateCredentialRequest request;
    final ICreateCredentialCallback callback;
    CreateSession(CreateCredentialRequest request, ICreateCredentialCallback callback, String pkg) {
      super(pkg);
      this.request = request;
      this.callback = callback;
    }
    @Override CharSequence selectorTitle() {
      if (TYPE_PUBLIC_KEY.equals(request.getType())) return "Create passkey for " + appLabel() + "?";
      if (Credential.TYPE_PASSWORD_CREDENTIAL.equals(request.getType())) return "Save password for " + appLabel() + "?";
      return "Save sign-in info for " + appLabel() + "?";
    }
    @Override void error(String type, String message) {
      if (done) return;
      finish();
      try { callback.onError(type, message); } catch (RemoteException e) { }
    }
    void respond(CreateCredentialResponse r) {
      if (done) return;
      finish();
      try { callback.onResponse(r); } catch (RemoteException e) { }
    }
    void start() {
      String type = request.getType();
      pending = 1;
      if (!request.isSystemProviderRequired()) {
        for (Provider p : providers()) {
          if (!p.capabilities.contains(type)) continue;
          pending++;
          final Provider provider = p;
          bind(this, p, service -> query(provider, service));
        }
      }
      if (browserSupports(type)) {
        if (TYPE_PUBLIC_KEY.equals(type)) browserEntry(type, "This browser", "Save a passkey here", null);
        else browserEntry(type, "This browser", "Save the password here", null);
      }
      timeout();
      answered();
    }
    private void query(Provider p, ICredentialProviderService service) {
      if (service == null || done) { answered(); return; }
      BeginCreateCredentialRequest r = new BeginCreateCredentialRequest(request.getType(), request.getCandidateQueryData(),
          request.alwaysSendAppInfoToProvider() ? callingAppInfo(pkg, request.getOrigin()) : null);
      final boolean[] once = {false};
      try {
        service.onBeginCreateCredential(r, new IBeginCreateCredentialCallback.Stub() {
          @Override public void onSuccess(BeginCreateCredentialResponse resp) {
            mMain.post(() -> {
              if (once[0]) return;
              once[0] = true;
              if (!queried && !done) {
                for (CreateEntry ce : resp.getCreateEntries()) {
                  Entry e = fromSlice(ce.getSlice(), Entry.CREATE, p);
                  if (e == null) continue;
                  e.type = request.getType();
                  entries.add(e);
                }
              }
              answered();
            });
          }
          @Override public void onFailure(String errorType, CharSequence message) {
            mMain.post(() -> {
              if (once[0]) return;
              once[0] = true;
              answered();
            });
          }
          @Override public void onCancellable(ICancellationSignal cancellation) { }
        });
      } catch (Throwable t) {
        answered();
      }
    }
    @Override void queriedAll() {
      if (entries.isEmpty()) error(CreateCredentialException.TYPE_NO_CREATE_OPTIONS, "No create options available");
      else if (onlyBrowser()) picked(null, entries.get(0));
      else { try { callback.onPendingIntent(selectorIntent()); } catch (RemoteException e) { } }
    }
    @Override void picked(Activity from, Entry e) {
      if (e.kind == Entry.BROWSER) {
        browser(e);
        return;
      }
      Intent fill = new Intent();
      fill.putExtra(CredentialProviderService.EXTRA_CREATE_CREDENTIAL_REQUEST,
          new android.service.credentials.CreateCredentialRequest(callingAppInfo(pkg, request.getOrigin()), request.getType(), request.getCredentialData()));
      launch(this, from, e, fill);
    }
    @Override void result(Entry e, int resultCode, Intent data) {
      if (done) return;
      if (data != null) {
        Object ex = data.getSerializableExtra(CredentialProviderService.EXTRA_CREATE_CREDENTIAL_EXCEPTION);
        if (ex instanceof CreateCredentialException) {
          CreateCredentialException c = (CreateCredentialException) ex;
          error(c.getType(), c.getMessage());
          return;
        }
        CreateCredentialResponse r = data.getParcelableExtra(CredentialProviderService.EXTRA_CREATE_CREDENTIAL_RESPONSE, CreateCredentialResponse.class);
        if (r != null && resultCode == Activity.RESULT_OK) { respond(r); return; }
      }
      showSelector(this, null);
    }
    private void browser(Entry e) {
      final int run = sNextBrowser++;
      browserRun = run;
      Bundle data = request.getCredentialData();
      String arg;
      String kind;
      if (TYPE_PUBLIC_KEY.equals(e.type)) {
        kind = "publicKey";
        arg = data.getString(KEY_REQUEST_JSON);
        if (arg == null) { error(CreateCredentialException.TYPE_UNKNOWN, "The request has no JSON"); return; }
      } else {
        kind = "password";
        String id = data.getString(KEY_ID), pw = data.getString(KEY_PASSWORD);
        if (id == null || pw == null) { error(CreateCredentialException.TYPE_UNKNOWN, "The request has no ID or password"); return; }
        arg = id + "\n" + pw;
      }
      try {
        browserCreate(run, kind, arg, (code, result) -> mMain.post(() -> browserDone(e, run, code, result)));
      } catch (Throwable t) {
        error(CreateCredentialException.TYPE_UNKNOWN, String.valueOf(t));
      }
    }
    private void browserDone(Entry e, int run, int code, String result) {
      if (done || browserRun != run) return;
      browserRun = 0;
      switch (code) {
        case OK: {
          Bundle b = new Bundle();
          if (TYPE_PUBLIC_KEY.equals(e.type)) b.putString(KEY_REGISTRATION_RESPONSE_JSON, result);
          respond(new CreateCredentialResponse(b));
          break;
        }
        case NOT_ALLOWED: error(CreateCredentialException.TYPE_USER_CANCELED, "The user canceled the operation"); break;
        case ABORTED: break;
        case INVALID_STATE: error(CREATE_DOM_EXCEPTION + "androidx.credentials.TYPE_INVALID_STATE_ERROR", result); break;
        case SECURITY: error(CREATE_DOM_EXCEPTION + "androidx.credentials.TYPE_SECURITY_ERROR", result); break;
        default: error(CreateCredentialException.TYPE_UNKNOWN, result);
      }
    }
  }

  public ICancellationSignal executeCreateCredential(CreateCredentialRequest request, ICreateCredentialCallback callback, String pkg) throws RemoteException {
    final CreateSession s = new CreateSession(request, callback, pkg);
    mMain.post(s::start);
    return s.signal();
  }

  // ------------------------------------------------------------------ clearing the state

  public ICancellationSignal clearCredentialState(ClearCredentialStateRequest request, IClearCredentialStateCallback callback, String pkg) throws RemoteException {
    final Session s = new Session(pkg) {
      @Override void error(String type, String message) { }
      @Override void queriedAll() {
        finish();
        try { callback.onSuccess(); } catch (RemoteException e) { }
      }
      @Override void picked(Activity from, Entry e) { }
      @Override void result(Entry e, int resultCode, Intent data) { }
      @Override CharSequence selectorTitle() { return null; }
    };
    mMain.post(() -> {
      try { browserPreventSilentAccess(); } catch (Throwable t) { }
      s.pending = 1;
      for (Provider p : providers()) {
        s.pending++;
        bind(s, p, service -> {
          if (service == null || s.done) { s.answered(); return; }
          try {
            service.onClearCredentialState(new android.service.credentials.ClearCredentialStateRequest(callingAppInfo(pkg, null), request.getData()),
                new android.service.credentials.IClearCredentialStateCallback.Stub() {
                  @Override public void onSuccess() { mMain.post(s::answered); }
                  @Override public void onFailure(String errorType, CharSequence message) { mMain.post(s::answered); }
                  @Override public void onCancellable(ICancellationSignal cancellation) { }
                });
          } catch (Throwable t) {
            s.answered();
          }
        });
      }
      s.timeout();
      s.answered();
    });
    return s.signal();
  }

  // ------------------------------------------------------------------ the rest of the service

  public boolean isEnabledCredentialProviderService(ComponentName component, String pkg) throws RemoteException {
    for (Provider p : providers()) if (p.component.equals(component)) return true;
    return false;
  }

  public boolean isServiceEnabled() throws RemoteException { return true; }

  /** the credential description registry (its API is off, as DeviceConfig's flag leaves it: the manager refuses first) */
  public void registerCredentialDescription(RegisterCredentialDescriptionRequest request, String pkg) throws RemoteException {
    throw new UnsupportedOperationException("This API is not currently supported.");
  }
  public void unregisterCredentialDescription(UnregisterCredentialDescriptionRequest request, String pkg) throws RemoteException {
    throw new UnsupportedOperationException("This API is not currently supported.");
  }

  // ------------------------------------------------------------------ the selector

  /** ActivityThread: the selector's PendingIntent, started by the client */
  public static boolean isSelectorRequest(Intent intent) { return ACTION_SELECTOR.equals(intent.getAction()); }

  public static void showSelector(Activity from, Intent intent) {
    CredentialService cs = get();
    Session s = cs.mSessions.get(intent.getIntExtra(EXTRA_SESSION, -1));
    if (s == null || s.done) return;
    cs.showSelector(s, from);
  }

  private Activity mFrom;

  private void showSelector(final Session s, Activity from) {
    if (from != null) mFrom = from;
    if (s.done) return;
    if (s.entries.size() == 1 && s.entries.get(0).kind == Entry.BROWSER) { s.picked(from, s.entries.get(0)); return; }
    Context app = app();
    Context c = new android.view.ContextThemeWrapper(app, Values.frameworkId("style/Theme.Material.Light.Dialog.Alert"));
    float dp = c.getResources().getDisplayMetrics().density;
    LinearLayout list = new LinearLayout(c);
    list.setOrientation(LinearLayout.VERTICAL);
    list.setPadding((int) (8 * dp), 0, (int) (8 * dp), 0);
    Provider last = null;
    boolean first = true;
    for (final Entry e : s.entries) {
      if (first || e.provider != last) {
        String group = e.provider == null ? "This browser" : String.valueOf(e.provider.label);
        TextView h = new TextView(c);
        h.setText(group);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        h.setTextColor(0xff5f6368);
        h.setPadding((int) (16 * dp), (int) (12 * dp), (int) (16 * dp), (int) (4 * dp));
        list.addView(h);
        last = e.provider;
        first = false;
      }
      LinearLayout row = new LinearLayout(c);
      row.setOrientation(LinearLayout.VERTICAL);
      row.setPadding((int) (16 * dp), (int) (10 * dp), (int) (16 * dp), (int) (10 * dp));
      TextView t = new TextView(c);
      t.setText(e.title);
      t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
      t.setTextColor(0xff1f1f1f);
      if (e.kind == Entry.ACTION || e.kind == Entry.AUTHENTICATION) t.setTypeface(Typeface.DEFAULT_BOLD);
      row.addView(t);
      if (!TextUtils.isEmpty(e.subtitle)) {
        TextView st = new TextView(c);
        st.setText(e.subtitle);
        st.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        st.setTextColor(0xff5f6368);
        row.addView(st);
      }
      row.setClickable(true);
      row.setFocusable(true);
      row.setOnClickListener(v -> {
        AlertDialog d = s.dialog;
        s.dialog = null;
        if (d != null) d.dismiss();
        s.picked(mFrom, e);
      });
      list.addView(row);
    }
    ScrollView scroll = new ScrollView(c);
    scroll.addView(list);
    AlertDialog d = new AlertDialog.Builder(c).setTitle(s.selectorTitle()).setView(scroll)
        .setNegativeButton("Cancel", (dd, w) -> userCanceled(s))
        .setOnCancelListener(dd -> userCanceled(s))
        .create();
    s.dialog = d;
    d.show();
  }

  private static void userCanceled(Session s) {
    if (s.done) return;
    s.dialog = null;
    s.error(s instanceof CreateSession ? CreateCredentialException.TYPE_USER_CANCELED : GetCredentialException.TYPE_USER_CANCELED,
        "User cancelled the selector");
  }

  // ------------------------------------------------------------------ the providers' activities

  private static final int REQUEST_BASE = 0x5c00_0000;
  private final HashMap<Integer, Object[]> mLaunched = new HashMap<>();
  private int mNextLaunch;

  private void launch(Session s, Activity from, Entry e, Intent fill) {
    Activity a = from != null ? from : mFrom != null && !mFrom.isFinishing() ? mFrom : ActivityThread.top();
    if (a == null || e.pendingIntent == null) {
      s.error(s instanceof CreateSession ? CreateCredentialException.TYPE_UNKNOWN : GetCredentialException.TYPE_UNKNOWN, "The entry cannot be started");
      return;
    }
    int code = REQUEST_BASE + (mNextLaunch++ & 0xffff);
    mLaunched.put(code, new Object[] {s, e});
    try {
      a.startIntentSenderForResult(e.pendingIntent.getIntentSender(), code, fill, 0, 0, 0);
    } catch (IntentSender.SendIntentException x) {
      mLaunched.remove(code);
      s.error(s instanceof CreateSession ? CreateCredentialException.TYPE_UNKNOWN : GetCredentialException.TYPE_UNKNOWN, "The entry cannot be started");
    }
  }

  /** Activity.dispatchActivityResult: a provider activity's result for an entry this started (consumed) */
  public static boolean onActivityResult(Activity a, int requestCode, int resultCode, Intent data) {
    if (sInstance == null) return false;
    Object[] o = sInstance.mLaunched.remove(requestCode);
    if (o == null) return false;
    sInstance.mFrom = a;
    ((Session) o[0]).result((Entry) o[1], resultCode, data);
    return true;
  }

  // ------------------------------------------------------------------ entries' slices

  /** an entry's title, subtitle and PendingIntent from its slice (androidx.credentials' hints, or its texts in order) */
  static Entry fromSlice(Slice slice, int kind, Provider p) {
    if (slice == null) return null;
    Entry e = new Entry();
    e.kind = kind;
    e.provider = p;
    List<CharSequence> texts = new ArrayList<>();
    collect(slice, e, texts);
    if (e.title == null && !texts.isEmpty()) e.title = texts.remove(0);
    if (e.subtitle == null && !texts.isEmpty()) e.subtitle = texts.get(0);
    if (e.title == null) e.title = p == null ? "" : p.label;
    return e;
  }

  private static void collect(Slice slice, Entry e, List<CharSequence> texts) {
    for (SliceItem item : slice.getItems()) {
      String f = item.getFormat();
      if (SliceItem.FORMAT_ACTION.equals(f)) {
        if (e.pendingIntent == null) e.pendingIntent = item.getAction();
      } else if (SliceItem.FORMAT_SLICE.equals(f)) {
        collect(item.getSlice(), e, texts);
      } else if (SliceItem.FORMAT_TEXT.equals(f) && item.getText() != null && item.getText().length() > 0) {
        String hints = String.join(" ", item.getHints());
        if (e.title == null && (hints.contains("USER_NAME") || hints.contains("ACCOUNT_NAME") || hints.contains("ACTION_TITLE") || hints.contains("TITLE"))) {
          e.title = item.getText();
        } else if (e.subtitle == null && (hints.contains("DISPLAY_NAME") || hints.contains("SUBTEXT") || hints.contains("SUBTITLE") || hints.contains("NOTE"))) {
          e.subtitle = item.getText();
        } else {
          texts.add(item.getText());
        }
      }
    }
  }

  private static CharSequence appLabel() {
    Context c = app();
    if (c == null) return "this app";
    return c.getApplicationInfo().loadLabel(c.getPackageManager());
  }
}
