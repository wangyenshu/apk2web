package a2w;

import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.webkit.GeolocationPermissions;
import android.webkit.ServiceWorkerClient;
import android.webkit.ServiceWorkerController;
import android.webkit.ServiceWorkerWebSettings;
import android.webkit.TracingConfig;
import android.webkit.TracingController;
import android.webkit.ValueCallback;
import android.webkit.WebIconDatabase;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebViewDatabase;
import java.io.IOException;
import java.io.OutputStream;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;

/**
 * (not API) The WebView provider's singletons (AOSP's WebViewFactoryProvider gives them from Chromium): the web
 * storage of the origins the app's WebViews loaded (the page keeps no per-origin quota or usage it can read, and a
 * cross-origin frame's storage is out of reach, so usage is 0 and deleting forgets the origin), the geolocation
 * permissions the app retained (kept in Chromium's preferences file), HTTP authentication credentials, the
 * service worker settings, the icon database (no icons) and tracing (a trace with no events: the page has no
 * Chromium tracing to record).
 */
public final class WebProvider {
  private WebProvider() {}
  static final String PREFS = "WebViewChromiumPrefs";

  private static Context ctx() { return ActivityThread.baseContext(); }
  /** a callback runs on the caller's looper (the main one when it has none), as Chromium posts it */
  static <T> void post(ValueCallback<T> cb, T value) {
    if (cb == null) return;
    Looper l = Looper.myLooper();
    new Handler(l != null ? l : Looper.getMainLooper()).post(() -> cb.onReceiveValue(value));
  }
  /** an origin (scheme://host[:port]) of a URL, or null */
  public static String origin(String url) {
    if (url == null) return null;
    try {
      android.net.Uri u = android.net.Uri.parse(url);
      String scheme = u.getScheme() == null ? null : u.getScheme().toLowerCase(java.util.Locale.ROOT);
      if ("file".equals(scheme)) return "file://";
      if (scheme == null || u.getHost() == null) return null;
      int port = u.getPort();
      if (port == 80 && scheme.equals("http") || port == 443 && scheme.equals("https")) port = -1;
      return scheme + "://" + u.getHost().toLowerCase(java.util.Locale.ROOT) + (port > 0 ? ":" + port : "");
    } catch (RuntimeException e) {
      return null;
    }
  }

  // ---------------------------------------------------------------- web storage

  static final LinkedHashMap<String, Long> quotas = new LinkedHashMap<>();
  /** a WebView loaded a page: its origin has web storage now */
  public static void visited(String url) {
    String o = origin(url);
    if (o == null || !(o.startsWith("http") || o.startsWith("file"))) return;
    synchronized (quotas) { if (!quotas.containsKey(o)) quotas.put(o, 0L); }
  }
  static final class StorageOrigin extends WebStorage.Origin {
    StorageOrigin(String origin, long quota) { super(origin, quota, 0); }
  }
  static final WebStorage STORAGE = new Storage();
  public static WebStorage webStorage() { return STORAGE; }
  static final class Storage extends WebStorage {
    @Override public void getOrigins(ValueCallback<Map> callback) {
      Map<String, Origin> m = new HashMap<>();
      synchronized (quotas) { for (Map.Entry<String, Long> e : quotas.entrySet()) m.put(e.getKey(), new StorageOrigin(e.getKey(), e.getValue())); }
      post(callback, m);
    }
    @Override public void getUsageForOrigin(String origin, ValueCallback<Long> callback) {
      post(callback, 0L);
    }
    @Override public void getQuotaForOrigin(String origin, ValueCallback<Long> callback) {
      Long q;
      synchronized (quotas) { q = quotas.get(origin); }
      post(callback, q == null ? 0L : q);
    }
    @Override public void setQuotaForOrigin(String origin, long quota) {
      // (deprecated: Chromium ignores it) the quota is remembered for getQuotaForOrigin
      synchronized (quotas) { if (quotas.containsKey(origin)) quotas.put(origin, quota); }
    }
    @Override public void deleteOrigin(String origin) { synchronized (quotas) { quotas.remove(origin); } }
    @Override public void deleteAllData() { synchronized (quotas) { quotas.clear(); } }
  }

  // ---------------------------------------------------------------- geolocation permissions (the origins with a retained answer)

  static final GeolocationPermissions GEO = new Geo();
  public static GeolocationPermissions geolocationPermissions() { return GEO; }
  private static SharedPreferences prefs() { return ctx().getSharedPreferences(PREFS, Context.MODE_PRIVATE); }
  /** the origin's retained answer (allowed or denied), or null */
  public static Boolean geolocationRetained(String origin) {
    SharedPreferences p = prefs();
    return p.contains("geo:" + origin) ? p.getBoolean("geo:" + origin, false) : null;
  }
  public static void retainGeolocation(String origin, boolean allow) { prefs().edit().putBoolean("geo:" + origin, allow).apply(); }
  static final class Geo extends GeolocationPermissions {
    private Set<String> allowed() {
      Set<String> s = new LinkedHashSet<>();
      for (String k : prefs().getAll().keySet()) if (k.startsWith("geo:")) s.add(k.substring(4));
      return s;
    }
    @Override public void getOrigins(ValueCallback<Set<String>> callback) { post(callback, allowed()); }
    @Override public void getAllowed(String origin, ValueCallback<Boolean> callback) {
      String o = origin(origin);
      post(callback, o != null && prefs().getBoolean("geo:" + o, false));
    }
    @Override public void clear(String origin) { String o = origin(origin); if (o != null) prefs().edit().remove("geo:" + o).apply(); }
    @Override public void allow(String origin) { String o = origin(origin); if (o != null) prefs().edit().putBoolean("geo:" + o, true).apply(); }
    @Override public void clearAll() {
      SharedPreferences.Editor e = prefs().edit();
      for (String o : allowed()) e.remove("geo:" + o);
      e.apply();
    }
  }

