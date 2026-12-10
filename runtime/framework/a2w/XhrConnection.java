package a2w;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLStreamHandler;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.teavm.interop.Async;
import org.teavm.interop.AsyncCallback;
import org.teavm.jso.JSBody;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;
import org.teavm.jso.typedarrays.Int8Array;

/**
 * java.net.URL's http and https connections, over XMLHttpRequest (installed by {@link #install}). Unlike TeaVM's
 * own, a request that fails (no network, a name that does not resolve, refused by the browser's CORS policy) throws
 * IOException as on Android, instead of answering an empty body; HTTP errors throw FileNotFoundException (404, 410)
 * or IOException from getInputStream, with the body in getErrorStream. Headers the browser sets itself are skipped.
 * Requests made while native code waits for Java (a JNI call) are synchronous: the calling thread cannot suspend there.
 */
public class XhrConnection extends HttpURLConnection {
  public static void install() {
    URLStreamHandler h = new URLStreamHandler() {
      @Override protected java.net.URLConnection openConnection(URL u) {
        return "https".equals(u.getProtocol()) ? new a2w.jdk.HttpsURLConnection(u) : new XhrConnection(u);
      }
    };
    // (and file: and jar:, which TeaVM's URL has no handler for)
    URL.setURLStreamHandlerFactory(p -> "http".equals(p) || "https".equals(p) ? h
        : "file".equals(p) ? UrlHandlers.FILE : "jar".equals(p) ? UrlHandlers.JAR : null);
  }

  @JSFunctor interface Done extends JSObject { void done(int status, String statusText, String headers, Int8Array body, String responseUrl); }
  @JSBody(params = {"method", "url", "headers", "body", "sync", "done"}, script =
      "var x = new XMLHttpRequest(), finished = false, threw = false;"
      + "function end() { if (finished) return; finished = true; var b = null;"
      + "  if (x.status) { if (sync) { var t = x.responseText || ''; b = new Int8Array(t.length); for (var i = 0; i < t.length; i++) b[i] = t.charCodeAt(i); }"
      + "  else b = new Int8Array(x.response || new ArrayBuffer(0)); }"
      + "  done(x.status | 0, x.statusText || '', x.getAllResponseHeaders() || '', b, x.responseURL || ''); }"
      + "try { x.open(method, url, !sync);"
      + "  for (var i = 0; i + 1 < headers.length; i += 2) x.setRequestHeader(headers[i], headers[i + 1]);"
      + "  if (sync) x.overrideMimeType('text/plain; charset=x-user-defined'); else { x.responseType = 'arraybuffer'; x.onloadend = end; }"
      + "  x.send(body);"
      + "} catch (e) { threw = true; }"
      + "if (sync) end(); else if (threw) setTimeout(end, 0);")
  static native void request(String method, String url, String[] headers, Int8Array body, boolean sync, Done done);
  @JSBody(script = "return typeof HW !== 'undefined' && !!HW.inNative && HW.inNative();")
  static native boolean inNative();

  private ByteArrayOutputStream out;
  private String finalUrl;
  /** the URL the response came from, after the redirects the browser followed */
  public String finalUrl() {
    try {
      perform();
    } catch (IOException e) {
      // no response
    }
    return finalUrl != null ? finalUrl : url.toString();
  }
  private InputStream in, err;
  private boolean done, failed;
  private final List<String> keys = new ArrayList<>(), values = new ArrayList<>();
  private final Map<String, List<String>> fields = new LinkedHashMap<>();
  private final Map<String, String> byLower = new HashMap<>();

  public XhrConnection(URL u) { super(u); }

  /** request headers the browser refuses to let pages set (it logs an error for each) */
  static boolean forbidden(String k) {
    String l = k.toLowerCase();
    return l.equals("content-length") || l.equals("host") || l.equals("connection") || l.equals("keep-alive") || l.equals("accept-encoding")
        || l.equals("accept-charset") || l.equals("cookie") || l.equals("cookie2") || l.equals("date") || l.equals("dnt") || l.equals("expect")
        || l.equals("referer") || l.equals("te") || l.equals("trailer") || l.equals("transfer-encoding") || l.equals("upgrade") || l.equals("user-agent")
        || l.equals("via") || l.startsWith("proxy-") || l.startsWith("sec-");
  }

