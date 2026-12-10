package com.a2w.jnitest;

import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowManager;
import android.webkit.ConsoleMessage;
import android.webkit.CookieManager;
import android.webkit.CookieSyncManager;
import android.webkit.DateSorter;
import android.webkit.GeolocationPermissions;
import android.webkit.JsPromptResult;
import android.webkit.JsResult;
import android.webkit.ServiceWorkerClient;
import android.webkit.ServiceWorkerController;
import android.webkit.ServiceWorkerWebSettings;
import android.webkit.TracingConfig;
import android.webkit.TracingController;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebStorage;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.webkit.WebViewDatabase;
import android.widget.FrameLayout;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.Map;

/**
 * The WebView's provider pieces: the cookie jar (CookieManager, a page's document.cookie), the WebView database,
 * geolocation permissions and a page's prompt, tracing, service worker settings, web storage origins, DateSorter,
 * and a page's console messages, uncaught errors and alert/confirm/prompt reaching the WebChromeClient.
 */
final class WebkitChecks {
  private WebkitChecks() {}
  static final String TITLE = "webkit provider";
  static void run(final MainActivity t) {
    final StringBuilder b = new StringBuilder();
    try {
      final Context ctx = t.getApplicationContext();
      // ---- the cookie jar
      final CookieManager cm = CookieManager.getInstance();
      cm.setAcceptCookie(true);
      cm.removeAllCookie();
      cm.setCookie("https://a2w.test/app/page", "a=1; Path=/app");
      cm.setCookie("https://a2w.test/", "b=2; Domain=a2w.test; Max-Age=3600; HttpOnly");
      cm.setCookie("https://sub.a2w.test/", "c=3; Domain=other.test");   // not its domain
      cm.setCookie("http://a2w.test/", "s=1; Secure");   // secure from an insecure URL
      cm.setCookie("https://a2w.test/", "gone=1; Max-Age=0");
      cm.setCookie("https://a2w.test/", "old=1; Expires=Wed, 21 Oct 2015 07:28:00 GMT");
      String app = cm.getCookie("https://a2w.test/app/x"), sub = cm.getCookie("https://sub.a2w.test/"), other = cm.getCookie("https://other.test/");
      b.append("app=").append(app).append(" sub=").append(sub).append(" other=").append(other).append(' ');
      boolean cookies = "a=1; b=2".equals(app) && "b=2".equals(sub) && other == null && cm.hasCookies() && !CookieManager.allowFileSchemeCookies();
      CookieSyncManager.createInstance(ctx).sync();
      cm.flush();
      // ---- the WebView database, geolocation permissions, tracing, service workers, DateSorter, data classes
      WebViewDatabase db = WebViewDatabase.getInstance(ctx);
      db.setHttpAuthUsernamePassword("host.test", "realm", "user", "pass");
      String[] up = db.getHttpAuthUsernamePassword("host.test", "realm");
      boolean database = db.hasHttpAuthUsernamePassword() && up != null && "user".equals(up[0]) && "pass".equals(up[1]);
      db.clearHttpAuthUsernamePassword();
      database &= !db.hasHttpAuthUsernamePassword() && db.getHttpAuthUsernamePassword("host.test", "realm") == null;
      b.append("database:").append(database).append(' ');

      TracingController tc = TracingController.getInstance();
      TracingConfig cfg = new TracingConfig.Builder().addCategories(TracingConfig.CATEGORIES_WEB_DEVELOPER).addCategories("blink*")
          .setTracingMode(TracingConfig.RECORD_CONTINUOUSLY).build();
      boolean before = tc.isTracing();
      tc.start(cfg);
      boolean twice = false;
      try { tc.start(cfg); } catch (IllegalStateException e) { twice = true; }
      ByteArrayOutputStream trace = new ByteArrayOutputStream();
      boolean stopped = tc.stop(trace, Runnable::run);
      boolean tracing = !before && twice && stopped && !tc.isTracing() && trace.toString("UTF-8").contains("traceEvents")
          && cfg.getPredefinedCategories() == TracingConfig.CATEGORIES_WEB_DEVELOPER && cfg.getCustomIncludedCategories().contains("blink*")
          && cfg.getTracingMode() == TracingConfig.RECORD_CONTINUOUSLY;
      b.append("tracing:").append(tracing).append(' ');

      ServiceWorkerWebSettings sw = ServiceWorkerController.getInstance().getServiceWorkerWebSettings();
      sw.setCacheMode(WebSettings.LOAD_NO_CACHE);
      sw.setBlockNetworkLoads(true);
      ServiceWorkerController.getInstance().setServiceWorkerClient(new ServiceWorkerClient());
      boolean workers = sw.getCacheMode() == WebSettings.LOAD_NO_CACHE && sw.getBlockNetworkLoads() && sw == ServiceWorkerController.getInstance().getServiceWorkerWebSettings();
      b.append("workers:").append(workers).append(' ');

      DateSorter ds = new DateSorter(ctx);
      long now = System.currentTimeMillis();
      boolean sorter = ds.getIndex(now) == 0 && ds.getIndex(now - 3 * 86400000L) == 2 && ds.getIndex(0) == 4 && "Today".equals(ds.getLabel(0))
          && ds.getBoundary(0) <= now && ds.getBoundary(1) < ds.getBoundary(0);
      b.append("sorter:").append(sorter).append(' ');

      ConsoleMessage msg = new ConsoleMessage("m", "src", 3, ConsoleMessage.MessageLevel.WARNING);
      Map<String, String> headers = new HashMap<>();
      headers.put("X", "1");
      WebResourceResponse resp = new WebResourceResponse("text/plain", "utf-8", 200, "OK", headers, new ByteArrayInputStream(new byte[1]));
      resp.setStatusCodeAndReasonPhrase(404, "Not Found");
      boolean bad = false;
      try { resp.setStatusCodeAndReasonPhrase(302, "Found"); } catch (IllegalArgumentException e) { bad = true; }
      boolean data = "m".equals(msg.message()) && msg.lineNumber() == 3 && msg.messageLevel() == ConsoleMessage.MessageLevel.WARNING
          && resp.getStatusCode() == 404 && "Not Found".equals(resp.getReasonPhrase()) && bad && "1".equals(resp.getResponseHeaders().get("X"));
      b.append("data:").append(data).append(' ');

      final boolean partA = cookies && database && tracing && workers && sorter && data;
      final GeolocationPermissions geo = GeolocationPermissions.getInstance();
      geo.allow("https://geo.test");
      final boolean[] geoOk = {false};
      geo.getAllowed("https://geo.test/x", allowed -> geo.getOrigins(origins -> {
        geoOk[0] = allowed && origins.contains("https://geo.test");
        geo.clear("https://geo.test");
        geo.getAllowed("https://geo.test", again -> { geoOk[0] &= !again; b.append("geo:").append(geoOk[0]).append(' '); });
      }));
      cm.removeSessionCookies(removed -> {
        b.append("session:").append(removed).append(':').append(cm.getCookie("https://a2w.test/app/x")).append(' ');
        page(t, ctx, cm, partA, geoOk, b);
      });
    } catch (Throwable e) {
      t.check(TITLE, false, b + " " + e);
      android.util.Log.e("JNITEST", "webkit", e);
    }
  }