  // ---------------------------------------------------------------- the WebView database: HTTP authentication

  static final WebViewDatabase DATABASE = new Database();
  public static WebViewDatabase viewDatabase() { return DATABASE; }
  static final class Database extends WebViewDatabase {
    private final LinkedHashMap<String, String[]> auth = new LinkedHashMap<>();
    @Override public boolean hasUsernamePassword() { return false; }
    @Override public void clearUsernamePassword() { }
    @Override public synchronized boolean hasHttpAuthUsernamePassword() { return !auth.isEmpty(); }
    @Override public synchronized void clearHttpAuthUsernamePassword() { auth.clear(); }
    @Override public synchronized void setHttpAuthUsernamePassword(String host, String realm, String username, String password) {
      if (host == null || realm == null) return;
      auth.put(host + "\u0000" + realm, new String[] {username, password});
    }
    @Override public synchronized String[] getHttpAuthUsernamePassword(String host, String realm) {
      if (host == null || realm == null) return null;
      String[] v = auth.get(host + "\u0000" + realm);
      return v == null ? null : v.clone();
    }
    @Override public boolean hasFormData() { return false; }
    @Override public void clearFormData() { }
  }

  // ---------------------------------------------------------------- service workers

  static final ServiceWorkerController SERVICE_WORKERS = new Workers();
  public static ServiceWorkerController serviceWorkerController() { return SERVICE_WORKERS; }
  static ServiceWorkerClient serviceWorkerClient;
  static final class Workers extends ServiceWorkerController {
    private final ServiceWorkerWebSettings settings = new WorkerSettings();
    @Override public ServiceWorkerWebSettings getServiceWorkerWebSettings() { return settings; }
    @Override public void setServiceWorkerClient(ServiceWorkerClient client) { serviceWorkerClient = client; }
  }
  static final class WorkerSettings extends ServiceWorkerWebSettings {
    private int cacheMode = WebSettings.LOAD_DEFAULT;
    private boolean contentAccess = true, fileAccess = false, blockNetwork;
    private Set<String> requestedWithHeaderOriginAllowList = new LinkedHashSet<>();
    @Override public synchronized void setCacheMode(int mode) { cacheMode = mode; }
    @Override public synchronized int getCacheMode() { return cacheMode; }
    @Override public synchronized void setAllowContentAccess(boolean allow) { contentAccess = allow; }
    @Override public synchronized boolean getAllowContentAccess() { return contentAccess; }
    @Override public synchronized void setAllowFileAccess(boolean allow) { fileAccess = allow; }
    @Override public synchronized boolean getAllowFileAccess() { return fileAccess; }
    @Override public synchronized void setBlockNetworkLoads(boolean flag) { blockNetwork = flag; }
    @Override public synchronized boolean getBlockNetworkLoads() { return blockNetwork; }
  }

  // ---------------------------------------------------------------- the icon database (deprecated: no icons)

  static final WebIconDatabase ICONS = new Icons();
  public static WebIconDatabase iconDatabase() { return ICONS; }
  static final class Icons extends WebIconDatabase {
    @Override public void open(String path) { }
    @Override public void close() { }
    @Override public void removeAllIcons() { }
    @Override public void requestIconForPageUrl(String url, IconListener listener) { }
    @Override public void bulkRequestIconForPageUrl(ContentResolver cr, String where, IconListener listener) { }
    @Override public void retainIconForPageUrl(String url) { }
    @Override public void releaseIconForPageUrl(String url) { }
  }

  // ---------------------------------------------------------------- tracing

  static final TracingController TRACING = new Tracing();
  public static TracingController tracingController() { return TRACING; }
  static final class Tracing extends TracingController {
    private boolean tracing;
    @Override public synchronized void start(TracingConfig tracingConfig) {
      if (tracingConfig == null) throw new IllegalArgumentException("tracingConfig cannot be null");
      if (tracing) throw new IllegalStateException("cannot start tracing: tracing is already enabled");
      tracing = true;
    }
    /** the trace (Chrome's JSON trace format) has no events: written on the executor, the stream then closed */
    @Override public synchronized boolean stop(OutputStream outputStream, Executor executor) {
      if (!tracing) return false;
      tracing = false;
      if (outputStream != null) {
        Executor ex = executor != null ? executor : Runnable::run;
        ex.execute(() -> {
          try {
            outputStream.write("{\"traceEvents\":[]}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            outputStream.close();
          } catch (IOException e) {
            android.util.Log.w("TracingController", "Unable to write the trace", e);
          }
        });
      }
      return true;
    }
    @Override public synchronized boolean isTracing() { return tracing; }
  }
}