  private List<String> headers;
  private Map<String, List<String>> requestHeaders;
  /** the request headers, taken when connecting (they cannot change afterwards) */
  @Override public void connect() {
    if (connected) return;
    requestHeaders = new LinkedHashMap<>(getRequestProperties());
    headers = new ArrayList<>();
    for (Map.Entry<String, List<String>> e : getRequestProperties().entrySet())
      if (e.getKey() != null && !forbidden(e.getKey())) for (String v : e.getValue()) { headers.add(e.getKey()); headers.add(v); }
    connected = true;
  }

  private void perform() throws IOException {
    if (!done) {
      android.os.StrictMode.noteNetwork(); // BlockGuard's onNetwork (NetworkOnMainThreadException under penaltyDeathOnNetwork)
      done = true;
      connect();
      List<String> h = headers;
      String m = method;
      Int8Array body = null;
      if (out != null) {
        if ("GET".equals(m)) m = "POST";   // as Android: writing a body makes a GET a POST
        byte[] b = out.toByteArray();
        body = new Int8Array(b.length);
        for (int i = 0; i < b.length; i++) body.set(i, b[i]);
      }
      // the installed ResponseCache (HttpResponseCache's, or the app's), as OkHttp consults it
      a2w.jdk.net.ResponseCache rc = getUseCaches() && body == null ? a2w.jdk.net.ResponseCache.getDefault() : null;
      android.net.http.HttpResponseCache hc = rc instanceof android.net.http.HttpResponseCache ? (android.net.http.HttpResponseCache) rc : null;
      android.net.http.HttpResponseCache.Entry cached = null;
      boolean get = "GET".equals(m);
      if (rc != null && get) {
        cached = cachedEntry(rc, hc);
        String cc = String.valueOf(requestHeader("Cache-Control")).toLowerCase(java.util.Locale.US);
        boolean noCache = cc.contains("no-cache") || requestHeader("If-None-Match") != null || requestHeader("If-Modified-Since") != null;
        if (cached != null && !noCache && android.net.http.HttpResponseCache.isFresh(cached, System.currentTimeMillis())) {
          serve(cached);
          if (hc != null) hc.trackResponse(false, true);
          return;
        }
        if (cc.contains("only-if-cached")) {
          responseCode = 504;
          responseMessage = "Unsatisfiable Request (only-if-cached)";
          err = new ByteArrayInputStream(new byte[0]);
          if (hc != null) hc.trackResponse(false, false);
          return;
        }
        if (cached != null && !noCache) {
          // revalidate the stale entry with its validators
          h = new ArrayList<>(h);
          String etag = cached.header("ETag"), lm = cached.header("Last-Modified");
          if (etag != null) { h.add("If-None-Match"); h.add(etag); }
          else if (lm != null) { h.add("If-Modified-Since"); h.add(lm); }
          else cached = null;
        } else {
          cached = null;
        }
      }
      long sent = System.currentTimeMillis();
      Object[] r = inNative() ? send(m, h.toArray(new String[0]), body, true) : sendAsync(m, h.toArray(new String[0]), body);
      int status = (Integer) r[0];
      if (r.length > 4 && r[4] != null && !((String) r[4]).isEmpty()) finalUrl = (String) r[4];
      if (status == 0) failed = true;
      else if (status == 304 && cached != null) {
        // the server confirmed the entry: served with the new headers, and stored again
        android.net.http.HttpResponseCache.Entry updated = cached;
        List<String> nk = new ArrayList<>(), nv = new ArrayList<>();
        for (String line : ((String) r[2]).split("\r\n")) {
          int c = line.indexOf(':');
          if (c > 0) { nk.add(line.substring(0, c).trim()); nv.add(line.substring(c + 1).trim()); }
        }
        for (int i = 0; i < nk.size(); i++) {
          for (int j = updated.keys.size() - 1; j >= 0; j--) if (updated.keys.get(j).equalsIgnoreCase(nk.get(i))) { updated.keys.remove(j); updated.values.remove(j); }
        }
        updated.keys.addAll(nk);
        updated.values.addAll(nv);
        updated.sentMillis = sent;
        updated.receivedMillis = System.currentTimeMillis();
        serve(updated);
        if (hc != null) {
          hc.trackConditionalCacheHit();
          hc.trackResponse(true, true);
          hc.store(updated, requestHeaders);
        }
      } else {
        responseCode = status;
        responseMessage = (String) r[1];
        parseHeaders((String) r[2]);
        Int8Array a = (Int8Array) r[3];
        byte[] bytes = new byte[a == null ? 0 : a.getLength()];
        for (int i = 0; i < bytes.length; i++) bytes[i] = a.get(i);
        if (status >= 400) err = new ByteArrayInputStream(bytes); else in = new ByteArrayInputStream(bytes);
        if (hc != null) hc.trackResponse(true, false);
        if (rc != null) cacheResponse(rc, hc, m, bytes, sent);
      }
    }
    if (failed) throw new IOException("Unable to reach " + url + " (no network, or refused by the browser's CORS policy)");
  }
  private String requestHeader(String name) {
    if (requestHeaders == null) return null;
    for (Map.Entry<String, List<String>> e : requestHeaders.entrySet()) {
      if (e.getKey() != null && e.getKey().equalsIgnoreCase(name) && !e.getValue().isEmpty()) return e.getValue().get(0);
    }
    return null;
  }