  /** a page's console, errors, dialogs, geolocation and document.cookie */
  static void page(MainActivity t, Context ctx, CookieManager cm, boolean partA, boolean[] geoOk, StringBuilder b) {
    final WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
    final FrameLayout frame = new FrameLayout(t);
    final WebView web = new WebView(t);
    web.getSettings().setJavaScriptEnabled(true);
    frame.addView(web, new FrameLayout.LayoutParams(100, 100));
    final StringBuilder log = new StringBuilder();
    final boolean[] done = {false}, finished = {false}, answered = {false};
    final boolean thirdDefault = ctx.getApplicationInfo().targetSdkVersion < android.os.Build.VERSION_CODES.LOLLIPOP;
    final boolean third = cm.acceptThirdPartyCookies(web);
    cm.setAcceptThirdPartyCookies(web, true);
    final boolean thirdNow = cm.acceptThirdPartyCookies(web);
    final Runnable finish = () -> {
      if (done[0] || !finished[0] || !answered[0]) return;
      done[0] = true;
      String l = log.toString(), jar = cm.getCookie("https://a2w.test/app/page.html");
      b.append("jar=").append(jar).append(' ');
      WebStorage.getInstance().getOrigins(origins -> {
        boolean stored = origins.containsKey("https://a2w.test");
        WebStorage.getInstance().deleteOrigin("https://a2w.test");
        WebStorage.getInstance().getOrigins(after -> {
          boolean storage = stored && !after.containsKey("https://a2w.test");
          b.append("storage:").append(storage).append(" third:").append(third).append(thirdNow).append(' ').append(l);
          boolean console = l.contains("LOG:hello 42@") && l.contains("src=https://a2w.test/app/page.html")
              && l.contains("ERROR:Uncaught ReferenceError: undefinedFn is not defined");
          boolean dialogs = l.contains("alert:hi") && l.contains("LOG:confirm:true") && l.contains("prompt:name?/x") && l.contains("LOG:prompt:xy");
          boolean pageCookies = l.contains("WARNING:cookie:js=1@") && "b=2; js=1".equals(jar);
          boolean geolocation = l.contains("geoprompt:https://a2w.test") && l.contains("LOG:geo:1");
          wm.removeView(frame);
          t.check(TITLE, partA && geoOk[0] && storage && third == thirdDefault && thirdNow && console && dialogs && pageCookies && geolocation, b.toString());
        });
      });
    };
    web.setWebChromeClient(new WebChromeClient() {
      @Override public boolean onConsoleMessage(ConsoleMessage m) {
        log.append(m.messageLevel()).append(':').append(m.message()).append('@').append(m.lineNumber() > 0).append(' ');
        if (m.message().startsWith("hello")) log.append("src=").append(m.sourceId()).append(' ');
        if (m.message().startsWith("geo:")) { answered[0] = true; finish.run(); }
        return true;
      }
      @Override public boolean onJsAlert(WebView view, String url, String message, JsResult result) {
        log.append("alert:").append(message).append(' ');
        result.confirm();
        return true;
      }
      @Override public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
        result.confirm();
        return true;
      }
      @Override public boolean onJsPrompt(WebView view, String url, String message, String defaultValue, JsPromptResult result) {
        log.append("prompt:").append(message).append('/').append(defaultValue).append(' ');
        result.confirm(defaultValue + "y");
        return true;
      }
      @Override public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback callback) {
        log.append("geoprompt:").append(origin).append(' ');
        callback.invoke(origin, false, false);
      }
    });
    web.setWebViewClient(new WebViewClient() {
      @Override public void onPageFinished(WebView view, String url) { log.append("finished:").append(url).append(' '); finished[0] = true; finish.run(); }
    });
    String html = "<html><body><script>\n"
        + "console.log('hello', 42);\n"
        + "document.cookie = 'js=1; Path=/';\n"
        + "document.cookie = 'h=1; HttpOnly';\n"
        + "console.warn('cookie:' + document.cookie);\n"
        + "alert('hi');\n"
        + "console.log('confirm:' + confirm('sure?'));\n"
        + "console.log('prompt:' + prompt('name?', 'x'));\n"
        + "if (navigator.geolocation) navigator.geolocation.getCurrentPosition(function () { console.log('geo:ok'); }, function (e) { console.log('geo:' + e.code); });\n"
        + "else console.log('geo:none');\n"
        + "undefinedFn();\n"
        + "</script></body></html>";
    wm.addView(frame, new WindowManager.LayoutParams(110, 110, WindowManager.LayoutParams.TYPE_APPLICATION, 0, PixelFormat.OPAQUE));
    web.loadDataWithBaseURL("https://a2w.test/app/page.html", html, "text/html", "utf-8", null);
    new Handler(Looper.getMainLooper()).postDelayed(() -> {
      if (!done[0]) { done[0] = true; try { wm.removeView(frame); } catch (RuntimeException e) { } t.check(TITLE, false, "no page result: " + b + log); }
    }, 10000);
  }
}
