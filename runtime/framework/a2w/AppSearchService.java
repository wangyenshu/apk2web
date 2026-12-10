package a2w;

import android.app.appsearch.AppSearchBatchResult;
import android.app.appsearch.AppSearchMigrationHelper;
import android.app.appsearch.AppSearchResult;
import android.app.appsearch.AppSearchSchema;
import android.app.appsearch.GenericDocument;
import android.app.appsearch.GetByDocumentIdRequest;
import android.app.appsearch.GetSchemaResponse;
import android.app.appsearch.InternalVisibilityConfig;
import android.app.appsearch.PackageIdentifier;
import android.app.appsearch.RemoveByDocumentIdRequest;
import android.app.appsearch.SchemaVisibilityConfig;
import android.app.appsearch.SearchResult;
import android.app.appsearch.SearchResultPage;
import android.app.appsearch.SearchSpec;
import android.app.appsearch.SetSchemaRequest;
import android.app.appsearch.SetSchemaResponse;
import android.app.appsearch.aidl.AppSearchBatchResultParcel;
import android.app.appsearch.aidl.AppSearchResultParcel;
import android.app.appsearch.aidl.ExecuteAppFunctionAidlRequest;
import android.app.appsearch.aidl.GetDocumentsAidlRequest;
import android.app.appsearch.aidl.GetNamespacesAidlRequest;
import android.app.appsearch.aidl.GetNextPageAidlRequest;
import android.app.appsearch.aidl.GetSchemaAidlRequest;
import android.app.appsearch.aidl.GetStorageInfoAidlRequest;
import android.app.appsearch.aidl.GlobalSearchAidlRequest;
import android.app.appsearch.aidl.IAppFunctionService;
import android.app.appsearch.aidl.IAppSearchBatchResultCallback;
import android.app.appsearch.aidl.IAppSearchManager;
import android.app.appsearch.aidl.IAppSearchObserverProxy;
import android.app.appsearch.aidl.IAppSearchResultCallback;
import android.app.appsearch.aidl.InitializeAidlRequest;
import android.app.appsearch.aidl.InvalidateNextPageTokenAidlRequest;
import android.app.appsearch.aidl.PersistToDiskAidlRequest;
import android.app.appsearch.aidl.PutDocumentsAidlRequest;
import android.app.appsearch.aidl.PutDocumentsFromFileAidlRequest;
import android.app.appsearch.aidl.RegisterObserverCallbackAidlRequest;
import android.app.appsearch.aidl.RemoveByDocumentIdAidlRequest;
import android.app.appsearch.aidl.RemoveByQueryAidlRequest;
import android.app.appsearch.aidl.ReportUsageAidlRequest;
import android.app.appsearch.aidl.SearchAidlRequest;
import android.app.appsearch.aidl.SearchSuggestionAidlRequest;
import android.app.appsearch.aidl.SetSchemaAidlRequest;
import android.app.appsearch.aidl.UnregisterObserverCallbackAidlRequest;
import android.app.appsearch.aidl.WriteSearchResultsToFileAidlRequest;
import android.app.appsearch.functions.AppFunctionManager;
import android.app.appsearch.functions.AppFunctionService;
import android.app.appsearch.functions.ExecuteAppFunctionRequest;
import android.app.appsearch.observer.ObserverSpec;
import android.app.appsearch.safeparcel.GenericDocumentParcel;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.RemoteException;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * (not API) The AppSearch system service (AOSP's AppSearchManagerService) in process: IAppSearchManager's calls
 * run in order on the service's thread over a2w.AppSearchStore, kept in the AppSearch directory of the system's
 * user data. Search results are paged by tokens, observers hear of schema and document changes they can see,
 * global calls see other packages' schema types as their visibility settings allow, the enterprise profile is
 * absent (enterprise calls get empty results), and executeAppFunction binds the target app's AppFunctionService.
 */
public final class AppSearchService extends IAppSearchManager.Stub {
  static final String TAG = "AppSearchManagerService";
  private static AppSearchService sInstance;
  public static synchronized AppSearchService get() {
    if (sInstance == null) sInstance = new AppSearchService();
    return sInstance;
  }

  private Handler handler;
  private AppSearchStore store;
  private boolean saveQueued;
  private final Random random = new Random();

  private static final class Page {
    final String pkg; final SearchSpec spec; final String query; final List<AppSearchStore.Ranked> results;
    int offset;
    Page(String pkg, SearchSpec spec, String query, List<AppSearchStore.Ranked> results) { this.pkg = pkg; this.spec = spec; this.query = query; this.results = results; }
  }
  private final HashMap<Long, Page> pages = new HashMap<>();

  private static final class Observer {
    final String observer, target; final ObserverSpec spec; final IAppSearchObserverProxy proxy;
    Observer(String observer, String target, ObserverSpec spec, IAppSearchObserverProxy proxy) { this.observer = observer; this.target = target; this.spec = spec; this.proxy = proxy; }
  }
  private final ArrayList<Observer> observers = new ArrayList<>();

  private AppSearchService() {}

  private synchronized Handler handler() {
    if (handler == null) {
      HandlerThread t = new HandlerThread(TAG);
      t.start();
      handler = new Handler(t.getLooper());
    }
    return handler;
  }
  private AppSearchStore store() {
    if (store == null) {
      File dir = new android.app.appsearch.FrameworkAppSearchEnvironment().getAppSearchDir(ctx(), android.os.Process.myUserHandle());
      store = new AppSearchStore(dir);
    }
    return store;
  }
  private static Context ctx() { return ActivityThread.baseContext(); }

  private interface Op { void run() throws Exception; }
  /** runs on the service's thread; a failure goes to the callback */
  private void run(IAppSearchResultCallback cb, Op op) {
    handler().post(() -> {
      try {
        op.run();
      } catch (AppSearchStore.Failure f) {
        send(cb, AppSearchResultParcel.fromFailedResult(f.result()));
      } catch (Throwable e) {
        android.util.Log.w(TAG, "AppSearch call failed", e);
        send(cb, AppSearchResultParcel.fromFailedResult(AppSearchResult.throwableToFailedResult(e)));
      }
      queueSave();
    });
  }
  private void runBatch(IAppSearchBatchResultCallback cb, Op op) {
    handler().post(() -> {
      try {
        op.run();
      } catch (Throwable e) {
        android.util.Log.w(TAG, "AppSearch call failed", e);
        try { cb.onSystemError(AppSearchResultParcel.fromFailedResult(AppSearchResult.throwableToFailedResult(e))); } catch (RemoteException ignored) { }
      }
      queueSave();
    });
  }
  private static void send(IAppSearchResultCallback cb, AppSearchResultParcel<?> p) {
    try { if (cb != null) cb.onResult(p); } catch (RemoteException e) { android.util.Log.w(TAG, "callback", e); }
  }
  /** the changes are written a second after the last (AOSP persists them in the background too) */
  private void queueSave() {
    if (store == null || store.dirty.isEmpty() || saveQueued) return;
    saveQueued = true;
    handler().postDelayed(() -> { saveQueued = false; store.save(); }, 1000);
  }

  // ---------------------------------------------------------------- visibility

  /** whether the caller may see a schema type of another package's database (its own: always) */
  boolean visible(String caller, AppSearchStore.Db db, String type) {
    if (db.pkg.equals(caller)) return true;
    InternalVisibilityConfig v = db.visibility.get(type);
    if (v == null) return false;
    if (!v.isNotDisplayedBySystem() && granted(caller, "android.permission.READ_GLOBAL_APP_SEARCH_DATA")) return true;
    SchemaVisibilityConfig c = v.getVisibilityConfig();
    if (c != null) {
      for (PackageIdentifier p : c.getAllowedPackages()) if (sameApp(caller, p)) return true;
      for (Set<Integer> all : c.getRequiredPermissions()) if (!all.isEmpty() && holdsAll(caller, all)) return true;
      PackageIdentifier pub = c.getPubliclyVisibleTargetPackage();
      if (pub != null && installed(pub.getPackageName())) return true;
    }
    for (SchemaVisibilityConfig all : v.getVisibleToConfigs()) {
      boolean ok = true;
      if (!all.getAllowedPackages().isEmpty()) {
        boolean any = false;
        for (PackageIdentifier p : all.getAllowedPackages()) any |= sameApp(caller, p);
        ok = any;
      }
      if (ok && !all.getRequiredPermissions().isEmpty()) {
        boolean any = false;
        for (Set<Integer> perms : all.getRequiredPermissions()) any |= holdsAll(caller, perms);
        ok = any;
      }
      if (ok && all.getPubliclyVisibleTargetPackage() != null) ok = installed(all.getPubliclyVisibleTargetPackage().getPackageName());
      if (ok) return true;
    }
    return false;
  }
  private static boolean sameApp(String caller, PackageIdentifier p) {
    if (!p.getPackageName().equals(caller)) return false;
    try {
      return ctx().getPackageManager().hasSigningCertificate(caller, p.getSha256Certificate(), PackageManager.CERT_INPUT_SHA256);
    } catch (RuntimeException e) {
      return false;
    }
  }
  private static boolean installed(String pkg) {
    try { ctx().getPackageManager().getPackageInfo(pkg, 0); return true; } catch (PackageManager.NameNotFoundException e) { return false; }
  }
  private static boolean granted(String pkg, String permission) {
    return pkg.equals(ctx().getPackageName()) && ctx().checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
  }
  private static boolean holdsAll(String pkg, Set<Integer> perms) {
    for (int p : perms) {
      String name;
      switch (p) {
        case SetSchemaRequest.READ_SMS: name = "android.permission.READ_SMS"; break;
        case SetSchemaRequest.READ_CALENDAR: name = "android.permission.READ_CALENDAR"; break;
        case SetSchemaRequest.READ_CONTACTS: name = "android.permission.READ_CONTACTS"; break;
        case SetSchemaRequest.READ_EXTERNAL_STORAGE: name = "android.permission.READ_EXTERNAL_STORAGE"; break;
        case SetSchemaRequest.READ_HOME_APP_SEARCH_DATA: name = "android.permission.READ_HOME_APP_SEARCH_DATA"; break;
        case SetSchemaRequest.READ_ASSISTANT_APP_SEARCH_DATA: name = "android.permission.READ_ASSISTANT_APP_SEARCH_DATA"; break;
        default: return false;   // enterprise and managed profile access: no such profile
      }
      if (!granted(pkg, name)) return false;
    }
    return true;
  }

  // ---------------------------------------------------------------- schemas and documents

  @Override public void initialize(InitializeAidlRequest request, IAppSearchResultCallback callback) {
    run(callback, () -> send(callback, AppSearchResultParcel.fromVoid()));
  }

  @Override public void setSchema(SetSchemaAidlRequest request, IAppSearchResultCallback callback) {
    String pkg = request.getCallerAttributionSource().getPackageName();
    run(callback, () -> {
      AppSearchStore.SchemaChange c = store().setSchema(pkg, request.getDatabaseName(), request.getSchemas(), request.getVisibilityConfigs(),
          request.isForceOverride(), request.getSchemaVersion());
      send(callback, AppSearchResultParcel.fromInternalSetSchemaResponse(c.response));
      if (!c.changed.isEmpty()) notifySchema(pkg, request.getDatabaseName(), c.changed);
    });
  }

  @Override public void getSchema(GetSchemaAidlRequest request, IAppSearchResultCallback callback) {
    String caller = request.getCallerAttributionSource().getPackageName();
    run(callback, () -> {
      GetSchemaResponse.Builder b = new GetSchemaResponse.Builder();
      if (request.isForEnterprise()) { send(callback, AppSearchResultParcel.fromGetSchemaResponse(b.build())); return; }
      String target = request.getTargetPackageName();
      AppSearchStore.Db db = store().db(target, request.getDatabaseName(), false);
      boolean own = target.equals(caller);
      b.setVisibilitySettingSupported(true);
      if (db != null) {
        b.setVersion(db.version);
        for (AppSearchSchema s : db.schemas.values()) {
          if (!visible(caller, db, s.getSchemaType())) continue;
          b.addSchema(s);
          InternalVisibilityConfig v = db.visibility.get(s.getSchemaType());
          if (!own || v == null) continue;
          if (v.isNotDisplayedBySystem()) b.addSchemaTypeNotDisplayedBySystem(s.getSchemaType());
          SchemaVisibilityConfig c = v.getVisibilityConfig();
          if (c != null) {
            if (!c.getAllowedPackages().isEmpty()) b.setSchemaTypeVisibleToPackages(s.getSchemaType(), new LinkedHashSet<>(c.getAllowedPackages()));
            if (!c.getRequiredPermissions().isEmpty()) b.setRequiredPermissionsForSchemaTypeVisibility(s.getSchemaType(), c.getRequiredPermissions());
            if (c.getPubliclyVisibleTargetPackage() != null) b.setPubliclyVisibleSchema(s.getSchemaType(), c.getPubliclyVisibleTargetPackage());
          }
          if (!v.getVisibleToConfigs().isEmpty()) b.setSchemaTypeVisibleToConfigs(s.getSchemaType(), v.getVisibleToConfigs());
        }
      }
      send(callback, AppSearchResultParcel.fromGetSchemaResponse(b.build()));
    });
  }

  @Override public void getNamespaces(GetNamespacesAidlRequest request, IAppSearchResultCallback callback) {
    String pkg = request.getCallerAttributionSource().getPackageName();
    run(callback, () -> send(callback, AppSearchResultParcel.fromStringList(store().namespaces(pkg, request.getDatabaseName()))));
  }

  @Override public void putDocuments(PutDocumentsAidlRequest request, IAppSearchBatchResultCallback callback) {
    String pkg = request.getCallerAttributionSource().getPackageName();
    String dbName = request.getDatabaseName();
    runBatch(callback, () -> {
      AppSearchBatchResult.Builder<String, Void> r = new AppSearchBatchResult.Builder<>();
      Changes changes = new Changes();
      List<GenericDocumentParcel> all = new ArrayList<>(request.getDocumentsParcel().getDocumentParcels());
      all.addAll(request.getDocumentsParcel().getTakenActionGenericDocumentParcels());
      for (GenericDocumentParcel p : all) {
        GenericDocument doc = new GenericDocument(p);
        try {
          store().put(pkg, dbName, doc);
          r.setSuccess(doc.getId(), null);
          changes.add(doc.getNamespace(), doc.getSchemaType(), doc.getId());
        } catch (AppSearchStore.Failure f) {
          r.setFailure(doc.getId(), f.code, f.getMessage());
        }
      }
      callback.onResult(AppSearchBatchResultParcel.fromStringToVoid(r.build()));
      notifyDocuments(pkg, dbName, changes);
    });
  }

  @Override public void getDocuments(GetDocumentsAidlRequest request, IAppSearchBatchResultCallback callback) {
    String caller = request.getCallerAttributionSource().getPackageName();
    runBatch(callback, () -> {
      AppSearchBatchResult.Builder<String, GenericDocumentParcel> r = new AppSearchBatchResult.Builder<>();
      if (request.isForEnterprise()) { callback.onResult(AppSearchBatchResultParcel.fromStringToGenericDocumentParcel(r.build())); return; }
      GetByDocumentIdRequest g = request.getGetByDocumentIdRequest();
      String target = request.getTargetPackageName();
      for (String id : g.getIds()) {
        AppSearchStore.Doc d = store().find(target, request.getDatabaseName(), g.getNamespace(), id);
        AppSearchStore.Db db = store().db(target, request.getDatabaseName(), false);
        if (d == null || !visible(caller, db, d.doc.getSchemaType())) {
          r.setFailure(id, AppSearchResult.RESULT_NOT_FOUND, "Document (" + g.getNamespace() + ", " + id + ") not found.");
          continue;
        }
        GenericDocument out = AppSearchStore.output(db, d.doc, g.getProjections().isEmpty() ? null : g.getProjections());
        r.setSuccess(id, out.getDocumentParcel());
      }
      callback.onResult(AppSearchBatchResultParcel.fromStringToGenericDocumentParcel(r.build()));
    });
  }

  @Override public void removeByDocumentId(RemoveByDocumentIdAidlRequest request, IAppSearchBatchResultCallback callback) {
    String pkg = request.getCallerAttributionSource().getPackageName();
    runBatch(callback, () -> {
      RemoveByDocumentIdRequest rr = request.getRemoveByDocumentIdRequest();
      AppSearchBatchResult.Builder<String, Void> r = new AppSearchBatchResult.Builder<>();
      Changes changes = new Changes();
      for (String id : rr.getIds()) {
        try {
          String type = store().remove(pkg, request.getDatabaseName(), rr.getNamespace(), id);
          r.setSuccess(id, null);
          changes.add(rr.getNamespace(), type, id);
        } catch (AppSearchStore.Failure f) {
          r.setFailure(id, f.code, f.getMessage());
        }
      }
      callback.onResult(AppSearchBatchResultParcel.fromStringToVoid(r.build()));
      notifyDocuments(pkg, request.getDatabaseName(), changes);
    });
  }

  @Override public void removeByQuery(RemoveByQueryAidlRequest request, IAppSearchResultCallback callback) {
    String pkg = request.getCallerAttributionSource().getPackageName();
    run(callback, () -> {
      AppSearchStore.Db db = store().db(pkg, request.getDatabaseName(), false);
      Changes changes = new Changes();
      if (db != null) {
        List<AppSearchStore.Ranked> found = store().search(java.util.Collections.singletonList(db), request.getQueryExpression(), request.getSearchSpec(), null);
        for (AppSearchStore.Ranked r : found) {
          GenericDocument d = r.doc.doc;
          store().remove(pkg, request.getDatabaseName(), d.getNamespace(), d.getId());
          changes.add(d.getNamespace(), d.getSchemaType(), d.getId());
        }
      }
      send(callback, AppSearchResultParcel.fromVoid());
      notifyDocuments(pkg, request.getDatabaseName(), changes);
    });
  }

  @Override public void reportUsage(ReportUsageAidlRequest request, IAppSearchResultCallback callback) {
    String caller = request.getCallerAttributionSource().getPackageName();
    run(callback, () -> {
      String target = request.getTargetPackageName();
      android.app.appsearch.ReportUsageRequest u = request.getReportUsageRequest();
      AppSearchStore.Doc d = store().find(target, request.getDatabaseName(), u.getNamespace(), u.getDocumentId());
      if (request.isSystemUsage() && d != null && !visible(caller, store().db(target, request.getDatabaseName(), false), d.doc.getSchemaType())) {
        throw new AppSearchStore.Failure(AppSearchResult.RESULT_SECURITY_ERROR, caller + " does not have access to report system usage");
      }
      store().reportUsage(target, request.getDatabaseName(), u.getNamespace(), u.getDocumentId(), u.getUsageTimestampMillis(), request.isSystemUsage());
      send(callback, AppSearchResultParcel.fromVoid());
    });
  }

  @Override public void getStorageInfo(GetStorageInfoAidlRequest request, IAppSearchResultCallback callback) {
    String pkg = request.getCallerAttributionSource().getPackageName();
    run(callback, () -> send(callback, AppSearchResultParcel.fromStorageInfo(store().storageInfo(pkg, request.getDatabaseName()))));
  }

  @Override public void persistToDisk(PersistToDiskAidlRequest request) {
    handler().post(() -> { if (store != null) store.save(); });
  }

  // ---------------------------------------------------------------- search

  @Override public void search(SearchAidlRequest request, IAppSearchResultCallback callback) {
    String pkg = request.getCallerAttributionSource().getPackageName();
    run(callback, () -> {
      AppSearchStore.Db db = store().db(pkg, request.getDatabaseName(), false);
      List<AppSearchStore.Db> sources = db == null ? new ArrayList<>() : java.util.Collections.singletonList(db);
      List<AppSearchStore.Ranked> found = store().search(sources, request.getSearchExpression(), request.getSearchSpec(), null);
      send(callback, AppSearchResultParcel.fromSearchResultPage(firstPage(pkg, request.getSearchSpec(), request.getSearchExpression(), found)));
    });
  }

  @Override public void globalSearch(GlobalSearchAidlRequest request, IAppSearchResultCallback callback) {
    String caller = request.getCallerAttributionSource().getPackageName();
    run(callback, () -> {
      if (request.isForEnterprise()) { send(callback, AppSearchResultParcel.fromSearchResultPage(new SearchResultPage())); return; }
      store().loadAll();
      List<AppSearchStore.Ranked> found = store().search(store().all(), request.getSearchExpression(), request.getSearchSpec(), (db, type) -> visible(caller, db, type));
      send(callback, AppSearchResultParcel.fromSearchResultPage(firstPage(caller, request.getSearchSpec(), request.getSearchExpression(), found)));
    });
  }

  private SearchResultPage firstPage(String pkg, SearchSpec spec, String query, List<AppSearchStore.Ranked> found) {
    Page p = new Page(pkg, spec, query, found);
    long token = 0;
    if (found.size() > spec.getResultCountPerPage()) {
      do { token = random.nextLong() & Long.MAX_VALUE; } while (token == 0 || pages.containsKey(token));
      pages.put(token, p);
    }
    return page(p, token);
  }
  /** the next page of results; snippets for the first ones overall */
  private SearchResultPage page(Page p, long token) {
    ArrayList<SearchResult> out = new ArrayList<>();
    int end = Math.min(p.results.size(), p.offset + p.spec.getResultCountPerPage());
    for (int i = p.offset; i < end; i++) out.add(store().result(p.results.get(i), p.spec, p.query, i < p.spec.getSnippetCount()));
    p.offset = end;
    if (p.offset >= p.results.size() && token != 0) { pages.remove(token); token = 0; }
    return new SearchResultPage(token, out);
  }

  @Override public void getNextPage(GetNextPageAidlRequest request, IAppSearchResultCallback callback) {
    String caller = request.getCallerAttributionSource().getPackageName();
    run(callback, () -> {
      Page p = pages.get(request.getNextPageToken());
      if (p == null || !p.pkg.equals(caller)) {
        if (p == null) { send(callback, AppSearchResultParcel.fromSearchResultPage(new SearchResultPage())); return; }
        throw new AppSearchStore.Failure(AppSearchResult.RESULT_SECURITY_ERROR, "Package \"" + caller + "\" cannot use nextPageToken: " + request.getNextPageToken());
      }
      send(callback, AppSearchResultParcel.fromSearchResultPage(page(p, request.getNextPageToken())));
    });
  }

  @Override public void invalidateNextPageToken(InvalidateNextPageTokenAidlRequest request) {
    String caller = request.getCallerAttributionSource().getPackageName();
    handler().post(() -> {
      Page p = pages.get(request.getNextPageToken());
      if (p != null && p.pkg.equals(caller)) pages.remove(request.getNextPageToken());
    });
  }

  @Override public void searchSuggestion(SearchSuggestionAidlRequest request, IAppSearchResultCallback callback) {
    String pkg = request.getCallerAttributionSource().getPackageName();
    run(callback, () -> send(callback, AppSearchResultParcel.fromSearchSuggestionResultList(
        store().suggest(store().db(pkg, request.getDatabaseName(), false), request.getSuggestionQueryExpression(), request.getSearchSuggestionSpec()))));
  }

  // ---------------------------------------------------------------- schema migration through files

  @Override public void writeSearchResultsToFile(WriteSearchResultsToFileAidlRequest request, IAppSearchResultCallback callback) {
    String pkg = request.getCallerAttributionSource().getPackageName();
    run(callback, () -> {
      AppSearchStore.Db db = store().db(pkg, request.getDatabaseName(), false);
      try (DataOutputStream out = new DataOutputStream(new android.os.ParcelFileDescriptor.AutoCloseOutputStream(request.getParcelFileDescriptor()))) {
        if (db != null) {
          for (AppSearchStore.Ranked r : store().search(java.util.Collections.singletonList(db), request.getSearchExpression(), request.getSearchSpec(), null)) {
            AppSearchMigrationHelper.writeDocumentToOutputStream(out, r.doc.doc);
          }
        }
      }
      send(callback, AppSearchResultParcel.fromVoid());
    });
  }

  @Override public void putDocumentsFromFile(PutDocumentsFromFileAidlRequest request, IAppSearchResultCallback callback) {
    String pkg = request.getCallerAttributionSource().getPackageName();
    run(callback, () -> {
      ArrayList<SetSchemaResponse.MigrationFailure> failures = new ArrayList<>();
      try (DataInputStream in = new DataInputStream(new android.os.ParcelFileDescriptor.AutoCloseInputStream(request.getParcelFileDescriptor()))) {
        while (true) {
          GenericDocument doc;
          try {
            doc = AppSearchMigrationHelper.readDocumentFromInputStream(in);
          } catch (EOFException e) {
            break;
          }
          try {
            // (as AOSP: no change notifications for migrated documents)
            store().put(pkg, request.getDatabaseName(), doc);
          } catch (AppSearchStore.Failure f) {
            failures.add(new SetSchemaResponse.MigrationFailure(doc.getNamespace(), doc.getId(), doc.getSchemaType(), AppSearchResult.newFailedResult(f.code, f.getMessage())));
          }
        }
      }
      store().save();
      send(callback, AppSearchResultParcel.fromMigrationFailuresList(failures));
    });
  }

  // ---------------------------------------------------------------- observers

  @Override public AppSearchResultParcel registerObserverCallback(RegisterObserverCallbackAidlRequest request, IAppSearchObserverProxy observerProxy) {
    String caller = request.getCallerAttributionSource().getPackageName();
    synchronized (observers) {
      observers.add(new Observer(caller, request.getTargetPackageName(), request.getObserverSpec(), observerProxy));
    }
    return AppSearchResultParcel.fromVoid();
  }

  @Override public AppSearchResultParcel unregisterObserverCallback(UnregisterObserverCallbackAidlRequest request, IAppSearchObserverProxy observerProxy) {
    synchronized (observers) {
      observers.removeIf(o -> o.target.equals(request.getObservedPackage()) && o.proxy.asBinder() == observerProxy.asBinder());
    }
    return AppSearchResultParcel.fromVoid();
  }

  /** changed document ids by namespace and schema type */
  private static final class Changes {
    final LinkedHashMap<String, ArrayList<String>> ids = new LinkedHashMap<>();
    void add(String ns, String type, String id) { ids.computeIfAbsent(ns + "\u0000" + type, k -> new ArrayList<>()).add(id); }
  }
  private List<Observer> observing(String pkg) {
    ArrayList<Observer> out = new ArrayList<>();
    synchronized (observers) { for (Observer o : observers) if (o.target.equals(pkg)) out.add(o); }
    return out;
  }
  private static boolean wants(Observer o, String type) {
    Set<String> f = o.spec.getFilterSchemas();
    return f.isEmpty() || f.contains(type);
  }
  private void notifyDocuments(String pkg, String dbName, Changes changes) {
    if (changes.ids.isEmpty()) return;
    AppSearchStore.Db db = store().db(pkg, dbName, false);
    for (Observer o : observing(pkg)) {
      for (Map.Entry<String, ArrayList<String>> e : changes.ids.entrySet()) {
        String[] k = e.getKey().split("\u0000", 2);
        if (!wants(o, k[1]) || db != null && !visible(o.observer, db, k[1])) continue;
        try { o.proxy.onDocumentChanged(pkg, dbName, k[0], k[1], new ArrayList<>(e.getValue())); } catch (RemoteException ignored) { }
      }
    }
  }
  private void notifySchema(String pkg, String dbName, Set<String> changed) {
    AppSearchStore.Db db = store().db(pkg, dbName, false);
    for (Observer o : observing(pkg)) {
      ArrayList<String> mine = new ArrayList<>();
      for (String t : changed) if (wants(o, t) && (o.observer.equals(pkg) || db != null && db.schemas.containsKey(t) && visible(o.observer, db, t))) mine.add(t);
      if (mine.isEmpty()) continue;
      try { o.proxy.onSchemaChanged(pkg, dbName, mine); } catch (RemoteException ignored) { }
    }
  }

  // ---------------------------------------------------------------- app functions

  @Override public void executeAppFunction(ExecuteAppFunctionAidlRequest request, IAppSearchResultCallback callback) {
    String caller = request.getCallerAttributionSource().getPackageName();
    ExecuteAppFunctionRequest r = request.getClientRequest();
    run(callback, () -> {
      String target = r.getTargetPackageName();
      if (target == null || target.isEmpty()) throw new AppSearchStore.Failure(AppSearchResult.RESULT_INVALID_ARGUMENT, "targetPackageName cannot be empty.");
      if (!caller.equals(target)) throw new AppSearchStore.Failure(AppSearchResult.RESULT_SECURITY_ERROR, caller + " is not allowed to call executeAppFunction");
      Intent intent = new Intent(AppFunctionService.SERVICE_INTERFACE).setPackage(target);
      ResolveInfo ri = ctx().getPackageManager().resolveService(intent, 0);
      if (ri == null || ri.serviceInfo == null) throw new AppSearchStore.Failure(AppSearchResult.RESULT_NOT_FOUND, "Cannot find the target service.");
      if (!AppFunctionManager.PERMISSION_BIND_APP_FUNCTION_SERVICE.equals(ri.serviceInfo.permission)) {
        throw new AppSearchStore.Failure(AppSearchResult.RESULT_NOT_FOUND,
            "Failed to find a valid target service. The resolved service is missing the BIND_APP_FUNCTION_SERVICE permission.");
      }
      if (r.getSha256Certificate() != null && !ctx().getPackageManager().hasSigningCertificate(target, r.getSha256Certificate(), PackageManager.CERT_INPUT_SHA256)) {
        throw new AppSearchStore.Failure(AppSearchResult.RESULT_NOT_FOUND, "Cannot find the target service");
      }
      intent.setComponent(new ComponentName(ri.serviceInfo.packageName, ri.serviceInfo.name));
      final boolean[] done = {false};
      ServiceConnection conn = new ServiceConnection() {
        @Override public void onServiceConnected(ComponentName name, IBinder service) {
          ServiceConnection self = this;
          try {
            IAppFunctionService.Stub.asInterface(service).executeAppFunction(r, new IAppSearchResultCallback.Stub() {
              @Override public void onResult(AppSearchResultParcel resultParcel) {
                if (done[0]) return;
                done[0] = true;
                send(callback, resultParcel);
                ctx().unbindService(self);
              }
            });
          } catch (Exception e) {
            if (!done[0]) { done[0] = true; send(callback, AppSearchResultParcel.fromFailedResult(AppSearchResult.throwableToFailedResult(e))); }
            ctx().unbindService(self);
          }
        }
        @Override public void onServiceDisconnected(ComponentName name) {
          if (!done[0]) { done[0] = true; send(callback, AppSearchResultParcel.fromFailedResult(AppSearchResult.newFailedResult(AppSearchResult.RESULT_INTERNAL_ERROR, null))); }
        }
      };
      if (!ctx().bindService(intent, conn, Context.BIND_AUTO_CREATE)) {
        throw new AppSearchStore.Failure(AppSearchResult.RESULT_INTERNAL_ERROR, "Failed to bind the target service.");
      }
      // (AOSP's call times out after the AppSearch config's limit)
      handler().postDelayed(() -> {
        if (done[0]) return;
        done[0] = true;
        send(callback, AppSearchResultParcel.fromFailedResult(AppSearchResult.newFailedResult(AppSearchResult.RESULT_TIMED_OUT, null)));
        try { ctx().unbindService(conn); } catch (RuntimeException ignored) { }
      }, 30000);
    });
  }
}