  /** the stored response for this GET: HttpResponseCache's entry, or the app's ResponseCache's CacheResponse */
  private android.net.http.HttpResponseCache.Entry cachedEntry(a2w.jdk.net.ResponseCache rc, android.net.http.HttpResponseCache hc) {
    if (hc != null) return hc.lookup(url.toString(), requestHeaders);
    try {
      a2w.jdk.net.CacheResponse cr = rc.get(new java.net.URI(url.toString()), "GET", requestHeaders);
      if (cr == null) return null;
      android.net.http.HttpResponseCache.Entry e = new android.net.http.HttpResponseCache.Entry();
      e.url = url.toString();
      for (Map.Entry<String, List<String>> x : cr.getHeaders().entrySet()) {
        if (x.getKey() == null) {
          String line = x.getValue().isEmpty() ? "" : x.getValue().get(0);
          String[] parts = line.split(" ", 3);
          e.code = parts.length > 1 ? Integer.parseInt(parts[1]) : 200;
          e.message = parts.length > 2 ? parts[2] : "";
        } else {
          for (String v : x.getValue()) { e.keys.add(x.getKey()); e.values.add(v); }
        }
      }
      if (e.code == 0) e.code = 200;
      String sentAt = e.header("X-Android-Sent-Millis"), receivedAt = e.header("X-Android-Received-Millis");
      long now = System.currentTimeMillis();
      e.sentMillis = sentAt != null ? Long.parseLong(sentAt) : now;
      e.receivedMillis = receivedAt != null ? Long.parseLong(receivedAt) : now;
      e.body = readAll(cr.getBody());
      return e;
    } catch (Exception x) {
      return null;
    }
  }

  private static byte[] readAll(InputStream in) throws IOException {
    ByteArrayOutputStream o = new ByteArrayOutputStream();
    byte[] b = new byte[8192];
    for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
    in.close();
    return o.toByteArray();
  }

  private void serve(android.net.http.HttpResponseCache.Entry e) {
    responseCode = e.code;
    responseMessage = e.message;
    for (int i = 0; i < e.keys.size(); i++) {
      String k = e.keys.get(i), v = e.values.get(i);
      keys.add(k); values.add(v);
      fields.computeIfAbsent(k, x -> new ArrayList<>()).add(v);
      byLower.put(k.toLowerCase(), v);
    }
    byte[] b = e.body == null ? new byte[0] : e.body;
    if (e.code >= 400) err = new ByteArrayInputStream(b); else in = new ByteArrayInputStream(b);
  }

  /** a network response stored (when cacheable), or the URL's entry invalidated by an unsafe method */
  private void cacheResponse(a2w.jdk.net.ResponseCache rc, android.net.http.HttpResponseCache hc, String m, byte[] bytes, long sent) {
    if (!"GET".equals(m)) {
      if (hc != null && !"HEAD".equals(m) && !"OPTIONS".equals(m)) hc.remove(url.toString());
      return;
    }
    android.net.http.HttpResponseCache.Entry e = new android.net.http.HttpResponseCache.Entry();
    e.url = url.toString();
    e.code = responseCode;
    e.message = responseMessage;
    e.keys.addAll(keys);
    e.values.addAll(values);
    e.body = bytes;
    e.sentMillis = sent;
    e.receivedMillis = System.currentTimeMillis();
    if (!android.net.http.HttpResponseCache.isCacheable(e, requestHeaders)) return;
    if (hc != null) {
      hc.store(e, requestHeaders);
      return;
    }
    try {
      a2w.jdk.net.CacheRequest req = rc.put(new java.net.URI(url.toString()), this);
      if (req != null) {
        OutputStream o = req.getBody();
        o.write(bytes);
        o.close();
      }
    } catch (Exception x) {
      // the app's cache refused it
    }
  }

  private Object[] send(String m, String[] h, Int8Array body, boolean sync) {
    Object[][] box = new Object[1][];
    request(m, url.toString(), h, body, sync, (st, text, headers, b, ru) -> box[0] = new Object[] {st, text, headers, b, ru});
    return box[0] != null ? box[0] : new Object[] {0, "", "", null};
  }
  @Async private native Object[] sendAsync(String m, String[] h, Int8Array body);
  private void sendAsync(String m, String[] h, Int8Array body, AsyncCallback<Object[]> cb) {
    request(m, url.toString(), h, body, false, (st, text, headers, b, ru) -> cb.complete(new Object[] {st, text, headers, b, ru}));
  }

  private void parseHeaders(String all) {
    for (String line : all.split("\r\n")) {
      int c = line.indexOf(':');
      if (c <= 0) continue;
      String k = line.substring(0, c).trim(), v = line.substring(c + 1).trim();
      keys.add(k); values.add(v);
      fields.computeIfAbsent(k, x -> new ArrayList<>()).add(v);
      byLower.put(k.toLowerCase(), v);
    }
  }

  @Override public InputStream getInputStream() throws IOException {
    perform();
    if (responseCode >= 400) {
      if (responseCode == 404 || responseCode == 410) throw new FileNotFoundException(url.toString());
      throw new IOException("Server returned HTTP response code: " + responseCode + " for URL: " + url);
    }
    return in;
  }
  @Override public InputStream getErrorStream() { return done && !failed ? err : null; }
  @Override public OutputStream getOutputStream() throws IOException {
    if (done) throw new IOException("the request was already sent");
    if (out == null) out = new ByteArrayOutputStream();
    return out;
  }
  @Override public int getResponseCode() throws IOException { perform(); return responseCode; }
  @Override public String getResponseMessage() throws IOException { perform(); return responseMessage; }
  private boolean tryPerform() { try { perform(); return true; } catch (IOException e) { return false; } }
  @Override public String getHeaderField(String k) { return k != null && tryPerform() ? byLower.get(k.toLowerCase()) : null; }
  @Override public String getHeaderField(int n) { return tryPerform() && n >= 0 && n < values.size() ? values.get(n) : null; }
  @Override public String getHeaderFieldKey(int n) { return tryPerform() && n >= 0 && n < keys.size() ? keys.get(n) : null; }
  @Override public Map<String, List<String>> getHeaderFields() { tryPerform(); return Collections.unmodifiableMap(fields); }
  @Override public int getContentLength() { String v = getHeaderField("content-length"); try { return v == null ? -1 : Integer.parseInt(v.trim()); } catch (NumberFormatException e) { return -1; } }
  /** (TeaVM's URLConnection has neither: calls through javax.net.ssl.HttpsURLConnection, which is this class, land here) */
  public long getContentLengthLong() { String v = getHeaderField("content-length"); try { return v == null ? -1 : Long.parseLong(v.trim()); } catch (NumberFormatException e) { return -1; } }
  public long getHeaderFieldLong(String name, long dflt) { String v = getHeaderField(name); try { return v == null ? dflt : Long.parseLong(v.trim()); } catch (NumberFormatException e) { return dflt; } }
  @Override public String getContentType() { return getHeaderField("content-type"); }
  @Override public String getContentEncoding() { return getHeaderField("content-encoding"); }
  @Override public boolean usingProxy() { return false; }
  @Override public void disconnect() { connected = false; }
}
